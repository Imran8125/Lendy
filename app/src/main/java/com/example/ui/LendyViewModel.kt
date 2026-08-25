package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.model.Customer
import com.example.data.model.CustomerWithBalance
import com.example.data.model.LedgerHistoryEntry
import com.example.data.model.ProductWithCurrentPrice
import com.example.data.model.QuickStats
import com.example.data.model.TransactionItemEntity
import com.example.data.repository.LendyRepository
import com.example.export.LedgerExporter
import com.example.nlu.AudioFormat
import com.example.nlu.FailReason
import com.example.nlu.GeminiNluProvider
import com.example.nlu.InferenceConfig
import com.example.nlu.InferenceProvider
import com.example.nlu.IntentResult
import com.example.nlu.OpenRouterNemotronOmniProvider
import com.example.nlu.ParsedIntent
import com.example.nlu.ParsedItem
import com.example.nlu.ParsedPriceUpdate
import com.example.nlu.PromptContext
import com.example.nlu.QueryKind
import com.example.nlu.RateLimitException
import com.example.nlu.ResponseParser
import com.example.nlu.RuleBasedNluProvider
import com.example.security.AppLockManager
import com.example.speech.AudioRecordState
import com.example.speech.AudioRecorder
import com.example.speech.VoiceCaptureState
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
import java.io.IOException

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
    val audioRecorder: AudioRecorder
    val appLockManager: AppLockManager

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

    private val _activeProviderId = MutableStateFlow(InferenceConfig.MODEL_ID)
    val activeProviderId: StateFlow<String> = _activeProviderId.asStateFlow()

    private var countdownJob: Job? = null
    private var inFlightInference = false

    // Pluggable inference providers
    private val openRouterProvider = OpenRouterNemotronOmniProvider(application)
    private val geminiProvider = GeminiNluProvider(application)
    private val ruleBasedProvider = RuleBasedNluProvider()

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
        audioRecorder = AudioRecorder(application)
        appLockManager = AppLockManager(application)
        _isAppLocked.value = appLockManager.isLockEnabled

        // Listen to audio recorder state
        viewModelScope.launch {
            audioRecorder.recordState.collect { recordState ->
                when (recordState) {
                    is AudioRecordState.Completed -> {
                        processAudioRecording(recordState.wavBytes, recordState.durationMs)
                    }
                    is AudioRecordState.Error -> {
                        voiceRecognizer.setError(recordState.message)
                    }
                    else -> {}
                }
            }
        }

        // Listen to voice speech recognizer state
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

    // Voice Capture Controls
    fun openVoiceAssistant() {
        _isVoiceOverlayOpen.value = true
        if (!voiceRecognizer.isNetworkAvailable()) {
            // Friendly prompt if offline
            Log.d("LendyVM", "Network offline, speech will use local fallback if available.")
        }
        voiceRecognizer.startListening()
    }

    fun closeVoiceAssistant() {
        voiceRecognizer.stopListening()
        audioRecorder.reset()
        _isVoiceOverlayOpen.value = false
        voiceRecognizer.reset()
        inFlightInference = false
    }

    fun toggleAudioRecording() {
        if (audioRecorder.isCurrentlyRecording) {
            audioRecorder.stopRecording()
        } else {
            audioRecorder.startRecording(viewModelScope)
        }
    }

    fun simulateVoiceCommand(text: String) {
        voiceRecognizer.simulateTranscript(text)
    }

    /**
     * Core Pipeline: Audio Bytes -> Cloud Inference -> ResponseParser -> Confirmation / Query
     */
    private fun processAudioRecording(audioBytes: ByteArray, durationMs: Long) {
        if (inFlightInference) return
        inFlightInference = true

        viewModelScope.launch {
            voiceRecognizer.setProcessing("Understanding audio...")
            val products = productsWithPrices.value
            val customers = repository.allCustomers.first()
            val promptContext = PromptContext(products = products, recentCustomers = customers)

            try {
                // Call OpenRouter audio chat completion
                val rawJson = openRouterProvider.transcribeAndExtract(
                    audioBytes = audioBytes,
                    audioFormat = AudioFormat.WAV_16K_MONO,
                    promptContext = promptContext
                )

                handleRawJsonResponse(rawJson, rawTranscript = "Spoken Audio (${durationMs / 1000}s)", products, customers)
            } catch (e: RateLimitException) {
                Log.e("LendyVM", "Rate limited on OpenRouter: ${e.message}")
                voiceRecognizer.setError("Too many requests — try again in a moment", isRateLimit = true)
            } catch (e: IOException) {
                Log.w("LendyVM", "OpenRouter audio inference failed: ${e.message}, falling back to Gemini")
                try {
                    val rawJson = geminiProvider.transcribeAndExtract(
                        audioBytes = audioBytes,
                        audioFormat = AudioFormat.WAV_16K_MONO,
                        promptContext = promptContext
                    )
                    handleRawJsonResponse(rawJson, rawTranscript = "Spoken Audio", products, customers)
                } catch (e2: Exception) {
                    voiceRecognizer.setError("Didn't catch that — tap to try again.")
                }
            } catch (e: Exception) {
                Log.e("LendyVM", "Voice capture exception: ${e.message}", e)
                voiceRecognizer.setError("Didn't catch that — tap to try again.")
            } finally {
                inFlightInference = false
            }
        }
    }

    /**
     * Core Pipeline: Text Transcript -> Inference Provider -> ResponseParser -> IntentResult
     */
    fun processTranscript(transcript: String) {
        if (inFlightInference) return
        inFlightInference = true

        viewModelScope.launch {
            voiceRecognizer.setProcessing("Understanding...")
            val products = productsWithPrices.value
            val customers = repository.allCustomers.first()
            val promptContext = PromptContext(products = products, recentCustomers = customers)

            try {
                // Try OpenRouter first per spec, then Gemini, then Rule-based engine
                val rawJson = try {
                    openRouterProvider.extractFromText(transcript, promptContext)
                } catch (e: RateLimitException) {
                    throw e
                } catch (e: Exception) {
                    try {
                        geminiProvider.extractFromText(transcript, promptContext)
                    } catch (e2: Exception) {
                        ruleBasedProvider.extractFromText(transcript, promptContext)
                    }
                }

                handleRawJsonResponse(rawJson, rawTranscript = transcript, products, customers)
            } catch (e: RateLimitException) {
                voiceRecognizer.setError("Too many requests — try again in a moment", isRateLimit = true)
            } catch (e: Exception) {
                Log.e("LendyVM", "Transcript processing error: ${e.message}")
                // Fallback to rule engine immediately
                val fallbackJson = ruleBasedProvider.extractFromText(transcript, promptContext)
                handleRawJsonResponse(fallbackJson, rawTranscript = transcript, products, customers)
            } finally {
                inFlightInference = false
            }
        }
    }

    private suspend fun handleRawJsonResponse(
        rawJson: String,
        rawTranscript: String,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ) {
        val result = ResponseParser.parse(rawJson, rawTranscript)

        when (result) {
            is IntentResult.Valid -> {
                _isVoiceOverlayOpen.value = false
                voiceRecognizer.reset()
                routeParsedIntent(result.intent, products, customers)
            }

            is IntentResult.Partial -> {
                _isVoiceOverlayOpen.value = false
                voiceRecognizer.reset()
                routeParsedIntent(result.intent, products, customers)
            }

            is IntentResult.Failed -> {
                val errorMsg = when (result.reason) {
                    FailReason.RATE_LIMITED -> "Too many requests — try again in a moment"
                    FailReason.NO_SPEECH_DETECTED, FailReason.EMPTY_RESPONSE -> "Didn't hear anything, try again."
                    FailReason.NETWORK_ERROR, FailReason.TIMEOUT -> "Network issue. Please check your connection."
                    else -> "Didn't catch that — tap to try again."
                }
                voiceRecognizer.setError(errorMsg, isRateLimit = result.reason == FailReason.RATE_LIMITED)
            }
        }
    }

    private suspend fun routeParsedIntent(
        intent: ParsedIntent,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ) {
        when (intent) {
            is ParsedIntent.TransactionEntry -> {
                setupTransactionConfirmation(intent, products, customers)
            }

            is ParsedIntent.PriceUpdate -> {
                setupPriceUpdateConfirmation(intent, products)
            }

            is ParsedIntent.Payment -> {
                setupPaymentConfirmation(intent)
            }

            is ParsedIntent.Query -> {
                handleQueryIntent(intent)
            }

            is ParsedIntent.Correction -> {
                handleCorrectionIntent(intent)
            }

            is ParsedIntent.Unknown -> {
                showSnackbar("Could not understand utterance: \"${intent.rawTranscript}\"")
            }
        }
    }

    private fun setupTransactionConfirmation(
        intent: ParsedIntent.TransactionEntry,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ) {
        // Resolve prices, units, and products
        val resolvedItems = intent.items.map { item ->
            val matchedProd = products.find { it.product.name.equals(item.product, ignoreCase = true) }
            item.copy(
                resolvedPrice = item.resolvedPrice ?: matchedProd?.currentPrice,
                productId = item.productId ?: matchedProd?.product?.id,
                unit = if (item.unit.isBlank()) matchedProd?.unit ?: "kg" else item.unit,
                productUnmatched = (matchedProd == null && item.resolvedPrice == null)
            )
        }

        val subtotal = resolvedItems.sumOf { it.lineTotal }
        val due = (subtotal - intent.amountPaid).coerceAtLeast(0.0)

        val matchedCust = customers.find { it.name.equals(intent.customerName, ignoreCase = true) }

        _confirmationState.value = ConfirmationState.TransactionConfirmation(
            customerName = matchedCust?.name ?: intent.customerName,
            customerId = matchedCust?.id ?: intent.customerId,
            items = resolvedItems,
            amountPaid = intent.amountPaid,
            subtotal = subtotal,
            dueAmount = due,
            unresolvedFields = intent.unresolvedFields,
            rawTranscript = intent.rawTranscript
        )

        startCountdownTimer()
    }

    private fun setupPriceUpdateConfirmation(
        intent: ParsedIntent.PriceUpdate,
        products: List<ProductWithCurrentPrice>
    ) {
        val mappedUpdates = intent.updates.map { update ->
            val matchedProd = products.find { it.product.name.equals(update.product, ignoreCase = true) }
            update.copy(
                productId = matchedProd?.product?.id,
                oldPrice = matchedProd?.currentPrice,
                unit = if (update.unit.isBlank()) matchedProd?.unit ?: "kg" else update.unit
            )
        }

        _confirmationState.value = ConfirmationState.PriceUpdateConfirmation(
            updates = mappedUpdates,
            unresolvedFields = intent.unresolvedFields,
            rawTranscript = intent.rawTranscript
        )
        startCountdownTimer()
    }

    private suspend fun setupPaymentConfirmation(intent: ParsedIntent.Payment) {
        val customers = customersWithBalances.value
        val matched = customers.find { it.customer.name.equals(intent.customerName, ignoreCase = true) }
        val currentDue = matched?.totalDue ?: 0.0
        val remaining = (currentDue - intent.amount).coerceAtLeast(0.0)

        _confirmationState.value = ConfirmationState.PaymentConfirmation(
            customerName = matched?.customer?.name ?: intent.customerName,
            customerId = matched?.customer?.id,
            amount = intent.amount,
            currentDueBalance = currentDue,
            newRemainingDue = remaining,
            rawTranscript = intent.rawTranscript
        )
        startCountdownTimer()
    }

    private fun handleQueryIntent(intent: ParsedIntent.Query) {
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
                    _queryResultState.value = DynamicQueryResultState.NoResult("Try asking: \"What does Ramesh owe?\" or \"Today's sales\"")
                }
            }
        }
    }

    private fun handleCorrectionIntent(intent: ParsedIntent.Correction) {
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
            val updatedUnresolved = current.unresolvedFields.filter { it != "customer_name" }
            _confirmationState.value = current.copy(
                customerName = name,
                customerId = matched?.customer?.id,
                unresolvedFields = updatedUnresolved
            )
        }
    }

    fun updateConfirmationItem(index: Int, qty: Double, unit: String, price: Double) {
        val current = _confirmationState.value
        if (current is ConfirmationState.TransactionConfirmation) {
            val items = current.items.toMutableList()
            if (index in items.indices) {
                val old = items[index]
                items[index] = old.copy(quantity = qty, unit = unit, resolvedPrice = price, productUnmatched = false)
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
                productId = matched?.product?.id,
                productUnmatched = false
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
            // Hard block per PRD FR15/FR25 & IMPLEMENTATION.md §6
            val unresolvedPriceItem = current.items.find { (it.resolvedPrice ?: 0.0) <= 0.0 }
            if (unresolvedPriceItem != null) {
                showSnackbar("Please set a price for ${unresolvedPriceItem.product} before confirming.")
                return
            }

            if (current.customerName.isBlank()) {
                showSnackbar("Please provide customer name before confirming.")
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
