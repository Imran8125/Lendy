package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nlu.ParsedItem
import com.example.nlu.ParsedPriceUpdate
import com.example.ui.ConfirmationState
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedLight
import com.example.ui.theme.DueAmber
import com.example.ui.theme.DueAmberDark
import com.example.ui.theme.DueAmberLight
import com.example.ui.theme.PaidGreen
import com.example.ui.theme.TealPrimary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmationScreen(
    state: ConfirmationState,
    countdownSeconds: Int,
    onConfirmTransaction: () -> Unit,
    onConfirmPriceUpdate: () -> Unit,
    onConfirmPayment: () -> Unit,
    onDiscard: () -> Unit,
    onUpdateCustomer: (String) -> Unit,
    onUpdateItem: (Int, Double, String, Double) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onAddItem: (String, Double, String, Double) -> Unit,
    onUpdatePaidAmount: (Double) -> Unit
) {
    when (state) {
        is ConfirmationState.TransactionConfirmation -> {
            TransactionConfirmationView(
                data = state,
                countdownSeconds = countdownSeconds,
                onConfirm = onConfirmTransaction,
                onDiscard = onDiscard,
                onUpdateCustomer = onUpdateCustomer,
                onUpdateItem = onUpdateItem,
                onRemoveItem = onRemoveItem,
                onAddItem = onAddItem,
                onUpdatePaidAmount = onUpdatePaidAmount
            )
        }

        is ConfirmationState.PriceUpdateConfirmation -> {
            PriceUpdateConfirmationView(
                data = state,
                countdownSeconds = countdownSeconds,
                onConfirm = onConfirmPriceUpdate,
                onDiscard = onDiscard
            )
        }

        is ConfirmationState.PaymentConfirmation -> {
            PaymentConfirmationView(
                data = state,
                countdownSeconds = countdownSeconds,
                onConfirm = onConfirmPayment,
                onDiscard = onDiscard
            )
        }

        ConfirmationState.None -> {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionConfirmationView(
    data: ConfirmationState.TransactionConfirmation,
    countdownSeconds: Int,
    onConfirm: () -> Unit,
    onDiscard: () -> Unit,
    onUpdateCustomer: (String) -> Unit,
    onUpdateItem: (Int, Double, String, Double) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onAddItem: (String, Double, String, Double) -> Unit,
    onUpdatePaidAmount: (Double) -> Unit
) {
    var isEditingCustomerDialog by remember { mutableStateOf(false) }
    var editingItemIndex by remember { mutableStateOf<Int?>(null) }
    var isAddingItemDialog by remember { mutableStateOf(false) }
    var isEditingPaidDialog by remember { mutableStateOf(false) }

    val hasUnresolvedPrices = data.items.any { (it.resolvedPrice ?: 0.0) <= 0.0 }
    val isConfirmEnabled = countdownSeconds <= 0 && !hasUnresolvedPrices && data.items.isNotEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (data.isEditingPriorEntry) "Correcting Sale — ${data.customerName}" else "Review & Confirm Sale",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDiscard, modifier = Modifier.testTag("discard_sale_button")) {
                        Icon(Icons.Default.Close, contentDescription = "Discard")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            Surface(
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (hasUnresolvedPrices) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AlertRedLight),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = AlertRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Tap highlighted items below to enter price before confirming.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AlertRed
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDiscard,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("cancel_confirmation_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Discard", fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = onConfirm,
                            enabled = isConfirmEnabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TealPrimary,
                                disabledContainerColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.6f)
                                .height(52.dp)
                                .testTag("confirm_sale_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (countdownSeconds > 0) "Confirm (${countdownSeconds}s)" else "Save Sale",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Customer Header Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = TealPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Customer Name",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = data.customerName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        IconButton(
                            onClick = { isEditingCustomerDialog = true },
                            modifier = Modifier.testTag("edit_customer_name_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Change customer",
                                tint = TealPrimary
                            )
                        }
                    }
                }
            }

            // Line Items Table Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Items in Sale (${data.items.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = { isAddingItemDialog = true },
                        modifier = Modifier.testTag("add_item_to_sale_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Item")
                    }
                }
            }

            // Line Item Rows
            itemsIndexed(data.items) { index, item ->
                val isMissingPrice = (item.resolvedPrice ?: 0.0) <= 0.0

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isMissingPrice) AlertRedLight else MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingItemIndex = index }
                        .testTag("sale_item_row_$index")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.product,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isMissingPrice) AlertRed else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${String.format(Locale.ROOT, "%.2f", item.quantity).removeSuffix(".00")} ${item.unit} × ₹${String.format(Locale.ROOT, "%.0f", item.resolvedPrice ?: 0.0)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isMissingPrice) {
                                Text(
                                    text = "⚠️ Missing Price - Tap to Set",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AlertRed
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", item.lineTotal)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isMissingPrice) AlertRed else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = { onRemoveItem(index) },
                                modifier = Modifier.size(32.dp).testTag("delete_item_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete Item",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Totals Block
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Subtotal
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Subtotal",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", data.subtotal)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Amount Paid (Tap to edit)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isEditingPaidDialog = true }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Amount Paid Now",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Paid",
                                    modifier = Modifier.size(16.dp),
                                    tint = TealPrimary
                                )
                            }
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", data.amountPaid)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PaidGreen
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Large Due Amount Banner
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (data.dueAmount > 0.01) DueAmberLight else MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Remaining Due",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (data.dueAmount > 0.01) DueAmberDark else TealPrimary
                                )
                                Text(
                                    text = "₹${String.format(Locale.ROOT, "%.0f", data.dueAmount)}",
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 28.sp,
                                    color = if (data.dueAmount > 0.01) DueAmber else TealPrimary
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    // Dialog 1: Change Customer
    if (isEditingCustomerDialog) {
        var tempName by remember { mutableStateOf(data.customerName) }
        AlertDialog(
            onDismissRequest = { isEditingCustomerDialog = false },
            title = { Text("Edit Customer Name") },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    label = { Text("Customer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tempName.isNotBlank()) {
                            onUpdateCustomer(tempName.trim())
                            isEditingCustomerDialog = false
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { isEditingCustomerDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Dialog 2: Edit Item (Quantity, Unit, Price)
    editingItemIndex?.let { index ->
        if (index in data.items.indices) {
            val item = data.items[index]
            var tempQty by remember { mutableStateOf(item.quantity.toString()) }
            var tempUnit by remember { mutableStateOf(item.unit) }
            var tempPrice by remember { mutableStateOf((item.resolvedPrice ?: 0.0).toString()) }

            AlertDialog(
                onDismissRequest = { editingItemIndex = null },
                title = { Text("Edit ${item.product}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tempQty,
                            onValueChange = { tempQty = it },
                            label = { Text("Quantity") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tempUnit,
                            onValueChange = { tempUnit = it },
                            label = { Text("Unit (kg, packet, litre, piece)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tempPrice,
                            onValueChange = { tempPrice = it },
                            label = { Text("Price per unit (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val qty = tempQty.toDoubleOrNull() ?: 1.0
                            val price = tempPrice.toDoubleOrNull() ?: 0.0
                            onUpdateItem(index, qty, tempUnit.trim(), price)
                            editingItemIndex = null
                        }
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editingItemIndex = null }) { Text("Cancel") }
                }
            )
        }
    }

    // Dialog 3: Add Item to Sale
    if (isAddingItemDialog) {
        var tempName by remember { mutableStateOf("") }
        var tempQty by remember { mutableStateOf("1") }
        var tempUnit by remember { mutableStateOf("kg") }
        var tempPrice by remember { mutableStateOf("50") }

        AlertDialog(
            onDismissRequest = { isAddingItemDialog = false },
            title = { Text("Add Item to Sale") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tempName,
                        onValueChange = { tempName = it },
                        label = { Text("Product Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tempQty,
                            onValueChange = { tempQty = it },
                            label = { Text("Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tempUnit,
                            onValueChange = { tempUnit = it },
                            label = { Text("Unit") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = tempPrice,
                        onValueChange = { tempPrice = it },
                        label = { Text("Price per unit (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tempName.isNotBlank()) {
                            val qty = tempQty.toDoubleOrNull() ?: 1.0
                            val price = tempPrice.toDoubleOrNull() ?: 0.0
                            onAddItem(tempName.trim(), qty, tempUnit.trim(), price)
                            isAddingItemDialog = false
                        }
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { isAddingItemDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Dialog 4: Edit Amount Paid
    if (isEditingPaidDialog) {
        var tempPaid by remember { mutableStateOf(data.amountPaid.toString()) }

        AlertDialog(
            onDismissRequest = { isEditingPaidDialog = false },
            title = { Text("Amount Paid Now") },
            text = {
                OutlinedTextField(
                    value = tempPaid,
                    onValueChange = { tempPaid = it },
                    label = { Text("Paid Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val paid = tempPaid.toDoubleOrNull() ?: 0.0
                        onUpdatePaidAmount(paid)
                        isEditingPaidDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { isEditingPaidDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PriceUpdateConfirmationView(
    data: ConfirmationState.PriceUpdateConfirmation,
    countdownSeconds: Int,
    onConfirm: () -> Unit,
    onDiscard: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Review Price Updates", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onDiscard) {
                        Icon(Icons.Default.Close, contentDescription = "Discard")
                    }
                }
            )
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDiscard,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text("Discard")
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = countdownSeconds <= 0,
                        colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                        modifier = Modifier.weight(1.5f).height(50.dp)
                    ) {
                        Text(if (countdownSeconds > 0) "Confirm (${countdownSeconds}s)" else "Save New Prices")
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "New prices will be set as active and appended to Price History.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            itemsIndexed(data.updates) { _, update ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = update.product,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Per ${update.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (update.oldPrice != null) {
                                Text(
                                    text = "₹${String.format(Locale.ROOT, "%.0f", update.oldPrice)}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", update.price)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentConfirmationView(
    data: ConfirmationState.PaymentConfirmation,
    countdownSeconds: Int,
    onConfirm: () -> Unit,
    onDiscard: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Confirm Payment Received", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onDiscard) {
                        Icon(Icons.Default.Close, contentDescription = "Discard")
                    }
                }
            )
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDiscard,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text("Discard")
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = countdownSeconds <= 0,
                        colors = ButtonDefaults.buttonColors(containerColor = PaidGreen),
                        modifier = Modifier.weight(1.5f).height(50.dp)
                    ) {
                        Text(if (countdownSeconds > 0) "Confirm (${countdownSeconds}s)" else "Record Payment")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Customer",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = data.customerName,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Amount Received", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "+₹${String.format(Locale.ROOT, "%.0f", data.amount)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = PaidGreen
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Previous Due", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "₹${String.format(Locale.ROOT, "%.0f", data.currentDueBalance)}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = DueAmber
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (data.newRemainingDue > 0.01) DueAmberLight else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "New Remaining Due",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", data.newRemainingDue)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (data.newRemainingDue > 0.01) DueAmber else TealPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
