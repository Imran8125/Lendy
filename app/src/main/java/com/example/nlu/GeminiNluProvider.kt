package com.example.nlu

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.Customer
import com.example.data.model.ProductWithCurrentPrice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiNluProvider(
    private val fallbackProvider: RuleBasedNluProvider = RuleBasedNluProvider()
) : InferenceProvider {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    override suspend fun parseUtterance(
        transcript: String,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ): NluIntent = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            // Local fallback immediately
            return@withContext fallbackProvider.parseUtterance(transcript, products, customers)
        }

        try {
            val productCatalogPrompt = products.joinToString(", ") {
                "${it.product.name} (Unit: ${it.unit}, Price: ${it.currentPrice ?: "none"})"
            }
            val customerListPrompt = customers.joinToString(", ") { it.name }

            val systemPrompt = """
You are an expert NLU extraction engine for an Indian shopkeeper's voice ledger app called "Lendy".
Extract structured data from the shopkeeper's spoken English utterance.
Available Products in Shop: [$productCatalogPrompt]
Existing Customers: [$customerListPrompt]

Output strictly a single JSON object with ONE of the following shapes:
1. Transaction Entry:
{
  "intent": "transaction_entry",
  "customer_name": "Customer Name",
  "items": [
    { "product": "Product Name", "quantity": 1.0, "unit": "kg" }
  ],
  "amount_paid": 100.0,
  "confidence": 0.95,
  "unresolved_fields": []
}

2. Price Update:
{
  "intent": "price_update",
  "updates": [
    { "product": "Product Name", "unit": "kg", "price": 50.0 }
  ],
  "confidence": 0.95,
  "unresolved_fields": []
}

3. Query:
{
  "intent": "query",
  "query_kind": "due_balance" | "customer_history" | "all_dues_list" | "todays_sales" | "product_price",
  "subject_type": "customer" | "product",
  "subject_value": "Name",
  "confidence": 0.95
}

4. Standalone Payment:
{
  "intent": "payment",
  "customer_name": "Customer Name",
  "amount": 50.0,
  "confidence": 0.95,
  "unresolved_fields": []
}

Output only valid JSON with no markdown wrapping.
""".trimIndent()

            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", "Utterance: \"$transcript\""))
                        })
                    })
                }
                put("contents", contentsArray)
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", systemPrompt))
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.1)
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                Log.w("GeminiNLU", "Gemini call failed with code: ${response.code}, falling back to local NLU")
                return@withContext fallbackProvider.parseUtterance(transcript, products, customers)
            }

            val bodyString = response.body?.string() ?: ""
            val responseObj = JSONObject(bodyString)
            val candidates = responseObj.optJSONArray("candidates")
            val candidate = candidates?.optJSONObject(0)
            val content = candidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text") ?: ""

            parseGeminiJson(text, transcript, products, customers)
        } catch (e: Exception) {
            Log.e("GeminiNLU", "Error running Gemini NLU: ${e.message}", e)
            fallbackProvider.parseUtterance(transcript, products, customers)
        }
    }

    private suspend fun parseGeminiJson(
        jsonStr: String,
        rawTranscript: String,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ): NluIntent {
        try {
            val json = JSONObject(jsonStr.trim())
            val intentType = json.optString("intent")
            val confidence = json.optDouble("confidence", 0.95).toFloat()

            when (intentType) {
                "transaction_entry" -> {
                    val customerName = json.optString("customer_name", "Customer")
                    val amountPaid = json.optDouble("amount_paid", 0.0)
                    val itemsArray = json.optJSONArray("items") ?: JSONArray()
                    val parsedItems = mutableListOf<ParsedItem>()

                    for (i in 0 until itemsArray.length()) {
                        val itemObj = itemsArray.getJSONObject(i)
                        val prodName = itemObj.optString("product", "")
                        val qty = itemObj.optDouble("quantity", 1.0)
                        val unit = itemObj.optString("unit", "kg")

                        val matchedProd = products.find { it.product.name.equals(prodName, ignoreCase = true) }
                        parsedItems.add(
                            ParsedItem(
                                rawText = "$qty $unit $prodName",
                                product = matchedProd?.product?.name ?: prodName,
                                quantity = qty,
                                unit = unit,
                                resolvedPrice = matchedProd?.currentPrice,
                                productId = matchedProd?.product?.id
                            )
                        )
                    }

                    val matchedCust = customers.find { it.name.equals(customerName, ignoreCase = true) }
                    val unresolved = mutableListOf<String>()
                    val unresolvedArray = json.optJSONArray("unresolved_fields")
                    if (unresolvedArray != null) {
                        for (i in 0 until unresolvedArray.length()) {
                            unresolved.add(unresolvedArray.getString(i))
                        }
                    }

                    return NluIntent.TransactionEntry(
                        customerName = matchedCust?.name ?: customerName,
                        customerId = matchedCust?.id,
                        items = parsedItems,
                        amountPaid = amountPaid,
                        confidence = confidence,
                        unresolvedFields = unresolved,
                        rawTranscript = rawTranscript
                    )
                }

                "price_update" -> {
                    val updatesArray = json.optJSONArray("updates") ?: JSONArray()
                    val parsedUpdates = mutableListOf<ParsedPriceUpdate>()

                    for (i in 0 until updatesArray.length()) {
                        val uObj = updatesArray.getJSONObject(i)
                        val prodName = uObj.optString("product", "")
                        val unit = uObj.optString("unit", "kg")
                        val price = uObj.optDouble("price", 0.0)

                        val matchedProd = products.find { it.product.name.equals(prodName, ignoreCase = true) }
                        parsedUpdates.add(
                            ParsedPriceUpdate(
                                rawText = "$prodName $price per $unit",
                                product = matchedProd?.product?.name ?: prodName,
                                unit = unit,
                                price = price,
                                productId = matchedProd?.product?.id,
                                oldPrice = matchedProd?.currentPrice
                            )
                        )
                    }

                    return NluIntent.PriceUpdate(
                        updates = parsedUpdates,
                        confidence = confidence,
                        rawTranscript = rawTranscript
                    )
                }

                "query" -> {
                    val kindStr = json.optString("query_kind", "due_balance")
                    val subjectType = json.optString("subject_type", "customer")
                    val subjectVal = json.optString("subject_value", "")

                    val queryKind = when (kindStr) {
                        "due_balance" -> QueryKind.DUE_BALANCE
                        "customer_history" -> QueryKind.CUSTOMER_HISTORY
                        "all_dues_list" -> QueryKind.ALL_DUES_LIST
                        "todays_sales" -> QueryKind.TODAYS_SALES
                        "product_price" -> QueryKind.PRODUCT_PRICE
                        else -> QueryKind.GENERAL
                    }

                    val subject = if (subjectVal.isNotEmpty()) QuerySubject(subjectType, subjectVal) else null

                    return NluIntent.Query(
                        queryKind = queryKind,
                        subject = subject,
                        confidence = confidence,
                        rawTranscript = rawTranscript
                    )
                }

                "payment" -> {
                    val custName = json.optString("customer_name", "Customer")
                    val amount = json.optDouble("amount", 0.0)
                    val matchedCust = customers.find { it.name.equals(custName, ignoreCase = true) }

                    return NluIntent.Payment(
                        customerName = matchedCust?.name ?: custName,
                        customerId = matchedCust?.id,
                        amount = amount,
                        confidence = confidence,
                        rawTranscript = rawTranscript
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("GeminiNLU", "Error parsing JSON from Gemini: ${e.message}")
        }

        return fallbackProvider.parseUtterance(rawTranscript, products, customers)
    }
}
