package com.example.nlu

import org.json.JSONObject

object ResponseParser {

    /**
     * Defensive JSON parser for OpenRouter / Gemini / LLM responses.
     * Never throws an uncaught exception.
     */
    fun parse(rawJson: String, rawTranscript: String = ""): IntentResult {
        if (rawJson.isBlank()) {
            return IntentResult.Failed(FailReason.EMPTY_RESPONSE, rawJson)
        }

        val cleaned = stripMarkdownFences(rawJson).trim()
        val json = try {
            JSONObject(cleaned)
        } catch (e: Exception) {
            return IntentResult.Failed(FailReason.MALFORMED_JSON, rawJson)
        }

        val intentType = json.optString("intent", "").lowercase()
        if (intentType.isEmpty()) {
            return IntentResult.Failed(FailReason.UNKNOWN_INTENT, rawJson)
        }

        val confidence = json.optDouble("confidence", 0.95).toFloat()
        val unresolvedFields = mutableListOf<String>()
        val unresolvedArray = json.optJSONArray("unresolved_fields")
        if (unresolvedArray != null) {
            for (i in 0 until unresolvedArray.length()) {
                val f = unresolvedArray.optString(i)
                if (f.isNotBlank()) unresolvedFields.add(f)
            }
        }

        return try {
            when (intentType) {
                "transaction_entry" -> {
                    val customerName = json.optString("customer_name", "").trim()
                    if (customerName.isBlank()) {
                        unresolvedFields.add("customer_name")
                    }

                    val itemsArray = json.optJSONArray("items")
                    val items = mutableListOf<ParsedItem>()
                    var hasUnmatchedWithoutPrice = false

                    if (itemsArray != null) {
                        for (i in 0 until itemsArray.length()) {
                            val itemObj = itemsArray.optJSONObject(i) ?: continue
                            val prodName = itemObj.optString("product", "").trim()
                            val qty = itemObj.optDouble("quantity", 1.0)
                            val unit = itemObj.optString("unit", "kg").ifBlank { "kg" }
                            val rawText = itemObj.optString("raw_text", "$qty $unit $prodName")
                            val isUnmatched = itemObj.optBoolean("product_unmatched", false)
                            val priceVal = if (itemObj.has("price") && !itemObj.isNull("price")) {
                                itemObj.optDouble("price", 0.0)
                            } else null

                            if (isUnmatched && (priceVal == null || priceVal <= 0.0)) {
                                hasUnmatchedWithoutPrice = true
                            }

                            items.add(
                                ParsedItem(
                                    rawText = rawText,
                                    product = prodName,
                                    quantity = qty,
                                    unit = unit,
                                    resolvedPrice = priceVal,
                                    productUnmatched = isUnmatched
                                )
                            )
                        }
                    }

                    if (items.isEmpty() && customerName.isBlank()) {
                        return IntentResult.Failed(FailReason.UNKNOWN_INTENT, rawJson)
                    }

                    val amountPaid = json.optDouble("amount_paid", 0.0)
                    val parsed = ParsedIntent.TransactionEntry(
                        customerName = customerName,
                        items = items,
                        amountPaid = amountPaid,
                        confidence = confidence,
                        unresolvedFields = unresolvedFields,
                        rawTranscript = rawTranscript
                    )

                    if (unresolvedFields.isNotEmpty() || hasUnmatchedWithoutPrice || confidence < InferenceConfig.CONFIDENCE_THRESHOLD) {
                        IntentResult.Partial(parsed, unresolvedFields)
                    } else {
                        IntentResult.Valid(parsed)
                    }
                }

                "price_update" -> {
                    val updatesArray = json.optJSONArray("updates")
                    val updates = mutableListOf<ParsedPriceUpdate>()
                    if (updatesArray != null) {
                        for (i in 0 until updatesArray.length()) {
                            val uObj = updatesArray.optJSONObject(i) ?: continue
                            val prodName = uObj.optString("product", "").trim()
                            val unit = uObj.optString("unit", "kg").ifBlank { "kg" }
                            val price = uObj.optDouble("price", 0.0)
                            val rawText = uObj.optString("raw_text", "$prodName $price per $unit")

                            if (prodName.isNotBlank() && price > 0.0) {
                                updates.add(
                                    ParsedPriceUpdate(
                                        rawText = rawText,
                                        product = prodName,
                                        unit = unit,
                                        price = price
                                    )
                                )
                            }
                        }
                    }

                    if (updates.isEmpty()) {
                        return IntentResult.Failed(FailReason.UNKNOWN_INTENT, rawJson)
                    }

                    val parsed = ParsedIntent.PriceUpdate(
                        updates = updates,
                        confidence = confidence,
                        unresolvedFields = unresolvedFields,
                        rawTranscript = rawTranscript
                    )

                    if (unresolvedFields.isNotEmpty() || confidence < InferenceConfig.CONFIDENCE_THRESHOLD) {
                        IntentResult.Partial(parsed, unresolvedFields)
                    } else {
                        IntentResult.Valid(parsed)
                    }
                }

                "query" -> {
                    val kindStr = json.optString("query_kind", "general").lowercase()
                    val kind = when (kindStr) {
                        "due_balance" -> QueryKind.DUE_BALANCE
                        "customer_history" -> QueryKind.CUSTOMER_HISTORY
                        "all_dues_list" -> QueryKind.ALL_DUES_LIST
                        "todays_sales" -> QueryKind.TODAYS_SALES
                        "product_price" -> QueryKind.PRODUCT_PRICE
                        else -> QueryKind.GENERAL
                    }

                    val subType = json.optString("subject_type", "")
                    val subVal = json.optString("subject_value", "").trim()
                    val subject = if (subVal.isNotBlank()) QuerySubject(subType, subVal) else null

                    val parsed = ParsedIntent.Query(
                        queryKind = kind,
                        subject = subject,
                        confidence = confidence,
                        rawTranscript = rawTranscript
                    )

                    if (confidence < InferenceConfig.CONFIDENCE_THRESHOLD) {
                        IntentResult.Partial(parsed, unresolvedFields)
                    } else {
                        IntentResult.Valid(parsed)
                    }
                }

                "payment" -> {
                    val customerName = json.optString("customer_name", "").trim()
                    val amount = json.optDouble("amount", 0.0)

                    if (customerName.isBlank()) {
                        unresolvedFields.add("customer_name")
                    }
                    if (amount <= 0.0) {
                        unresolvedFields.add("amount")
                    }

                    val parsed = ParsedIntent.Payment(
                        customerName = customerName,
                        amount = amount,
                        confidence = confidence,
                        unresolvedFields = unresolvedFields,
                        rawTranscript = rawTranscript
                    )

                    if (unresolvedFields.isNotEmpty() || confidence < InferenceConfig.CONFIDENCE_THRESHOLD) {
                        IntentResult.Partial(parsed, unresolvedFields)
                    } else {
                        IntentResult.Valid(parsed)
                    }
                }

                else -> {
                    IntentResult.Failed(FailReason.UNKNOWN_INTENT, rawJson)
                }
            }
        } catch (e: Exception) {
            IntentResult.Failed(FailReason.MALFORMED_JSON, rawJson)
        }
    }

    private fun stripMarkdownFences(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```json")) {
            text = text.removePrefix("```json")
        } else if (text.startsWith("```")) {
            text = text.removePrefix("```")
        }
        if (text.endsWith("```")) {
            text = text.removeSuffix("```")
        }
        return text.trim()
    }
}
