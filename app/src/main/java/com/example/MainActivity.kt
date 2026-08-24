package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppScreen
import com.example.ui.ConfirmationState
import com.example.ui.LendyViewModel
import com.example.ui.components.VoiceAssistantOverlay
import com.example.ui.components.VoiceKhataBottomNav
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.ConfirmationScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomersListScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ManualTransactionScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.QuerySearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LendyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LendyTheme {
                LendyApp()
            }
        }
    }
}

@Composable
fun LendyApp(viewModel: LendyViewModel = viewModel()) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val isAppLocked by viewModel.isAppLocked.collectAsState()
    val currentScreen by viewModel.currentScreen.collectAsState()
    val confirmationState by viewModel.confirmationState.collectAsState()
    val confirmCountdown by viewModel.confirmCountdown.collectAsState()
    val isVoiceOverlayOpen by viewModel.isVoiceOverlayOpen.collectAsState()
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()

    val quickStats by viewModel.quickStats.collectAsState()
    val customersWithBalances by viewModel.customersWithBalances.collectAsState()
    val productsWithPrices by viewModel.productsWithPrices.collectAsState()
    val recentActivity by viewModel.recentActivity.collectAsState()
    val queryResultState by viewModel.queryResultState.collectAsState()

    // Permission launcher for Microphone
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.openVoiceAssistant()
        } else {
            viewModel.showSnackbar("Microphone permission is needed to speak sales and updates.")
        }
    }

    val requestVoiceCapture: () -> Unit = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            viewModel.openVoiceAssistant()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Snackbar Collector with Undo Action
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            val hasUndo = msg.startsWith("Sale saved for")
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (hasUndo) "Undo" else null,
                duration = if (hasUndo) SnackbarDuration.Short else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoLastSavedTransaction()
            }
            viewModel.clearSnackbar()
        }
    }

    // Handle Android system Back button
    BackHandler(enabled = currentScreen !is AppScreen.Home || confirmationState !is ConfirmationState.None) {
        viewModel.navigateBack()
    }

    if (isAppLocked) {
        AppLockScreen(
            shopName = viewModel.appLockManager.shopName,
            onUnlockAttempt = { pin -> viewModel.unlockApp(pin) }
        )
        return
    }

    val showBottomBar = confirmationState is ConfirmationState.None && (
        currentScreen is AppScreen.Home ||
        currentScreen is AppScreen.CustomersList ||
        currentScreen is AppScreen.ProductsList ||
        currentScreen is AppScreen.QuerySearch ||
        currentScreen is AppScreen.Settings
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                VoiceKhataBottomNav(
                    currentScreen = currentScreen,
                    onNavigate = { viewModel.navigateTo(it) },
                    onMicClick = requestVoiceCapture
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Main Screen Routing
            when (val screen = currentScreen) {
                AppScreen.Home -> {
                    HomeScreen(
                        shopName = viewModel.appLockManager.shopName,
                        quickStats = quickStats,
                        recentActivity = recentActivity,
                        onMicClick = requestVoiceCapture,
                        onNavigate = { viewModel.navigateTo(it) },
                        onActivityClick = { entry ->
                            viewModel.navigateTo(AppScreen.CustomerDetail(entry.customerId))
                        }
                    )
                }

                AppScreen.CustomersList -> {
                    CustomersListScreen(
                        customers = customersWithBalances,
                        onCustomerClick = { customerId ->
                            viewModel.navigateTo(AppScreen.CustomerDetail(customerId))
                        },
                        onAddCustomer = { name, phone ->
                            // Handled via ViewModel
                            viewModel.recordStandalonePayment(0, name, 0.0, null)
                        },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is AppScreen.CustomerDetail -> {
                    val customerData = customersWithBalances.find { it.customer.id == screen.customerId }
                    val history = recentActivity.filter { it.customerId == screen.customerId }
                    CustomerDetailScreen(
                        customerWithBalance = customerData,
                        historyEntries = history,
                        onRecordPayment = { amount, notes ->
                            if (customerData != null) {
                                viewModel.recordStandalonePayment(customerData.customer.id, customerData.customer.name, amount, notes)
                            }
                        },
                        onAddSaleForCustomer = { custName ->
                            viewModel.navigateTo(AppScreen.ManualTransaction)
                        },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                AppScreen.ProductsList -> {
                    ProductsScreen(
                        products = productsWithPrices,
                        onUpdatePrice = { prodId, price, unit ->
                            viewModel.updateProductPrice(prodId, price, unit)
                        },
                        onCreateProduct = { name, unit, price ->
                            viewModel.createNewProduct(name, unit, price)
                        },
                        onVoiceUpdateClick = requestVoiceCapture,
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is AppScreen.ProductPriceHistory -> {
                    ProductsScreen(
                        products = productsWithPrices,
                        onUpdatePrice = { prodId, price, unit ->
                            viewModel.updateProductPrice(prodId, price, unit)
                        },
                        onCreateProduct = { name, unit, price ->
                            viewModel.createNewProduct(name, unit, price)
                        },
                        onVoiceUpdateClick = requestVoiceCapture,
                        onBack = { viewModel.navigateBack() }
                    )
                }

                AppScreen.QuerySearch -> {
                    QuerySearchScreen(
                        queryResultState = queryResultState,
                        onExecuteQuery = { viewModel.executeTypedQuery(it) },
                        onVoiceClick = requestVoiceCapture,
                        onCustomerClick = { customerId ->
                            viewModel.navigateTo(AppScreen.CustomerDetail(customerId))
                        },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                AppScreen.ManualTransaction -> {
                    ManualTransactionScreen(
                        customers = customersWithBalances,
                        products = productsWithPrices,
                        onSubmitToConfirmation = { customerName, items, amountPaid ->
                            viewModel.submitManualTransaction(customerName, items, amountPaid)
                        },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                AppScreen.Settings -> {
                    SettingsScreen(
                        appLockManager = viewModel.appLockManager,
                        onExportLedger = { viewModel.exportLedger(context) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is AppScreen.TransactionDetail -> {
                    HomeScreen(
                        shopName = viewModel.appLockManager.shopName,
                        quickStats = quickStats,
                        recentActivity = recentActivity,
                        onMicClick = requestVoiceCapture,
                        onNavigate = { viewModel.navigateTo(it) },
                        onActivityClick = {}
                    )
                }
            }

            // Trust Confirmation Screen (Overlay when active)
            if (confirmationState !is ConfirmationState.None) {
                ConfirmationScreen(
                    state = confirmationState,
                    countdownSeconds = confirmCountdown,
                    onConfirmTransaction = { viewModel.confirmActiveTransaction() },
                    onConfirmPriceUpdate = { viewModel.confirmPriceUpdate() },
                    onConfirmPayment = { viewModel.confirmPayment() },
                    onDiscard = { viewModel.discardConfirmation() },
                    onUpdateCustomer = { viewModel.updateConfirmationCustomer(it) },
                    onUpdateItem = { index, qty, unit, price ->
                        viewModel.updateConfirmationItem(index, qty, unit, price)
                    },
                    onRemoveItem = { viewModel.removeConfirmationItem(it) },
                    onAddItem = { name, qty, unit, price ->
                        viewModel.addConfirmationItem(name, qty, unit, price)
                    },
                    onUpdatePaidAmount = { viewModel.updateConfirmationAmountPaid(it) }
                )
            }

            // Voice Assistant Modal Sheet
            if (isVoiceOverlayOpen) {
                VoiceAssistantOverlay(
                    voiceRecognizer = viewModel.voiceRecognizer,
                    onDismiss = { viewModel.closeVoiceAssistant() },
                    onSimulateCommand = { simulatedCmd ->
                        viewModel.simulateVoiceCommand(simulatedCmd)
                    }
                )
            }
        }
    }
}
