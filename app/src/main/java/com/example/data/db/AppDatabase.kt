package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.Customer
import com.example.data.model.PaymentEntity
import com.example.data.model.PriceHistory
import com.example.data.model.Product
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionItemEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        Customer::class,
        Product::class,
        PriceHistory::class,
        TransactionEntity::class,
        TransactionItemEntity::class,
        PaymentEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun productDao(): ProductDao
    abstract fun priceHistoryDao(): PriceHistoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun paymentDao(): PaymentDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "lendy_database"
                )
                    .addCallback(DatabaseCallback(scope))
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback(
            private val scope: CoroutineScope
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateInitialData(database)
                    }
                }
            }
        }

        suspend fun populateInitialData(database: AppDatabase) {
            val customerDao = database.customerDao()
            val productDao = database.productDao()
            val priceDao = database.priceHistoryDao()
            val txDao = database.transactionDao()
            val paymentDao = database.paymentDao()

            if (customerDao.getCustomerCount() > 0) return

            // Initial Sample Customers
            val c1Id = customerDao.insertCustomer(Customer(name = "John", phone = "9876543210"))
            val c2Id = customerDao.insertCustomer(Customer(name = "Ramesh Kumar", phone = "9812345678"))
            val c3Id = customerDao.insertCustomer(Customer(name = "Anita Sharma", phone = "9123456780"))
            val c4Id = customerDao.insertCustomer(Customer(name = "Vikram Patel", phone = "9988776655"))

            // Initial Common Shop Products & Active Prices
            val initialProducts = listOf(
                Triple("Onion", "kg", 40.0),
                Triple("Tomato", "kg", 30.0),
                Triple("Milk", "litre", 60.0),
                Triple("Rice", "kg", 55.0),
                Triple("Sugar", "kg", 45.0),
                Triple("Cooking Oil", "litre", 140.0),
                Triple("Wheat Flour (Atta)", "kg", 38.0),
                Triple("Eggs", "piece", 7.0),
                Triple("Toor Dal", "kg", 150.0),
                Triple("Tea Powder", "packet", 120.0),
                Triple("Bread", "packet", 35.0),
                Triple("Potato", "kg", 30.0)
            )

            val productMap = mutableMapOf<String, Long>()
            val now = System.currentTimeMillis()

            for ((name, unit, price) in initialProducts) {
                val pId = productDao.insertProduct(Product(name = name, defaultUnit = unit))
                productMap[name] = pId
                priceDao.insertPrice(
                    PriceHistory(
                        productId = pId,
                        price = price,
                        unit = unit,
                        effectiveFrom = now - (86400000L * 7) // 7 days ago
                    )
                )
            }

            // Seed a few initial realistic transactions & payments to showcase UI immediately
            val onionId = productMap["Onion"] ?: 1L
            val tomatoId = productMap["Tomato"] ?: 2L
            val milkId = productMap["Milk"] ?: 3L
            val riceId = productMap["Rice"] ?: 4L

            // John's initial transaction (2 days ago: Total 200, paid 100, due 100)
            val tx1Time = now - (86400000L * 2)
            val tx1 = TransactionEntity(
                customerId = c1Id,
                timestamp = tx1Time,
                subtotal = 200.0,
                amountPaidAtSale = 100.0,
                dueAmount = 100.0
            )
            val tx1Items = listOf(
                TransactionItemEntity(
                    transactionId = 0,
                    productId = onionId,
                    productName = "Onion",
                    quantity = 2.0,
                    unit = "kg",
                    priceAtSale = 40.0,
                    lineTotal = 80.0
                ),
                TransactionItemEntity(
                    transactionId = 0,
                    productId = milkId,
                    productName = "Milk",
                    quantity = 2.0,
                    unit = "litre",
                    priceAtSale = 60.0,
                    lineTotal = 120.0
                )
            )
            txDao.insertTransactionWithItems(tx1, tx1Items)

            // Ramesh's transaction (1 day ago: Total 350, paid 150, due 200)
            val tx2Time = now - (86400000L * 1)
            val tx2 = TransactionEntity(
                customerId = c2Id,
                timestamp = tx2Time,
                subtotal = 350.0,
                amountPaidAtSale = 150.0,
                dueAmount = 200.0
            )
            val tx2Items = listOf(
                TransactionItemEntity(
                    transactionId = 0,
                    productId = riceId,
                    productName = "Rice",
                    quantity = 5.0,
                    unit = "kg",
                    priceAtSale = 55.0,
                    lineTotal = 275.0
                ),
                TransactionItemEntity(
                    transactionId = 0,
                    productId = tomatoId,
                    productName = "Tomato",
                    quantity = 2.5,
                    unit = "kg",
                    priceAtSale = 30.0,
                    lineTotal = 75.0
                )
            )
            txDao.insertTransactionWithItems(tx2, tx2Items)

            // Anita's payment (today: paid 100)
            paymentDao.insertPayment(
                PaymentEntity(
                    customerId = c3Id,
                    amount = 100.0,
                    timestamp = now - 3600000L,
                    notes = "Cash received"
                )
            )
        }
    }
}
