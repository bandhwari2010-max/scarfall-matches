package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PaymentGateway
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.payment.GatewayConfigStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.CombatCrimson
import com.example.ui.theme.CrimsonMuted
import com.example.ui.theme.ElevatedArmor
import com.example.ui.theme.EmeraldMuted
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCharcoal
import com.example.ui.theme.TacticalSilver
import com.example.ui.theme.VerifiedEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WalletScreen(
    userProfile: UserProfile?,
    transactionsState: UiState<List<WalletTransaction>>,
    gatewayStatus: GatewayConfigStatus,
    isSubmitting: Boolean,
    onTopUp: (Long, PaymentGateway, String) -> Unit,
    onWithdraw: (Long, String, PaymentGateway) -> Unit
) {
    var showDepositSheet by remember { mutableStateOf(false) }
    var showWithdrawSheet by remember { mutableStateOf(false) }

    val availableBalance = userProfile?.coinBalance ?: 0L
    val lockedBalance = userProfile?.lockedCoins ?: 0L
    val lifetimeWinnings = userProfile?.totalWinnings ?: 0L

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "SCARCOIN VAULT",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TacticalAmber
                    )
                    Text(
                        text = "Encrypted wallet balance, gateway top-ups, and immutable ledger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalSilver
                    )
                }
            }

            item {
                VaultBalanceHeroCard(
                    availableCoins = availableBalance,
                    lockedCoins = lockedBalance,
                    totalWinnings = lifetimeWinnings,
                    gatewayStatus = gatewayStatus,
                    onDepositClick = { showDepositSheet = true },
                    onWithdrawClick = { showWithdrawSheet = true }
                )
            }

            item {
                GatewaySecurityBanner(gatewayStatus)
            }

            item {
                Text(
                    text = "TRANSACTION LEDGER",
                    style = MaterialTheme.typography.titleMedium,
                    color = TacticalAmber
                )
            }

            when (transactionsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = TacticalAmber)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        EmptyStatePanel(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = "Ledger Unavailable",
                            subtitle = transactionsState.message
                        )
                    }
                }
                is UiState.Success -> {
                    if (transactionsState.data.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Filled.AccountBalanceWallet,
                                title = "No Ledger Entries Yet",
                                subtitle = "Top up ScarCoins via Razorpay (UPI/Cards/NetBanking) or Stripe, or join a free custom room.",
                                actionLabel = "Add ScarCoins",
                                onAction = { showDepositSheet = true }
                            )
                        }
                    } else {
                        items(transactionsState.data, key = { it.id }) { tx ->
                            TransactionLedgerCard(tx)
                        }
                    }
                }
            }
        }
    }

    if (showDepositSheet) {
        GatewayDepositSheet(
            gatewayStatus = gatewayStatus,
            isSubmitting = isSubmitting,
            onDismiss = { showDepositSheet = false },
            onConfirmTopUp = { amount, gateway, methodLabel ->
                showDepositSheet = false
                onTopUp(amount, gateway, methodLabel)
            }
        )
    }

    if (showWithdrawSheet) {
        WithdrawCoinsSheet(
            availableBalance = availableBalance,
            isSubmitting = isSubmitting,
            onDismiss = { showWithdrawSheet = false },
            onConfirmWithdraw = { amount, dest, gateway ->
                showWithdrawSheet = false
                onWithdraw(amount, dest, gateway)
            }
        )
    }
}

