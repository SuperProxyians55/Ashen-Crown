package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AshenDarkColorScheme = darkColorScheme(
    primary = TarnishedGold,
    onPrimary = ObsidianBg,
    primaryContainer = WeatheredSteel,
    onPrimaryContainer = TarnishedGold,
    secondary = BrightEmber,
    onSecondary = ObsidianBg,
    secondaryContainer = IronSurface,
    onSecondaryContainer = AshenBone,
    tertiary = CrimsonBlood,
    onTertiary = AshenBone,
    tertiaryContainer = DeepCrimson,
    onTertiaryContainer = AshenBone,
    background = ObsidianBg,
    onBackground = AshenBone,
    surface = SlateSurface,
    onSurface = AshenBone,
    surfaceVariant = IronSurface,
    onSurfaceVariant = MutedParchment,
    outline = CharcoalBorder,
    error = CrimsonBlood,
    onError = AshenBone
)

val AshenShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun AshenCrownTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AshenDarkColorScheme,
        typography = AshenCrownTypography,
        shapes = AshenShapes,
        content = content
    )
}
