package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

private val UniCleanColorScheme = darkColorScheme(
    primary = ElectricSapphire,
    onPrimary = FrostWhite,
    primaryContainer = ElevatedSapphire,
    onPrimaryContainer = PearlPinkGlint,
    secondary = GlowingSkyCyan,
    onSecondary = ObsidianBlack,
    secondaryContainer = RoyalSlateBlue,
    onSecondaryContainer = FrostWhite,
    tertiary = AuroraViolet,
    onTertiary = ObsidianBlack,
    tertiaryContainer = DeepAbyssNavy,
    onTertiaryContainer = RamadanGold,
    background = ObsidianBlack,
    onBackground = FrostWhite,
    surface = MidnightVoid,
    onSurface = FrostWhite,
    surfaceVariant = DeepAbyssNavy,
    onSurfaceVariant = MistBlue,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = MidnightVoid,
    surfaceContainer = DeepAbyssNavy,
    surfaceContainerHigh = RoyalSlateBlue,
    surfaceContainerHighest = ElevatedSapphire,
    outline = NavyOutline,
    outlineVariant = RoyalSlateBlue,
    error = WarningCoral,
    onError = ObsidianBlack,
    errorContainer = WarningCoralContainer,
    onErrorContainer = WarningCoral
)

val UniCleanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object UnicornBrushes {
    val backgroundGradient = Brush.verticalGradient(
        colors = listOf(ObsidianBlack, MidnightVoid, DeepAbyssNavy, ObsidianBlack)
    )
    val iridescentBorder = Brush.linearGradient(
        colors = listOf(
            ElectricSapphire.copy(alpha = 0.72f),
            CosmicPeriwinkle.copy(alpha = 0.45f),
            GlowingSkyCyan.copy(alpha = 0.55f)
        )
    )
    val subtleBorder = Brush.linearGradient(
        colors = listOf(
            NavyOutline.copy(alpha = 0.85f),
            NavyOutline.copy(alpha = 0.45f)
        )
    )
    val primaryAction = Brush.horizontalGradient(
        colors = listOf(
            ElectricSapphire,
            CosmicPeriwinkle
        )
    )
    val cyanSapphire = Brush.horizontalGradient(
        colors = listOf(
            GlowingSkyCyan,
            SafeEmerald
        )
    )
    val ramadanAccent = Brush.horizontalGradient(
        colors = listOf(
            RamadanGold,
            AuroraViolet
        )
    )
    val cardSurface = Brush.verticalGradient(
        colors = listOf(
            RoyalSlateBlue.copy(alpha = 0.90f),
            DeepAbyssNavy.copy(alpha = 0.96f)
        )
    )
}

@Composable
fun UniCleanTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = UniCleanColorScheme,
        typography = UniCleanTypography,
        shapes = UniCleanShapes,
        content = content
    )
}
