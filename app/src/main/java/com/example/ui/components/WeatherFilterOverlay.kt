package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.FogMistTint
import com.example.weather.EnvironmentalCondition
import com.example.weather.WeatherState
import kotlin.math.PI
import kotlin.math.sin

private data class WeatherDropSeed(
    val xFrac: Float,
    val phase: Float,
    val speed: Float,
    val lengthDp: Float,
    val alpha: Float
)

private val WEATHER_SEEDS = List(28) { idx ->
    WeatherDropSeed(
        xFrac = ((idx * 37 + 13) % 100) / 100f,
        phase = ((idx * 29 + 7) % 100) / 100f,
        speed = 0.75f + (idx % 5) * 0.16f,
        lengthDp = 12f + (idx % 4) * 5f,
        alpha = 0.16f + (idx % 5) * 0.06f
    )
}

/**
 * Non-interactive atmospheric color filter and weather particle overlay driven by [WeatherState].
 */
@Composable
fun WeatherFilterOverlay(
    weatherState: WeatherState,
    modifier: Modifier = Modifier,
    particleOpacityScale: Float = 1f
) {
    val condition = weatherState.condition
    val palette = weatherState.themePalette

    val animatedTint by animateColorAsState(
        targetValue = palette.atmosphericTint,
        animationSpec = tween(durationMillis = 500),
        label = "weather_filter_tint"
    )
    val animatedFilterAlpha by animateFloatAsState(
        targetValue = condition.filterOverlayAlpha,
        animationSpec = tween(durationMillis = 500),
        label = "weather_filter_alpha"
    )
    val animatedFogDensity by animateFloatAsState(
        targetValue = condition.fogDensity,
        animationSpec = tween(durationMillis = 500),
        label = "weather_fog_density"
    )
    val animatedRainDensity by animateFloatAsState(
        targetValue = condition.rainDensity,
        animationSpec = tween(durationMillis = 450),
        label = "weather_rain_density"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "weather_overlay_motion")
    val phaseClock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weather_phase_clock"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("weather_filter_overlay")
            .semantics {
                contentDescription = "Weather atmosphere filter: ${condition.label}"
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Ambient atmospheric vignette/tint filter
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    animatedTint.copy(alpha = animatedFilterAlpha * 0.85f),
                    Color.Transparent,
                    animatedTint.copy(alpha = animatedFilterAlpha * 0.65f)
                )
            )
        )

        // Drifting fog banks for Fog / Storm conditions
        if (animatedFogDensity > 0.05f) {
            val fogShift = sin(phaseClock * 2f * PI).toFloat() * w * 0.06f
            val fogAlpha = animatedFogDensity * 0.16f * particleOpacityScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(FogMistTint.copy(alpha = fogAlpha), Color.Transparent),
                    center = Offset(w * 0.28f + fogShift, h * 0.78f),
                    radius = w * 0.65f
                ),
                center = Offset(w * 0.28f + fogShift, h * 0.78f),
                radius = w * 0.65f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AshenBone.copy(alpha = fogAlpha * 0.75f), Color.Transparent),
                    center = Offset(w * 0.75f - fogShift, h * 0.22f),
                    radius = w * 0.55f
                ),
                center = Offset(w * 0.75f - fogShift, h * 0.22f),
                radius = w * 0.55f
            )
        }

        // Rain / Storm streaks
        if (animatedRainDensity > 0.05f) {
            val count = (WEATHER_SEEDS.size * animatedRainDensity).toInt().coerceAtLeast(1)
            val slantX = (-14f * weatherState.windStrength).dp.toPx()
            for (i in 0 until count) {
                val seed = WEATHER_SEEDS[i]
                val t = (phaseClock * seed.speed * 1.6f + seed.phase) % 1f
                val startX = ((seed.xFrac * w) + t * slantX * 4f + w) % w
                val startY = t * (h + 40.dp.toPx()) - 20.dp.toPx()
                val dropLen = seed.lengthDp.dp.toPx() * (0.8f + animatedRainDensity * 0.4f)
                drawLine(
                    color = animatedTint.copy(alpha = (seed.alpha * animatedRainDensity * particleOpacityScale).coerceIn(0f, 0.55f)),
                    start = Offset(startX, startY),
                    end = Offset(startX + slantX * 0.45f, startY + dropLen),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        } else if (condition == EnvironmentalCondition.ASHFALL) {
            // Drifting glowing ash motes
            val emberCount = 14
            for (i in 0 until emberCount) {
                val seed = WEATHER_SEEDS[i]
                val t = (phaseClock * 0.65f * seed.speed + seed.phase) % 1f
                val y = h * (1.02f - t * 1.05f)
                val x = (seed.xFrac * w + sin((t * 2f * PI + i).toDouble()).toFloat() * 14.dp.toPx())
                    .coerceIn(0f, w)
                drawCircle(
                    color = BrightEmber.copy(alpha = seed.alpha * 0.75f * particleOpacityScale),
                    radius = 2.0.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }

        // Storm lightning flash pulse
        if (weatherState.lightningFlashAlpha > 0.01f) {
            drawRect(color = AshenBone.copy(alpha = (weatherState.lightningFlashAlpha * 0.25f).coerceIn(0f, 0.3f)))
        }
    }
}
