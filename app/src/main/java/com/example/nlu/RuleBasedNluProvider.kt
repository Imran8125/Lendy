package com.example.nlu

import com.example.data.model.Customer
import com.example.data.model.ProductWithCurrentPrice
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.regex.Pattern

class RuleBasedNluProvider : InferenceProvider {

    override val providerId: String = "local-rule-engine"
    override val isOffline: Boolean = true

    override suspend fun transcribeAndExtract(
        audioBytes: ByteArray,
        audioFormat: AudioFormat,
        promptContext: PromptContext
    ): String {
        return """{"intent":"unknown","reason":"offline_audio_unsupported"}"""
    }

    override suspend fun extractFromText(
        transcript: String,
        promptContext: PromptContext
    ): String {
        val parsed = parseUtterance(transcript, promptContext.products, promptContext.recentCustomers)
        return convertIntentToJson(parsed)
    }

    private fun convertIntentToJson(intent: ParsedIntent): String {
        return when (intent) {
            is ParsedIntent.TransactionEntry -> {
                val json = JSONObject().apply {
                    put("intent", "transaction_entry")
                    put("customer_name", intent.customerName)
                    put("amount_paid", intent.amountPaid)
                    put("confidence", intent.confidence)
                    val itemsArr = JSONArray().apply {
                        intent.items.forEach { item ->
                            put(JSONObject().apply {
                                put("product", item.product)
                                put("quantity", item.quantity)
                                put("unit", item.unit)
                                put("raw_text", item.rawText)
                                put("product_unmatched", item.productUnmatched)
                                if (item.resolvedPrice != null) {
                                    put("price", item.resolvedPrice)
                                }
                            })
                        }
                    }
                    put("items", itemsArr)
                    put("unresolved_fields", JSONArray(intent.unresolvedFields))
                }
                json.toString()
            }
            is ParsedIntent.PriceUpdate -> {
                val json = JSONObject().apply {
                    put("intent", "price_update")
                    put("confidence", intent.confidence)
                    val updatesArr = JSONArray().apply {
                        intent.updates.forEach { u ->
                            put(JSONObject().apply {
                                put("product", u.product)
                                put("price", u.price)
                                put("unit", u.unit)
                                put("raw_text", u.rawText)
                            })
                        }
                    }
                    put("updates", updatesArr)
                    put("unresolved_fields", JSONArray(intent.unresolvedFields))
                }
                json.toString()
            }
            is ParsedIntent.Query -> {
                val kindStr = when (intent.queryKind) {
                    QueryKind.DUE_BALANCE -> "due_balance"
                    QueryKind.CUSTOMER_HISTORY -> "customer_history"
                    QueryKind.ALL_DUES_LIST -> "all_dues_list"
                    QueryKind.TODAYS_SALES -> "todays_sales"
                    QueryKind.PRODUCT_PRICE -> "product_price"
                    QueryKind.GENERAL -> "general"
                }
                val json = JSONObject().apply {
                    put("intent", "query")
                    put("query_kind", kindStr)
                    put("confidence", intent.confidence)
                    if (intent.subject != null) {
                        put("subject_type", intent.subject.type)
                        put("subject_value", intent.subject.value)
                    }
                }
                json.toString()
            }
            is ParsedIntent.Payment -> {
                val json = JSONObject().apply {
                    put("intent", "payment")
                    put("customer_name", intent.customerName)
                    put("amount", intent.amount)
                    put("confidence", intent.confidence)
                    put("unresolved_fields", JSONArray(intent.unresolvedFields))
                }
                json.toString()
            }
            is ParsedIntent.Correction -> {
                val json = JSONObject().apply {
                    put("intent", "correction")
                    put("target_field", intent.targetField)
                    put("corrected_value", intent.correctedValue)
                    put("confidence", intent.confidence)
                }
                json.toString()
            }
            is ParsedIntent.Unknown -> {
                """{"intent":"unknown","reason":"${intent.reason}","confidence":0.0}"""
            }
        }
    }

