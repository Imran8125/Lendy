package com.example.nlu

import com.example.data.model.Customer
import com.example.data.model.ProductWithCurrentPrice
import org.json.JSONArray
import org.json.JSONObject

object PromptBuilder {

    fun buildSystemPrompt(
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ): String {
        val productsJson = JSONArray().apply {
            products.forEach {
                put(JSONObject().apply {
                    put("name", it.product.name)
                    put("current_price", it.currentPrice ?: JSONObject.NULL)
                    put("unit", it.unit)
                })
            }
        }.toString()

        val customerNamesJson = JSONArray().apply {
            customers.take(50).forEach {
                put(it.name)
            }
        }.toString()

        return """
You are a strict data-extraction engine for a shopkeeper's voice ledger app called "Lendy".
You will receive spoken audio in English (Indian-accented) or shopkeeper transcript. Transcribe it mentally, then output ONLY a single JSON object matching one of these exact shapes. Do not include any prose, explanation, or markdown formatting — JSON only.

Known products (name: current_price per unit): $productsJson
Known recent customers: $customerNamesJson

Rules:
- Never guess a value you are not confident about. If a field is unclear, omit it from its normal place and add its key name to "unresolved_fields".
- If a spoken product does not match any known product, still include it in "items" with the raw text, but add "product_unmatched": true on that item — do not invent a price.
- Quantities: parse "half"→0.5, "quarter"→0.25, "one and a half"→1.5, "one and half"→1.5, "two and a half"→2.5, "three quarters"→0.75, etc.
- Choose exactly one "intent" value: "transaction_entry", "price_update", "query", or "payment".
- confidence is your own estimate (0.0-1.0) of overall extraction certainty.
- Output must be valid JSON parseable by a strict parser. No trailing commas, no comments, no markdown code fences.

Schema for transaction_entry:
{
  "intent": "transaction_entry",
  "customer_name": "Customer Name",
  "items": [
    {
      "product": "Product Name",
      "quantity": 1.5,
      "unit": "kg",
      "raw_text": "one and a half kg onion",
      "product_unmatched": false,
      "price": 40.0
    }
  ],
  "amount_paid": 50.0,
  "confidence": 0.95,
  "unresolved_fields": []
}

Schema for price_update:
{
  "intent": "price_update",
  "updates": [
    {
      "product": "Product Name",
      "unit": "kg",
      "price": 60.0,
      "raw_text": "onion 60 rupees per kg"
    }
  ],
  "confidence": 0.95,
  "unresolved_fields": []
}

Schema for query:
{
  "intent": "query",
  "query_kind": "due_balance" | "customer_history" | "all_dues_list" | "todays_sales" | "product_price",
  "subject_type": "customer" | "product",
  "subject_value": "Name",
  "confidence": 0.95
}

Schema for payment:
{
  "intent": "payment",
  "customer_name": "Customer Name",
  "amount": 200.0,
  "confidence": 0.95,
  "unresolved_fields": []
}
""".trimIndent()
    }
}
