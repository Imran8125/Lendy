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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.CustomerWithBalance
import com.example.ui.theme.BgCanvas
import com.example.ui.theme.BorderHeavy
import com.example.ui.theme.DueRed
import com.example.ui.theme.DueRedContainer
import com.example.ui.theme.OnPrimary
import com.example.ui.theme.OnPrimaryContainer
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PaidGreenContainer
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceLowest
import com.example.ui.theme.Tertiary
import com.example.ui.theme.TertiaryContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CustomerFilter {
    ALL, WITH_DUES, SETTLED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersListScreen(
    customers: List<CustomerWithBalance>,
    onCustomerClick: (Long) -> Unit,
    onAddCustomer: (String, String?) -> Unit,
    onBack: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(CustomerFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var isAddDialogVisible by remember { mutableStateOf(false) }

    val filteredList = remember(customers, selectedFilter, searchQuery) {
        customers
            .filter {
                when (selectedFilter) {
                    CustomerFilter.ALL -> true
                    CustomerFilter.WITH_DUES -> it.totalDue > 0.01
                    CustomerFilter.SETTLED -> it.totalDue <= 0.01
                }
            }
            .filter {
                if (searchQuery.isBlank()) true
                else it.customer.name.contains(searchQuery, ignoreCase = true) ||
                        (it.customer.phone?.contains(searchQuery) == true)
            }
            .sortedByDescending { it.totalDue }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Customers",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            color = OnSurface
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("back_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = "Store",
                            tint = Primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { isSearchExpanded = !isSearchExpanded },
                        modifier = Modifier.testTag("toggle_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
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
        floatingActionButton = {
            Box(
                modifier = Modifier
                    .padding(bottom = 70.dp, end = 4.dp)
                    .size(68.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        spotColor = Primary
                    )
                    .border(width = 2.dp, color = BorderHeavy, shape = CircleShape)
                    .background(Primary, CircleShape)
                    .clickable { isAddDialogVisible = true }
                    .testTag("fab_add_customer"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Customer",
                    tint = OnPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(BgCanvas)
        ) {
            // Optional Expandable Search Input
            if (isSearchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by customer name or phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Primary) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                        .testTag("customer_search_input")
                )
            }

            // Filter Chips Section
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    FilterChipPill(
                        label = "ALL",
                        isSelected = selectedFilter == CustomerFilter.ALL,
                        onClick = { selectedFilter = CustomerFilter.ALL },
                        testTag = "filter_chip_all"
                    )
                }
                item {
                    FilterChipPill(
                        label = "WITH DUES",
                        isSelected = selectedFilter == CustomerFilter.WITH_DUES,
                        onClick = { selectedFilter = CustomerFilter.WITH_DUES },
                        testTag = "filter_chip_dues"
                    )
                }
                item {
                    FilterChipPill(
                        label = "SETTLED",
                        isSelected = selectedFilter == CustomerFilter.SETTLED,
                        onClick = { selectedFilter = CustomerFilter.SETTLED },
                        testTag = "filter_chip_settled"
                    )
                }
            }

            // Sorting & Count indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${filteredList.size} CUSTOMERS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp,
                    color = OnSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Sort,
                        contentDescription = null,
                        tint = OnSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "HIGHEST DUE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.5.sp,
                        color = OnSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Customers List
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (filteredList.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No customers found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filteredList) { item ->
                        CustomerListItem(
                            customerWithBalance = item,
                            onClick = { onCustomerClick(item.customer.id) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }
    }

    if (isAddDialogVisible) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { isAddDialogVisible = false },
            title = { Text("Add New Customer", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Customer Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddCustomer(name.trim(), phone.trim().ifEmpty { null })
                            isAddDialogVisible = false
                        }
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { isAddDialogVisible = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val bg = if (isSelected) PrimaryContainer else SurfaceLowest
    val textColor = if (isSelected) OnPrimaryContainer else OnSurface

    Box(
        modifier = Modifier
            .border(width = 2.dp, color = BorderHeavy, shape = CircleShape)
            .background(bg, CircleShape)
            .clickable { onClick() }
            .testTag(testTag)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.5.sp,
            color = textColor
        )
    }
}

@Composable
private fun CustomerListItem(
    customerWithBalance: CustomerWithBalance,
    onClick: () -> Unit
) {
    val cust = customerWithBalance.customer
    val due = customerWithBalance.totalDue
    val relativeTime = formatRelativeTime(customerWithBalance.lastActivityTime)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
            .background(SurfaceLowest, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag("customer_card_${cust.id}")
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Name & Last Active
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cust.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = OnSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Last: $relativeTime",
                    fontSize = 13.sp,
                    color = OnSurfaceVariant
                )
            }

            // Right: Amount & DUE / SETTLED Badge
            Column(horizontalAlignment = Alignment.End) {
                if (due > 0.01) {
                    Text(
                        text = "₹${String.format(Locale.ROOT, "%,.0f", due)}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = DueRed
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .background(DueRedContainer, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "DUE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = DueRed
                        )
                    }
                } else {
                    Text(
                        text = "₹0",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tertiary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .background(PaidGreenContainer, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "SETTLED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = TertiaryContainer
                        )
                    }
                }
            }
        }
    }
}

private fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0) return "Never"
    val now = System.currentTimeMillis()
    val diff = (now - timestamp).coerceAtLeast(0)
    val mins = diff / (1000 * 60)
    val hours = diff / (1000 * 60 * 60)
    val days = diff / (1000 * 60 * 60 * 24)

    return when {
        mins < 5 -> "Just now"
        mins < 60 -> "$mins mins ago"
        hours < 24 -> "$hours hrs ago"
        days == 1L -> "1 day ago"
        days < 7 -> "$days days ago"
        days < 14 -> "1 week ago"
        else -> SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(timestamp))
    }
}
