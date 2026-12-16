package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.firebase.signOutUser
import com.example.data.model.UserProfile
import com.example.data.payment.GatewayConfigStatus
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.CombatCrimson
import com.example.ui.theme.ElevatedArmor
import com.example.ui.theme.EmeraldMuted
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCharcoal
import com.example.ui.theme.TacticalSilver
import com.example.ui.theme.VerifiedEmerald

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    currentUserId: String,
    userEmail: String?,
    isModerator: Boolean,
    isBootstrappedAdmin: Boolean,
    gatewayStatus: GatewayConfigStatus,
    isSubmitting: Boolean,
    onSaveScarfallProfile: (displayName: String, ign: String, sfUid: String, region: String) -> Unit,
    onOpenModeratorConsole: () -> Unit,
    onNotifyCopied: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var displayName by remember { mutableStateOf("") }
    var scarfallIgn by remember { mutableStateOf("") }
    var scarfallUid by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("India") }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(userProfile) {
        if (userProfile != null) {
            if (displayName.isBlank()) displayName = userProfile.displayName
            if (scarfallIgn.isBlank()) scarfallIgn = userProfile.scarfallIgn
            if (scarfallUid.isBlank()) scarfallUid = userProfile.scarfallUid
            region = userProfile.region
        }
    }

    val regions = listOf("India", "Asia", "Europe", "Global")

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
                        text = "OPERATOR HUD",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TacticalAmber
                    )
                    Text(
                        text = userEmail ?: "Authenticated Google Account",
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalSilver
                    )
                }
            }

            item {
                TacticalCard(accentTopBar = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AmberMuted),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Badge, contentDescription = null, tint = TacticalAmber)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = userProfile?.scarfallIgn?.ifBlank { userProfile.displayName } ?: "Operator",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = if (userProfile?.hasLinkedScarfallId == true) {
                                        "UID: ${userProfile.scarfallUid}"
                                    } else {
                                        "ScarFall ID Not Linked"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalSilver
                                )
                            }
                        }
                        if (userProfile?.hasLinkedScarfallId == true) {
                            StatusPill("LINKED", EmeraldMuted, VerifiedEmerald)
                        } else {
                            StatusPill("UNLINKED", AmberMuted, TacticalAmber)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OperatorMetricBox("MATCHES", "${userProfile?.matchesPlayed ?: 0L}", Modifier.weight(1f))
                        OperatorMetricBox("WINS", "${userProfile?.totalWins ?: 0L}", Modifier.weight(1f))
                        OperatorMetricBox("KILLS", "${userProfile?.totalKills ?: 0L}", Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ElevatedArmor)
                            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ACCOUNT UID (FOR MODERATOR ACCESS)", style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
                            Text(currentUserId, style = MaterialTheme.typography.labelMedium, color = TacticalAmber)
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(currentUserId))
                                onNotifyCopied("Account UID copied")
                            },
                            modifier = Modifier.testTag("copy_account_uid_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Account UID", tint = TacticalAmber)
                        }
                    }
                }
            }

            if (isModerator) {
                item {
                    TacticalCard(highlightBorder = VerifiedEmerald.copy(alpha = 0.55f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = VerifiedEmerald)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("MODERATOR SYNC CONSOLE", style = MaterialTheme.typography.titleSmall, color = VerifiedEmerald)
                            }
                            StatusPill(
                                text = if (isBootstrappedAdmin) "ADMIN" else "VERIFIED MOD",
                                containerColor = EmeraldMuted,
                                contentColor = VerifiedEmerald
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Scan ScarFall lobby screenshots, pull Bot Sync API telemetry, inspect sync logs, and manage moderators.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TacticalSilver
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onOpenModeratorConsole,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VerifiedEmerald,
                                contentColor = TacticalCharcoal
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_moderator_console_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Moderator Sync Console", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                TacticalCard {
                    Text(
                        text = "SCARFALL ID LINKING",
                        style = MaterialTheme.typography.titleMedium,
                        color = TacticalAmber
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Your ScarFall IGN & UID appear on room rosters and seasonal leaderboards.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalSilver
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(60); localError = null },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_display_name_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = scarfallIgn,
                        onValueChange = { scarfallIgn = it.take(24); localError = null },
                        label = { Text("ScarFall In-Game Name (IGN)") },
                        placeholder = { Text("e.g. ViperActual") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_scarfall_ign_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = scarfallUid,
                        onValueChange = { scarfallUid = it.take(24); localError = null },
                        label = { Text("ScarFall Player UID") },
                        placeholder = { Text("e.g. SF-8892014") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_scarfall_uid_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Server Region", style = MaterialTheme.typography.labelLarge, color = TacticalSilver)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        regions.forEach { reg ->
                            FilterChip(
                                selected = region == reg,
                                onClick = { region = reg },
                                label = { Text(reg) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberMuted,
                                    selectedLabelColor = TacticalAmber
                                )
                            )
                        }
                    }

                    if (localError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(localError!!, style = MaterialTheme.typography.bodySmall, color = CombatCrimson)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            val cleanIgn = scarfallIgn.trim()
                            val cleanUid = scarfallUid.trim()
                            when {
                                cleanIgn.length < 2 -> localError = "ScarFall IGN must be at least 2 characters."
                                cleanUid.length < 2 -> localError = "ScarFall Player UID must be at least 2 characters."
                                else -> onSaveScarfallProfile(
                                    displayName.ifBlank { "Operator" },
                                    cleanIgn,
                                    cleanUid,
                                    region
                                )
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
                            .testTag("save_scarfall_profile_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSubmitting) "Syncing..." else "Save & Sync ScarFall ID", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                TacticalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = TacticalAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("PAYMENT GATEWAY CONFIGURATION", style = MaterialTheme.typography.titleSmall, color = TacticalAmber)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Razorpay Key: ${gatewayStatus.razorpayKeyMasked}\nStripe Key: ${gatewayStatus.stripeKeyMasked}\nBackend: ${if (gatewayStatus.liveBackendConnected) "Connected" else "Sandbox Mode (Configure PAYMENT_BACKEND_URL in AI Studio Secrets)"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalSilver
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = { signOutUser(credentialManager, scope) },
                    border = BorderStroke(1.dp, CombatCrimson.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CombatCrimson)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out", color = CombatCrimson, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun OperatorMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ElevatedArmor)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = TacticalAmber, fontWeight = FontWeight.Bold)
    }
}
