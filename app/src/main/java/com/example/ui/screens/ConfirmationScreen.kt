package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.ConfirmationState
import com.example.ui.theme.BgCanvas
import com.example.ui.theme.BorderHeavy
import com.example.ui.theme.DueRed
import com.example.ui.theme.DueRedContainer
import com.example.ui.theme.OnDueRedContainer
import com.example.ui.theme.OnPrimary
import com.example.ui.theme.OnPrimaryFixed
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PaidGreen
import com.example.ui.theme.PaidGreenContainer
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryFixedDim
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceLowest
import com.example.ui.theme.Tertiary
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

    // Countdown progress (3s countdown)
    val progress = if (countdownSeconds > 0) (3 - countdownSeconds) / 3f else 1f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 300),
        label = "autoFillProgress"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (data.isEditingPriorEntry) "Edit Sale" else "Confirm Sale",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            color = OnSurface
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onDiscard,
                        modifier = Modifier.testTag("discard_sale_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = OnSurface,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                },
                actions = {
                    // Balancing spacer for center alignment
                    Spacer(modifier = Modifier.size(48.dp))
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
                    .padding(18.dp)
            ) {
                // Confirm & Save heavy button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = RoundedCornerShape(12.dp),
                            spotColor = BorderHeavy
                        )
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isConfirmEnabled) Primary else Primary.copy(alpha = 0.5f))
                        .clickable(enabled = isConfirmEnabled) { onConfirm() }
                        .testTag("confirm_sale_button"),
                    contentAlignment = Alignment.Center
                ) {
                    // Auto-fill progress bar background if countdown active
                    if (countdownSeconds > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress)
                                .align(Alignment.CenterStart)
                                .background(Color(0x40FFFFFF))
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = OnPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (countdownSeconds > 0) "Confirm & Save (${countdownSeconds}s)" else "Confirm & Save",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.5.sp,
                            color = OnPrimary
                        )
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
            // Unresolved price warning banner
            if (hasUnresolvedPrices) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(10.dp))
                            .background(DueRedContainer, RoundedCornerShape(10.dp))
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = DueRed,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Tap highlighted item below to enter price before confirming.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = OnDueRedContainer
                            )
                        }
                    }
                }
            }

            // 1. Customer Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "CUSTOMER",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.6.sp,
                                color = OnSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = data.customerName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = OnSurface
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(SurfaceContainerHigh, CircleShape)
                                .clickable { isEditingCustomerDialog = true }
                                .testTag("edit_customer_name_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Customer",
                                tint = Primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. Line Items Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .padding(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "ITEMS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.6.sp,
                            color = OnSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        data.items.forEachIndexed { index, item ->
                            val isMissingPrice = (item.resolvedPrice ?: 0.0) <= 0.0

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingItemIndex = index }
                                    .padding(vertical = 8.dp)
                                    .testTag("sale_item_row_$index"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.product,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (isMissingPrice) DueRed else OnSurface
                                    )
                                    Text(
                                        text = "${String.format(Locale.ROOT, "%.2f", item.quantity).removeSuffix(".00")} ${item.unit} × ₹${String.format(Locale.ROOT, "%.0f", item.resolvedPrice ?: 0.0)}",
                                        fontSize = 13.sp,
                                        color = OnSurfaceVariant
                                    )
                                    if (isMissingPrice) {
                                        Text(
                                            text = "⚠️ Price Missing - Tap to enter",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DueRed
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "₹${String.format(Locale.ROOT, "%.0f", item.lineTotal)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = if (isMissingPrice) DueRed else OnSurface
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(
                                        onClick = { onRemoveItem(index) },
                                        modifier = Modifier.size(28.dp).testTag("delete_item_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = DueRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            if (index < data.items.size - 1) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(Color(0xFFE5E7EB))
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // + Add Item centered button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isAddingItemDialog = true }
                                .testTag("add_item_to_sale_button")
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+ Add Item",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = Primary
                            )
                        }
                    }
                }
            }

            // 3. Totals Block
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .padding(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Subtotal
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Subtotal",
                                fontSize = 15.sp,
                                color = OnSurfaceVariant
                            )
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", data.subtotal)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = OnSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Paid Editable Input Row
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(width = 2.dp, color = Primary, shape = RoundedCornerShape(8.dp))
                                .background(PrimaryFixedDim.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                .clickable { isEditingPaidDialog = true }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Paid",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Paid",
                                        tint = Primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "₹${String.format(Locale.ROOT, "%.0f", data.amountPaid)}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tertiary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Balance Due
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BALANCE DUE",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.6.sp,
                                color = DueRed
                            )
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", data.dueAmount)}",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = DueRed
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Dialog 1: Change Customer
    if (isEditingCustomerDialog) {
        var tempName by remember { mutableStateOf(data.customerName) }
        AlertDialog(
            onDismissRequest = { isEditingCustomerDialog = false },
            title = { Text("Edit Customer Name", fontWeight = FontWeight.Bold) },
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
                title = { Text("Edit ${item.product}", fontWeight = FontWeight.Bold) },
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
            title = { Text("Add Item to Sale", fontWeight = FontWeight.Bold) },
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
            title = { Text("Amount Paid Now", fontWeight = FontWeight.Bold) },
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
                title = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Confirm Price Updates", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDiscard) {
                        Icon(Icons.Default.Close, contentDescription = "Discard")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceContainer),
                modifier = Modifier.border(width = 2.dp, color = BorderHeavy)
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 2.dp, color = BorderHeavy)
                    .background(SurfaceLowest)
                    .padding(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp))
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(Primary, RoundedCornerShape(12.dp))
                        .clickable { onConfirm() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (countdownSeconds > 0) "Save New Prices (${countdownSeconds}s)" else "Save New Prices",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = OnPrimary
                    )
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "New prices will be saved to Price List and logged in Price History.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnSurfaceVariant
                )
            }

            itemsIndexed(data.updates) { _, update ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = update.product,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = OnSurface
                            )
                            Text(
                                text = "Per ${update.unit}",
                                fontSize = 13.sp,
                                color = OnSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (update.oldPrice != null) {
                                Text(
                                    text = "₹${String.format(Locale.ROOT, "%.0f", update.oldPrice)}",
                                    fontSize = 16.sp,
                                    color = OnSurfaceVariant,
                                    textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = OnSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", update.price)}",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary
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
                title = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Confirm Payment", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDiscard) {
                        Icon(Icons.Default.Close, contentDescription = "Discard")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceContainer),
                modifier = Modifier.border(width = 2.dp, color = BorderHeavy)
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 2.dp, color = BorderHeavy)
                    .background(SurfaceLowest)
                    .padding(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp))
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(Tertiary, RoundedCornerShape(12.dp))
                        .clickable { onConfirm() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (countdownSeconds > 0) "Record Payment (${countdownSeconds}s)" else "Record Payment",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = OnPrimary
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(BgCanvas)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                    .background(SurfaceLowest, RoundedCornerShape(12.dp))
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        text = "CUSTOMER",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.6.sp,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = data.customerName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        color = OnSurface
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Amount Received", fontSize = 16.sp, color = OnSurfaceVariant)
                        Text(
                            text = "+₹${String.format(Locale.ROOT, "%.0f", data.amount)}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tertiary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Previous Due", fontSize = 14.sp, color = OnSurfaceVariant)
                        Text(
                            text = "₹${String.format(Locale.ROOT, "%.0f", data.currentDueBalance)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DueRed
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = 1.dp, color = BorderHeavy, shape = RoundedCornerShape(8.dp))
                            .background(
                                if (data.newRemainingDue > 0.01) DueRedContainer else PaidGreenContainer,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "New Remaining Due",
                                fontWeight = FontWeight.Bold,
                                color = if (data.newRemainingDue > 0.01) DueRed else Tertiary
                            )
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%.0f", data.newRemainingDue)}",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (data.newRemainingDue > 0.01) DueRed else Tertiary
                            )
                        }
                    }
                }
            }
        }
    }
}
