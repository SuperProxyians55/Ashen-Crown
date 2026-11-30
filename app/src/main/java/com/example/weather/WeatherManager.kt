package com.example.weather

import androidx.compose.ui.graphics.Color
import com.example.data.model.WeatherType
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.FogMistTint
import com.example.ui.theme.MistCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RainCrimsonTint
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.StormIndigo
import com.example.ui.theme.StormOverlayTint
import com.example.ui.theme.TarnishedGold
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class EnvironmentalCondition(
    val label: String,
    val mappedWeather: WeatherType,
    val filterOverlayAlpha: Float,
    val fogDensity: Float,
    val rainDensity: Float,
    val ashDensity: Float,
    val lightningFrequency: Float
) {
    ASHFALL(
        label = "Ashfall",
        mappedWeather = WeatherType.ASHFALL,
        filterOverlayAlpha = 0.08f,
        fogDensity = 0.16f,
        rainDensity = 0.0f,
        ashDensity = 0.85f,
        lightningFrequency = 0f
    ),
    RAIN(
        label = "Rain",
        mappedWeather = WeatherType.BLOOD_GALE,
        filterOverlayAlpha = 0.14f,
        fogDensity = 0.25f,
        rainDensity = 0.80f,
        ashDensity = 0.15f,
        lightningFrequency = 0f
    ),
    FOG(
        label = "Fog",
        mappedWeather = WeatherType.BLIZZARD,
        filterOverlayAlpha = 0.18f,
        fogDensity = 0.90f,
        rainDensity = 0.12f,
        ashDensity = 0.35f,
        lightningFrequency = 0f
    ),
    STORM(
        label = "Storm",
        mappedWeather = WeatherType.THUNDERSTORM,
        filterOverlayAlpha = 0.20f,
        fogDensity = 0.42f,
        rainDensity = 1.0f,
        ashDensity = 0.10f,
        lightningFrequency = 0.35f
    );

    companion object {
        fun fromWeatherType(weatherType: WeatherType): EnvironmentalCondition = when (weatherType) {
            WeatherType.ASHFALL -> ASHFALL
            WeatherType.BLOOD_GALE -> RAIN
            WeatherType.BLIZZARD -> FOG
            WeatherType.THUNDERSTORM -> STORM
        }
    }
}

data class WeatherThemePalette(
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val atmosphericTint: Color,
    val surfaceTint: Color,
    val borderTint: Color
) {
    companion object {
        fun forCondition(condition: EnvironmentalCondition): WeatherThemePalette = when (condition) {
            EnvironmentalCondition.ASHFALL -> WeatherThemePalette(
                primaryAccent = TarnishedGold,
                secondaryAccent = BrightEmber,
                atmosphericTint = BrightEmber,
                surfaceTint = SlateSurface,
                borderTint = Color(0xFF45342A)
            )
            EnvironmentalCondition.RAIN -> WeatherThemePalette(
                primaryAccent = TarnishedGold,
                secondaryAccent = CrimsonBlood,
                atmosphericTint = RainCrimsonTint,
                surfaceTint = Color(0xFF1A1217),
                borderTint = Color(0xFF4B2830)
            )
            EnvironmentalCondition.FOG -> WeatherThemePalette(
                primaryAccent = MistCyan,
                secondaryAccent = TarnishedGold,
                atmosphericTint = FogMistTint,
                surfaceTint = Color(0xFF131B21),
                borderTint = Color(0xFF2B414D)
            )
            EnvironmentalCondition.STORM -> WeatherThemePalette(
                primaryAccent = StormIndigo,
                secondaryAccent = BrightEmber,
                atmosphericTint = StormOverlayTint,
                surfaceTint = Color(0xFF121422),
                borderTint = Color(0xFF333C5E)
            )
        }
    }
}

data class WeatherState(
    val condition: EnvironmentalCondition = EnvironmentalCondition.ASHFALL,
    val autoCycleEnabled: Boolean = true,
    val intensity: Float = 0.78f,
    val windStrength: Float = 0.45f,
    val lightningFlashAlpha: Float = 0f,
    val secondsUntilNextShift: Float = WeatherManager.DEFAULT_SHIFT_INTERVAL_SECONDS,
    val transitionCount: Int = 0
) {
    val weatherType: WeatherType
        get() = condition.mappedWeather

    val themePalette: WeatherThemePalette
        get() = WeatherThemePalette.forCondition(condition)
}

