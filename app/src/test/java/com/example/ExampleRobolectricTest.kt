package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Customer
import com.example.data.model.Product
import com.example.data.model.ProductWithCurrentPrice
import com.example.nlu.NluIntent
import com.example.nlu.QueryKind
import com.example.nlu.RuleBasedNluProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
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
            ProductWithCurrentPrice(Product(1, "Onion", "kg", 0), 50.0, "kg", 0),
            ProductWithCurrentPrice(Product(2, "Tomato", "kg", 0), 30.0, "kg", 0),
            ProductWithCurrentPrice(Product(3, "Milk", "packet", 0), 40.0, "packet", 0)
        )
        val customers = listOf(
            Customer(1, "John", "9876543210", 0)
        )

        val utterance = "John has taken 1kg onion, 2kg tomato and a half milk packet and he has paid 100 now"
        val intent = nlu.parseUtterance(utterance, products, customers)

        assertTrue("Intent should be TransactionEntry", intent is NluIntent.TransactionEntry)
        val tx = intent as NluIntent.TransactionEntry
        assertEquals("John", tx.customerName)
        assertEquals(100.0, tx.amountPaid, 0.01)
        assertEquals(3, tx.items.size)
    }

    @Test
    fun testRuleBasedNluPriceUpdate() = runBlocking {
        val nlu = RuleBasedNluProvider()
        val products = listOf(
            ProductWithCurrentPrice(Product(1, "Onion", "kg", 0), 40.0, "kg", 0),
            ProductWithCurrentPrice(Product(2, "Tomato", "kg", 0), 25.0, "kg", 0)
        )
        val customers = emptyList<Customer>()

        val utterance = "Today's product prices: 1kg onion is 50, 1kg tomato is 30"
        val intent = nlu.parseUtterance(utterance, products, customers)

        assertTrue("Intent should be PriceUpdate", intent is NluIntent.PriceUpdate)
        val pu = intent as NluIntent.PriceUpdate
        assertEquals(2, pu.updates.size)
    }

    @Test
    fun testRuleBasedNluQueries() = runBlocking {
        val nlu = RuleBasedNluProvider()
        val products = emptyList<ProductWithCurrentPrice>()
        val customers = listOf(Customer(1, "John", null, 0))

        val dueUtterance = "What is the remaining amount John has to pay?"
        val dueIntent = nlu.parseUtterance(dueUtterance, products, customers)
        assertTrue(dueIntent is NluIntent.Query)
        assertEquals(QueryKind.DUE_BALANCE, (dueIntent as NluIntent.Query).queryKind)

        val duesListUtterance = "Who owes money?"
        val duesListIntent = nlu.parseUtterance(duesListUtterance, products, customers)
        assertTrue(duesListIntent is NluIntent.Query)
        assertEquals(QueryKind.ALL_DUES_LIST, (duesListIntent as NluIntent.Query).queryKind)

        val paymentUtterance = "John paid 50"
        val paymentIntent = nlu.parseUtterance(paymentUtterance, products, customers)
        assertTrue(paymentIntent is NluIntent.Payment)
        assertEquals(50.0, (paymentIntent as NluIntent.Payment).amount, 0.01)
    }
}
