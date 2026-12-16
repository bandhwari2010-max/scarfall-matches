package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.MatchFormat
import com.example.data.model.ParsedRoomTelemetry
import com.example.data.model.ParsedScoreRow
import com.example.data.model.RoomAccessCredentials
import com.example.data.model.SyncSource
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.sync.BotSyncConfigStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MatchFormatPill
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.components.TournamentStatusPill
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.CombatCrimson
import com.example.ui.theme.ElevatedArmor
import com.example.ui.theme.EmeraldMuted
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCharcoal
import com.example.ui.theme.TacticalSilver
import com.example.ui.theme.VerifiedEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomDetailScreen(
    tournamentState: UiState<Tournament?>,
    entriesState: UiState<List<TournamentEntry>>,
    roomCredentials: RoomAccessCredentials?,
    credentialsLoading: Boolean,
    userProfile: UserProfile?,
    currentUserId: String,
    isModerator: Boolean,
    isSubmitting: Boolean,
    isScanningOrSyncing: Boolean,
    parsedTelemetry: ParsedRoomTelemetry?,
    botConfigStatus: BotSyncConfigStatus,
    onBack: () -> Unit,
    onJoinRoom: (Tournament, List<String>) -> Unit,
    onRefreshCredentials: (String) -> Unit,
    onUpdateCredentials: (String, String, String) -> Unit,
    onUpdateStatus: (String, TournamentStatus) -> Unit,
    onRecordResult: (String, String, Long, Long, Long) -> Unit,
    onClaimPrize: (Tournament, TournamentEntry) -> Unit,
    onClaimRefund: (Tournament, TournamentEntry) -> Unit,
    onScanScreenshot: (Uri) -> Unit,
    onPullBotSync: (String) -> Unit,
    onParseManualJson: (String) -> Unit,
    onClearTelemetry: () -> Unit,
    onApplyLiveSync: (
        room: Tournament,
        roomCode: String?,
        roomPassword: String?,
        filledSlots: Long?,
        status: TournamentStatus?,
        scoreRows: List<ParsedScoreRow>,
        entries: List<TournamentEntry>,
        source: SyncSource,
        onDone: () -> Unit
    ) -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToWallet: () -> Unit,
    onOpenSpectatorPlaybook: () -> Unit,
    onNotifyCopied: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var showJoinDialog by remember { mutableStateOf(false) }
    var showEditCredsDialog by remember { mutableStateOf(false) }
    var showLiveSyncSheet by remember { mutableStateOf(false) }
    var scoringEntry by remember { mutableStateOf<TournamentEntry?>(null) }

    Scaffold(
        containerColor = TacticalCharcoal,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = (tournamentState as? UiState.Success)?.data?.title ?: "Custom Room",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("room_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GunmetalSurface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (tournamentState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(
                        color = TacticalAmber,
                        modifier = Modifier.padding(top = 48.dp)
                    )
                }
                is UiState.Error -> {
                    EmptyStatePanel(
                        icon = Icons.Filled.Lock,
                        title = "Unable to Load Room",
                        subtitle = tournamentState.message,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                is UiState.Success -> {
                    val room = tournamentState.data
                    if (room == null) {
                        EmptyStatePanel(
                            icon = Icons.Filled.Lock,
                            title = "Room Not Found",
                            subtitle = "This custom room may have been removed by its host.",
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        val isHost = room.hostUid == currentUserId
                        val canManageRoom = isHost || isModerator
                        val isJoined = room.participantUids.contains(currentUserId)
                        val entries = (entriesState as? UiState.Success)?.data.orEmpty()
                        val myEntry = entries.firstOrNull { it.userId == currentUserId }
                        val status = TournamentStatus.fromWire(room.status)
                        val format = MatchFormat.fromWire(room.format)

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                TacticalCard(accentTopBar = true) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TournamentStatusPill(status)
                                        MatchFormatPill(format)
                                        if (isModerator && !isHost) {
                                            StatusPill(
                                                text = "MOD ACCESS",
                                                containerColor = EmeraldMuted,
                                                contentColor = VerifiedEmerald
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = room.title,
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Text(
                                        text = "Hosted by ${room.hostIgn} • Map: ${room.mapName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TacticalSilver
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        TelemetryStatBox("ENTRY FEE", if (room.entryFee == 0L) "FREE" else "${room.entryFee} SC", Modifier.weight(1f))
                                        TelemetryStatBox("PRIZE POOL", "${room.prizePool} SC", Modifier.weight(1f))
                                        TelemetryStatBox("SLOTS", "${room.filledSlots}/${room.maxSlots}", Modifier.weight(1f))
                                    }
                                    if (room.rulesSummary.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "RULES",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TacticalAmber
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = room.rulesSummary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TacticalSilver
                                        )
                                    }
                                }
                            }

                            // Protected Room Access Vault
                            item {
                                RoomCredentialsVaultCard(
                                    hasAccess = canManageRoom || isJoined,
                                    canEdit = canManageRoom,
                                    credentials = roomCredentials,
                                    isLoading = credentialsLoading,
                                    onRefresh = { onRefreshCredentials(room.id) },
                                    onEdit = { showEditCredsDialog = true },
                                    onCopied = onNotifyCopied
                                )
                            }

                            // Primary Action Card (Join / Claim Prize / Claim Refund / Host & Mod Controls)
                            item {
                                RoomActionSection(
                                    room = room,
                                    status = status,
                                    isHost = isHost,
                                    isModerator = isModerator,
                                    canManageRoom = canManageRoom,
                                    isJoined = isJoined,
                                    myEntry = myEntry,
                                    userProfile = userProfile,
                                    isSubmitting = isSubmitting,
                                    onJoinClick = {
                                        if (userProfile?.hasLinkedScarfallId != true) {
                                            onNavigateToProfile()
                                        } else if (userProfile.coinBalance < room.entryFee) {
                                            onNavigateToWallet()
                                        } else {
                                            showJoinDialog = true
                                        }
                                    },
                                    onClaimPrize = {
                                        if (myEntry != null) onClaimPrize(room, myEntry)
                                    },
                                    onClaimRefund = {
                                        if (myEntry != null) onClaimRefund(room, myEntry)
                                    },
                                    onUpdateStatus = { nextStatus ->
                                        onUpdateStatus(room.id, nextStatus)
                                    },
                                    onOpenLiveSync = {
                                        onClearTelemetry()
                                        showLiveSyncSheet = true
                                    },
                                    onOpenSpectatorPlaybook = onOpenSpectatorPlaybook
                                )
                            }

                            // Registered Roster
                            item {
                                Text(
                                    text = "REGISTERED ROSTER (${entries.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TacticalAmber
                                )
                            }

                            if (entries.isEmpty()) {
                                item {
                                    EmptyStatePanel(
                                        icon = Icons.Filled.EmojiEvents,
                                        title = "Lobby Waiting for Players",
                                        subtitle = "No squads have locked in yet. Share or join to claim the first slot."
                                    )
                                }
                            } else {
                                items(entries, key = { it.userId }) { entry ->
                                    RosterEntryCard(
                                        entry = entry,
                                        canScore = canManageRoom,
                                        isSelf = entry.userId == currentUserId,
                                        onScoreClick = { scoringEntry = entry }
                                    )
                                }
                            }
                        }

                        if (showLiveSyncSheet) {
                            LiveRoomSyncSheet(
                                tournament = room,
                                currentCredentials = roomCredentials,
                                currentEntries = entries,
                                isModerator = isModerator,
                                isScanningOrSyncing = isScanningOrSyncing,
                                isSubmitting = isSubmitting,
                                parsedTelemetry = parsedTelemetry,
                                botConfigStatus = botConfigStatus,
                                onScanScreenshot = onScanScreenshot,
                                onPullBotSync = onPullBotSync,
                                onParseManualJson = onParseManualJson,
                                onApplySync = { code, pass, slots, nextStatus, scores, source ->
                                    onApplyLiveSync(
                                        room,
                                        code,
                                        pass,
                                        slots,
                                        nextStatus,
                                        scores,
                                        entries,
                                        source
                                    ) {
                                        showLiveSyncSheet = false
                                    }
                                },
                                onOpenSpectatorPlaybook = onOpenSpectatorPlaybook,
                                onDismiss = {
                                    showLiveSyncSheet = false
                                    onClearTelemetry()
                                }
                            )
                        }

                        if (showJoinDialog) {
                            JoinRoomDialog(
                                tournament = room,
                                format = format,
                                isSubmitting = isSubmitting,
                                onDismiss = { showJoinDialog = false },
                                onConfirm = { teammates ->
                                    showJoinDialog = false
                                    onJoinRoom(room, teammates)
                                }
                            )
                        }

                        if (showEditCredsDialog) {
                            EditCredentialsDialog(
                                initialCode = roomCredentials?.roomCode.orEmpty(),
                                initialPassword = roomCredentials?.roomPassword.orEmpty(),
                                onDismiss = { showEditCredsDialog = false },
                                onSave = { code, pass ->
                                    showEditCredsDialog = false
                                    onUpdateCredentials(room.id, code, pass)
                                }
                            )
                        }

                        if (scoringEntry != null) {
                            ScoreParticipantDialog(
                                entry = scoringEntry!!,
                                onDismiss = { scoringEntry = null },
                                onSave = { kills, placement, prize ->
                                    val targetUid = scoringEntry!!.userId
                                    scoringEntry = null
                                    onRecordResult(room.id, targetUid, kills, placement, prize)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ElevatedArmor)
            .padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
        Spacer(modifier = Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, color = TacticalAmber, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RoomCredentialsVaultCard(
    hasAccess: Boolean,
    canEdit: Boolean,
    credentials: RoomAccessCredentials?,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
    onCopied: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    TacticalCard(
        highlightBorder = if (hasAccess) VerifiedEmerald.copy(alpha = 0.55f) else ArmorBorder
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (hasAccess) Icons.Filled.Key else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = if (hasAccess) VerifiedEmerald else TacticalAmber
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasAccess) "ROOM CREDENTIALS UNLOCKED" else "PROTECTED ROOM VAULT",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (hasAccess) VerifiedEmerald else TacticalAmber
                )
            }
            if (canEdit) {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_credentials_button")) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit Credentials", tint = TacticalAmber)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!hasAccess) {
            Text(
                text = "Room ID & Password are encrypted to registered participants. Join this match to unlock drop credentials.",
                style = MaterialTheme.typography.bodySmall,
                color = TacticalSilver
            )
        } else if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = VerifiedEmerald, strokeWidth = 2.dp)
        } else if (credentials == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap Refresh to sync room drop credentials.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TacticalSilver
                )
                TextButton(onClick = onRefresh) {
                    Text("Refresh")
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CredentialCopyChip(
                    label = "ROOM ID",
                    value = credentials.roomCode,
                    modifier = Modifier.weight(1f),
                    onCopy = {
                        clipboard.setText(AnnotatedString(credentials.roomCode))
                        onCopied("Room ID copied to clipboard")
                    }
                )
                CredentialCopyChip(
                    label = "PASSWORD",
                    value = credentials.roomPassword,
                    modifier = Modifier.weight(1f),
                    onCopy = {
                        clipboard.setText(AnnotatedString(credentials.roomPassword))
                        onCopied("Room Password copied to clipboard")
                    }
                )
            }
        }
    }
}