@Composable
private fun VaultBalanceHeroCard(
    availableCoins: Long,
    lockedCoins: Long,
    totalWinnings: Long,
    gatewayStatus: GatewayConfigStatus,
    onDepositClick: () -> Unit,
    onWithdrawClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(GunmetalSurface)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_vault_shield),
            contentDescription = "ScarCoin Vault Shield",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            TacticalCharcoal.copy(alpha = 0.78f),
                            TacticalCharcoal.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AVAILABLE BALANCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalSilver
                )
                StatusPill(
                    text = if (gatewayStatus.liveBackendConnected) "LIVE GATEWAY" else "SANDBOX MODE",
                    containerColor = if (gatewayStatus.liveBackendConnected) EmeraldMuted else AmberMuted,
                    contentColor = if (gatewayStatus.liveBackendConnected) VerifiedEmerald else TacticalAmber
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "$availableCoins SC",
                style = MaterialTheme.typography.displaySmall,
                color = TacticalAmber
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ElevatedArmor.copy(alpha = 0.85f))
                        .padding(10.dp)
                ) {
                    Text("IN ESCROW", style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
                    Text("$lockedCoins SC", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ElevatedArmor.copy(alpha = 0.85f))
                        .padding(10.dp)
                ) {
                    Text("TOTAL WON", style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
                    Text("$totalWinnings SC", style = MaterialTheme.typography.labelMedium, color = VerifiedEmerald)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onDepositClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TacticalAmber,
                        contentColor = TacticalCharcoal
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("wallet_add_coins_button")
                ) {
                    Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Coins", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onWithdrawClick,
                    border = BorderStroke(1.dp, ArmorBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("wallet_withdraw_button")
                ) {
                    Text("Withdraw", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun GatewaySecurityBanner(gatewayStatus: GatewayConfigStatus) {
    TacticalCard(
        highlightBorder = VerifiedEmerald.copy(alpha = 0.35f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Filled.Security, contentDescription = null, tint = VerifiedEmerald)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RAZORPAY & STRIPE GATEWAY READY",
                    style = MaterialTheme.typography.labelLarge,
                    color = VerifiedEmerald
                )
                val info = if (gatewayStatus.liveBackendConnected) {
                    "Connected to verified HTTPS payment backend."
                } else {
                    "Supports UPI, Cards, NetBanking & Stripe in Sandbox Mode. Set PAYMENT_BACKEND_URL, RAZORPAY_KEY_ID, and STRIPE_PUBLISHABLE_KEY in AI Studio Secrets for live charges."
                }
                Text(
                    text = info,
                    style = MaterialTheme.typography.bodySmall,
                    color = TacticalSilver
                )
            }
        }
    }
}

@Composable
private fun TransactionLedgerCard(tx: WalletTransaction) {
    val txType = TransactionType.fromWire(tx.type)
    val gateway = PaymentGateway.fromWire(tx.gateway)
    val dateLabel = remember(tx.createdAt) {
        val dt = tx.createdAt?.toDate() ?: Date()
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(dt)
    }
    val amountColor = if (txType.isCredit) VerifiedEmerald else CombatCrimson
    val amountPrefix = if (txType.isCredit) "+" else "-"

    TacticalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (txType.isCredit) EmeraldMuted else CrimsonMuted),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (txType.isCredit) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                        contentDescription = null,
                        tint = amountColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${gateway.displayName} • ${tx.referenceId} • $dateLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalSilver
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$amountPrefix${tx.amount} SC",
                    style = MaterialTheme.typography.labelMedium,
                    color = amountColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = tx.status.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalSilver
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GatewayDepositSheet(
    gatewayStatus: GatewayConfigStatus,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmTopUp: (Long, PaymentGateway, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedGateway by remember { mutableStateOf(PaymentGateway.RAZORPAY) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.RAZORPAY_UPI) }
    var amountText by remember { mutableStateOf("250") }
    var localError by remember { mutableStateOf<String?>(null) }
    val presets = listOf(100L, 250L, 500L, 1000L, 2500L)
    val availableMethods = remember(selectedGateway) { PaymentMethod.forGateway(selectedGateway) }
    val parsedAmount = amountText.toLongOrNull() ?: 0L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GunmetalSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = TacticalAmber)
                Spacer(modifier = Modifier.width(8.dp))
                Text("SECURE CHECKOUT", style = MaterialTheme.typography.headlineSmall, color = TacticalAmber)
            }

            Text("1. Payment Gateway", style = MaterialTheme.typography.labelLarge, color = TacticalSilver)

            listOf(PaymentGateway.RAZORPAY, PaymentGateway.STRIPE).forEach { gw ->
                val isSelected = selectedGateway == gw
                Surface(
                    color = if (isSelected) AmberMuted.copy(alpha = 0.45f) else ElevatedArmor,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isSelected) TacticalAmber else ArmorBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedGateway = gw
                            selectedMethod = PaymentMethod.forGateway(gw).first()
                        }
                        .testTag("gateway_option_${gw.wireValue}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(gw.displayName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(gw.subtitle, style = MaterialTheme.typography.bodySmall, color = TacticalSilver)
                            val keyMasked = if (gw == PaymentGateway.RAZORPAY) gatewayStatus.razorpayKeyMasked else gatewayStatus.stripeKeyMasked
                            Text("Key: $keyMasked", style = MaterialTheme.typography.labelSmall, color = TacticalAmber)
                        }
                        if (isSelected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = TacticalAmber)
                        }
                    }
                }
            }

            Text("2. Payment Method", style = MaterialTheme.typography.labelLarge, color = TacticalSilver)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableMethods.forEach { method ->
                    FilterChip(
                        selected = selectedMethod == method,
                        onClick = { selectedMethod = method },
                        label = { Text(method.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberMuted,
                            selectedLabelColor = TacticalAmber
                        ),
                        modifier = Modifier.testTag("payment_method_${method.name.lowercase()}")
                    )
                }
            }

            Text("3. Select Coin Pack (1 SC = ₹1)", style = MaterialTheme.typography.labelLarge, color = TacticalSilver)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { amt ->
                    FilterChip(
                        selected = amountText == amt.toString(),
                        onClick = { amountText = amt.toString(); localError = null },
                        label = { Text("$amt SC") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberMuted,
                            selectedLabelColor = TacticalAmber
                        ),
                        modifier = Modifier.testTag("deposit_preset_$amt")
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(5); localError = null },
                label = { Text("Custom ScarCoins Amount (10 - 50,000)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("deposit_amount_input")
            )

            if (parsedAmount >= 10L) {
                Text(
                    text = "Payable: ₹$parsedAmount INR via ${selectedMethod.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VerifiedEmerald
                )
            }

            if (localError != null) {
                Text(localError!!, style = MaterialTheme.typography.bodySmall, color = CombatCrimson)
            }

            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    if (amount !in 10L..50_000L) {
                        localError = "Enter an amount between 10 and 50,000 SC."
                    } else {
                        onConfirmTopUp(amount, selectedGateway, selectedMethod.label)
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TacticalAmber,
                    contentColor = TacticalCharcoal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_deposit_button")
            ) {
                Text(
                    text = if (isSubmitting) "Verifying..." else "Pay ₹$parsedAmount & Credit $parsedAmount SC",
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WithdrawCoinsSheet(
    availableBalance: Long,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmWithdraw: (Long, String, PaymentGateway) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val payoutMethods = listOf(
        "UPI Instant (GPay/PhonePe)" to PaymentGateway.RAZORPAY,
        "Bank IMPS / NEFT" to PaymentGateway.RAZORPAY,
        "Stripe Payout" to PaymentGateway.STRIPE
    )
    var selectedOptionIndex by remember { mutableStateOf(0) }
    var amountText by remember { mutableStateOf("100") }
    var destinationText by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val selectedGateway = payoutMethods[selectedOptionIndex].second

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GunmetalSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("WITHDRAW WINNINGS", style = MaterialTheme.typography.headlineSmall, color = TacticalAmber)
            Text(
                text = "Available: $availableBalance SC • Min withdrawal: 100 SC • 0% Arena Fee",
                style = MaterialTheme.typography.bodySmall,
                color = TacticalSilver
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                payoutMethods.forEachIndexed { idx, (label, _) ->
                    FilterChip(
                        selected = selectedOptionIndex == idx,
                        onClick = { selectedOptionIndex = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberMuted,
                            selectedLabelColor = TacticalAmber
                        )
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(5); localError = null },
                label = { Text("Amount (SC)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("withdraw_amount_input")
            )

            OutlinedTextField(
                value = destinationText,
                onValueChange = { destinationText = it.take(40); localError = null },
                label = {
                    Text(
                        when (selectedOptionIndex) {
                            0 -> "UPI ID (e.g. player@okaxis)"
                            1 -> "Account / IFSC Reference"
                            else -> "Stripe Payout Email"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("withdraw_destination_input")
            )

            if (localError != null) {
                Text(localError!!, style = MaterialTheme.typography.bodySmall, color = CombatCrimson)
            }

            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    when {
                        amount < 100L -> localError = "Minimum withdrawal is 100 SC."
                        amount > availableBalance -> localError = "Insufficient ScarCoins."
                        destinationText.trim().length < 4 -> localError = "Enter a valid payout handle."
                        else -> onConfirmWithdraw(amount, destinationText.trim(), selectedGateway)
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TacticalAmber,
                    contentColor = TacticalCharcoal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_withdraw_button")
            ) {
                Text(if (isSubmitting) "Submitting..." else "Submit Payout Request", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