    fun parseUtterance(
        transcript: String,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ): ParsedIntent {
        val text = transcript.trim()
        if (text.isEmpty()) {
            return ParsedIntent.Unknown("Empty input", 0f, transcript)
        }

        val lower = text.lowercase(Locale.ROOT)

        // 1. Check for Query Intents (Dues, Sales, Prices, History)
        val queryIntent = tryParseQuery(lower, text, products, customers)
        if (queryIntent != null) return queryIntent

        // 2. Check for Transaction Entry if verbs or item counts indicate sale
        val hasTxKeywords = lower.contains("took") || lower.contains("taken") || lower.contains("bought") ||
                lower.contains("wants") || lower.contains("purchased") || lower.contains("kg") || lower.contains("packet") ||
                lower.contains("litre") || lower.contains("piece")
        if (hasTxKeywords && !lower.contains("product prices") && !lower.contains("price list") && !lower.contains("update price") && !lower.contains("set rate")) {
            val txIntent = tryParseTransaction(lower, text, products, customers)
            if (txIntent != null) return txIntent
        }

        // 3. Check for Price Updates Intent
        val priceUpdateIntent = tryParsePriceUpdate(lower, text, products)
        if (priceUpdateIntent != null) return priceUpdateIntent

        // 4. Check for Standalone Payment Intent
        val paymentIntent = tryParsePayment(lower, text, customers)
        if (paymentIntent != null) return paymentIntent

        // 5. Fallback check for Transaction Entry
        val txIntentFallback = tryParseTransaction(lower, text, products, customers)
        if (txIntentFallback != null) return txIntentFallback

        return ParsedIntent.Unknown("Could not determine intent from utterance", 0.3f, transcript)
    }

    private fun tryParseQuery(
        lower: String,
        raw: String,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ): ParsedIntent.Query? {
        // "What is the remaining amount John has to pay?" / "What does John owe?" / "How much John owes?"
        val dueQueryPatterns = listOf(
            Pattern.compile("what\\s+(?:is\\s+the\\s+remaining\\s+amount|is\\s+the\\s+due|is\\s+the\\s+balance|does|is)\\s+([a-zA-Z\\s]+?)(?:\\s+(?:have|has)\\s+to\\s+pay|\\s+(?:owe|owes)|\\s+due|'s\\s+due|'s\\s+balance|\\s+balance)"),
            Pattern.compile("how\\s+much\\s+([a-zA-Z\\s]+?)(?:\\s+(?:owes|owe)|\\s+(?:has|have)\\s+to\\s+pay|\\s+due|'s\\s+due)"),
            Pattern.compile("(?:check|show|get|what\\s+is)\\s+(?:the\\s+)?(?:remaining\\s+amount|due|balance)\\s+(?:for|of)\\s+([a-zA-Z\\s]+)"),
            Pattern.compile("([a-zA-Z\\s]+?)\\s+balance")
        )

        for (pattern in dueQueryPatterns) {
            val matcher = pattern.matcher(lower)
            if (matcher.find()) {
                val candidateName = cleanCustomerName(matcher.group(1)?.trim() ?: "")
                if (candidateName.isNotEmpty() && !isGeneralKeyword(candidateName)) {
                    val matchedCustomer = findBestMatchingCustomer(candidateName, customers)
                    return ParsedIntent.Query(
                        queryKind = QueryKind.DUE_BALANCE,
                        subject = QuerySubject("customer", matchedCustomer?.name ?: candidateName.replaceFirstChar { it.uppercase() }),
                        rawTranscript = raw
                    )
                }
            }
        }

        // Today's sales query
        if (lower.contains("today's sales") || lower.contains("today sales") || lower.contains("sales today") || lower.contains("todays sale")) {
            return ParsedIntent.Query(
                queryKind = QueryKind.TODAYS_SALES,
                rawTranscript = raw
            )
        }

        // All dues list / Who owes money
        if (lower.contains("who owes") || lower.contains("all dues") || lower.contains("pending dues") || lower.contains("customers with dues") || lower.contains("list of dues") || lower.contains("due list")) {
            return ParsedIntent.Query(
                queryKind = QueryKind.ALL_DUES_LIST,
                rawTranscript = raw
            )
        }

        // History query
        if (lower.contains("history of") || lower.contains("transactions of") || lower.contains("statement for") || lower.contains("statement of")) {
            val namePart = lower.substringAfter("history of")
                .substringAfter("transactions of")
                .substringAfter("statement for")
                .substringAfter("statement of")
                .trim()
            val candidateName = cleanCustomerName(namePart)
            if (candidateName.isNotEmpty()) {
                val matchedCustomer = findBestMatchingCustomer(candidateName, customers)
                return ParsedIntent.Query(
                    queryKind = QueryKind.CUSTOMER_HISTORY,
                    subject = QuerySubject("customer", matchedCustomer?.name ?: candidateName.replaceFirstChar { it.uppercase() }),
                    rawTranscript = raw
                )
            }
        }

        // Product price query: "Price of onion", "How much is tomato", "Rate of potato"
        if (lower.contains("price of") || lower.contains("rate of") || lower.contains("how much is") || lower.contains("cost of")) {
            val prodPart = lower.substringAfter("price of")
                .substringAfter("rate of")
                .substringAfter("how much is")
                .substringAfter("cost of")
                .trim()
            val matchedProduct = findBestMatchingProduct(prodPart, products)
            if (matchedProduct != null) {
                return ParsedIntent.Query(
                    queryKind = QueryKind.PRODUCT_PRICE,
                    subject = QuerySubject("product", matchedProduct.product.name),
                    rawTranscript = raw
                )
            }
        }

        return null
    }

