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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.security.AppLockManager
import com.example.ui.theme.BgCanvas
import com.example.ui.theme.BorderHeavy
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceLowest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    appLockManager: AppLockManager,
    onExportLedger: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var isLockEnabled by remember { mutableStateOf(appLockManager.isLockEnabled) }
    var isChangePinDialogVisible by remember { mutableStateOf(false) }
    var isShopNameDialogVisible by remember { mutableStateOf(false) }
    var currentShopName by remember { mutableStateOf(appLockManager.shopName) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Settings",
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceContainer
                ),
                modifier = Modifier.border(width = 2.dp, color = BorderHeavy)
            )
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
            // Store Profile Section
            item {
                Text(
                    text = "STORE PROFILE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.6.sp,
                    color = OnSurfaceVariant
                )
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .clickable { isShopNameDialogVisible = true }
                        .testTag("shop_name_setting")
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(Primary.copy(alpha = 0.12f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Store, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("Store Name", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(currentShopName, style = MaterialTheme.typography.bodyMedium, color = OnSurfaceVariant)
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = OnSurfaceVariant)
                    }
                }
            }

            // Export Section
            item {
                Text(
                    text = "BACKUP & EXPORT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.6.sp,
                    color = OnSurfaceVariant
                )
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .clickable { onExportLedger() }
                        .testTag("export_ledger_button")
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(Primary.copy(alpha = 0.12f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("Export Ledger (CSV / Excel)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Share customer balances and transactions", fontSize = 13.sp, color = OnSurfaceVariant)
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = OnSurfaceVariant)
                    }
                }
            }

            // Security & App Lock Section
            item {
                Text(
                    text = "SECURITY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.6.sp,
                    color = OnSurfaceVariant
                )
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(Primary.copy(alpha = 0.12f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text("PIN App Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Protect ledger with 4-digit PIN", fontSize = 13.sp, color = OnSurfaceVariant)
                                }
                            }
                            Switch(
                                checked = isLockEnabled,
                                onCheckedChange = {
                                    isLockEnabled = it
                                    appLockManager.isLockEnabled = it
                                },
                                modifier = Modifier.testTag("app_lock_switch")
                            )
                        }

                        if (isLockEnabled) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isChangePinDialogVisible = true }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Change 4-digit PIN", style = MaterialTheme.typography.bodyMedium, color = Primary, fontWeight = FontWeight.Bold)
                                Text("Default: 1234", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Voice & AI Engine Section
            item {
                Text(
                    text = "VOICE ENGINE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.6.sp,
                    color = OnSurfaceVariant
                )
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                        .background(SurfaceLowest, RoundedCornerShape(12.dp))
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(Primary.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text("Lendy NLU Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            val hasApiKey = BuildConfig.GEMINI_API_KEY.isNotEmpty() && BuildConfig.GEMINI_API_KEY != "MY_GEMINI_API_KEY"
                            Text(
                                text = if (hasApiKey) "Active: Online Gemini 2.5 Flash + Local Rule Engine" else "Active: Zero-Latency Local NLU Rule Engine",
                                fontSize = 13.sp,
                                color = OnSurfaceVariant
                            )
                        }
                    }
                }
            }

            // App Info
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Lendy v1.0", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text("Voice Ledger for Kirana & Retail Shopkeepers", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                }
            }

            item {
                Spacer(modifier = Modifier.height(60.dp))
            }
        }
    }

    // Dialog: Shop Name
    if (isShopNameDialogVisible) {
        var tempName by remember { mutableStateOf(currentShopName) }
        AlertDialog(
            onDismissRequest = { isShopNameDialogVisible = false },
            title = { Text("Update Shop Name", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    label = { Text("Shop / Store Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tempName.isNotBlank()) {
                            currentShopName = tempName.trim()
                            appLockManager.shopName = tempName.trim()
                            isShopNameDialogVisible = false
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { isShopNameDialogVisible = false }) { Text("Cancel") }
            }
        )
    }

    // Dialog: Change PIN
    if (isChangePinDialogVisible) {
        var tempPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { isChangePinDialogVisible = false },
            title = { Text("Set New 4-Digit PIN", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = tempPin,
                    onValueChange = { if (it.length <= 4) tempPin = it },
                    label = { Text("New PIN (4 digits)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tempPin.length == 4) {
                            appLockManager.savedPin = tempPin
                            isChangePinDialogVisible = false
                        }
                    },
                    enabled = tempPin.length == 4
                ) {
                    Text("Set PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { isChangePinDialogVisible = false }) { Text("Cancel") }
            }
        )
    }
}
