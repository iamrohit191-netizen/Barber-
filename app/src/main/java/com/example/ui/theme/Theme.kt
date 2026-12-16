package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BarberDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianBlack,
    primaryContainer = GoldContainer,
    onPrimaryContainer = OnGoldContainer,
    secondary = WarmGold,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedCardHigh,
    onSecondaryContainer = IvoryText,
    tertiary = MutedBronze,
    onTertiary = IvoryText,
    background = ObsidianBlack,
    onBackground = IvoryText,
    surface = CharcoalSurface,
    onSurface = IvoryText,
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = WarmGrayText,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = ElevatedCard,
    surfaceContainerHigh = ElevatedCardHigh,
    outline = SubtleBorder,
    outlineVariant = ColorTokens.OutlineHairline,
    error = StatusRejected,
    onError = IvoryText,
    errorContainer = StatusRejectedBg,
    onErrorContainer = StatusRejected
)

private object ColorTokens {
    val OutlineHairline = androidx.compose.ui.graphics.Color(0xFF24242A)
}

val BarberShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BarberAtHomeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BarberDarkColorScheme,
        typography = BarberTypography,
        shapes = BarberShapes,
        content = content
    )
}
