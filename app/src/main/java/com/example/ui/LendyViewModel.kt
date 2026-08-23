package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.model.Customer
import com.example.data.model.CustomerWithBalance
import com.example.data.model.LedgerHistoryEntry
import com.example.data.model.ProductWithCurrentPrice
import com.example.data.model.QuickStats
import com.example.data.model.TransactionItemEntity
import com.example.data.model.TransactionWithDetails
import com.example.data.repository.LendyRepository
import com.example.export.LedgerExporter
import com.example.nlu.GeminiNluProvider
import com.example.nlu.InferenceProvider
import com.example.nlu.NluIntent
import com.example.nlu.ParsedItem
import com.example.nlu.ParsedPriceUpdate
import com.example.nlu.QueryKind
import com.example.nlu.RuleBasedNluProvider
import com.example.security.AppLockManager
import com.example.speech.VoiceRecognizerHelper
import com.example.speech.VoiceState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppScreen {
    data object Home : AppScreen
    data object CustomersList : AppScreen
    data class CustomerDetail(val customerId: Long) : AppScreen
    data object ProductsList : AppScreen
    data class ProductPriceHistory(val productId: Long) : AppScreen
    data object QuerySearch : AppScreen
    data object ManualTransaction : AppScreen
    data object Settings : AppScreen
    data class TransactionDetail(val transactionId: Long) : AppScreen
}

sealed interface ConfirmationState {
    data object None : ConfirmationState

    data class TransactionConfirmation(
        val customerName: String,
        val customerId: Long?,
        val items: List<ParsedItem>,
        val amountPaid: Double,
        val subtotal: Double,
        val dueAmount: Double,
        val unresolvedFields: List<String>,
        val rawTranscript: String,
        val isEditingPriorEntry: Boolean = false,
        val priorTransactionId: Long? = null
    ) : ConfirmationState

    data class PriceUpdateConfirmation(
        val updates: List<ParsedPriceUpdate>,
        val unresolvedFields: List<String>,
        val rawTranscript: String
    ) : ConfirmationState

    data class PaymentConfirmation(
        val customerName: String,
        val customerId: Long?,
        val amount: Double,
        val currentDueBalance: Double,
        val newRemainingDue: Double,
        val rawTranscript: String
    ) : ConfirmationState
}

sealed interface DynamicQueryResultState {
    data object Idle : DynamicQueryResultState
    data class CustomerDue(val customer: CustomerWithBalance, val recentEntries: List<LedgerHistoryEntry>) : DynamicQueryResultState
    data class CustomerHistory(val customerName: String, val entries: List<LedgerHistoryEntry>) : DynamicQueryResultState
    data class AllDues(val customersWithDues: List<CustomerWithBalance>) : DynamicQueryResultState
    data class TodaysSales(val totalSales: Double, val entries: List<LedgerHistoryEntry>) : DynamicQueryResultState
    data class ProductPrice(val productWithPrice: ProductWithCurrentPrice) : DynamicQueryResultState
    data class Ambiguous(val prompt: String, val options: List<String>) : DynamicQueryResultState
    data class NoResult(val message: String) : DynamicQueryResultState
}

class LendyViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: LendyRepository
    val voiceRecognizer: VoiceRecognizerHelper
    val appLockManager: AppLockManager
    private val inferenceProvider: InferenceProvider

    // App state
    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Home)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _confirmationState = MutableStateFlow<ConfirmationState>(ConfirmationState.None)
    val confirmationState: StateFlow<ConfirmationState> = _confirmationState.asStateFlow()

    private val _confirmCountdown = MutableStateFlow(3)
    val confirmCountdown: StateFlow<Int> = _confirmCountdown.asStateFlow()

    private val _queryResultState = MutableStateFlow<DynamicQueryResultState>(DynamicQueryResultState.Idle)
    val queryResultState: StateFlow<DynamicQueryResultState> = _queryResultState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _lastSavedTransactionId = MutableStateFlow<Long?>(null)
    val lastSavedTransactionId: StateFlow<Long?> = _lastSavedTransactionId.asStateFlow()

    private val _isVoiceOverlayOpen = MutableStateFlow(false)
    val isVoiceOverlayOpen: StateFlow<Boolean> = _isVoiceOverlayOpen.asStateFlow()

    private var countdownJob: Job? = null

    init {
        val db = AppDatabase.getDatabase(application, viewModelScope)
        repository = LendyRepository(
            db.customerDao(),
            db.productDao(),
            db.priceHistoryDao(),
            db.transactionDao(),
            db.paymentDao()
        )
        voiceRecognizer = VoiceRecognizerHelper(application)
        appLockManager = AppLockManager(application)
        _isAppLocked.value = appLockManager.isLockEnabled

        // Initialize Pluggable Inference Provider
        inferenceProvider = GeminiNluProvider(fallbackProvider = RuleBasedNluProvider())

        // Collect voice state changes
        viewModelScope.launch {
            voiceRecognizer.voiceState.collect { state ->
                if (state is VoiceState.Success) {
                    processTranscript(state.transcript)
                }
            }
        }
    }

    // Data streams
    val quickStats: StateFlow<QuickStats> = repository.quickStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), QuickStats(0.0, 0.0, 0, 0))

    val customersWithBalances: StateFlow<List<CustomerWithBalance>> = repository.customersWithBalances
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val productsWithPrices: StateFlow<List<ProductWithCurrentPrice>> = repository.allProductsWithPrices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentActivity: StateFlow<List<LedgerHistoryEntry>> = repository.recentActivity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Navigation
    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun navigateBack() {
        if (_confirmationState.value !is ConfirmationState.None) {
            discardConfirmation()
            return
        }
        _currentScreen.value = when (_currentScreen.value) {
            is AppScreen.CustomerDetail -> AppScreen.CustomersList
            is AppScreen.ProductPriceHistory -> AppScreen.ProductsList
            is AppScreen.TransactionDetail -> AppScreen.Home
            is AppScreen.ManualTransaction -> AppScreen.Home
            is AppScreen.QuerySearch -> AppScreen.Home
            is AppScreen.CustomersList -> AppScreen.Home
            is AppScreen.ProductsList -> AppScreen.Home
            is AppScreen.Settings -> AppScreen.Home
            AppScreen.Home -> AppScreen.Home
        }
    }

    // App Lock
    fun unlockApp(pin: String): Boolean {
        if (appLockManager.verifyPin(pin)) {
            _isAppLocked.value = false
            return true
        }
        return false
    }

    fun lockApp() {
        if (appLockManager.isLockEnabled) {
            _isAppLocked.value = true
        }
    }

    fun setLockEnabled(enabled: Boolean, newPin: String? = null) {
        appLockManager.isLockEnabled = enabled
        if (newPin != null && newPin.length == 4) {
            appLockManager.savedPin = newPin
        }
        if (!enabled) {
            _isAppLocked.value = false
        }
    }

    // Voice Capture
    fun openVoiceAssistant() {
        _isVoiceOverlayOpen.value = true
        voiceRecognizer.startListening()
    }

    fun closeVoiceAssistant() {
        voiceRecognizer.stopListening()
        _isVoiceOverlayOpen.value = false
        voiceRecognizer.reset()
    }

    fun simulateVoiceCommand(text: String) {
        _isVoiceOverlayOpen.value = false
        voiceRecognizer.simulateTranscript(text)
    }

    // Core Transcript Processing & Intent Routing
    fun processTranscript(transcript: String) {
        viewModelScope.launch {
            _isVoiceOverlayOpen.value = false
            voiceRecognizer.stopListening()

            val products = productsWithPrices.value
            val customers = repository.allCustomers.first()

            val intent = inferenceProvider.parseUtterance(transcript, products, customers)

            when (intent) {
                is NluIntent.TransactionEntry -> {
                    setupTransactionConfirmation(intent, products, customers)
                }

                is NluIntent.PriceUpdate -> {
                    setupPriceUpdateConfirmation(intent)
                }

                is NluIntent.Payment -> {
                    setupPaymentConfirmation(intent)
                }

                is NluIntent.Query -> {
                    handleQueryIntent(intent)
                }

                is NluIntent.Correction -> {
                    handleCorrectionIntent(intent)
                }

                is NluIntent.Unknown -> {
                    showSnackbar("Could not understand: \"$transcript\". Try tapping manual entry or speaking again.")
                }
            }
        }
    }

    private fun setupTransactionConfirmation(
        intent: NluIntent.TransactionEntry,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ) {
        // Resolve prices and quantities
        val resolvedItems = intent.items.map { item ->
            val matchedProd = products.find { it.product.name.equals(item.product, ignoreCase = true) }
            item.copy(
                resolvedPrice = item.resolvedPrice ?: matchedProd?.currentPrice,
                productId = item.productId ?: matchedProd?.product?.id,
                unit = if (item.unit.isBlank()) matchedProd?.unit ?: "kg" else item.unit
            )
        }

        val subtotal = resolvedItems.sumOf { it.lineTotal }
        val due = (subtotal - intent.amountPaid).coerceAtLeast(0.0)

        _confirmationState.value = ConfirmationState.TransactionConfirmation(
            customerName = intent.customerName,
            customerId = intent.customerId,
            items = resolvedItems,
            amountPaid = intent.amountPaid,
            subtotal = subtotal,
            dueAmount = due,
            unresolvedFields = intent.unresolvedFields,
            rawTranscript = intent.rawTranscript
        )

        startCountdownTimer()
    }

    private fun setupPriceUpdateConfirmation(intent: NluIntent.PriceUpdate) {
        _confirmationState.value = ConfirmationState.PriceUpdateConfirmation(
            updates = intent.updates,
            unresolvedFields = intent.unresolvedFields,
            rawTranscript = intent.rawTranscript
        )
        startCountdownTimer()
    }

    private suspend fun setupPaymentConfirmation(intent: NluIntent.Payment) {
        val customers = customersWithBalances.value
        val matched = customers.find { it.customer.name.equals(intent.customerName, ignoreCase = true) }
        val currentDue = matched?.totalDue ?: 0.0
        val remaining = (currentDue - intent.amount).coerceAtLeast(0.0)

        _confirmationState.value = ConfirmationState.PaymentConfirmation(
            customerName = intent.customerName,
            customerId = matched?.customer?.id,
            amount = intent.amount,
            currentDueBalance = currentDue,
            newRemainingDue = remaining,
            rawTranscript = intent.rawTranscript
        )
        startCountdownTimer()
    }

    private fun handleQueryIntent(intent: NluIntent.Query) {
        viewModelScope.launch {
            _currentScreen.value = AppScreen.QuerySearch

            when (intent.queryKind) {
                QueryKind.DUE_BALANCE -> {
                    val subjectName = intent.subject?.value ?: ""
                    val customers = customersWithBalances.value
                    val matched = customers.find { it.customer.name.contains(subjectName, ignoreCase = true) }

                    if (matched != null) {
                        val history = repository.getCustomerHistory(matched.customer.id).first()
                        _queryResultState.value = DynamicQueryResultState.CustomerDue(matched, history)
                    } else {
                        _queryResultState.value = DynamicQueryResultState.NoResult("No customer named \"$subjectName\" found with active balance.")
                    }
                }

                QueryKind.CUSTOMER_HISTORY -> {
                    val subjectName = intent.subject?.value ?: ""
                    val customers = customersWithBalances.value
                    val matched = customers.find { it.customer.name.contains(subjectName, ignoreCase = true) }

                    if (matched != null) {
                        val history = repository.getCustomerHistory(matched.customer.id).first()
                        _queryResultState.value = DynamicQueryResultState.CustomerHistory(matched.customer.name, history)
                    } else {
                        _queryResultState.value = DynamicQueryResultState.NoResult("No history found for \"$subjectName\".")
                    }
                }

                QueryKind.ALL_DUES_LIST -> {
                    val dues = customersWithBalances.value.filter { it.totalDue > 0.01 }
                    _queryResultState.value = DynamicQueryResultState.AllDues(dues)
                }

                QueryKind.TODAYS_SALES -> {
                    val entries = recentActivity.value.filter {
                        it.type == com.example.data.model.LedgerEntryType.SALE && isToday(it.timestamp)
                    }
                    val total = quickStats.value.todaysSales
                    _queryResultState.value = DynamicQueryResultState.TodaysSales(total, entries)
                }

                QueryKind.PRODUCT_PRICE -> {
                    val prodName = intent.subject?.value ?: ""
                    val matched = productsWithPrices.value.find { it.product.name.contains(prodName, ignoreCase = true) }
                    if (matched != null) {
                        _queryResultState.value = DynamicQueryResultState.ProductPrice(matched)
                    } else {
                        _queryResultState.value = DynamicQueryResultState.NoResult("No product named \"$prodName\" in price list.")
                    }
                }

                QueryKind.GENERAL -> {
                    _queryResultState.value = DynamicQueryResultState.NoResult("Try asking: \"What does John owe?\" or \"Today's sales\"")
                }
            }
        }
    }

    private fun handleCorrectionIntent(intent: NluIntent.Correction) {
        val lastTxId = _lastSavedTransactionId.value
        if (lastTxId != null) {
            viewModelScope.launch {
                val txWithDetails = repository.getTransactionWithDetails(lastTxId)
                if (txWithDetails != null) {
                    val items = txWithDetails.items.map {
                        ParsedItem(
                            rawText = "${it.quantity} ${it.unit} ${it.productName}",
                            product = it.productName,
                            quantity = it.quantity,
                            unit = it.unit,
                            resolvedPrice = it.priceAtSale,
                            productId = it.productId
                        )
                    }
                    _confirmationState.value = ConfirmationState.TransactionConfirmation(
                        customerName = txWithDetails.customerName,
                        customerId = txWithDetails.transaction.customerId,
                        items = items,
                        amountPaid = txWithDetails.transaction.amountPaidAtSale,
                        subtotal = txWithDetails.transaction.subtotal,
                        dueAmount = txWithDetails.transaction.dueAmount,
                        unresolvedFields = emptyList(),
                        rawTranscript = intent.rawTranscript,
                        isEditingPriorEntry = true,
                        priorTransactionId = lastTxId
                    )
                    startCountdownTimer()
                    showSnackbar("Reopened last sale for correction: ${intent.rawTranscript}")
                }
            }
        }
    }

    private fun startCountdownTimer() {
        countdownJob?.cancel()
        _confirmCountdown.value = 3
        countdownJob = viewModelScope.launch {
            for (i in 3 downTo 1) {
                _confirmCountdown.value = i
                delay(1000L)
            }
            _confirmCountdown.value = 0
        }
    }

    // Confirmation Screen Mutations & Confirm Actions
    fun updateConfirmationCustomer(name: String) {
        val current = _confirmationState.value
        if (current is ConfirmationState.TransactionConfirmation) {
            val matched = customersWithBalances.value.find { it.customer.name.equals(name, ignoreCase = true) }
            _confirmationState.value = current.copy(
                customerName = name,
                customerId = matched?.customer?.id
            )
        }
    }

    fun updateConfirmationItem(index: Int, qty: Double, unit: String, price: Double) {
        val current = _confirmationState.value
        if (current is ConfirmationState.TransactionConfirmation) {
            val items = current.items.toMutableList()
            if (index in items.indices) {
                val old = items[index]
                items[index] = old.copy(quantity = qty, unit = unit, resolvedPrice = price)
                val subtotal = items.sumOf { it.lineTotal }
                val due = (subtotal - current.amountPaid).coerceAtLeast(0.0)
                _confirmationState.value = current.copy(
                    items = items,
                    subtotal = subtotal,
                    dueAmount = due
                )
            }
        }
    }

    fun removeConfirmationItem(index: Int) {
        val current = _confirmationState.value
        if (current is ConfirmationState.TransactionConfirmation) {
            val items = current.items.toMutableList()
            if (index in items.indices) {
                items.removeAt(index)
                val subtotal = items.sumOf { it.lineTotal }
                val due = (subtotal - current.amountPaid).coerceAtLeast(0.0)
                _confirmationState.value = current.copy(
                    items = items,
                    subtotal = subtotal,
                    dueAmount = due
                )
            }
        }
    }

    fun addConfirmationItem(productName: String, qty: Double, unit: String, price: Double) {
        val current = _confirmationState.value
        if (current is ConfirmationState.TransactionConfirmation) {
            val matched = productsWithPrices.value.find { it.product.name.equals(productName, ignoreCase = true) }
            val newItem = ParsedItem(
                rawText = "$qty $unit $productName",
                product = matched?.product?.name ?: productName,
                quantity = qty,
                unit = unit,
                resolvedPrice = price,
                productId = matched?.product?.id
            )
            val items = current.items + newItem
            val subtotal = items.sumOf { it.lineTotal }
            val due = (subtotal - current.amountPaid).coerceAtLeast(0.0)
            _confirmationState.value = current.copy(
                items = items,
                subtotal = subtotal,
                dueAmount = due
            )
        }
    }

    fun updateConfirmationAmountPaid(paid: Double) {
        val current = _confirmationState.value
        if (current is ConfirmationState.TransactionConfirmation) {
            val due = (current.subtotal - paid).coerceAtLeast(0.0)
            _confirmationState.value = current.copy(
                amountPaid = paid,
                dueAmount = due
            )
        }
    }

    fun confirmActiveTransaction() {
        val current = _confirmationState.value
        if (current is ConfirmationState.TransactionConfirmation) {
            // Check hard block per FR15/FR25: every item must have a resolved price > 0
            val unresolvedPriceItem = current.items.find { (it.resolvedPrice ?: 0.0) <= 0.0 }
            if (unresolvedPriceItem != null) {
                showSnackbar("Please set a price for ${unresolvedPriceItem.product} before confirming.")
                return
            }

            viewModelScope.launch {
                val customer = repository.getOrCreateCustomer(current.customerName)
                val txItems = current.items.map { item ->
                    val prod = repository.getOrCreateProduct(item.product, item.unit, item.resolvedPrice)
                    TransactionItemEntity(
                        transactionId = 0,
                        productId = prod.id,
                        productName = prod.name,
                        quantity = item.quantity,
                        unit = item.unit,
                        priceAtSale = item.resolvedPrice ?: 0.0,
                        lineTotal = item.lineTotal
                    )
                }

                if (current.isEditingPriorEntry && current.priorTransactionId != null) {
                    repository.updateTransactionWithAudit(
                        transactionId = current.priorTransactionId,
                        updatedCustomer = customer,
                        updatedItems = txItems,
                        updatedAmountPaid = current.amountPaid,
                        changeReason = "Voice/Manual Correction: ${current.rawTranscript}"
                    )
                    _lastSavedTransactionId.value = current.priorTransactionId
                    showSnackbar("Sale updated for ${customer.name}")
                } else {
                    val newTxId = repository.saveTransaction(
                        customer = customer,
                        items = txItems,
                        amountPaid = current.amountPaid
                    )
                    _lastSavedTransactionId.value = newTxId
                    showSnackbar("Sale saved for ${customer.name}! Due: ₹${String.format("%.0f", current.dueAmount)}")
                }

                _confirmationState.value = ConfirmationState.None
                _currentScreen.value = AppScreen.Home
            }
        }
    }

    fun confirmPriceUpdate() {
        val current = _confirmationState.value
        if (current is ConfirmationState.PriceUpdateConfirmation) {
            viewModelScope.launch {
                for (update in current.updates) {
                    val prod = repository.getOrCreateProduct(update.product, update.unit)
                    repository.updateProductPrice(prod.id, update.price, update.unit)
                }
                showSnackbar("Updated prices for ${current.updates.size} products.")
                _confirmationState.value = ConfirmationState.None
                _currentScreen.value = AppScreen.ProductsList
            }
        }
    }

    fun confirmPayment() {
        val current = _confirmationState.value
        if (current is ConfirmationState.PaymentConfirmation) {
            viewModelScope.launch {
                val customer = repository.getOrCreateCustomer(current.customerName)
                repository.recordPayment(customer.id, current.amount, "Payment from ${customer.name}")
                showSnackbar("Recorded payment of ₹${String.format("%.0f", current.amount)} for ${customer.name}")
                _confirmationState.value = ConfirmationState.None
                _currentScreen.value = AppScreen.Home
            }
        }
    }

    fun discardConfirmation() {
        countdownJob?.cancel()
        _confirmationState.value = ConfirmationState.None
    }

    fun undoLastSavedTransaction() {
        val id = _lastSavedTransactionId.value ?: return
        viewModelScope.launch {
            repository.deleteTransaction(id)
            _lastSavedTransactionId.value = null
            showSnackbar("Undid last sale entry.")
        }
    }

    // Manual Entry Submission (routes into Confirmation Screen per DESIGN §5.5)
    fun submitManualTransaction(customerName: String, items: List<ParsedItem>, amountPaid: Double) {
        val subtotal = items.sumOf { it.lineTotal }
        val due = (subtotal - amountPaid).coerceAtLeast(0.0)

        _confirmationState.value = ConfirmationState.TransactionConfirmation(
            customerName = customerName,
            customerId = null,
            items = items,
            amountPaid = amountPaid,
            subtotal = subtotal,
            dueAmount = due,
            unresolvedFields = emptyList(),
            rawTranscript = "Manual Entry"
        )
        startCountdownTimer()
    }

    fun recordStandalonePayment(customerId: Long, customerName: String, amount: Double, notes: String?) {
        viewModelScope.launch {
            repository.recordPayment(customerId, amount, notes)
            showSnackbar("Recorded payment of ₹${String.format("%.0f", amount)} for $customerName")
        }
    }

    fun updateProductPrice(productId: Long, price: Double, unit: String) {
        viewModelScope.launch {
            repository.updateProductPrice(productId, price, unit)
            showSnackbar("Price updated.")
        }
    }

    fun createNewProduct(name: String, unit: String, price: Double) {
        viewModelScope.launch {
            repository.getOrCreateProduct(name, unit, price)
            showSnackbar("Added $name to catalog.")
        }
    }

    fun executeTypedQuery(query: String) {
        processTranscript(query)
    }

    fun exportLedger(context: Context) {
        viewModelScope.launch {
            val customers = customersWithBalances.value
            val activity = recentActivity.value
            val shopName = appLockManager.shopName
            LedgerExporter.exportAndShareLedger(context, shopName, customers, activity)
        }
    }

    fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private fun isToday(timestamp: Long): Boolean {
        val cal1 = java.util.Calendar.getInstance()
        val cal2 = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
        return cal1.get(java.util.Calendar.YEAR) == cal2.get(java.util.Calendar.YEAR) &&
                cal1.get(java.util.Calendar.DAY_OF_YEAR) == cal2.get(java.util.Calendar.DAY_OF_YEAR)
    }
}
