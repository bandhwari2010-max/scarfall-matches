package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MatchFormat
import com.example.data.model.TournamentStatus
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.CombatCrimson
import com.example.ui.theme.CrimsonMuted
import com.example.ui.theme.CyanMuted
import com.example.ui.theme.ElevatedArmor
import com.example.ui.theme.EmeraldMuted
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.SteelCyan
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalSilver
import com.example.ui.theme.VerifiedEmerald

@Composable
fun TacticalCard(
    modifier: Modifier = Modifier,
    highlightBorder: Color = ArmorBorder,
    accentTopBar: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.medium
    val baseModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(GunmetalSurface)
        .border(1.dp, highlightBorder, shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(modifier = baseModifier) {
        if (accentTopBar) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(TacticalAmber, TacticalAmber.copy(alpha = 0.15f))
                        )
                    )
            )
        }
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun TournamentStatusPill(status: TournamentStatus) {
    val (bg, fg) = when (status) {
        TournamentStatus.OPEN -> AmberMuted to TacticalAmber
        TournamentStatus.LIVE -> CrimsonMuted to CombatCrimson
        TournamentStatus.COMPLETED -> EmeraldMuted to VerifiedEmerald
        TournamentStatus.CANCELLED -> ElevatedArmor to TacticalSilver
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg)
}

@Composable
fun MatchFormatPill(format: MatchFormat) {
    StatusPill(
        text = format.label,
        containerColor = CyanMuted,
        contentColor = SteelCyan
    )
}

@Composable
fun ScarCoinPill(
    balance: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = AmberMuted.copy(alpha = 0.65f),
        contentColor = TacticalAmber,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.45f)),
        modifier = modifier.testTag("header_coin_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.MonetizationOn,
                contentDescription = "ScarCoins",
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$balance SC",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ScarFallLinkPromptCard(
    onLinkClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TacticalCard(
        modifier = modifier,
        highlightBorder = TacticalAmber.copy(alpha = 0.55f),
        accentTopBar = true
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AmberMuted),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Badge,
                    contentDescription = "ScarFall ID",
                    tint = TacticalAmber
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LINK YOUR SCARFALL ID",
                    style = MaterialTheme.typography.titleSmall,
                    color = TacticalAmber
                )
                Text(
                    text = "Verify your IGN & UID to join or host custom rooms.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onLinkClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = TacticalAmber,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("link_scarfall_prompt_button")
        ) {
            Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Link ScarFall ID Now", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    TacticalCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElevatedArmor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TacticalAmber,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier.testTag("empty_state_action_button")
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
