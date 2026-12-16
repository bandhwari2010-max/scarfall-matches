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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MatchFormat
import com.example.data.model.Tournament
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MatchFormatPill
import com.example.ui.components.ScarCoinPill
import com.example.ui.components.ScarFallLinkPromptCard
import com.example.ui.components.TacticalCard
import com.example.ui.components.TournamentStatusPill
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.ElevatedArmor
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCharcoal
import com.example.ui.theme.TacticalSilver
import com.example.ui.theme.VerifiedEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ArenaLobbyScreen(
    tournamentsState: UiState<List<Tournament>>,
    userProfile: UserProfile?,
    currentUserId: String,
    onSelectTournament: (String) -> Unit,
    onOpenHostSheet: () -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToProfile: () -> Unit
) {
    var selectedFormat by remember { mutableStateOf<MatchFormat?>(null) }
    var selectedStatus by remember { mutableStateOf<TournamentStatus?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (userProfile?.hasLinkedScarfallId == true) {
                        onOpenHostSheet()
                    } else {
                        onNavigateToProfile()
                    }
                },
                containerColor = TacticalAmber,
                contentColor = TacticalCharcoal,
                modifier = Modifier.testTag("host_room_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Host Custom Room")
            }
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    ArenaTopBar(
                        userProfile = userProfile,
                        onCoinClick = onNavigateToWallet
                    )
                }

                if (userProfile != null && !userProfile.hasLinkedScarfallId) {
                    item {
                        ScarFallLinkPromptCard(onLinkClick = onNavigateToProfile)
                    }
                }

                item {
                    val featuredRoom = (tournamentsState as? UiState.Success)?.data
                        ?.firstOrNull { it.status == TournamentStatus.OPEN.wireValue || it.status == TournamentStatus.LIVE.wireValue }
                    ArenaHeroBanner(
                        featuredRoom = featuredRoom,
                        onClickFeatured = {
                            if (featuredRoom != null) onSelectTournament(featuredRoom.id)
                            else if (userProfile?.hasLinkedScarfallId == true) onOpenHostSheet()
                            else onNavigateToProfile()
                        }
                    )
                }

                item {
                    FilterControlsRow(
                        selectedFormat = selectedFormat,
                        onFormatSelected = { selectedFormat = it },
                        selectedStatus = selectedStatus,
                        onStatusSelected = { selectedStatus = it }
                    )
                }

                when (tournamentsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = TacticalAmber)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Filled.SportsEsports,
                                title = "Signal Interrupted",
                                subtitle = tournamentsState.message
                            )
                        }
                    }
                    is UiState.Success -> {
                        val filtered = tournamentsState.data.filter { room ->
                            val formatOk = selectedFormat == null || room.format == selectedFormat!!.wireValue
                            val statusOk = selectedStatus == null || room.status == selectedStatus!!.wireValue
                            formatOk && statusOk
                        }
                        if (filtered.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.SportsEsports,
                                    title = "No Custom Rooms Found",
                                    subtitle = "Be the first captain to deploy a custom ScarFall lobby for this bracket.",
                                    actionLabel = if (userProfile?.hasLinkedScarfallId == true) "Host Custom Room" else "Link ScarFall ID",
                                    onAction = {
                                        if (userProfile?.hasLinkedScarfallId == true) onOpenHostSheet()
                                        else onNavigateToProfile()
                                    }
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { room ->
                                TournamentRoomCard(
                                    tournament = room,
                                    isJoined = room.participantUids.contains(currentUserId),
                                    isHost = room.hostUid == currentUserId,
                                    onClick = { onSelectTournament(room.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArenaTopBar(
    userProfile: UserProfile?,
    onCoinClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "SCARDROP",
                style = MaterialTheme.typography.headlineMedium,
                color = TacticalAmber
            )
            val ignLabel = if (userProfile?.hasLinkedScarfallId == true) {
                "IGN: ${userProfile.scarfallIgn} • ${userProfile.region}"
            } else {
                "Tactical Custom Rooms"
            }
            Text(
                text = ignLabel,
                style = MaterialTheme.typography.bodySmall,
                color = TacticalSilver
            )
        }
        ScarCoinPill(
            balance = userProfile?.coinBalance ?: 0L,
            onClick = onCoinClick
        )
    }
}

@Composable
private fun ArenaHeroBanner(
    featuredRoom: Tournament?,
    onClickFeatured: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClickFeatured)
            .testTag("arena_hero_banner")
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_arena_hero),
            contentDescription = "ScarFall Featured Arena",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            TacticalCharcoal.copy(alpha = 0.92f),
                            TacticalCharcoal.copy(alpha = 0.55f),
                            TacticalCharcoal.copy(alpha = 0.25f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = AmberMuted,
                contentColor = TacticalAmber,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.5f))
            ) {
                Text(
                    text = if (featuredRoom != null) "FEATURED DROP" else "COMMUNITY ARENA",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Column {
                Text(
                    text = featuredRoom?.title ?: "DEPLOY YOUR CUSTOM LOBBY",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (featuredRoom != null) {
                        "${featuredRoom.prizePool} SC Prize • ${featuredRoom.filledSlots}/${featuredRoom.maxSlots} Slots • ${featuredRoom.mapName}"
                    } else {
                        "Host Solo, Duo, or Squad ScarFall matches with automatic prize tracking."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TacticalSilver
                )
            }
        }
    }
}