    private fun tryParsePriceUpdate(
        lower: String,
        raw: String,
        products: List<ProductWithCurrentPrice>
    ): ParsedIntent.PriceUpdate? {
        val updateKeywords = listOf("update price", "set rate", "prices:", "prices are", "product prices", "price list", "new price", "rate is", "price is")
        val hasPriceKeyword = updateKeywords.any { lower.contains(it) }

        if (!hasPriceKeyword) return null

        val updates = mutableListOf<ParsedPriceUpdate>()
        val segments = lower.replace("today's product prices:", "")
            .replace("product prices:", "")
            .replace("price list:", "")
            .replace("update prices:", "")
            .split(",", " and ", ";")

        for (segment in segments) {
            val s = segment.trim()
            if (s.isEmpty()) continue
            // e.g. "1kg onion is 50", "1kg tomato is 30", "onion 50 per kg", "onion is 60"
            val priceRegex = Regex("(\\d+(?:\\.\\d+)?)\\s*([a-zA-Z]+)?\\s+([a-zA-Z\\s]+?)\\s+(?:is|to|at)?\\s*(\\d+(?:\\.\\d+)?)")
            val m = priceRegex.find(s)
            if (m != null) {
                val unitRaw = m.groupValues[2].trim()
                val prodNameRaw = m.groupValues[3].trim()
                val priceVal = m.groupValues[4].toDoubleOrNull() ?: continue
                val cleanProd = cleanProductName(prodNameRaw)
                if (cleanProd.isNotEmpty()) {
                    val matched = findBestMatchingProduct(cleanProd, products)
                    updates.add(
                        ParsedPriceUpdate(
                            rawText = s,
                            product = matched?.product?.name ?: cleanProd.replaceFirstChar { it.uppercase() },
                            unit = if (unitRaw.isNotEmpty()) unitRaw else matched?.unit ?: "kg",
                            price = priceVal,
                            productId = matched?.product?.id,
                            oldPrice = matched?.currentPrice
                        )
                    )
                }
            } else {
                val simpleRegex = Regex("([a-zA-Z\\s]+?)\\s+(?:is|to|at)?\\s*(\\d+(?:\\.\\d+)?)\\s*(?:per\\s+([a-zA-Z]+))?")
                val sm = simpleRegex.find(s)
                if (sm != null) {
                    val prodNameRaw = sm.groupValues[1].trim()
                    val priceVal = sm.groupValues[2].toDoubleOrNull() ?: continue
                    val unitRaw = sm.groupValues.getOrNull(3)?.trim().orEmpty()
                    val cleanProd = cleanProductName(prodNameRaw)
                    if (cleanProd.isNotEmpty() && !isGeneralKeyword(cleanProd)) {
                        val matched = findBestMatchingProduct(cleanProd, products)
                        updates.add(
                            ParsedPriceUpdate(
                                rawText = s,
                                product = matched?.product?.name ?: cleanProd.replaceFirstChar { it.uppercase() },
                                unit = if (unitRaw.isNotEmpty()) unitRaw else matched?.unit ?: "kg",
                                price = priceVal,
                                productId = matched?.product?.id,
                                oldPrice = matched?.currentPrice
                            )
                        )
                    }
                }
            }
        }

        return if (updates.isNotEmpty()) {
            ParsedIntent.PriceUpdate(updates = updates, confidence = 0.90f, rawTranscript = raw)
        } else null
    }

