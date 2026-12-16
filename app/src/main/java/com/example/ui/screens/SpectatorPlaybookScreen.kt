package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PhonelinkSetup
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RoomAccessCredentials
import com.example.data.sync.BotSyncClient
import com.example.data.sync.BotSyncConfigStatus
import com.example.data.sync.SpectatorChecklistStep
import com.example.data.sync.SpectatorPlaybookCatalog
import com.example.data.sync.SpectatorPlaybookPhase
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.ArmorBorder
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
fun SpectatorPlaybookScreen(
    completedStepIds: Set<String>,
    botConfigStatus: BotSyncConfigStatus,
    activeRoomTitle: String? = null,
    activeRoomCredentials: RoomAccessCredentials? = null,
    onToggleStep: (String) -> Unit,
    onResetChecklist: () -> Unit,
    onNotifyCopied: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val clipboard = LocalClipboardManager.current
    val checklist = SpectatorPlaybookCatalog.checklistSteps
    val phases = SpectatorPlaybookCatalog.phases

    val completedCount = checklist.count { it.id in completedStepIds }
    val totalCount = checklist.size
    val progressTarget = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
    val animatedProgress by animateFloatAsState(targetValue = progressTarget, label = "checklist_progress")
    val allReady = completedCount == totalCount && totalCount > 0

    val expandedPhases = remember {
        mutableStateMapOf(1 to true, 2 to true, 3 to true, 4 to true)
    }

    Scaffold(
        containerColor = TacticalCharcoal,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Spectator Bot Playbook",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("spectator_playbook_back_button")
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
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.PhonelinkSetup, contentDescription = null, tint = TacticalAmber)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "SPARE DEVICE SPECTATOR OPS",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TacticalAmber
                                )
                            }
                            StatusPill(
                                text = if (allReady) "$completedCount/$totalCount READY" else "$completedCount/$totalCount DONE",
                                containerColor = if (allReady) EmeraldMuted else AmberMuted,
                                contentColor = if (allReady) VerifiedEmerald else TacticalAmber
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Run a dedicated ScarFall observer account on a spare Android phone or tablet in the Spectator seat, then sync telemetry via Screenshot OCR or Webhook JSON.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TacticalSilver
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = if (allReady) VerifiedEmerald else TacticalAmber,
                            trackColor = ElevatedArmor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (botConfigStatus.liveBotConnected) {
                                    "Webhook API: Connected"
                                } else {
                                    "Sync Mode: Screenshot OCR + JSON Paste"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalSilver
                            )
                            TextButton(
                                onClick = onResetChecklist,
                                modifier = Modifier.testTag("reset_spectator_checklist_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset Match")
                            }
                        }
                    }
                }

                if (activeRoomCredentials != null) {
                    item {
                        TacticalCard(highlightBorder = VerifiedEmerald.copy(alpha = 0.5f)) {
                            Text(
                                text = "ENTER ON SPARE PHONE • ${activeRoomTitle ?: "ACTIVE ROOM"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = VerifiedEmerald
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PlaybookCopyBox(
                                    label = "ROOM ID",
                                    value = activeRoomCredentials.roomCode,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        clipboard.setText(AnnotatedString(activeRoomCredentials.roomCode))
                                        onNotifyCopied("Room ID copied for spare phone")
                                    }
                                )
                                PlaybookCopyBox(
                                    label = "PASSWORD",
                                    value = activeRoomCredentials.roomPassword,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        clipboard.setText(AnnotatedString(activeRoomCredentials.roomPassword))
                                        onNotifyCopied("Room Password copied for spare phone")
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "PRE-MATCH READINESS CHECKLIST",
                        style = MaterialTheme.typography.titleMedium,
                        color = TacticalAmber
                    )
                }

                items(checklist, key = { it.id }) { step ->
                    ChecklistStepCard(
                        step = step,
                        checked = step.id in completedStepIds,
                        onToggle = { onToggleStep(step.id) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "4-PHASE SPECTATOR OPERATING GUIDE",
                        style = MaterialTheme.typography.titleMedium,
                        color = TacticalAmber
                    )
                }

                items(phases, key = { it.phaseNumber }) { phase ->
                    val expanded = expandedPhases[phase.phaseNumber] ?: true
                    PlaybookPhaseCard(
                        phase = phase,
                        expanded = expanded,
                        onToggleExpand = { expandedPhases[phase.phaseNumber] = !expanded }
                    )
                }

                item {
                    TacticalCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Sync, contentDescription = null, tint = SteelCyan)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("WEBHOOK JSON PAYLOAD FORMAT", style = MaterialTheme.typography.titleSmall, color = SteelCyan)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElevatedArmor)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = BotSyncClient.SAMPLE_BOT_PAYLOAD_JSON,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(BotSyncClient.SAMPLE_BOT_PAYLOAD_JSON))
                                onNotifyCopied("Bot Webhook JSON template copied")
                            },
                            border = BorderStroke(1.dp, SteelCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("playbook_copy_json_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = SteelCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Copy Webhook JSON Template", color = SteelCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TacticalAmber,
                            contentColor = TacticalCharcoal
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("playbook_done_button")
                    ) {
                        Text("Return to Sync Controls", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistStepCard(
    step: SpectatorChecklistStep,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        color = GunmetalSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (checked) VerifiedEmerald.copy(alpha = 0.65f) else ArmorBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("checklist_step_${step.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = VerifiedEmerald,
                    checkmarkColor = TacticalCharcoal,
                    uncheckedColor = TacticalAmber
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (checked) VerifiedEmerald else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = step.tag,
                        containerColor = if (checked) EmeraldMuted else ElevatedArmor,
                        contentColor = if (checked) VerifiedEmerald else TacticalSilver
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = step.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TacticalSilver
                )
            }
        }
    }
}

@Composable
private fun PlaybookPhaseCard(
    phase: SpectatorPlaybookPhase,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    TacticalCard(highlightBorder = ArmorBorder) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleExpand)
                .padding(vertical = 4.dp)
                .testTag("playbook_phase_${phase.phaseNumber}"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmberMuted),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "0${phase.phaseNumber}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TacticalAmber
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(phase.title, style = MaterialTheme.typography.titleSmall)
                    StatusPill(
                        text = phase.badge,
                        containerColor = CyanMuted,
                        contentColor = SteelCyan,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse phase" else "Expand phase",
                tint = TacticalAmber
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                Text(
                    text = phase.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = TacticalSilver
                )
                Spacer(modifier = Modifier.height(8.dp))
                phase.steps.forEachIndexed { idx, line ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.labelMedium,
                            color = TacticalAmber,
                            modifier = Modifier.width(20.dp)
                        )
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmberMuted.copy(alpha = 0.4f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lightbulb,
                        contentDescription = null,
                        tint = TacticalAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = phase.proTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybookCopyBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = ElevatedArmor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.45f)),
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