@Composable
private fun FilterControlsRow(
    selectedFormat: MatchFormat?,
    onFormatSelected: (MatchFormat?) -> Unit,
    selectedStatus: TournamentStatus?,
    onStatusSelected: (TournamentStatus?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFormat == null,
                onClick = { onFormatSelected(null) },
                label = { Text("All Modes") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AmberMuted,
                    selectedLabelColor = TacticalAmber
                ),
                modifier = Modifier.testTag("filter_mode_all")
            )
            MatchFormat.entries.forEach { format ->
                FilterChip(
                    selected = selectedFormat == format,
                    onClick = { onFormatSelected(if (selectedFormat == format) null else format) },
                    label = { Text(format.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberMuted,
                        selectedLabelColor = TacticalAmber
                    ),
                    modifier = Modifier.testTag("filter_mode_${format.wireValue}")
                )
            }
            listOf(TournamentStatus.OPEN, TournamentStatus.LIVE, TournamentStatus.COMPLETED).forEach { st ->
                FilterChip(
                    selected = selectedStatus == st,
                    onClick = { onStatusSelected(if (selectedStatus == st) null else st) },
                    label = { Text(st.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElevatedArmor,
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.testTag("filter_status_${st.wireValue}")
                )
            }
        }
    }
}

@Composable
fun TournamentRoomCard(
    tournament: Tournament,
    isJoined: Boolean,
    isHost: Boolean,
    onClick: () -> Unit
) {
    val format = MatchFormat.fromWire(tournament.format)
    val status = TournamentStatus.fromWire(tournament.status)
    val progress = if (tournament.maxSlots > 0) {
        (tournament.filledSlots.toFloat() / tournament.maxSlots.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val formattedTime = remember(tournament.startTimeMillis) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(tournament.startTimeMillis))
    }

    TacticalCard(
        onClick = onClick,
        accentTopBar = status == TournamentStatus.OPEN || status == TournamentStatus.LIVE,
        highlightBorder = if (isJoined) VerifiedEmerald.copy(alpha = 0.55f) else ArmorBorder,
        modifier = Modifier.testTag("room_card_${tournament.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TournamentStatusPill(status)
                MatchFormatPill(format)
                if (isHost) {
                    Surface(
                        color = AmberMuted,
                        contentColor = TacticalAmber,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "HOST",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                } else if (isJoined) {
                    Surface(
                        color = VerifiedEmerald.copy(alpha = 0.16f),
                        contentColor = VerifiedEmerald,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "JOINED",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Text(
                text = if (tournament.entryFee == 0L) "FREE ENTRY" else "${tournament.entryFee} SC",
                style = MaterialTheme.typography.labelMedium,
                color = TacticalAmber,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = tournament.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Map, contentDescription = null, tint = TacticalSilver, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(tournament.mapName, style = MaterialTheme.typography.bodySmall, color = TacticalSilver)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = TacticalSilver, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(formattedTime, style = MaterialTheme.typography.bodySmall, color = TacticalSilver)
            }
            Text(
                text = "Host: ${tournament.hostIgn}",
                style = MaterialTheme.typography.bodySmall,
                color = TacticalSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ElevatedArmor)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Pool: ${tournament.prizePool} SC",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (tournament.perKillBonus > 0L) {
                Text(
                    text = "+${tournament.perKillBonus} SC / Kill",
                    style = MaterialTheme.typography.labelSmall,
                    color = VerifiedEmerald
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Groups, contentDescription = null, tint = TacticalSilver, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${tournament.filledSlots} / ${tournament.maxSlots} Slots",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalSilver
                )
            }
            Text(
                text = if (tournament.filledSlots >= tournament.maxSlots) "FULL" else "${tournament.maxSlots - tournament.filledSlots} LEFT",
                style = MaterialTheme.typography.labelSmall,
                color = TacticalAmber
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = TacticalAmber,
            trackColor = ElevatedArmor,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}