    private fun tryParsePayment(
        lower: String,
        raw: String,
        customers: List<Customer>
    ): ParsedIntent.Payment? {
        // "Ramesh gave 200 rupees", "Received 500 from Suresh", "John paid 50"
        val paymentRegexes = listOf(
            Regex("([a-zA-Z\\s]+?)\\s+(?:gave|paid|cleared|settled|deposited)\\s+(\\d+(?:\\.\\d+)?)\\s*(?:rupees|rs)?"),
            Regex("(?:received|got|collected)\\s+(\\d+(?:\\.\\d+)?)\\s*(?:rupees|rs)?\\s+(?:from|by)\\s+([a-zA-Z\\s]+)")
        )

        for (regex in paymentRegexes) {
            val match = regex.find(lower)
            if (match != null) {
                var custName: String
                var amountVal: Double

                if (match.groupValues[1].toDoubleOrNull() != null) {
                    amountVal = match.groupValues[1].toDouble()
                    custName = match.groupValues[2].trim()
                } else {
                    custName = match.groupValues[1].trim()
                    amountVal = match.groupValues[2].toDoubleOrNull() ?: 0.0
                }

                custName = cleanCustomerName(custName)
                if (custName.isNotEmpty() && amountVal > 0 && !isGeneralKeyword(custName)) {
                    val matchedCust = findBestMatchingCustomer(custName, customers)
                    return ParsedIntent.Payment(
                        customerName = matchedCust?.name ?: custName.replaceFirstChar { it.uppercase() },
                        customerId = matchedCust?.id,
                        amount = amountVal,
                        confidence = 0.92f,
                        rawTranscript = raw
                    )
                }
            }
        }
        return null
    }

    private fun tryParseTransaction(
        lower: String,
        raw: String,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ): ParsedIntent.TransactionEntry? {
        // Extract paid amount if present ("paid 50", "gave 100", "and he has paid 100 now", "and paid 200")
        var amountPaid = 0.0
        val paidRegex = Regex("(?:and\\s+)?(?:he\\s+has\\s+|she\\s+has\\s+)?(?:paid|gave|received|deposited)\\s+(\\d+(?:\\.\\d+)?)\\s*(?:rupees|rs)?(?:\\s+now)?")
        val paidMatch = paidRegex.find(lower)
        val textWithoutPaid = if (paidMatch != null) {
            amountPaid = paidMatch.groupValues[1].toDoubleOrNull() ?: 0.0
            lower.replace(paidMatch.value, "")
        } else {
            lower
        }

        // Extract Customer Name (typically leading: "John has taken...", "Ramesh took...", "Priya 2kg...", "Suresh bought...")
        var customerName = ""
        var remainingForItems = textWithoutPaid

        val custActionRegex = Regex("^([a-zA-Z\\s]+?)\\s+(?:has\\s+taken|took|bought|wants|purchased|ordered|added)\\s+(.*)")
        val custActionMatch = custActionRegex.find(textWithoutPaid)

        if (custActionMatch != null) {
            customerName = cleanCustomerName(custActionMatch.groupValues[1].trim())
            remainingForItems = custActionMatch.groupValues[2]
        } else {
            for (cust in customers) {
                if (textWithoutPaid.startsWith(cust.name.lowercase(Locale.ROOT))) {
                    customerName = cust.name
                    remainingForItems = textWithoutPaid.removePrefix(cust.name.lowercase(Locale.ROOT)).trim()
                    break
                }
            }
        }

        // Fallback customer extraction: first word if not a number or product
        if (customerName.isEmpty()) {
            val words = textWithoutPaid.trim().split("\\s+".toRegex())
            if (words.isNotEmpty()) {
                val first = words.first()
                if (!first.matches(Regex("\\d+.*")) && !isUnitWord(first) && !isProductWord(first, products)) {
                    customerName = cleanCustomerName(first)
                    remainingForItems = textWithoutPaid.removePrefix(first).trim()
                }
            }
        }

        // Parse Items: quantity + unit + product (e.g. "1kg onion, 2kg tomato and a half milk packet")
        val items = parseItemsFromText(remainingForItems, products)

        if (items.isNotEmpty() || customerName.isNotEmpty()) {
            val matchedCust = if (customerName.isNotEmpty()) findBestMatchingCustomer(customerName, customers) else null
            val finalCustName = matchedCust?.name ?: customerName.ifEmpty { "Customer" }.replaceFirstChar { it.uppercase() }

            val unresolved = mutableListOf<String>()
            if (customerName.isEmpty()) unresolved.add("customer_name")

            return ParsedIntent.TransactionEntry(
                customerName = finalCustName,
                customerId = matchedCust?.id,
                items = items,
                amountPaid = amountPaid,
                confidence = if (items.isNotEmpty() && customerName.isNotEmpty()) 0.95f else 0.70f,
                unresolvedFields = unresolved,
                rawTranscript = raw
            )
        }

        return null
    }

