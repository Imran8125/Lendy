package com.example.nlu

import com.example.data.model.Customer
import com.example.data.model.ProductWithCurrentPrice
import java.util.Locale
import java.util.regex.Pattern

class RuleBasedNluProvider : InferenceProvider {

    override suspend fun parseUtterance(
        transcript: String,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ): NluIntent {
        val text = transcript.trim()
        if (text.isEmpty()) {
            return NluIntent.Unknown("Empty input", 0f, transcript)
        }

        val lower = text.lowercase(Locale.ROOT)

        // 1. Check for Query Intents (Dues, Sales, Prices, History)
        val queryIntent = tryParseQuery(lower, text, products, customers)
        if (queryIntent != null) return queryIntent

        // 2. Check for Price Updates Intent
        val priceUpdateIntent = tryParsePriceUpdate(lower, text, products)
        if (priceUpdateIntent != null) return priceUpdateIntent

        // 3. Check for Standalone Payment Intent
        val paymentIntent = tryParsePayment(lower, text, customers)
        if (paymentIntent != null) return paymentIntent

        // 4. Check for Transaction Entry (Sale / Due)
        val txIntent = tryParseTransaction(lower, text, products, customers)
        if (txIntent != null) return txIntent

        return NluIntent.Unknown("Could not determine intent from utterance", 0.3f, transcript)
    }

