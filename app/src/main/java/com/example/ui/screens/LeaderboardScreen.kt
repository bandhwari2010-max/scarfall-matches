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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LeaderboardEntry
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.TacticalCard
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.CyanMuted
import com.example.ui.theme.ElevatedArmor
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.SteelCyan
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalSilver
import com.example.ui.theme.VerifiedEmerald

@Composable
fun LeaderboardScreen(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUserId: String,
    onNavigateToProfile: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Points", "Kills", "Earnings")

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "SEASON LEADERBOARD",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TacticalAmber
                    )
                    Text(
                        text = "Verified ScarFall custom room standings across all operators.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalSilver
                    )
                }
            }

            item {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = GunmetalSurface,
                    contentColor = TacticalAmber,
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = TacticalAmber
                            )
                        }
                    },
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                            modifier = Modifier.testTag("leaderboard_tab_${title.lowercase()}")
                        )
                    }
                }
            }

            when (leaderboardState) {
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
                            icon = Icons.Filled.Leaderboard,
                            title = "Leaderboard Unavailable",
                            subtitle = leaderboardState.message
                        )
                    }
                }
                is UiState.Success -> {
                    val sorted = when (selectedTab) {
                        1 -> leaderboardState.data.sortedByDescending { it.kills }
                        2 -> leaderboardState.data.sortedByDescending { it.totalEarnings }
                        else -> leaderboardState.data.sortedByDescending { it.points }
                    }
                    if (sorted.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Filled.EmojiEvents,
                                title = "Season Standings Open",
                                subtitle = "Link your ScarFall ID to register on the seasonal leaderboard and compete in custom rooms.",
                                actionLabel = "Link ScarFall ID",
                                onAction = onNavigateToProfile
                            )
                        }
                    } else {
                        item {
                            TacticalPodium(
                                topThree = sorted.take(3),
                                metricIndex = selectedTab
                            )
                        }
                        val myRankIdx = sorted.indexOfFirst { it.userId == currentUserId }
                        if (myRankIdx >= 0) {
                            item {
                                val me = sorted[myRankIdx]
                                Surface(
                                    color = AmberMuted.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "YOUR RANK: #${myRankIdx + 1} • ${me.scarfallIgn}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TacticalAmber
                                        )
                                        Text(
                                            text = metricValue(me, selectedTab),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        itemsIndexed(sorted, key = { _, item -> item.userId }) { index, entry ->
                            LeaderboardRowCard(
                                rank = index + 1,
                                entry = entry,
                                metricIndex = selectedTab,
                                isSelf = entry.userId == currentUserId
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TacticalPodium(
    topThree: List<LeaderboardEntry>,
    metricIndex: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val second = topThree.getOrNull(1)
        val first = topThree.getOrNull(0)
        val third = topThree.getOrNull(2)

        if (second != null) {
            PodiumSlotCard(rank = 2, entry = second, metricIndex = metricIndex, accent = SteelCyan, modifier = Modifier.weight(1f))
        }
        if (first != null) {
            PodiumSlotCard(rank = 1, entry = first, metricIndex = metricIndex, accent = TacticalAmber, modifier = Modifier.weight(1.15f))
        }
        if (third != null) {
            PodiumSlotCard(rank = 3, entry = third, metricIndex = metricIndex, accent = VerifiedEmerald, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun PodiumSlotCard(
    rank: Int,
    entry: LeaderboardEntry,
    metricIndex: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = GunmetalSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = "Rank $rank",
                tint = accent,
                modifier = Modifier.size(if (rank == 1) 28.dp else 22.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = entry.scarfallIgn,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = metricValue(entry, metricIndex),
                style = MaterialTheme.typography.labelSmall,
                color = TacticalSilver
            )
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    entry: LeaderboardEntry,
    metricIndex: Int,
    isSelf: Boolean
) {
    val rankColor = when (rank) {
        1 -> TacticalAmber
        2 -> SteelCyan
        3 -> VerifiedEmerald
        else -> TacticalSilver
    }
    TacticalCard(
        highlightBorder = if (isSelf) TacticalAmber.copy(alpha = 0.65f) else ArmorBorder
    ) {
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (rank <= 3) AmberMuted else ElevatedArmor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelMedium,
                        color = rankColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.scarfallIgn,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.wins} Wins • ${entry.kills} Kills • ${entry.region}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalSilver
                    )
                }
            }
            Surface(
                color = CyanMuted.copy(alpha = 0.6f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = metricValue(entry, metricIndex),
                    style = MaterialTheme.typography.labelMedium,
                    color = TacticalAmber,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun metricValue(entry: LeaderboardEntry, metricIndex: Int): String = when (metricIndex) {
    1 -> "${entry.kills} KILLS"
    2 -> "${entry.totalEarnings} SC"
    else -> "${entry.points} PTS"
}