    private fun parseItemsFromText(
        text: String,
        products: List<ProductWithCurrentPrice>
    ): List<ParsedItem> {
        val items = mutableListOf<ParsedItem>()
        var normalized = text
            .replace("one and a half", "1.5")
            .replace("one and half", "1.5")
            .replace("two and a half", "2.5")
            .replace("two and half", "2.5")
            .replace("three quarters", "0.75")
            .replace("a half", "0.5")
            .replace("half a", "0.5")
            .replace("half", "0.5")
            .replace("quarter", "0.25")
            .replace("a kilo", "1 kg")
            .replace("a packet", "1 packet")
            .replace("a bottle", "1 bottle")
            .replace("a litre", "1 litre")
            .replace("a liter", "1 liter")

        val chunks = normalized.split(",", " and ", "+", "&")
        for (chunk in chunks) {
            val trimmed = chunk.trim()
            if (trimmed.isEmpty()) continue

            val itemRegex = Regex("(\\d+(?:\\.\\d+)?)\\s*([a-zA-Z]+)?\\s+([a-zA-Z\\s]+)")
            val match = itemRegex.find(trimmed)
            if (match != null) {
                val qty = match.groupValues[1].toDoubleOrNull() ?: 1.0
                val possibleUnit = match.groupValues[2].trim()
                val prodPart = match.groupValues[3].trim()

                val unit = if (isUnitWord(possibleUnit)) possibleUnit else if (isUnitWord(prodPart)) prodPart else "kg"
                val prodName = if (isUnitWord(possibleUnit)) prodPart else if (isUnitWord(prodPart)) possibleUnit else "$possibleUnit $prodPart".trim()
                val cleanProd = cleanProductName(prodName)

                if (cleanProd.isNotEmpty() && !isGeneralKeyword(cleanProd)) {
                    val matched = findBestMatchingProduct(cleanProd, products)
                    items.add(
                        ParsedItem(
                            rawText = trimmed,
                            product = matched?.product?.name ?: cleanProd.replaceFirstChar { it.uppercase() },
                            quantity = qty,
                            unit = if (matched != null) matched.unit else unit,
                            resolvedPrice = matched?.currentPrice,
                            productId = matched?.product?.id,
                            productUnmatched = (matched == null)
                        )
                    )
                }
            } else {
                for (prod in products) {
                    if (trimmed.contains(prod.product.name.lowercase(Locale.ROOT))) {
                        items.add(
                            ParsedItem(
                                rawText = trimmed,
                                product = prod.product.name,
                                quantity = 1.0,
                                unit = prod.unit,
                                resolvedPrice = prod.currentPrice,
                                productId = prod.product.id,
                                productUnmatched = false
                            )
                        )
                        break
                    }
                }
            }
        }
        return items
    }

    private fun findBestMatchingCustomer(name: String, customers: List<Customer>): Customer? {
        val lower = name.lowercase(Locale.ROOT).trim()
        return customers.find { it.name.lowercase(Locale.ROOT) == lower }
            ?: customers.find { it.name.lowercase(Locale.ROOT).contains(lower) || lower.contains(it.name.lowercase(Locale.ROOT)) }
    }

    private fun findBestMatchingProduct(name: String, products: List<ProductWithCurrentPrice>): ProductWithCurrentPrice? {
        val lower = name.lowercase(Locale.ROOT).trim()
        return products.find { it.product.name.lowercase(Locale.ROOT) == lower }
            ?: products.find { it.product.name.lowercase(Locale.ROOT).contains(lower) || lower.contains(it.product.name.lowercase(Locale.ROOT)) }
    }

    private fun cleanCustomerName(raw: String): String {
        return raw.replace(Regex("(?:and|the|a|for|of|to|is|took|bought|has|wants)$"), "")
            .replace(Regex("^(?:and|the|a|for|of|to|is)\\s+"), "")
            .trim()
    }

    private fun cleanProductName(raw: String): String {
        return raw.replace(Regex("(?:rupees|rs|and|please|also|paid|give|only)$"), "").trim()
    }

    private fun isUnitWord(w: String): Boolean {
        val units = setOf("kg", "kgs", "kilo", "kilos", "gram", "grams", "gm", "gms", "litre", "liter", "litres", "liters", "packet", "packets", "pkt", "pkts", "piece", "pieces", "pc", "pcs", "bottle", "bottles", "box", "boxes")
        return units.contains(w.lowercase(Locale.ROOT))
    }

    private fun isProductWord(w: String, products: List<ProductWithCurrentPrice>): Boolean {
        return products.any { it.product.name.lowercase(Locale.ROOT).contains(w.lowercase(Locale.ROOT)) }
    }

    private fun isGeneralKeyword(w: String): Boolean {
        val stopWords = setOf("what", "how", "much", "total", "balance", "today", "yesterday", "due", "price", "rate", "money", "history", "statement")
        return stopWords.contains(w.lowercase(Locale.ROOT))
    }
}