    private fun tryParseQuery(
        lower: String,
        raw: String,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ): NluIntent.Query? {
        // "What is the remaining amount John has to pay?" / "What does John owe?" / "How much John owes?"
        val dueQueryPatterns = listOf(
            Pattern.compile("what\\s+(?:is\\s+the\\s+remaining\\s+amount|does|is)\\s+([a-zA-Z\\s]+?)(?:\\s+have\\s+to\\s+pay|\\s+owe|\\s+due|'s\\s+due|'s\\s+balance|\\s+balance)"),
            Pattern.compile("how\\s+much\\s+([a-zA-Z\\s]+?)(?:\\s+owes|\\s+has\\s+to\\s+pay|\\s+due|'s\\s+due)"),
            Pattern.compile("(?:check|show|get)\\s+due\\s+(?:for|of)\\s+([a-zA-Z\\s]+)"),
            Pattern.compile("([a-zA-Z\\s]+?)\\s+balance")
        )

        for (pattern in dueQueryPatterns) {
            val matcher = pattern.matcher(lower)
            if (matcher.find()) {
                val candidateName = cleanCustomerName(matcher.group(1)?.trim() ?: "")
                if (candidateName.isNotEmpty() && !isGeneralKeyword(candidateName)) {
                    val matchedCustomer = findBestMatchingCustomer(candidateName, customers)
                    return NluIntent.Query(
                        queryKind = QueryKind.DUE_BALANCE,
                        subject = QuerySubject("customer", matchedCustomer?.name ?: candidateName.replaceFirstChar { it.uppercase() }),
                        rawTranscript = raw
                    )
                }
            }
        }

        // Today's sales query
        if (lower.contains("today's sales") || lower.contains("today sales") || lower.contains("sales today") || lower.contains("todays sale")) {
            return NluIntent.Query(
                queryKind = QueryKind.TODAYS_SALES,
                rawTranscript = raw
            )
        }

        // All dues list / Who owes money
        if (lower.contains("who owes") || lower.contains("all dues") || lower.contains("pending dues") || lower.contains("customers with dues") || lower.contains("list of dues") || lower.contains("due list")) {
            return NluIntent.Query(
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
                return NluIntent.Query(
                    queryKind = QueryKind.CUSTOMER_HISTORY,
                    subject = QuerySubject("customer", matchedCustomer?.name ?: candidateName.replaceFirstChar { it.uppercase() }),
                    rawTranscript = raw
                )
            }
        }

        // Product price query: "Price of onion", "What is tomato price", "Rate of milk"
        if (lower.contains("price of") || lower.contains("rate of") || lower.endsWith("price") || lower.endsWith("rate")) {
            val prodPart = lower.replace("price of", "")
                .replace("rate of", "")
                .replace("what is", "")
                .replace("the", "")
                .replace("price", "")
                .replace("rate", "")
                .trim()
            if (prodPart.isNotEmpty()) {
                val matchedProduct = findBestMatchingProduct(prodPart, products)
                return NluIntent.Query(
                    queryKind = QueryKind.PRODUCT_PRICE,
                    subject = QuerySubject("product", matchedProduct?.product?.name ?: prodPart.replaceFirstChar { it.uppercase() }),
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
    ): NluIntent.PriceUpdate? {
        val isPriceUpdateContext = lower.contains("product prices") ||
                lower.contains("price update") ||
                lower.contains("prices includes") ||
                lower.contains("today's price") ||
                lower.contains("todays price") ||
                lower.contains("update price") ||
                lower.contains("is ₹") ||
                lower.contains("is rs") ||
                lower.contains("per kg") ||
                lower.contains("per litre") ||
                (lower.contains("is ") && (lower.contains("₹") || lower.contains("rs") || lower.contains("rupees")))

        if (!isPriceUpdateContext) return null

        val updates = mutableListOf<ParsedPriceUpdate>()
        val segments = lower.split(Regex("[,;\\n]|(?:and\\s+)"))

        for (segment in segments) {
            val seg = segment.trim()
            if (seg.isEmpty()) continue

            // e.g. "1kg onion is ₹50" / "onion is 50" / "half litre milk is 40" / "tomato 30 per kg"
            val priceRegex = Regex("([0-9.]+|half|quarter|one and a half)?\\s*(kg|kilo|litre|liters|l|packet|piece|pieces|dozen|g|gram)?\\s*(?:of\\s+)?([a-zA-Z\\s]+?)(?:\\s+is|\\s+at|\\s*[:=]|\\s+rate\\s+is)?\\s*(?:₹|rs\\.?|inr|rupees)?\\s*([0-9]+(?:\\.[0-9]+)?)(?:\\s*(?:₹|rs\\.?|inr|rupees))?(?:\\s+per\\s+(kg|litre|packet|piece|dozen))?")
            val match = priceRegex.find(seg)
            if (match != null) {
                val qtyStr = match.groupValues[1].ifEmpty { "1" }
                var unit = match.groupValues[2].ifEmpty { match.groupValues[5].ifEmpty { "kg" } }
                val prodNameRaw = match.groupValues[3].trim()
                val priceStr = match.groupValues[4]

                val priceVal = priceStr.toDoubleOrNull() ?: continue
                val qtyVal = parseQuantity(qtyStr)

                // Normalize unit
                unit = normalizeUnit(unit)

                // Check against existing products
                val matchedProd = findBestMatchingProduct(prodNameRaw, products)
                val finalProdName = matchedProd?.product?.name ?: prodNameRaw.replaceFirstChar { it.uppercase() }

                // Calculate base unit price if phrase was "half litre milk is 40" -> 1 litre = 80
                val unitPrice = if (qtyVal > 0 && qtyVal != 1.0) priceVal / qtyVal else priceVal

                if (finalProdName.isNotEmpty() && !isPriceKeyword(finalProdName)) {
                    updates.add(
                        ParsedPriceUpdate(
                            rawText = seg,
                            product = finalProdName,
                            unit = matchedProd?.unit ?: unit,
                            price = unitPrice,
                            productId = matchedProd?.product?.id,
                            oldPrice = matchedProd?.currentPrice
                        )
                    )
                }
            }
        }

        if (updates.isNotEmpty()) {
            return NluIntent.PriceUpdate(
                updates = updates,
                rawTranscript = raw
            )
        }

        return null
    }

    private fun tryParsePayment(
        lower: String,
        raw: String,
        customers: List<Customer>
    ): NluIntent.Payment? {
        // e.g. "John paid ₹50" / "Received 100 from John" / "Pay 200 for Ramesh" / "John gave 500"
        val paymentPatterns = listOf(
            Regex("([a-zA-Z\\s]+?)\\s+(?:has\\s+)?paid\\s+(?:₹|rs\\.?|inr|rupees)?\\s*([0-9]+(?:\\.[0-9]+)?)"),
            Regex("(?:received|got|collected)\\s+(?:₹|rs\\.?|inr|rupees)?\\s*([0-9]+(?:\\.[0-9]+)?)\\s+(?:from|by)\\s+([a-zA-Z\\s]+)"),
            Regex("(?:record\\s+payment|payment)\\s+(?:of\\s+)?(?:₹|rs\\.?|inr|rupees)?\\s*([0-9]+(?:\\.[0-9]+)?)\\s+(?:for|from)\\s+([a-zA-Z\\s]+)"),
            Regex("([a-zA-Z\\s]+?)\\s+(?:gave|has\\s+given)\\s+(?:₹|rs\\.?|inr|rupees)?\\s*([0-9]+(?:\\.[0-9]+)?)")
        )

        // Make sure it doesn't have grocery items like "onion", "tomato", "milk" which indicate a sale transaction
        val groceryTerms = listOf("kg", "packet", "litre", "piece", "taken", "bought", "tomato", "onion", "rice", "sugar", "oil")
        val hasGrocery = groceryTerms.any { lower.contains(it) }

        if (!hasGrocery) {
            for (pattern in paymentPatterns) {
                val match = pattern.find(lower)
                if (match != null) {
                    val (custStr, amountStr) = if (match.groupValues[1].toDoubleOrNull() != null) {
                        Pair(match.groupValues[2], match.groupValues[1])
                    } else {
                        Pair(match.groupValues[1], match.groupValues[2])
                    }

                    val amount = amountStr.toDoubleOrNull() ?: continue
                    val cleanName = cleanCustomerName(custStr)
                    val matchedCust = findBestMatchingCustomer(cleanName, customers)

                    return NluIntent.Payment(
                        customerName = matchedCust?.name ?: cleanName.replaceFirstChar { it.uppercase() },
                        customerId = matchedCust?.id,
                        amount = amount,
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
    ): NluIntent.TransactionEntry? {
        // Extract Customer Name
        var customerName = ""
        var matchedCustomer: Customer? = null

        val customerPatterns = listOf(
            Regex("^([a-zA-Z\\s]+?)\\s+(?:has\\s+taken|took|bought|has\\s+bought|purchased|has\\s+purchased|ordered)"),
            Regex("(?:add\\s+(?:the\\s+)?(?:remaining\\s+amount|due|balance|this)?\\s+to)\\s+([a-zA-Z\\s]+?)(?:'s\\s+name|'s\\s+account|$)"),
            Regex("(?:for|to)\\s+customer\\s+([a-zA-Z\\s]+?)(?:\\s+paid|\\s+and|$)"),
            Regex("(?:sale\\s+for|customer)\\s+([a-zA-Z\\s]+?)(?:\\s+items|\\s*[:=]|$)")
        )

        for (pattern in customerPatterns) {
            val match = pattern.find(lower)
            if (match != null) {
                val candidate = cleanCustomerName(match.groupValues[1])
                if (candidate.isNotEmpty() && !isGeneralKeyword(candidate)) {
                    customerName = candidate
                    break
                }
            }
        }

        // If not found by regex, scan existing customers list
        if (customerName.isEmpty()) {
            for (c in customers) {
                if (lower.contains(c.name.lowercase(Locale.ROOT))) {
                    customerName = c.name
                    matchedCustomer = c
                    break
                }
            }
        } else {
            matchedCustomer = findBestMatchingCustomer(customerName, customers)
            if (matchedCustomer != null) {
                customerName = matchedCustomer.name
            } else {
                customerName = customerName.replaceFirstChar { it.uppercase() }
            }
        }

        // Extract Amount Paid
        var amountPaid = 0.0
        val paidRegex = Regex("(?:paid|has\\s+paid|gave|has\\s+given|pay)\\s+(?:₹|rs\\.?|inr|rupees)?\\s*([0-9]+(?:\\.[0-9]+)?)(?:\\s*(?:₹|rs\\.?|inr|rupees|now|cash))?")
        val paidMatch = paidRegex.find(lower)
        if (paidMatch != null) {
            amountPaid = paidMatch.groupValues[1].toDoubleOrNull() ?: 0.0
        }

        // Extract Line Items
        val items = mutableListOf<ParsedItem>()
        // Split text around items section
        val itemsSection = lower
            .replace(Regex("^(?:[a-zA-Z\\s]+?)(?:has\\s+taken|took|bought|has\\s+bought|purchased|ordered)"), "")
            .replace(paidRegex, "")
            .replace(Regex("add\\s+(?:the\\s+)?(?:remaining\\s+amount|due|balance|this)?\\s+to\\s+.*"), "")
            .trim()

        val itemTokens = itemsSection.split(Regex("[,;]|(?:and\\s+(?:a\\s+)?)"))

        for (token in itemTokens) {
            val trimmedToken = token.trim()
            if (trimmedToken.isEmpty()) continue

            val itemMatch = parseLineItem(trimmedToken, products)
            if (itemMatch != null) {
                items.add(itemMatch)
            }
        }

        // Unresolved fields detection per PRD FR26
        val unresolved = mutableListOf<String>()
        if (customerName.isEmpty()) {
            customerName = "Customer"
            unresolved.add("customer_name")
        }
        if (items.isEmpty()) {
            unresolved.add("items")
        }
        // Flag any item missing a resolved price
        for (it in items) {
            if (it.resolvedPrice == null) {
                unresolved.add("price_${it.product}")
            }
        }

        if (items.isNotEmpty() || customerName.isNotEmpty()) {
            return NluIntent.TransactionEntry(
                customerName = customerName,
                customerId = matchedCustomer?.id,
                items = items,
                amountPaid = amountPaid,
                unresolvedFields = unresolved,
                rawTranscript = raw
            )
        }

        return null
    }

    private fun parseLineItem(
        token: String,
        products: List<ProductWithCurrentPrice>
    ): ParsedItem? {
        val cleaned = token
            .replace("a half", "0.5")
            .replace("half", "0.5")
            .replace("quarter", "0.25")
            .replace("one and a half", "1.5")
            .replace("two and a half", "2.5")
            .replace(Regex("^a\\s+"), "1 ")
            .replace(Regex("^an\\s+"), "1 ")
            .trim()

        // Match: quantity + unit + product name
        // e.g. "1kg onion", "2.5 kg tomato", "0.5 litre milk", "2 packets bread", "6 eggs"
        val itemPattern = Regex("([0-9]+(?:\\.[0-9]+)?)\\s*(kg|kilo|kilos|grams|g|litre|litres|liter|l|packet|packets|pkt|piece|pieces|pcs|dozen|dozens)?\\s*(?:of\\s+)?([a-zA-Z\\s]+)")
        val match = itemPattern.find(cleaned)

        if (match != null) {
            val qty = match.groupValues[1].toDoubleOrNull() ?: 1.0
            val rawUnit = match.groupValues[2]
            val rawProdName = match.groupValues[3].trim()

            if (rawProdName.isNotEmpty() && !isGeneralKeyword(rawProdName)) {
                val matchedProd = findBestMatchingProduct(rawProdName, products)
                val finalUnit = if (rawUnit.isNotEmpty()) normalizeUnit(rawUnit) else matchedProd?.unit ?: "kg"
                val finalProdName = matchedProd?.product?.name ?: rawProdName.replaceFirstChar { it.uppercase() }

                return ParsedItem(
                    rawText = token,
                    product = finalProdName,
                    quantity = qty,
                    unit = finalUnit,
                    resolvedPrice = matchedProd?.currentPrice,
                    productId = matchedProd?.product?.id
                )
            }
        } else {
            // Check if it's just a product name mentioned without explicit quantity, e.g. "milk packet", "onion"
            for (p in products) {
                if (cleaned.contains(p.product.name.lowercase(Locale.ROOT))) {
                    val qty = if (cleaned.contains("half")) 0.5 else 1.0
                    return ParsedItem(
                        rawText = token,
                        product = p.product.name,
                        quantity = qty,
                        unit = p.unit,
                        resolvedPrice = p.currentPrice,
                        productId = p.product.id
                    )
                }
            }
        }

        return null
    }

    private fun parseQuantity(str: String): Double {
        return when (str.lowercase(Locale.ROOT).trim()) {
            "half", "a half", "0.5" -> 0.5
            "quarter", "0.25" -> 0.25
            "one and a half", "1.5" -> 1.5
            "two and a half", "2.5" -> 2.5
            "one" -> 1.0
            "two" -> 2.0
            "three" -> 3.0
            "four" -> 4.0
            "five" -> 5.0
            else -> str.toDoubleOrNull() ?: 1.0
        }
    }

    private fun normalizeUnit(unit: String): String {
        return when (unit.lowercase(Locale.ROOT).trim()) {
            "kg", "kilo", "kilos", "kilogram", "kilograms" -> "kg"
            "g", "gram", "grams" -> "g"
            "l", "litre", "litres", "liter", "liters" -> "litre"
            "packet", "packets", "pkt", "pkts" -> "packet"
            "piece", "pieces", "pc", "pcs" -> "piece"
            "dozen", "dozens" -> "dozen"
            else -> if (unit.isEmpty()) "kg" else unit
        }
    }

    private fun cleanCustomerName(raw: String): String {
        return raw.replace(Regex("(?:has\\s+taken|took|bought|paid|owes|due|balance|account|name|'s)"), "")
            .replace(Regex("[^a-zA-Z\\s]"), "")
            .trim()
    }

    private fun isGeneralKeyword(str: String): Boolean {
        val s = str.lowercase(Locale.ROOT).trim()
        val keywords = listOf("today", "sales", "dues", "remaining", "amount", "total", "price", "rate", "customer", "product", "item", "the", "and", "yes", "no")
        return keywords.contains(s)
    }

    private fun isPriceKeyword(str: String): Boolean {
        val s = str.lowercase(Locale.ROOT).trim()
        return s.contains("price") || s.contains("rate") || s.contains("today") || s.contains("product")
    }

    private fun findBestMatchingCustomer(name: String, customers: List<Customer>): Customer? {
        val target = name.lowercase(Locale.ROOT).trim()
        // Exact match
        customers.find { it.name.lowercase(Locale.ROOT).trim() == target }?.let { return it }
        // Contains match
        customers.find { it.name.lowercase(Locale.ROOT).contains(target) || target.contains(it.name.lowercase(Locale.ROOT)) }?.let { return it }
        return null
    }

    private fun findBestMatchingProduct(name: String, products: List<ProductWithCurrentPrice>): ProductWithCurrentPrice? {
        val target = name.lowercase(Locale.ROOT).trim()
        // Exact match
        products.find { it.product.name.lowercase(Locale.ROOT).trim() == target }?.let { return it }
        // Contains match
        products.find { it.product.name.lowercase(Locale.ROOT).contains(target) || target.contains(it.product.name.lowercase(Locale.ROOT)) }?.let { return it }
        // Singular/Plural match (e.g. onions -> onion, tomatoes -> tomato)
        val singular = target.removeSuffix("s").removeSuffix("es")
        products.find { it.product.name.lowercase(Locale.ROOT).startsWith(singular) }?.let { return it }
        return null
    }
}