/**
 * Simulates dynamic environmental weather shifts (Ashfall, Rain, Fog, Storm)
 * and publishes reactive UI theme palettes and filter parameters.
 */
class WeatherManager(
    private val shiftIntervalSeconds: Float = DEFAULT_SHIFT_INTERVAL_SECONDS
) {
    private val _weatherState = MutableStateFlow(
        WeatherState(secondsUntilNextShift = shiftIntervalSeconds)
    )
    val weatherState: StateFlow<WeatherState> = _weatherState.asStateFlow()

    private var simulationJob: Job? = null

    fun setCondition(condition: EnvironmentalCondition) {
        _weatherState.update { current ->
            if (current.condition == condition) {
                current.copy(secondsUntilNextShift = shiftIntervalSeconds)
            } else {
                current.copy(
                    condition = condition,
                    intensity = intensityFor(condition),
                    windStrength = windFor(condition),
                    lightningFlashAlpha = if (condition == EnvironmentalCondition.STORM) 0.45f else 0f,
                    secondsUntilNextShift = shiftIntervalSeconds,
                    transitionCount = current.transitionCount + 1
                )
            }
        }
    }

    fun syncFromWeatherType(weatherType: WeatherType) {
        val target = EnvironmentalCondition.fromWeatherType(weatherType)
        if (_weatherState.value.condition != target) {
            setCondition(target)
        }
    }

    fun cycleCondition(): EnvironmentalCondition {
        val entries = EnvironmentalCondition.entries
        val next = entries[(entries.indexOf(_weatherState.value.condition) + 1) % entries.size]
        setCondition(next)
        return next
    }

    fun setAutoCycle(enabled: Boolean) {
        _weatherState.update { it.copy(autoCycleEnabled = enabled) }
    }

    /**
     * Advances the weather simulation by [deltaSeconds], triggering periodic transitions
     * when [WeatherState.autoCycleEnabled] is active and decaying storm lightning flashes.
     */
    fun tickSimulation(deltaSeconds: Float) {
        val dt = deltaSeconds.coerceAtLeast(0f)
        if (dt <= 0f) return

        _weatherState.update { current ->
            var nextCondition = current.condition
            var nextShift = current.secondsUntilNextShift
            var nextTransitions = current.transitionCount
            var nextFlash = (current.lightningFlashAlpha - dt * 1.8f).coerceAtLeast(0f)

            if (current.autoCycleEnabled) {
                nextShift -= dt
                if (nextShift <= 0f) {
                    val entries = EnvironmentalCondition.entries
                    nextCondition = entries[(entries.indexOf(current.condition) + 1) % entries.size]
                    nextShift = shiftIntervalSeconds
                    nextTransitions += 1
                    if (nextCondition == EnvironmentalCondition.STORM) {
                        nextFlash = 0.55f
                    }
                }
            }

            if (nextCondition == EnvironmentalCondition.STORM && nextFlash == 0f && nextShift % 5f < dt) {
                nextFlash = 0.40f
            }

            current.copy(
                condition = nextCondition,
                intensity = intensityFor(nextCondition),
                windStrength = windFor(nextCondition),
                lightningFlashAlpha = nextFlash,
                secondsUntilNextShift = nextShift,
                transitionCount = nextTransitions
            )
        }
    }

    fun startSimulationLoop(scope: CoroutineScope) {
        if (simulationJob?.isActive == true) return
        simulationJob = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                tickSimulation(TICK_MS / 1000f)
            }
        }
    }

    fun stopSimulationLoop() {
        simulationJob?.cancel()
        simulationJob = null
    }

    private fun intensityFor(condition: EnvironmentalCondition): Float = when (condition) {
        EnvironmentalCondition.ASHFALL -> 0.55f
        EnvironmentalCondition.RAIN -> 0.80f
        EnvironmentalCondition.FOG -> 0.85f
        EnvironmentalCondition.STORM -> 1.0f
    }

    private fun windFor(condition: EnvironmentalCondition): Float = when (condition) {
        EnvironmentalCondition.ASHFALL -> 0.25f
        EnvironmentalCondition.RAIN -> 0.72f
        EnvironmentalCondition.FOG -> 0.18f
        EnvironmentalCondition.STORM -> 0.95f
    }

    companion object {
        const val DEFAULT_SHIFT_INTERVAL_SECONDS = 24f
        private const val TICK_MS = 250L
    }
}
