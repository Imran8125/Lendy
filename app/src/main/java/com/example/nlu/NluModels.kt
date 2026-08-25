package com.example.nlu

enum class QueryKind {
    DUE_BALANCE,
    CUSTOMER_HISTORY,
    ALL_DUES_LIST,
    TODAYS_SALES,
    PRODUCT_PRICE,
    GENERAL
}

data class QuerySubject(
    val type: String, // "customer" or "product"
    val value: String
)

data class ParsedItem(
    val rawText: String,
    val product: String,
    val quantity: Double,
    val unit: String,
    val resolvedPrice: Double? = null,
    val productId: Long? = null,
    val productUnmatched: Boolean = false
) {
    val lineTotal: Double
        get() = (resolvedPrice ?: 0.0) * quantity
}

data class ParsedPriceUpdate(
    val rawText: String,
    val product: String,
    val unit: String,
    val price: Double,
    val productId: Long? = null,
    val oldPrice: Double? = null
)

/**
 * Result returned by ResponseParser.parse()
 * Valid: all fields ok
 * Partial: unresolved_fields non-empty, product_unmatched without price, or confidence < 0.6
 * Failed: unparseable / bad shape / network / timeout
 */
sealed class IntentResult {
    data class Valid(val intent: ParsedIntent) : IntentResult()
    data class Partial(val intent: ParsedIntent, val unresolvedFields: List<String>) : IntentResult()
    data class Failed(val reason: FailReason, val rawResponse: String) : IntentResult()
}

enum class FailReason {
    MALFORMED_JSON,
    UNKNOWN_INTENT,
    NETWORK_ERROR,
    TIMEOUT,
    EMPTY_RESPONSE,
    RATE_LIMITED,
    NO_SPEECH_DETECTED
}

/**
 * Shared domain model populated by both Voice Path and Manual Form Path (DESIGN.md §5.5 convergence)
 */
sealed interface ParsedIntent {
    val rawTranscript: String
    val confidence: Float

    data class TransactionEntry(
        val customerName: String,
        val customerId: Long? = null,
        val items: List<ParsedItem>,
        val amountPaid: Double = 0.0,
        override val confidence: Float = 0.95f,
        val unresolvedFields: List<String> = emptyList(),
        override val rawTranscript: String = ""
    ) : ParsedIntent

    data class PriceUpdate(
        val updates: List<ParsedPriceUpdate>,
        override val confidence: Float = 0.95f,
        val unresolvedFields: List<String> = emptyList(),
        override val rawTranscript: String = ""
    ) : ParsedIntent

    data class Query(
        val queryKind: QueryKind,
        val subject: QuerySubject? = null,
        val filters: Map<String, String> = emptyMap(),
        override val confidence: Float = 0.95f,
        override val rawTranscript: String = ""
    ) : ParsedIntent

    data class Payment(
        val customerName: String,
        val customerId: Long? = null,
        val amount: Double,
        override val confidence: Float = 0.95f,
        val unresolvedFields: List<String> = emptyList(),
        override val rawTranscript: String = ""
    ) : ParsedIntent

    data class Correction(
        val targetField: String?,
        val correctedValue: String,
        override val confidence: Float = 0.90f,
        override val rawTranscript: String = ""
    ) : ParsedIntent

    data class Unknown(
        val reason: String,
        override val confidence: Float = 0.0f,
        override val rawTranscript: String = ""
    ) : ParsedIntent
}

// Alias for backwards compatibility where NluIntent was referenced
typealias NluIntent = ParsedIntent
