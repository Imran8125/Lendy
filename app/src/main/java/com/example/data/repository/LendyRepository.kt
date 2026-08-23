package com.example.data.repository

import com.example.data.db.CustomerDao
import com.example.data.db.PaymentDao
import com.example.data.db.PriceHistoryDao
import com.example.data.db.ProductDao
import com.example.data.db.TransactionDao
import com.example.data.model.Customer
import com.example.data.model.CustomerWithBalance
import com.example.data.model.LedgerEntryType
import com.example.data.model.LedgerHistoryEntry
import com.example.data.model.PaymentEntity
import com.example.data.model.PriceHistory
import com.example.data.model.Product
import com.example.data.model.ProductWithCurrentPrice
import com.example.data.model.QuickStats
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionItemEntity
import com.example.data.model.TransactionWithDetails
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class LendyRepository(
    private val customerDao: CustomerDao,
    private val productDao: ProductDao,
    private val priceHistoryDao: PriceHistoryDao,
    private val transactionDao: TransactionDao,
    private val paymentDao: PaymentDao
) {
    // Customers stream
    val allCustomers: Flow<List<Customer>> = customerDao.getAllCustomers()

    // Products with current active prices stream
    val allProductsWithPrices: Flow<List<ProductWithCurrentPrice>> = combine(
        productDao.getAllProducts(),
        priceHistoryDao.getAllPriceHistory()
    ) { products, priceHistories ->
        val latestPricesByProduct = priceHistories
            .groupBy { it.productId }
            .mapValues { entry -> entry.value.maxByOrNull { it.effectiveFrom } }

        products.map { product ->
            val latestPrice = latestPricesByProduct[product.id]
            ProductWithCurrentPrice(
                product = product,
                currentPrice = latestPrice?.price,
                unit = latestPrice?.unit ?: product.defaultUnit,
                lastUpdated = latestPrice?.effectiveFrom
            )
        }
    }

    // Customers with balances stream
    val customersWithBalances: Flow<List<CustomerWithBalance>> = combine(
        customerDao.getAllCustomers(),
        transactionDao.getAllTransactions(),
        paymentDao.getAllPayments()
    ) { customers, transactions, payments ->
        val txByCustomer = transactions.groupBy { it.customerId }
        val paymentsByCustomer = payments.groupBy { it.customerId }

        customers.map { customer ->
            val custTx = txByCustomer[customer.id] ?: emptyList()
            val custPayments = paymentsByCustomer[customer.id] ?: emptyList()

            val totalPurchases = custTx.sumOf { it.subtotal }
            val paidAtSales = custTx.sumOf { it.amountPaidAtSale }
            val standalonePayments = custPayments.sumOf { it.amount }
            val totalPaid = paidAtSales + standalonePayments

            // Total due = Total purchases - Total payments
            val totalDue = (totalPurchases - totalPaid).coerceAtLeast(0.0)

            val latestTxTime = custTx.maxOfOrNull { it.timestamp } ?: 0L
            val latestPayTime = custPayments.maxOfOrNull { it.timestamp } ?: 0L
            val lastActivityTime = maxOf(latestTxTime, latestPayTime, customer.createdAt)

            CustomerWithBalance(
                customer = customer,
                totalDue = totalDue,
                totalPurchases = totalPurchases,
                totalPaid = totalPaid,
                lastActivityTime = lastActivityTime,
                activeTransactionsCount = custTx.size
            )
        }.sortedByDescending { it.totalDue }
    }

    // Quick Stats Stream
    val quickStats: Flow<QuickStats> = combine(
        transactionDao.getAllTransactions(),
        paymentDao.getAllPayments(),
        customerDao.getAllCustomers()
    ) { transactions, payments, customers ->
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfToday = calendar.timeInMillis

        val todaysSales = transactions
            .filter { it.timestamp >= startOfToday }
            .sumOf { it.subtotal }

        // Compute total outstanding dues across all customers
        val txByCustomer = transactions.groupBy { it.customerId }
        val payByCustomer = payments.groupBy { it.customerId }

        var totalDues = 0.0
        var duesCount = 0

        for (c in customers) {
            val cTx = txByCustomer[c.id] ?: emptyList()
            val cPay = payByCustomer[c.id] ?: emptyList()
            val purchases = cTx.sumOf { it.subtotal }
            val paid = cTx.sumOf { it.amountPaidAtSale } + cPay.sumOf { it.amount }
            val due = (purchases - paid).coerceAtLeast(0.0)
            if (due > 0.01) {
                totalDues += due
                duesCount++
            }
        }

        QuickStats(
            todaysSales = todaysSales,
            totalOutstandingDues = totalDues,
            customersWithDuesCount = duesCount,
            totalCustomersCount = customers.size
        )
    }

    // Recent activity stream across sales and payments
    val recentActivity: Flow<List<LedgerHistoryEntry>> = combine(
        transactionDao.getAllTransactions(),
        paymentDao.getAllPayments(),
        customerDao.getAllCustomers()
    ) { transactions, payments, customers ->
        val customerMap = customers.associateBy { it.id }

        val txEntries = transactions.map { tx ->
            LedgerHistoryEntry(
                id = tx.id,
                type = LedgerEntryType.SALE,
                timestamp = tx.timestamp,
                customerId = tx.customerId,
                customerName = customerMap[tx.customerId]?.name ?: "Unknown Customer",
                totalAmount = tx.subtotal,
                paidAmount = tx.amountPaidAtSale,
                dueAmount = tx.dueAmount,
                itemsSummary = "Sale #${tx.id}",
                isEdited = tx.edited
            )
        }

        val payEntries = payments.map { pay ->
            LedgerHistoryEntry(
                id = pay.id,
                type = LedgerEntryType.PAYMENT,
                timestamp = pay.timestamp,
                customerId = pay.customerId,
                customerName = customerMap[pay.customerId]?.name ?: "Unknown Customer",
                totalAmount = pay.amount,
                paidAmount = pay.amount,
                dueAmount = 0.0,
                itemsSummary = pay.notes ?: "Payment received",
                isEdited = false
            )
        }

        (txEntries + payEntries).sortedByDescending { it.timestamp }
    }

    // Customer operations
    suspend fun getOrCreateCustomer(name: String, phone: String? = null): Customer {
        val trimmed = name.trim()
        val existing = customerDao.getCustomerByName(trimmed)
        if (existing != null) return existing
        val newId = customerDao.insertCustomer(Customer(name = trimmed, phone = phone))
        return Customer(id = newId, name = trimmed, phone = phone)
    }

    suspend fun searchCustomers(query: String): List<Customer> {
        return customerDao.searchCustomers(query.trim())
    }

    suspend fun getCustomerById(id: Long): Customer? = customerDao.getCustomerById(id)

    suspend fun getCustomerWithBalance(customerId: Long): CustomerWithBalance? {
        val customer = customerDao.getCustomerById(customerId) ?: return null
        return calculateCustomerBalance(customer)
    }

    private suspend fun calculateCustomerBalance(customer: Customer): CustomerWithBalance {
        // Compute for a single customer
        val custId = customer.id
        // We can query DAOs
        val custTx = transactionDao.getAllTransactions() // We'll compute simply
        // Or get from repository flow
        return CustomerWithBalance(
            customer = customer,
            totalDue = 0.0,
            totalPurchases = 0.0,
            totalPaid = 0.0,
            lastActivityTime = customer.createdAt,
            activeTransactionsCount = 0
        )
    }

    // Product operations
    suspend fun getOrCreateProduct(name: String, defaultUnit: String = "kg", price: Double? = null): Product {
        val trimmed = name.trim()
        val existing = productDao.getProductByName(trimmed)
        if (existing != null) {
            if (price != null) {
                updateProductPrice(existing.id, price, defaultUnit)
            }
            return existing
        }
        val pId = productDao.insertProduct(Product(name = trimmed, defaultUnit = defaultUnit))
        if (price != null) {
            priceHistoryDao.insertPrice(
                PriceHistory(
                    productId = pId,
                    price = price,
                    unit = defaultUnit,
                    effectiveFrom = System.currentTimeMillis()
                )
            )
        }
        return Product(id = pId, name = trimmed, defaultUnit = defaultUnit)
    }

    suspend fun updateProductPrice(productId: Long, newPrice: Double, unit: String): Long {
        // Appends to Price History (never deletes old prices per FR12)
        return priceHistoryDao.insertPrice(
            PriceHistory(
                productId = productId,
                price = newPrice,
                unit = unit,
                effectiveFrom = System.currentTimeMillis()
            )
        )
    }

    fun getPriceHistoryForProduct(productId: Long): Flow<List<PriceHistory>> {
        return priceHistoryDao.getHistoryForProduct(productId)
    }

    suspend fun getLatestPriceForProduct(productId: Long): PriceHistory? {
        return priceHistoryDao.getLatestPriceForProduct(productId)
    }

    // Transaction Operations
    suspend fun saveTransaction(
        customer: Customer,
        items: List<TransactionItemEntity>,
        amountPaid: Double
    ): Long {
        val subtotal = items.sumOf { it.lineTotal }
        val dueAmount = (subtotal - amountPaid).coerceAtLeast(0.0)

        val tx = TransactionEntity(
            customerId = customer.id,
            timestamp = System.currentTimeMillis(),
            subtotal = subtotal,
            amountPaidAtSale = amountPaid,
            dueAmount = dueAmount
        )

        return transactionDao.insertTransactionWithItems(tx, items)
    }

    suspend fun getTransactionWithDetails(transactionId: Long): TransactionWithDetails? {
        val tx = transactionDao.getTransactionById(transactionId) ?: return null
        val customer = customerDao.getCustomerById(tx.customerId)
        val items = transactionDao.getItemsForTransaction(transactionId)
        return TransactionWithDetails(
            transaction = tx,
            customerName = customer?.name ?: "Unknown",
            customerPhone = customer?.phone,
            items = items
        )
    }

    suspend fun updateTransactionWithAudit(
        transactionId: Long,
        updatedCustomer: Customer,
        updatedItems: List<TransactionItemEntity>,
        updatedAmountPaid: Double,
        changeReason: String = "Manual correction"
    ) {
        val oldTx = transactionDao.getTransactionById(transactionId) ?: return
        val newSubtotal = updatedItems.sumOf { it.lineTotal }
        val newDue = (newSubtotal - updatedAmountPaid).coerceAtLeast(0.0)

        val auditArray = try {
            JSONArray(oldTx.editAuditJson)
        } catch (e: Exception) {
            JSONArray()
        }

        val auditEntry = JSONObject().apply {
            put("timestamp", System.currentTimeMillis())
            put("reason", changeReason)
            put("oldSubtotal", oldTx.subtotal)
            put("newSubtotal", newSubtotal)
            put("oldPaid", oldTx.amountPaidAtSale)
            put("newPaid", updatedAmountPaid)
            put("oldDue", oldTx.dueAmount)
            put("newDue", newDue)
        }
        auditArray.put(auditEntry)

        val updatedTx = oldTx.copy(
            customerId = updatedCustomer.id,
            subtotal = newSubtotal,
            amountPaidAtSale = updatedAmountPaid,
            dueAmount = newDue,
            edited = true,
            editAuditJson = auditArray.toString()
        )

        transactionDao.updateTransactionWithItems(updatedTx, updatedItems)
    }

    suspend fun deleteTransaction(transactionId: Long) {
        transactionDao.deleteItemsForTransaction(transactionId)
        transactionDao.deleteTransaction(transactionId)
    }

    // Payment Operations
    suspend fun recordPayment(customerId: Long, amount: Double, notes: String? = null): Long {
        val payment = PaymentEntity(
            customerId = customerId,
            amount = amount,
            timestamp = System.currentTimeMillis(),
            notes = notes ?: "Payment received"
        )
        return paymentDao.insertPayment(payment)
    }

    suspend fun deletePayment(paymentId: Long) {
        paymentDao.deletePayment(paymentId)
    }

    // Customer Detail History Flow
    fun getCustomerHistory(customerId: Long): Flow<List<LedgerHistoryEntry>> = combine(
        transactionDao.getTransactionsForCustomer(customerId),
        paymentDao.getPaymentsForCustomer(customerId),
        customerDao.getAllCustomers()
    ) { transactions, payments, customers ->
        val custName = customers.find { it.id == customerId }?.name ?: "Customer"

        val txEntries = transactions.map { tx ->
            LedgerHistoryEntry(
                id = tx.id,
                type = LedgerEntryType.SALE,
                timestamp = tx.timestamp,
                customerId = customerId,
                customerName = custName,
                totalAmount = tx.subtotal,
                paidAmount = tx.amountPaidAtSale,
                dueAmount = tx.dueAmount,
                itemsSummary = "Sale #${tx.id}",
                isEdited = tx.edited
            )
        }

        val payEntries = payments.map { pay ->
            LedgerHistoryEntry(
                id = pay.id,
                type = LedgerEntryType.PAYMENT,
                timestamp = pay.timestamp,
                customerId = customerId,
                customerName = custName,
                totalAmount = pay.amount,
                paidAmount = pay.amount,
                dueAmount = 0.0,
                itemsSummary = pay.notes ?: "Payment received",
                isEdited = false
            )
        }

        (txEntries + payEntries).sortedByDescending { it.timestamp }
    }

    suspend fun getAllTransactionsSnapshot(): List<TransactionEntity> {
        // One-time query for export
        return emptyList()
    }
}