@Composable
private fun CredentialCopyChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onCopy: () -> Unit
) {
    Surface(
        onClick = onCopy,
        color = ElevatedArmor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
                Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label", tint = VerifiedEmerald, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun RoomActionSection(
    room: Tournament,
    status: TournamentStatus,
    isHost: Boolean,
    isModerator: Boolean,
    canManageRoom: Boolean,
    isJoined: Boolean,
    myEntry: TournamentEntry?,
    userProfile: UserProfile?,
    isSubmitting: Boolean,
    onJoinClick: () -> Unit,
    onClaimPrize: () -> Unit,
    onClaimRefund: () -> Unit,
    onUpdateStatus: (TournamentStatus) -> Unit,
    onOpenLiveSync: () -> Unit,
    onOpenSpectatorPlaybook: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!isJoined && status == TournamentStatus.OPEN && room.filledSlots < room.maxSlots) {
            val needsLink = userProfile?.hasLinkedScarfallId != true
            val needsCoins = !needsLink && userProfile.coinBalance < room.entryFee
            Button(
                onClick = onJoinClick,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TacticalAmber,
                    contentColor = TacticalCharcoal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("join_room_button")
            ) {
                Text(
                    text = when {
                        needsLink -> "Link ScarFall ID to Join"
                        needsCoins -> "Insufficient Coins (${room.entryFee} SC) • Top Up"
                        room.entryFee == 0L -> "Join Free Custom Room"
                        else -> "Join Match • Pay ${room.entryFee} SC"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (myEntry != null && myEntry.prizeAwarded > 0L && !myEntry.prizeClaimed) {
            Button(
                onClick = onClaimPrize,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VerifiedEmerald,
                    contentColor = TacticalCharcoal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("claim_prize_button")
            ) {
                Icon(Icons.Filled.Verified, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Claim Prize (+${myEntry.prizeAwarded} SC)", fontWeight = FontWeight.Bold)
            }
        }

        if (myEntry != null && status == TournamentStatus.CANCELLED && room.entryFee > 0L && !myEntry.refundClaimed) {
            Button(
                onClick = onClaimRefund,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TacticalAmber,
                    contentColor = TacticalCharcoal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("claim_refund_button")
            ) {
                Text("Claim Cancellation Refund (+${room.entryFee} SC)", fontWeight = FontWeight.Bold)
            }
        }

        if (canManageRoom) {
            TacticalCard(highlightBorder = TacticalAmber.copy(alpha = 0.45f)) {
                Text(
                    text = if (isModerator && !isHost) "MODERATOR LIVE SYNC CONTROLS" else "HOST & LIVE SYNC CONTROLS",
                    style = MaterialTheme.typography.labelLarge,
                    color = TacticalAmber
                )
                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onOpenLiveSync,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TacticalAmber,
                        contentColor = TacticalCharcoal
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_live_sync_button")
                ) {
                    Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isModerator) "Scan Screenshot / Pull Bot Sync" else "Scan ScarFall Screenshot (OCR)",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenSpectatorPlaybook,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("room_spectator_playbook_button")
                ) {
                    Icon(Icons.Filled.MenuBook, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Spectator Bot Playbook & Checklist", color = TacticalAmber)
                }

                if (status != TournamentStatus.COMPLETED && status != TournamentStatus.CANCELLED) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (status == TournamentStatus.OPEN) {
                            Button(
                                onClick = { onUpdateStatus(TournamentStatus.LIVE) },
                                enabled = !isSubmitting,
                                modifier = Modifier.weight(1f).testTag("host_go_live_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Go Live")
                            }
                        }
                        Button(
                            onClick = { onUpdateStatus(TournamentStatus.COMPLETED) },
                            enabled = !isSubmitting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VerifiedEmerald,
                                contentColor = TacticalCharcoal
                            ),
                            modifier = Modifier.weight(1f).testTag("host_complete_button")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Finish")
                        }
                        OutlinedButton(
                            onClick = { onUpdateStatus(TournamentStatus.CANCELLED) },
                            enabled = !isSubmitting,
                            border = BorderStroke(1.dp, CombatCrimson.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f).testTag("host_cancel_button")
                        ) {
                            Text("Cancel", color = CombatCrimson)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RosterEntryCard(
    entry: TournamentEntry,
    canScore: Boolean,
    isSelf: Boolean,
    onScoreClick: () -> Unit
) {
    TacticalCard(
        highlightBorder = if (isSelf) TacticalAmber.copy(alpha = 0.6f) else ArmorBorder
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (entry.placement > 0L) {
                        Surface(color = AmberMuted, shape = RoundedCornerShape(4.dp)) {
                            Text(
                                text = "#${entry.placement}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = entry.scarfallIgn,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "UID: ${entry.scarfallUid}" + if (entry.teammates.isNotEmpty()) " • Squad: ${entry.teammates.joinToString(", ")}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = TacticalSilver
                )
                if (entry.kills > 0L || entry.prizeAwarded > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${entry.kills} Kills • Awarded ${entry.prizeAwarded} SC" + if (entry.prizeClaimed) " (Claimed)" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.prizeAwarded > 0L) VerifiedEmerald else TacticalSilver
                    )
                }
            }
            if (canScore) {
                OutlinedButton(
                    onClick = onScoreClick,
                    modifier = Modifier.testTag("score_entry_${entry.userId}")
                ) {
                    Text("Score")
                }
            }
        }
    }
}

@Composable
private fun JoinRoomDialog(
    tournament: Tournament,
    format: MatchFormat,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    var mate1 by remember { mutableStateOf("") }
    var mate2 by remember { mutableStateOf("") }
    var mate3 by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GunmetalSurface,
        title = { Text("Confirm Slot • ${format.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (tournament.entryFee == 0L) {
                        "Free custom lobby. Confirm your roster to unlock Room ID & Password."
                    } else {
                        "${tournament.entryFee} SC will be moved from your Vault to Match Escrow."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TacticalSilver
                )
                if (format == MatchFormat.DUO || format == MatchFormat.SQUAD) {
                    OutlinedTextField(
                        value = mate1,
                        onValueChange = { mate1 = it.take(24) },
                        label = { Text("Teammate 1 IGN (Optional)") },
                        singleLine = true
                    )
                }
                if (format == MatchFormat.SQUAD) {
                    OutlinedTextField(
                        value = mate2,
                        onValueChange = { mate2 = it.take(24) },
                        label = { Text("Teammate 2 IGN (Optional)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mate3,
                        onValueChange = { mate3 = it.take(24) },
                        label = { Text("Teammate 3 IGN (Optional)") },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(listOf(mate1, mate2, mate3)) },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("confirm_join_dialog_button")
            ) {
                Text("Confirm & Join")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun EditCredentialsDialog(
    initialCode: String,
    initialPassword: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var code by remember { mutableStateOf(initialCode) }
    var pass by remember { mutableStateOf(initialPassword) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GunmetalSurface,
        title = { Text("Update Room Credentials") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(32) },
                    label = { Text("Room ID") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it.take(32) },
                    label = { Text("Room Password") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(code, pass) },
                enabled = code.isNotBlank() && pass.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ScoreParticipantDialog(
    entry: TournamentEntry,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Long) -> Unit
) {
    var killsText by remember { mutableStateOf(entry.kills.toString()) }
    var placementText by remember { mutableStateOf(entry.placement.toString()) }
    var prizeText by remember { mutableStateOf(entry.prizeAwarded.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GunmetalSurface,
        title = { Text("Score: ${entry.scarfallIgn}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = placementText,
                    onValueChange = { placementText = it.filter(Char::isDigit) },
                    label = { Text("Placement (#1 = Winner)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = killsText,
                    onValueChange = { killsText = it.filter(Char::isDigit) },
                    label = { Text("Eliminations (Kills)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = prizeText,
                    onValueChange = { prizeText = it.filter(Char::isDigit) },
                    label = { Text("Prize Awarded (SC)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val kills = (killsText.toLongOrNull() ?: 0L).coerceIn(0L, 99L)
                    val place = (placementText.toLongOrNull() ?: 0L).coerceIn(0L, 100L)
                    val prize = (prizeText.toLongOrNull() ?: 0L).coerceIn(0L, 500_000L)
                    onSave(kills, place, prize)
                }
            ) {
                Text("Save Score")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
