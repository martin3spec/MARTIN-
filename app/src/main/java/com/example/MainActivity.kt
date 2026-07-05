package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.BrokersScreen
import com.example.ui.screens.MarketScreen
import com.example.ui.screens.PortfolioScreen
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.NSEViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: NSEViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainLayout(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainLayout(viewModel: NSEViewModel) {
    var currentTab by remember { mutableStateOf(0) } // 0 = Markets, 1 = Portfolio, 2 = Brokers

    // Clear detail selection when tab changes to Markets
    LaunchedEffect(currentTab) {
        if (currentTab != 0) {
            viewModel.selectStock(null)
        }
    }

    // Custom Toast/Banner notification logic
    val toastMessage = viewModel.toastMessage
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            viewModel.clearToast()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            val userProfileState by viewModel.userProfile.collectAsState()
            val isRealModeActive = userProfileState.isRealMode
            
            CenterAlignedTopAppBar(
                navigationIcon = {
                    Surface(
                        onClick = { viewModel.toggleAccountMode(!isRealModeActive) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isRealModeActive) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("account_mode_toggle_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isRealModeActive) Color(0xFFEF4444) else Color(0xFF10B981))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRealModeActive) "Real" else "Demo",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isRealModeActive) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Fx Trading KE",
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            fontSize = 18.sp
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { currentTab = 4 },
                        modifier = Modifier.testTag("action_profile_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "User Profile",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("bottom_nav_bar"),
                containerColor = MaterialTheme.colorScheme.background,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.TrendingUp, contentDescription = "Markets") },
                    label = { Text("Markets") },
                    modifier = Modifier.testTag("tab_markets")
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.PieChart, contentDescription = "Portfolio") },
                    label = { Text("Portfolio") },
                    modifier = Modifier.testTag("tab_portfolio")
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.Chat, contentDescription = "AI Chat") },
                    label = { Text("AI Chat") },
                    modifier = Modifier.testTag("tab_aichat")
                )
                NavigationBarItem(
                    selected = currentTab == 3,
                    onClick = { currentTab = 3 },
                    icon = { Icon(Icons.Default.Storefront, contentDescription = "Brokers") },
                    label = { Text("Brokers") },
                    modifier = Modifier.testTag("tab_brokers")
                )
                NavigationBarItem(
                    selected = currentTab == 4,
                    onClick = { currentTab = 4 },
                    icon = { Icon(Icons.Default.AccountCircle, contentDescription = "Account") },
                    label = { Text("Account") },
                    modifier = Modifier.testTag("tab_account")
                )
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Screen switching with AnimatedVisibility for a polished feel
            AnimatedVisibility(
                visible = currentTab == 0,
                enter = fadeIn() + slideInVertically { it / 10 },
                exit = fadeOut()
            ) {
                MarketScreen(viewModel = viewModel)
            }

            AnimatedVisibility(
                visible = currentTab == 1,
                enter = fadeIn() + slideInVertically { it / 10 },
                exit = fadeOut()
            ) {
                PortfolioScreen(viewModel = viewModel)
            }

            AnimatedVisibility(
                visible = currentTab == 2,
                enter = fadeIn() + slideInVertically { it / 10 },
                exit = fadeOut()
            ) {
                ChatScreen(viewModel = viewModel)
            }

            AnimatedVisibility(
                visible = currentTab == 3,
                enter = fadeIn() + slideInVertically { it / 10 },
                exit = fadeOut()
            ) {
                BrokersScreen(viewModel = viewModel)
            }

            AnimatedVisibility(
                visible = currentTab == 4,
                enter = fadeIn() + slideInVertically { it / 10 },
                exit = fadeOut()
            ) {
                AccountScreen(viewModel = viewModel)
            }

            // Interactive Dialogs Overlay
            InteractiveDialogs(viewModel = viewModel)

            // Dynamic Toast Banner Overlay
            toastMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .align(Alignment.TopCenter)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.inverseSurface)
                        .testTag("toast_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveDialogs(viewModel: NSEViewModel) {
    val tradeStock = viewModel.showBuySellDialogForStock
    val isBuy = viewModel.isBuyActionSelected
    val showDeposit = viewModel.showDepositDialog
    val showWithdraw = viewModel.showWithdrawalDialog
    val showBrokerLogin = viewModel.showBrokerLoginDialog
    val userProfile by viewModel.userProfile.collectAsState()

    // 1. Trade Dialog (Buy/Sell)
    if (tradeStock != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissTradeDialog() },
            title = {
                Text(
                    text = if (isBuy) "Buy ${tradeStock.symbol}" else "Sell ${tradeStock.symbol}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Current NSE Price:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("KSh ${String.format("%.2f", tradeStock.currentPrice)}", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Available Cash:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("KSh ${String.format("%,.2f", userProfile.cashBalance)}", fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = viewModel.tradeQuantityString,
                        onValueChange = { viewModel.tradeQuantityString = it },
                        label = { Text("Number of Shares") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trade_qty_input")
                    )

                    val qty = viewModel.tradeQuantityString.toIntOrNull() ?: 0
                    val totalCost = qty * tradeStock.currentPrice
                    
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ESTIMATED COST:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "KSh ${String.format("%,.2f", totalCost)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = if (isBuy && totalCost > userProfile.cashBalance) Color.Red else MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (isBuy && totalCost > userProfile.cashBalance) {
                        Text(
                            text = "Warning: Cost exceeds your available cash balance.",
                            color = Color.Red,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.executeTrade() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBuy) Color(0xFF10B981) else Color(0xFFEF4444)
                    ),
                    modifier = Modifier.testTag("confirm_trade_button")
                ) {
                    Text(if (isBuy) "Confirm Buy" else "Confirm Sell")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissTradeDialog() },
                    modifier = Modifier.testTag("dismiss_trade_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 2. M-Pesa Simulated Deposit Dialog
    if (showDeposit) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDepositDialog() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF10B981)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("M", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("M-Pesa Sandbox Deposit", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Enter the amount in KSh to deposit into your virtual investment wallet. We will simulate an M-Pesa STK push prompt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = viewModel.depositAmountString,
                        onValueChange = { viewModel.depositAmountString = it },
                        label = { Text("Deposit Amount (KSh)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deposit_amount_input")
                    )

                    Text(
                        text = "Sandbox: A simulated prompt will pop up on your interface. Confirm to credit your cash ledger instantly.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF10B981),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.executeDeposit() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    modifier = Modifier.testTag("confirm_deposit_button")
                ) {
                    Text("Request STK Push")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissDepositDialog() },
                    modifier = Modifier.testTag("dismiss_deposit_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 3. Broker Connect CDSC login Dialog
    if (showBrokerLogin) {
        var cdscNumber by remember { mutableStateOf("") }
        var cdscPin by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { viewModel.showBrokerLoginDialog = false },
            title = {
                Text(
                    text = "Connect CDSC Account",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Log in with your CDSC credentials linked to ${viewModel.selectedBrokerName}. If you don't have one, enter a mock number.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = cdscNumber,
                        onValueChange = { cdscNumber = it },
                        label = { Text("CDSC Number (e.g. A-8829402-K)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("broker_cdsc_input")
                    )

                    OutlinedTextField(
                        value = cdscPin,
                        onValueChange = { cdscPin = it },
                        label = { Text("CDSC Access PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("broker_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmBrokerConnection() },
                    modifier = Modifier.testTag("confirm_broker_login")
                ) {
                    Text("Connect Account")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.showBrokerLoginDialog = false },
                    modifier = Modifier.testTag("dismiss_broker_login")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 4. M-Pesa Simulated Withdrawal Dialog
    if (showWithdraw) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissWithdrawalDialog() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFEF4444)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("M", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("M-Pesa Sandbox Withdrawal", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Enter the amount in KSh to withdraw from your virtual investment wallet. We will simulate an M-Pesa instant payout transfer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = viewModel.withdrawalAmountString,
                        onValueChange = { viewModel.withdrawalAmountString = it },
                        label = { Text("Withdrawal Amount (KSh)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("withdraw_amount_input")
                    )

                    Text(
                        text = "Available Balance: KSh ${String.format("%,.2f", userProfile.cashBalance)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.executeWithdrawal() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    modifier = Modifier.testTag("confirm_withdraw_button")
                ) {
                    Text("Request Payout")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissWithdrawalDialog() },
                    modifier = Modifier.testTag("dismiss_withdraw_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 5. User Profile Dialog
    if (viewModel.showProfileDialog) {
        var fullName by remember { mutableStateOf(userProfile.fullName) }
        var email by remember { mutableStateOf(userProfile.email) }
        var phone by remember { mutableStateOf(userProfile.phone) }
        var cdscAccount by remember { mutableStateOf(userProfile.cdscAccount) }

        AlertDialog(
            onDismissRequest = { viewModel.showProfileDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Profile & Wallet", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Personal Information",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_email_input")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("M-Pesa Phone Number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth().testTag("profile_phone_input")
                    )

                    OutlinedTextField(
                        value = cdscAccount,
                        onValueChange = { cdscAccount = it },
                        label = { Text("CDSC Account Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_cdsc_input")
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Text(
                        text = "Account Environment",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (userProfile.isRealMode) "Real Account Mode" else "Demo Account Mode",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (userProfile.isRealMode) "Simulating live funds & returns" else "Virtual practice money (KSh 500,000)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = userProfile.isRealMode,
                            onCheckedChange = { viewModel.toggleAccountMode(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFFEF4444),
                                checkedTrackColor = Color(0xFFFCA5A5)
                            ),
                            modifier = Modifier.testTag("profile_mode_switch")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Text(
                        text = if (userProfile.isRealMode) "Live Wallet Balance" else "Demo Wallet Balance",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (userProfile.isRealMode) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (userProfile.isRealMode) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (userProfile.isRealMode) "AVAILABLE REAL BALANCE" else "AVAILABLE DEMO BALANCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (userProfile.isRealMode) Color(0xFFEF4444) else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "KSh ${String.format("%,.2f", userProfile.cashBalance)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = if (userProfile.isRealMode) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.initiateDeposit() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_deposit_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Deposit")
                        }

                        Button(
                            onClick = { viewModel.initiateWithdrawal() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_withdraw_btn")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Withdraw")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.saveProfile(fullName, email, phone, cdscAccount) },
                    modifier = Modifier.testTag("save_profile_button")
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.showProfileDialog = false },
                    modifier = Modifier.testTag("dismiss_profile_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
