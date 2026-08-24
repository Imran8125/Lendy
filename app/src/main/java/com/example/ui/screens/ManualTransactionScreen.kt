package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerWithBalance
import com.example.data.model.ProductWithCurrentPrice
import com.example.nlu.ParsedItem
import com.example.ui.theme.BgCanvas
import com.example.ui.theme.BorderHeavy
import com.example.ui.theme.DueRed
import com.example.ui.theme.OnPrimary
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceLowest
import com.example.ui.theme.Tertiary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualTransactionScreen(
    initialCustomerName: String = "",
    customers: List<CustomerWithBalance>,
    products: List<ProductWithCurrentPrice>,
    onSubmitToConfirmation: (customerName: String, items: List<ParsedItem>, amountPaid: Double) -> Unit,
    onBack: () -> Unit
) {
    var customerName by remember { mutableStateOf(initialCustomerName) }
    var amountPaidText by remember { mutableStateOf("0") }

    val itemsList = remember {
        mutableStateListOf<ManualItemState>().apply {
            add(ManualItemState(productName = "Onion", quantity = 1.0, unit = "kg", unitPrice = 50.0))
        }
    }

    val subtotal = itemsList.sumOf { it.quantity * it.unitPrice }
    val paid = amountPaidText.toDoubleOrNull() ?: 0.0
    val due = (subtotal - paid).coerceAtLeast(0.0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Add Sale Entry",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            color = OnSurface
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceContainer
                ),
                modifier = Modifier.border(width = 2.dp, color = BorderHeavy)
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 2.dp, color = BorderHeavy)
                    .background(SurfaceLowest)
                    .padding(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(10.dp))
                        .background(
                            if (customerName.isNotBlank() && itemsList.isNotEmpty() && itemsList.all { it.unitPrice > 0 }) Primary else Primary.copy(alpha = 0.4f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable(enabled = customerName.isNotBlank() && itemsList.isNotEmpty() && itemsList.all { it.unitPrice > 0 }) {
                            val parsedItems = itemsList.filter { it.productName.isNotBlank() && it.unitPrice > 0 }.map {
                                ParsedItem(
                                    rawText = "${it.quantity} ${it.unit} ${it.productName}",
                                    product = it.productName,
                                    quantity = it.quantity,
                                    unit = it.unit,
                                    resolvedPrice = it.unitPrice
                                )
                            }
                            if (customerName.isNotBlank() && parsedItems.isNotEmpty()) {
                                onSubmitToConfirmation(customerName.trim(), parsedItems, paid)
                            }
                        }
                        .testTag("submit_manual_sale_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Proceed to Confirm Sale",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = OnPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = OnPrimary)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(BgCanvas),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Customer Selector Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = "CUSTOMER",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = OnSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { customerName = it },
                            placeholder = { Text("Enter customer name...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_customer_input")
                        )

                        if (customers.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (c in customers.take(4)) {
                                    Box(
                                        modifier = Modifier
                                            .border(width = 1.dp, color = BorderHeavy, shape = CircleShape)
                                            .clickable { customerName = c.customer.name }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = c.customer.name,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OnSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Items Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ITEMS (${itemsList.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = OnSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .border(width = 1.dp, color = Primary, shape = CircleShape)
                            .clickable {
                                val defaultProd = products.firstOrNull()
                                itemsList.add(
                                    ManualItemState(
                                        productName = defaultProd?.product?.name ?: "Product",
                                        quantity = 1.0,
                                        unit = defaultProd?.unit ?: "kg",
                                        unitPrice = defaultProd?.currentPrice ?: 50.0
                                    )
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("manual_add_item_button")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Primary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Item", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Primary)
                        }
                    }
                }
            }

            itemsIndexed(itemsList) { index, item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = item.productName,
                                onValueChange = { newName ->
                                    val matched = products.find { it.product.name.equals(newName, ignoreCase = true) }
                                    itemsList[index] = item.copy(
                                        productName = newName,
                                        unit = matched?.unit ?: item.unit,
                                        unitPrice = matched?.currentPrice ?: item.unitPrice
                                    )
                                },
                                label = { Text("Product Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (itemsList.size > 1) {
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(onClick = { itemsList.removeAt(index) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = DueRed)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val newQty = (item.quantity - 0.5).coerceAtLeast(0.5)
                                        itemsList[index] = item.copy(quantity = newQty)
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = null, tint = OnSurface)
                                }

                                Text(
                                    text = "${String.format(Locale.ROOT, "%.2f", item.quantity).removeSuffix(".00")} ${item.unit}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )

                                IconButton(
                                    onClick = {
                                        itemsList[index] = item.copy(quantity = item.quantity + 0.5)
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = OnSurface)
                                }
                            }

                            OutlinedTextField(
                                value = item.unitPrice.toString(),
                                onValueChange = {
                                    val p = it.toDoubleOrNull() ?: 0.0
                                    itemsList[index] = item.copy(unitPrice = p)
                                },
                                label = { Text("Rate (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )

                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", item.quantity * item.unitPrice)}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Primary
                            )
                        }
                    }
                }
            }

            // Calculation Summary Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Subtotal", fontSize = 15.sp, color = OnSurfaceVariant)
                            Text("₹${String.format(Locale.ROOT, "%,.0f", subtotal)}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = amountPaidText,
                            onValueChange = { amountPaidText = it },
                            label = { Text("Amount Paid Now (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_paid_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Balance Due", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%,.0f", due)}",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (due > 0.01) DueRed else Tertiary
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(60.dp)) }
        }
    }
}

private data class ManualItemState(
    val productName: String,
    val quantity: Double,
    val unit: String,
    val unitPrice: Double
)
