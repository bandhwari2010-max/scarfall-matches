package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.MatchFormat
import com.example.data.model.ScarFallMaps
import com.example.data.model.UserProfile
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCharcoal
import com.example.ui.theme.TacticalSilver

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostRoomSheet(
    userProfile: UserProfile,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onCreateRoom: (
        title: String,
        hostIgn: String,
        format: MatchFormat,
        mapName: String,
        entryFee: Long,
        prizePool: Long,
        perKillBonus: Long,
        maxSlots: Long,
        rulesSummary: String,
        startTimeMillis: Long,
        roomCode: String,
        roomPassword: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var format by remember { mutableStateOf(MatchFormat.SQUAD) }
    var mapName by remember { mutableStateOf(ScarFallMaps.officialMaps.first()) }
    var entryFeeText by remember { mutableStateOf("25") }
    var prizePoolText by remember { mutableStateOf("500") }
    var perKillText by remember { mutableStateOf("10") }
    var maxSlotsText by remember { mutableStateOf("40") }
    var delayMinutes by remember { mutableIntStateOf(30) }
    var roomCode by remember { mutableStateOf("") }
    var roomPassword by remember { mutableStateOf("") }
    var rulesSummary by remember { mutableStateOf("No teaming or hacking. Join lobby 10 mins prior with your linked ScarFall IGN.") }
    var localError by remember { mutableStateOf<String?>(null) }

    val maps = ScarFallMaps.officialMaps
    val slotOptions = listOf(8, 16, 25, 40, 50, 100)
    val delayOptions = listOf(15 to "15m", 30 to "30m", 60 to "1h", 180 to "3h")

    val parsedSlots = maxSlotsText.toLongOrNull() ?: 0L
    val playersPerSlot = when (format) {
        MatchFormat.SOLO -> 1L
        MatchFormat.DUO -> 2L
        MatchFormat.SQUAD -> 4L
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GunmetalSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "DEPLOY CUSTOM ROOM",
                style = MaterialTheme.typography.headlineSmall,
                color = TacticalAmber
            )
            Text(
                text = "Room ID & Password stay hidden until players register.",
                style = MaterialTheme.typography.bodySmall,
                color = TacticalSilver
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; localError = null },
                label = { Text("Tournament Title") },
                placeholder = { Text("Andaman Squad Scrims") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("host_title_input")
            )

            Text("Match Format", style = MaterialTheme.typography.labelLarge, color = TacticalSilver)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MatchFormat.entries.forEach { item ->
                    FilterChip(
                        selected = format == item,
                        onClick = { format = item },
                        label = { Text(item.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberMuted,
                            selectedLabelColor = TacticalAmber
                        ),
                        modifier = Modifier.testTag("host_format_${item.wireValue}")
                    )
                }
            }

            Text("ScarFall Map", style = MaterialTheme.typography.labelLarge, color = TacticalSilver)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                maps.forEach { m ->
                    FilterChip(
                        selected = mapName == m,
                        onClick = { mapName = m },
                        label = { Text(m, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberMuted,
                            selectedLabelColor = TacticalAmber
                        ),
                        modifier = Modifier.testTag("host_map_${m.lowercase().replace(" ", "_")}")
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = entryFeeText,
                    onValueChange = { entryFeeText = it.filter(Char::isDigit) },
                    label = { Text("Entry (SC)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("host_entry_input")
                )
                OutlinedTextField(
                    value = prizePoolText,
                    onValueChange = { prizePoolText = it.filter(Char::isDigit) },
                    label = { Text("Prize Pool") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("host_prize_input")
                )
                OutlinedTextField(
                    value = perKillText,
                    onValueChange = { perKillText = it.filter(Char::isDigit) },
                    label = { Text("Kill Bonus") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("host_kill_input")
                )
            }

            Text(
                text = if (format == MatchFormat.SOLO) "Maximum Players (2 - 100)"
                else "Maximum ${format.label} Slots (2 - 100 • ${parsedSlots * playersPerSlot} Players Total)",
                style = MaterialTheme.typography.labelLarge,
                color = TacticalSilver
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slotOptions.forEach { count ->
                    FilterChip(
                        selected = maxSlotsText == count.toString(),
                        onClick = { maxSlotsText = count.toString(); localError = null },
                        label = { Text("$count") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberMuted,
                            selectedLabelColor = TacticalAmber
                        ),
                        modifier = Modifier.testTag("host_slots_$count")
                    )
                }
            }
            OutlinedTextField(
                value = maxSlotsText,
                onValueChange = {
                    maxSlotsText = it.filter(Char::isDigit).take(3)
                    localError = null
                },
                label = {
                    Text(if (format == MatchFormat.SOLO) "Custom Max Players (2 - 100)" else "Custom Max ${format.label} Slots (2 - 100)")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("host_max_slots_input")
            )

            Text("Start Delay", style = MaterialTheme.typography.labelLarge, color = TacticalSilver)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                delayOptions.forEach { (mins, label) ->
                    FilterChip(
                        selected = delayMinutes == mins,
                        onClick = { delayMinutes = mins },
                        label = { Text("In $label") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberMuted,
                            selectedLabelColor = TacticalAmber
                        )
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = roomCode,
                    onValueChange = { roomCode = it; localError = null },
                    label = { Text("Custom Room ID") },
                    placeholder = { Text("SF-88120") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("host_room_code_input")
                )
                OutlinedTextField(
                    value = roomPassword,
                    onValueChange = { roomPassword = it; localError = null },
                    label = { Text("Room Password") },
                    placeholder = { Text("DROP24") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("host_room_pass_input")
                )
            }

            OutlinedTextField(
                value = rulesSummary,
                onValueChange = { rulesSummary = it.take(400) },
                label = { Text("Match Rules") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            if (localError != null) {
                Text(
                    text = localError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanCode = roomCode.trim()
                    val cleanPass = roomPassword.trim()
                    val fee = entryFeeText.toLongOrNull() ?: 0L
                    val prize = prizePoolText.toLongOrNull() ?: 0L
                    val killBonus = perKillText.toLongOrNull() ?: 0L
                    val slots = maxSlotsText.toLongOrNull() ?: 0L
                    when {
                        cleanTitle.length < 3 -> localError = "Title must be at least 3 characters."
                        slots !in 2L..100L -> localError = "Max players/slots must be between 2 and 100."
                        cleanCode.isEmpty() -> localError = "Enter a ScarFall Custom Room ID."
                        cleanPass.isEmpty() -> localError = "Enter a Custom Room Password."
                        fee > 50_000L -> localError = "Entry fee cannot exceed 50,000 SC."
                        prize > 500_000L -> localError = "Prize pool cannot exceed 500,000 SC."
                        else -> {
                            onCreateRoom(
                                cleanTitle,
                                userProfile.scarfallIgn,
                                format,
                                mapName,
                                fee,
                                prize,
                                killBonus,
                                slots,
                                rulesSummary.trim(),
                                System.currentTimeMillis() + (delayMinutes * 60_000L),
                                cleanCode,
                                cleanPass
                            )
                        }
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
                    .testTag("submit_host_room_button")
            ) {
                Text(
                    text = if (isSubmitting) "Deploying..." else "Launch Custom Room",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
