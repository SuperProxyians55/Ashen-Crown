package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import com.example.weather.EnvironmentalCondition
import com.example.weather.WeatherThemePalette

fun colorSchemeForCondition(condition: EnvironmentalCondition): ColorScheme {
    val palette = WeatherThemePalette.forCondition(condition)
    return darkColorScheme(
        primary = palette.primaryAccent,
        onPrimary = ObsidianBg,
        primaryContainer = WeatheredSteel,
        onPrimaryContainer = palette.primaryAccent,
        secondary = palette.secondaryAccent,
        onSecondary = ObsidianBg,
        secondaryContainer = IronSurface,
        onSecondaryContainer = AshenBone,
        tertiary = CrimsonBlood,
        onTertiary = AshenBone,
        tertiaryContainer = DeepCrimson,
        onTertiaryContainer = AshenBone,
        background = ObsidianBg,
        onBackground = AshenBone,
        surface = palette.surfaceTint,
        onSurface = AshenBone,
        surfaceVariant = IronSurface,
        onSurfaceVariant = MutedParchment,
        outline = palette.borderTint,
        error = CrimsonBlood,
        onError = AshenBone
    )
}

val AshenShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun AshenCrownTheme(
    weatherCondition: EnvironmentalCondition = EnvironmentalCondition.ASHFALL,
    content: @Composable () -> Unit
) {
    val targetScheme = colorSchemeForCondition(weatherCondition)
    val primary by animateColorAsState(targetScheme.primary, tween(450), label = "theme_primary")
    val secondary by animateColorAsState(targetScheme.secondary, tween(450), label = "theme_secondary")
    val surface by animateColorAsState(targetScheme.surface, tween(450), label = "theme_surface")
    val outline by animateColorAsState(targetScheme.outline, tween(450), label = "theme_outline")

    val animatedScheme = targetScheme.copy(
        primary = primary,
        onPrimaryContainer = primary,
        secondary = secondary,
        surface = surface,
        outline = outline
    )

    MaterialTheme(
        colorScheme = animatedScheme,
        typography = AshenCrownTypography,
        shapes = AshenShapes,
        content = content
    )
}
