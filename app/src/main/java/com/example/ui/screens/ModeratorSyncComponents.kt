package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BotSyncLog
import com.example.data.model.ModeratorRecord
import com.example.data.model.ParsedRoomTelemetry
import com.example.data.model.ParsedScoreRow
import com.example.data.model.RoomAccessCredentials
import com.example.data.model.SyncSource
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentStatus
import com.example.data.sync.BotSyncClient
import com.example.data.sync.BotSyncConfigStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.components.TournamentStatusPill
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.CombatCrimson
import com.example.ui.theme.CyanMuted
import com.example.ui.theme.ElevatedArmor
import com.example.ui.theme.EmeraldMuted
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.SteelCyan
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCharcoal
import com.example.ui.theme.TacticalSilver
import com.example.ui.theme.VerifiedEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveRoomSyncSheet(
    tournament: Tournament,
    currentCredentials: RoomAccessCredentials?,
    currentEntries: List<TournamentEntry>,
    isModerator: Boolean,
    isScanningOrSyncing: Boolean,
    isSubmitting: Boolean,
    parsedTelemetry: ParsedRoomTelemetry?,
    botConfigStatus: BotSyncConfigStatus,
    onScanScreenshot: (Uri) -> Unit,
    onPullBotSync: (String) -> Unit,
    onParseManualJson: (String) -> Unit,
    onApplySync: (
        roomCode: String?,
        roomPassword: String?,
        filledSlots: Long?,
        status: TournamentStatus?,
        scoreRows: List<ParsedScoreRow>,
        source: SyncSource
    ) -> Unit,
    onOpenSpectatorPlaybook: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onScanScreenshot(uri)
        }
    }

    var roomCode by remember(tournament.id) { mutableStateOf(currentCredentials?.roomCode.orEmpty()) }
    var roomPassword by remember(tournament.id) { mutableStateOf(currentCredentials?.roomPassword.orEmpty()) }
    var filledSlotsText by remember(tournament.id) { mutableStateOf(tournament.filledSlots.toString()) }
    var selectedStatus by remember(tournament.id) { mutableStateOf(TournamentStatus.fromWire(tournament.status)) }
    var activeSource by remember { mutableStateOf(SyncSource.OCR_SCREENSHOT) }
    var showJsonInput by remember { mutableStateOf(false) }
    var manualJsonText by remember { mutableStateOf("") }

    LaunchedEffect(parsedTelemetry) {
        val telemetry = parsedTelemetry ?: return@LaunchedEffect
        activeSource = telemetry.source
        if (!telemetry.roomCode.isNullOrBlank()) {
            roomCode = telemetry.roomCode
        }
        if (!telemetry.roomPassword.isNullOrBlank()) {
            roomPassword = telemetry.roomPassword
        }
        if (telemetry.filledSlots != null) {
            filledSlotsText = telemetry.filledSlots.toString()
        }
        if (telemetry.status != null) {
            selectedStatus = telemetry.status
        }
    }

    val isTerminal = tournament.status == TournamentStatus.COMPLETED.wireValue ||
        tournament.status == TournamentStatus.CANCELLED.wireValue
    val parsedScores = parsedTelemetry?.scoreRows.orEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GunmetalSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LIVE ROOM SYNC",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TacticalAmber
                    )
                    Text(
                        text = tournament.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalSilver
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenSpectatorPlaybook()
                        },
                        modifier = Modifier.testTag("sync_sheet_spectator_guide_button")
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Guide")
                    }
                    StatusPill(
                        text = if (isModerator) "MOD SYNC" else "HOST OCR",
                        containerColor = if (isModerator) EmeraldMuted else AmberMuted,
                        contentColor = if (isModerator) VerifiedEmerald else TacticalAmber
                    )
                }
            }

            // Capture Sources
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isScanningOrSyncing && !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TacticalAmber,
                        contentColor = TacticalCharcoal
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_screenshot_ocr_button")
                ) {
                    Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Screenshot", fontWeight = FontWeight.Bold)
                }

                if (isModerator) {
                    OutlinedButton(
                        onClick = { onPullBotSync(tournament.id) },
                        enabled = !isScanningOrSyncing && !isSubmitting,
                        border = BorderStroke(1.dp, SteelCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pull_bot_api_button")
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = SteelCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pull Bot API", color = SteelCyan)
                    }
                }
            }

            if (isModerator) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (botConfigStatus.liveBotConnected) {
                            "Webhook: ${botConfigStatus.apiUrlDisplay}"
                        } else {
                            "Webhook API in Standby (AI Studio Secrets)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalSilver,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showJsonInput = !showJsonInput },
                        modifier = Modifier.testTag("toggle_manual_json_button")
                    ) {
                        Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (showJsonInput) "Hide JSON" else "Paste Bot JSON")
                    }
                }

                if (showJsonInput) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ElevatedArmor)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualJsonText,
                            onValueChange = { manualJsonText = it },
                            label = { Text("Bot Telemetry JSON") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_bot_json_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { manualJsonText = BotSyncClient.SAMPLE_BOT_PAYLOAD_JSON },
                                modifier = Modifier.weight(1f).testTag("load_sample_bot_json_button")
                            ) {
                                Text("Sample JSON")
                            }
                            Button(
                                onClick = { onParseManualJson(manualJsonText) },
                                modifier = Modifier.weight(1f).testTag("parse_bot_json_button")
                            ) {
                                Text("Parse Payload")
                            }
                        }
                    }
                }
            }

            if (isScanningOrSyncing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmberMuted.copy(alpha = 0.45f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = TacticalAmber, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Extracting room telemetry...", style = MaterialTheme.typography.bodySmall, color = TacticalAmber)
                }
            }

            Text(
                text = "REVIEW & APPLY TELEMETRY",
                style = MaterialTheme.typography.labelLarge,
                color = TacticalAmber
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = roomCode,
                    onValueChange = { roomCode = it.take(32) },
                    label = { Text("Room ID") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("sync_room_code_input")
                )
                OutlinedTextField(
                    value = roomPassword,
                    onValueChange = { roomPassword = it.take(32) },
                    label = { Text("Password") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("sync_room_password_input")
                )
            }

            if (!isTerminal) {
                if (isModerator) {
                    OutlinedTextField(
                        value = filledSlotsText,
                        onValueChange = { filledSlotsText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Live Joined Slots (0..${tournament.maxSlots})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sync_filled_slots_input")
                    )
                }

                Text("Match Status", style = MaterialTheme.typography.labelLarge, color = TacticalSilver)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TournamentStatus.OPEN, TournamentStatus.LIVE, TournamentStatus.COMPLETED).forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberMuted,
                                selectedLabelColor = TacticalAmber
                            )
                        )
                    }
                }
            }

            if (parsedScores.isNotEmpty()) {
                Text(
                    text = "DETECTED SCOREBOARD (${parsedScores.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = VerifiedEmerald
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    parsedScores.forEach { row ->
                        val isMatched = currentEntries.any {
                            it.scarfallIgn.equals(row.ign, ignoreCase = true) ||
                                it.scarfallUid.equals(row.ign, ignoreCase = true)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(ElevatedArmor)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${row.placement} ${row.ign} • ${row.kills} Kills" +
                                    (row.prizeAwarded?.let { " • $it SC" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                text = if (isMatched) "MATCHED" else "NO ENTRY",
                                containerColor = if (isMatched) EmeraldMuted else ElevatedArmor,
                                contentColor = if (isMatched) VerifiedEmerald else TacticalSilver
                            )
                        }
                    }
                }
            }

            if (parsedTelemetry?.rawText?.isNotBlank() == true) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ElevatedArmor)
                        .padding(10.dp)
                ) {
                    Text("RAW OCR PREVIEW", style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = parsedTelemetry.rawText.take(260),
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalSilver
                    )
                }
            }

            Button(
                onClick = {
                    val parsedSlots = filledSlotsText.toLongOrNull()?.coerceIn(0L, tournament.maxSlots)
                    onApplySync(
                        roomCode.trim().takeIf { it.isNotEmpty() },
                        roomPassword.trim().takeIf { it.isNotEmpty() },
                        if (isModerator) parsedSlots else null,
                        if (!isTerminal) selectedStatus else null,
                        parsedScores,
                        activeSource
                    )
                },
                enabled = !isSubmitting && !isScanningOrSyncing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VerifiedEmerald,
                    contentColor = TacticalCharcoal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("apply_live_sync_button")
            ) {
                Icon(Icons.Filled.Sync, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isSubmitting) "Syncing Room..." else "Apply Live Sync to Room", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeratorSyncConsoleScreen(
    isBootstrappedAdmin: Boolean,
    tournaments: List<Tournament>,
    moderators: List<ModeratorRecord>,
    botSyncLogs: List<BotSyncLog>,
    botConfigStatus: BotSyncConfigStatus,
    spectatorCompletedCount: Int,
    spectatorTotalCount: Int,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSelectRoomForSync: (String) -> Unit,
    onOpenSpectatorPlaybook: () -> Unit,
    onAddModerator: (targetUid: String, label: String) -> Unit,
    onRemoveModerator: (targetUid: String) -> Unit,
    onNotifyCopied: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val clipboard = LocalClipboardManager.current

    var modUidInput by remember { mutableStateOf("") }
    var modLabelInput by remember { mutableStateOf("Lobby Bot Operator") }
    var localError by remember { mutableStateOf<String?>(null) }

    val activeRooms = remember(tournaments) {
        tournaments.filter {
            it.status == TournamentStatus.OPEN.wireValue || it.status == TournamentStatus.LIVE.wireValue
        }
    }

    Scaffold(
        containerColor = TacticalCharcoal,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Moderator Sync Console",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("mod_console_back_button")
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    TacticalCard(accentTopBar = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = TacticalAmber)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("BOT WEBHOOK & OCR BRIDGE", style = MaterialTheme.typography.titleMedium, color = TacticalAmber)
                            }
                            StatusPill(
                                text = if (botConfigStatus.liveBotConnected) "CONNECTED" else "STANDBY",
                                containerColor = if (botConfigStatus.liveBotConnected) EmeraldMuted else AmberMuted,
                                contentColor = if (botConfigStatus.liveBotConnected) VerifiedEmerald else TacticalAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Endpoint: ${botConfigStatus.apiUrlDisplay}\nX-Bot-Secret: ${if (botConfigStatus.secretConfigured) "Configured via AI Studio Secrets" else "Set BOT_SYNC_API_URL & BOT_SYNC_SECRET in AI Studio Secrets"}\nOn-device Screenshot OCR works offline with zero storage permissions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TacticalSilver
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(BotSyncClient.SAMPLE_BOT_PAYLOAD_JSON))
                                onNotifyCopied("Webhook JSON schema copied")
                            },
                            modifier = Modifier.testTag("copy_webhook_schema_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Webhook JSON Schema")
                        }
                    }
                }

                item {
                    val allReady = spectatorTotalCount > 0 && spectatorCompletedCount == spectatorTotalCount
                    TacticalCard(highlightBorder = TacticalAmber.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.MenuBook, contentDescription = null, tint = TacticalAmber)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("SPARE-DEVICE SPECTATOR PLAYBOOK", style = MaterialTheme.typography.titleSmall, color = TacticalAmber)
                            }
                            StatusPill(
                                text = "$spectatorCompletedCount/$spectatorTotalCount READY",
                                containerColor = if (allReady) EmeraldMuted else AmberMuted,
                                contentColor = if (allReady) VerifiedEmerald else TacticalAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Step-by-step guide and persistent readiness checklist for operating your ScarFall observer account on a spare phone or tablet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TacticalSilver
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onOpenSpectatorPlaybook,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TacticalAmber,
                                contentColor = TacticalCharcoal
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_spectator_playbook_button")
                        ) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Spectator Playbook & Checklist", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    Text(
                        text = "ACTIVE ROOMS TO SYNC (${activeRooms.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TacticalAmber
                    )
                }

                if (activeRooms.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.Sync,
                            title = "No Active Custom Rooms",
                            subtitle = "Host or wait for an open/live ScarFall match to push OCR or bot telemetry."
                        )
                    }
                } else {
                    items(activeRooms, key = { it.id }) { room ->
                        TacticalCard(onClick = { onSelectRoomForSync(room.id) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        TournamentStatusPill(TournamentStatus.fromWire(room.status))
                                        Text("${room.filledSlots}/${room.maxSlots} Slots", style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(room.title, style = MaterialTheme.typography.titleSmall)
                                    Text("Map: ${room.mapName} • Host: ${room.hostIgn}", style = MaterialTheme.typography.bodySmall, color = TacticalSilver)
                                }
                                Button(
                                    onClick = { onSelectRoomForSync(room.id) },
                                    modifier = Modifier.testTag("console_open_room_${room.id}")
                                ) {
                                    Text("Sync")
                                }
                            }
                        }
                    }
                }

                if (isBootstrappedAdmin) {
                    item {
                        TacticalCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = TacticalAmber)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("VERIFIED MODERATOR ROSTER", style = MaterialTheme.typography.titleMedium, color = TacticalAmber)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Grant verified Moderator UIDs permission to scan screenshots & pull bot telemetry across rooms.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TacticalSilver
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = modUidInput,
                                onValueChange = { modUidInput = it.take(128); localError = null },
                                label = { Text("Moderator Firebase UID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("add_moderator_uid_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = modLabelInput,
                                onValueChange = { modLabelInput = it.take(60) },
                                label = { Text("Role Label") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("add_moderator_label_input")
                            )
                            if (localError != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(localError!!, style = MaterialTheme.typography.bodySmall, color = CombatCrimson)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val clean = modUidInput.trim()
                                    if (clean.isEmpty()) {
                                        localError = "Enter the moderator's Firebase User UID."
                                    } else {
                                        onAddModerator(clean, modLabelInput)
                                        modUidInput = ""
                                    }
                                },
                                enabled = !isSubmitting,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_moderator_submit_button")
                            ) {
                                Text("Grant Moderator Access", fontWeight = FontWeight.Bold)
                            }

                            if (moderators.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                moderators.forEach { mod ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ElevatedArmor)
                                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(mod.label, style = MaterialTheme.typography.titleSmall)
                                            Text(mod.userId, style = MaterialTheme.typography.labelSmall, color = TacticalSilver)
                                        }
                                        IconButton(
                                            onClick = { onRemoveModerator(mod.userId) },
                                            modifier = Modifier.testTag("remove_moderator_${mod.userId}")
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Remove Moderator", tint = CombatCrimson)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "RECENT SYNC AUDIT LOGS (${botSyncLogs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TacticalAmber
                    )
                }

                if (botSyncLogs.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.DocumentScanner,
                            title = "No Sync Events Yet",
                            subtitle = "Every OCR or Bot Webhook push records an immutable audit trail here."
                        )
                    }
                } else {
                    items(botSyncLogs, key = { it.id }) { log ->
                        val source = SyncSource.fromWire(log.source)
                        TacticalCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = source.label,
                                    containerColor = CyanMuted,
                                    contentColor = SteelCyan
                                )
                                Text(
                                    text = "Room ${log.tournamentId.take(8)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalSilver
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "By Mod: ${log.moderatorUid.take(12)}...",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalSilver
                            )
                        }
                    }
                }
            }
        }
    }
}
