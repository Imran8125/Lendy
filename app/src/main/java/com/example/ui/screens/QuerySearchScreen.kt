package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.DynamicQueryResultState
import com.example.ui.theme.BgCanvas
import com.example.ui.theme.BorderHeavy
import com.example.ui.theme.DueRed
import com.example.ui.theme.DueRedContainer
import com.example.ui.theme.OnPrimary
import com.example.ui.theme.OnPrimaryFixed
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PaidGreenContainer
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.PrimaryFixed
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceLowest
import com.example.ui.theme.Tertiary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuerySearchScreen(
    queryResultState: DynamicQueryResultState,
    onExecuteQuery: (String) -> Unit,
    onVoiceClick: () -> Unit,
    onCustomerClick: (Long) -> Unit,
    onBack: () -> Unit
) {
    var queryText by remember { mutableStateOf("") }

    val quickQueries = listOf(
        "What does Ramesh owe?",
        "Today's sales",
        "Who owes money?",
        "Price of onion",
        "History of Ramesh"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Search & Ask",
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
                            imageVector = Icons.Default.Storefront,
                            contentDescription = "Store",
                            tint = Primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onVoiceClick, modifier = Modifier.testTag("search_voice_button")) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Ask",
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
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(BgCanvas)
        ) {
            // Search Input Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = queryText,
                    onValueChange = { queryText = it },
                    placeholder = { Text("Ask anything e.g. \"Ramesh's due\"") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Primary) },
                    trailingIcon = {
                        IconButton(onClick = onVoiceClick) {
                            Icon(Icons.Default.Mic, contentDescription = "Voice", tint = Primary)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("query_search_input")
                )

                if (queryText.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .height(54.dp)
                            .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(8.dp))
                            .background(Primary, RoundedCornerShape(8.dp))
                            .clickable { onExecuteQuery(queryText.trim()) }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ASK",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = OnPrimary
                        )
                    }
                }
            }

            // Quick Query Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp)
            ) {
                for (chip in quickQueries) {
                    Box(
                        modifier = Modifier
                            .border(width = 1.dp, color = BorderHeavy, shape = CircleShape)
                            .background(SurfaceLowest, CircleShape)
                            .clickable {
                                queryText = chip
                                onExecuteQuery(chip)
                            }
                            .testTag("query_chip_$chip")
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = chip,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = OnSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dynamic Result Body
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp)
            ) {
                when (val result = queryResultState) {
                    is DynamicQueryResultState.CustomerDue -> {
                        val cust = result.customer.customer
                        val due = result.customer.totalDue

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(elevation = 4.dp, shape = RoundedCornerShape(14.dp))
                                .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(14.dp))
                                .background(SurfaceLowest, RoundedCornerShape(14.dp))
                                .padding(20.dp)
                        ) {
                            Column {
                                Text(
                                    text = "CUSTOMER DUE BALANCE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.6.sp,
                                    color = OnSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = cust.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 24.sp,
                                    color = OnSurface
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = "Outstanding Due:",
                                    fontSize = 13.sp,
                                    color = OnSurfaceVariant
                                )
                                Text(
                                    text = "₹${String.format(Locale.ROOT, "%,.0f", due)}",
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (due > 0.01) DueRed else Tertiary
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(10.dp))
                                        .background(Primary, RoundedCornerShape(10.dp))
                                        .clickable { onCustomerClick(cust.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Open Full Ledger & Record Payment",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OnPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Default.ArrowForward,
                                            contentDescription = null,
                                            tint = OnPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is DynamicQueryResultState.AllDues -> {
                        val total = result.customersWithDues.sumOf { it.totalDue }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                                        .background(DueRedContainer, RoundedCornerShape(12.dp))
                                        .padding(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "TOTAL PENDING DUES",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                color = DueRed
                                            )
                                            Text(
                                                text = "₹${String.format(Locale.ROOT, "%,.0f", total)}",
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = DueRed
                                            )
                                        }
                                        Text(
                                            text = "${result.customersWithDues.size} Customers",
                                            fontWeight = FontWeight.Bold,
                                            color = OnSurface
                                        )
                                    }
                                }
                            }

                            items(result.customersWithDues) { c ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                                        .clickable { onCustomerClick(c.customer.id) }
                                        .padding(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .border(width = 2.dp, color = BorderHeavy, shape = CircleShape)
                                                    .background(PrimaryFixed, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = c.customer.name.take(1).uppercase(Locale.ROOT),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 18.sp,
                                                    color = OnPrimaryFixed
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = c.customer.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 18.sp,
                                                    color = OnSurface
                                                )
                                                if (!c.customer.phone.isNullOrBlank()) {
                                                    Text(
                                                        text = c.customer.phone,
                                                        fontSize = 13.sp,
                                                        color = OnSurfaceVariant
                                                    )
                                                }
                                            }
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "DUE",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                color = DueRed
                                            )
                                            Text(
                                                text = "₹${String.format(Locale.ROOT, "%,.0f", c.totalDue)}",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 20.sp,
                                                color = DueRed
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is DynamicQueryResultState.TodaysSales -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(14.dp))
                                .background(SurfaceLowest, RoundedCornerShape(14.dp))
                                .padding(20.dp)
                        ) {
                            Column {
                                Text(
                                    text = "TODAY'S TOTAL SALES",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = OnSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "₹${String.format(Locale.ROOT, "%,.0f", result.totalSales)}",
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Primary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "${result.entries.size} sales recorded today",
                                    fontSize = 13.sp,
                                    color = OnSurfaceVariant
                                )
                            }
                        }
                    }

                    is DynamicQueryResultState.ProductPrice -> {
                        val p = result.productWithPrice
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(14.dp))
                                .background(SurfaceLowest, RoundedCornerShape(14.dp))
                                .padding(20.dp)
                        ) {
                            Column {
                                Text(
                                    text = "CURRENT PRODUCT PRICE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = OnSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = p.product.name,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = OnSurface
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Rate per ${p.unit}:", fontSize = 15.sp, color = OnSurfaceVariant)
                                    Text(
                                        text = if (p.currentPrice != null) "₹${String.format(Locale.ROOT, "%.0f", p.currentPrice)}" else "Not set",
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Primary
                                    )
                                }
                            }
                        }
                    }

                    is DynamicQueryResultState.NoResult -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = result.message,
                                fontSize = 15.sp,
                                color = OnSurfaceVariant
                            )
                        }
                    }

                    DynamicQueryResultState.Idle -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Ask questions naturally by voice or typing.\nTry \"What does Ramesh owe?\" or \"Today's sales\"",
                                fontSize = 14.sp,
                                color = OnSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }

                    is DynamicQueryResultState.Ambiguous -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(text = result.prompt, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = OnSurface)
                            Spacer(modifier = Modifier.height(10.dp))
                            for (opt in result.options) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(width = 1.dp, color = BorderHeavy, shape = RoundedCornerShape(8.dp))
                                        .background(SurfaceLowest, RoundedCornerShape(8.dp))
                                        .clickable { onExecuteQuery(opt) }
                                        .padding(14.dp)
                                ) {
                                    Text(text = opt, fontWeight = FontWeight.Medium, color = OnSurface)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }

                    is DynamicQueryResultState.CustomerHistory -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Text(
                                    text = "History for ${result.customerName}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = OnSurface
                                )
                            }
                            items(result.entries) { e ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(10.dp))
                                        .background(SurfaceLowest, RoundedCornerShape(10.dp))
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                if (e.type == com.example.data.model.LedgerEntryType.SALE) "Sale" else "Payment",
                                                fontWeight = FontWeight.Bold,
                                                color = OnSurface
                                            )
                                            Text(e.itemsSummary, fontSize = 13.sp, color = OnSurfaceVariant)
                                        }
                                        Text(
                                            if (e.type == com.example.data.model.LedgerEntryType.SALE) "₹${String.format(Locale.ROOT, "%.0f", e.totalAmount)}" else "+₹${String.format(Locale.ROOT, "%.0f", e.paidAmount)}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = if (e.type == com.example.data.model.LedgerEntryType.SALE) OnSurface else Tertiary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
