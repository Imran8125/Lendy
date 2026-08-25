package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val phone: String? = null,
    val createdBy: String = "staff_1",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val defaultUnit: String = "kg",
    val createdBy: String = "staff_1",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "price_history",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["productId"])]
)
data class PriceHistory(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val productId: Long,
    val price: Double,
    val unit: String,
    val effectiveFrom: Long = System.currentTimeMillis(),
    val createdBy: String = "staff_1"
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["customerId"])]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val customerId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val subtotal: Double,
    val amountPaidAtSale: Double,
    val dueAmount: Double,
    val createdBy: String = "staff_1",
    val edited: Boolean = false,
    val editAuditJson: String = "[]" // JSON array of audit logs
)

@Entity(
    tableName = "transaction_items",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["transactionId"])]
)
data class TransactionItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val transactionId: Long,
    val productId: Long,
    val productName: String,
    val quantity: Double,
    val unit: String,
    val priceAtSale: Double,
    val lineTotal: Double
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["customerId"])]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val customerId: Long,
    val amount: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val linkedTransactionId: Long? = null,
    val notes: String? = null,
    val createdBy: String = "staff_1"
)

// Domain / View models

data class CustomerWithBalance(
    val customer: Customer,
    val totalDue: Double,
    val totalPurchases: Double,
    val totalPaid: Double,
    val lastActivityTime: Long,
    val activeTransactionsCount: Int
)

data class TransactionWithDetails(
    val transaction: TransactionEntity,
    val customerName: String,
    val customerPhone: String?,
    val items: List<TransactionItemEntity>
)

data class ProductWithCurrentPrice(
    val product: Product,
    val currentPrice: Double?,
    val unit: String,
    val lastUpdated: Long? = null
)

data class ProductPriceHistoryItem(
    val priceHistory: PriceHistory,
    val productName: String
)

data class LedgerHistoryEntry(
    val id: Long,
    val type: LedgerEntryType, // SALE or PAYMENT
    val timestamp: Long,
    val customerId: Long,
    val customerName: String,
    val totalAmount: Double,
    val paidAmount: Double,
    val dueAmount: Double,
    val itemsSummary: String,
    val isEdited: Boolean = false
)

enum class LedgerEntryType {
    SALE,
    PAYMENT
}

data class QuickStats(
    val todaysSales: Double,
    val totalOutstandingDues: Double,
    val customersWithDuesCount: Int,
    val totalCustomersCount: Int
)
