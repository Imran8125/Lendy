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
    val productId: Long? = null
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

sealed interface NluIntent {
    val rawTranscript: String
    val confidence: Float

    data class TransactionEntry(
        val customerName: String,
        val customerId: Long? = null,
        val items: List<ParsedItem>,
        val amountPaid: Double = 0.0,
        override val confidence: Float = 0.95f,
        val unresolvedFields: List<String> = emptyList(),
        override val rawTranscript: String
    ) : NluIntent

    data class PriceUpdate(
        val updates: List<ParsedPriceUpdate>,
        override val confidence: Float = 0.95f,
        val unresolvedFields: List<String> = emptyList(),
        override val rawTranscript: String
    ) : NluIntent

    data class Query(
        val queryKind: QueryKind,
        val subject: QuerySubject? = null,
        val filters: Map<String, String> = emptyMap(),
        override val confidence: Float = 0.95f,
        override val rawTranscript: String
    ) : NluIntent

    data class Payment(
        val customerName: String,
        val customerId: Long? = null,
        val amount: Double,
        override val confidence: Float = 0.95f,
        val unresolvedFields: List<String> = emptyList(),
        override val rawTranscript: String
    ) : NluIntent

    data class Correction(
        val targetField: String?,
        val correctedValue: String,
        override val confidence: Float = 0.90f,
        override val rawTranscript: String
    ) : NluIntent

    data class Unknown(
        val reason: String,
        override val confidence: Float = 0.0f,
        override val rawTranscript: String
    ) : NluIntent
}
