package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Customer
import com.example.data.model.Product
import com.example.data.model.ProductWithCurrentPrice
import com.example.nlu.IntentResult
import com.example.nlu.ParsedIntent
import com.example.nlu.QueryKind
import com.example.nlu.ResponseParser
import com.example.nlu.RuleBasedNluProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun readStringFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Lendy", appName)
    }

    @Test
    fun testRuleBasedNluTransactionParsing() = runBlocking {
        val nlu = RuleBasedNluProvider()
        val products = listOf(
            ProductWithCurrentPrice(Product(id = 1L, name = "Onion", defaultUnit = "kg"), currentPrice = 50.0, unit = "kg"),
            ProductWithCurrentPrice(Product(id = 2L, name = "Tomato", defaultUnit = "kg"), currentPrice = 30.0, unit = "kg"),
            ProductWithCurrentPrice(Product(id = 3L, name = "Milk", defaultUnit = "packet"), currentPrice = 40.0, unit = "packet")
        )
        val customers = listOf(
            Customer(id = 1L, name = "John", phone = "9876543210")
        )

        val utterance = "John has taken 1kg onion, 2kg tomato and a half milk packet and he has paid 100 now"
        val intent = nlu.parseUtterance(utterance, products, customers)

        assertTrue("Intent should be TransactionEntry", intent is ParsedIntent.TransactionEntry)
        val tx = intent as ParsedIntent.TransactionEntry
        assertEquals("John", tx.customerName)
        assertEquals(100.0, tx.amountPaid, 0.01)
        assertEquals(3, tx.items.size)
    }

    @Test
    fun testRuleBasedNluPriceUpdate() = runBlocking {
        val nlu = RuleBasedNluProvider()
        val products = listOf(
            ProductWithCurrentPrice(Product(id = 1L, name = "Onion", defaultUnit = "kg"), currentPrice = 40.0, unit = "kg"),
            ProductWithCurrentPrice(Product(id = 2L, name = "Tomato", defaultUnit = "kg"), currentPrice = 25.0, unit = "kg")
        )
        val customers = emptyList<Customer>()

        val utterance = "Today's product prices: 1kg onion is 50, 1kg tomato is 30"
        val intent = nlu.parseUtterance(utterance, products, customers)

        assertTrue("Intent should be PriceUpdate", intent is ParsedIntent.PriceUpdate)
        val pu = intent as ParsedIntent.PriceUpdate
        assertEquals(2, pu.updates.size)
    }

    @Test
    fun testRuleBasedNluQueries() = runBlocking {
        val nlu = RuleBasedNluProvider()
        val products = emptyList<ProductWithCurrentPrice>()
        val customers = listOf(Customer(id = 1L, name = "John"))

        val dueUtterance = "What is the remaining amount John has to pay?"
        val dueIntent = nlu.parseUtterance(dueUtterance, products, customers)
        assertTrue(dueIntent is ParsedIntent.Query)
        assertEquals(QueryKind.DUE_BALANCE, (dueIntent as ParsedIntent.Query).queryKind)

        val duesListUtterance = "Who owes money?"
        val duesListIntent = nlu.parseUtterance(duesListUtterance, products, customers)
        assertTrue(duesListIntent is ParsedIntent.Query)
        assertEquals(QueryKind.ALL_DUES_LIST, (duesListIntent as ParsedIntent.Query).queryKind)

        val paymentUtterance = "John paid 50"
        val paymentIntent = nlu.parseUtterance(paymentUtterance, products, customers)
        assertTrue(paymentIntent is ParsedIntent.Payment)
        assertEquals(50.0, (paymentIntent as ParsedIntent.Payment).amount, 0.01)
    }

    @Test
    fun testResponseParserStrictJson() {
        val rawJson = """
            {
              "intent": "transaction_entry",
              "customer_name": "Ramesh",
              "items": [
                {
                  "product": "Onion",
                  "quantity": 2.0,
                  "unit": "kg",
                  "raw_text": "2kg onion",
                  "product_unmatched": false,
                  "price": 50.0
                }
              ],
              "amount_paid": 50.0,
              "confidence": 0.95,
              "unresolved_fields": []
            }
        """.trimIndent()

        val result = ResponseParser.parse(rawJson, "Ramesh 2kg onion paid 50")
        assertTrue(result is IntentResult.Valid)
        val valid = result as IntentResult.Valid
        assertTrue(valid.intent is ParsedIntent.TransactionEntry)
        val tx = valid.intent as ParsedIntent.TransactionEntry
        assertEquals("Ramesh", tx.customerName)
        assertEquals(50.0, tx.amountPaid, 0.01)
        assertEquals(1, tx.items.size)
    }
}
