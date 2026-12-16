package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = TacticalAmber,
    onPrimary = ObsidianInk,
    primaryContainer = AmberMuted,
    onPrimaryContainer = AmberGlow,
    secondary = SteelCyan,
    onSecondary = ObsidianInk,
    secondaryContainer = CyanMuted,
    onSecondaryContainer = SteelCyan,
    tertiary = VerifiedEmerald,
    onTertiary = ObsidianInk,
    tertiaryContainer = EmeraldMuted,
    onTertiaryContainer = VerifiedEmerald,
    error = CombatCrimson,
    onError = TacticalWhite,
    errorContainer = CrimsonMuted,
    onErrorContainer = CombatCrimson,
    background = TacticalCharcoal,
    onBackground = TacticalWhite,
    surface = GunmetalSurface,
    onSurface = TacticalWhite,
    surfaceVariant = ElevatedArmor,
    onSurfaceVariant = TacticalSilver,
    outline = ArmorBorder,
    outlineVariant = ColorTokens.SubtleBorder
)

private object ColorTokens {
    val SubtleBorder = androidx.compose.ui.graphics.Color(0xFF1F2633)
}

val ScarDropShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun ScarDropTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = ScarDropTypography,
        shapes = ScarDropShapes,
        content = content
    )
}
