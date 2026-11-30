package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.GameCatalog
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.combat.CombatHudOverlay
import com.example.ui.components.WeatherFilterOverlay
import com.example.ui.theme.AshenCrownTheme
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.MistCyan
import com.example.ui.theme.StormIndigo
import com.example.ui.theme.TarnishedGold
import com.example.ui.theme.colorSchemeForCondition
import com.example.ui.viewmodel.BossViewModel
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import com.example.weather.EnvironmentalCondition
import com.example.weather.WeatherManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherManagerAndHudTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `weatherManager simulates dynamic transitions across ashfall rain fog storm`() {
        val manager = WeatherManager(shiftIntervalSeconds = 10f)
        assertEquals(EnvironmentalCondition.ASHFALL, manager.weatherState.value.condition)
        assertEquals(WeatherType.ASHFALL, manager.weatherState.value.weatherType)

        // Advance simulation past interval -> Ashfall transitions to Rain
        manager.tickSimulation(10.1f)
        assertEquals(EnvironmentalCondition.RAIN, manager.weatherState.value.condition)
        assertEquals(WeatherType.BLOOD_GALE, manager.weatherState.value.weatherType)
        assertEquals(1, manager.weatherState.value.transitionCount)
        assertTrue(EnvironmentalCondition.RAIN.rainDensity > 0.5f)

        // Advance again -> Fog
        manager.tickSimulation(10.1f)
        assertEquals(EnvironmentalCondition.FOG, manager.weatherState.value.condition)
        assertEquals(WeatherType.BLIZZARD, manager.weatherState.value.weatherType)
        assertTrue(EnvironmentalCondition.FOG.fogDensity >= 0.85f)

        // Advance again -> Storm with lightning flash spike
        manager.tickSimulation(10.1f)
        assertEquals(EnvironmentalCondition.STORM, manager.weatherState.value.condition)
        assertEquals(WeatherType.THUNDERSTORM, manager.weatherState.value.weatherType)
        assertTrue(manager.weatherState.value.lightningFlashAlpha > 0f)

        // Disabling auto-cycle freezes automatic environmental transitions
        manager.setAutoCycle(false)
        manager.tickSimulation(25f)
        assertEquals(EnvironmentalCondition.STORM, manager.weatherState.value.condition)
    }

    @Test
    fun `theme color schemes adapt dynamically to weather conditions`() {
        val ashScheme = colorSchemeForCondition(EnvironmentalCondition.ASHFALL)
        val rainScheme = colorSchemeForCondition(EnvironmentalCondition.RAIN)
        val fogScheme = colorSchemeForCondition(EnvironmentalCondition.FOG)
        val stormScheme = colorSchemeForCondition(EnvironmentalCondition.STORM)

        assertEquals(TarnishedGold, ashScheme.primary)
        assertEquals(BrightEmber, ashScheme.secondary)
        assertEquals(CrimsonBlood, rainScheme.secondary)
        assertEquals(MistCyan, fogScheme.primary)
        assertEquals(StormIndigo, stormScheme.primary)
        assertNotEquals(ashScheme.surface, fogScheme.surface)
        assertNotEquals(rainScheme.surface, stormScheme.surface)
    }

    @Test
    fun `combatHudOverlay updates combo multipliers stamina bars and weather in real time`() {
        val staminaViewModel = StaminaViewModel().apply {
            resetForEncounter(UserProfile(), WeatherType.ASHFALL)
        }
        val initialStaminaInt = staminaViewModel.staminaState.value.currentStamina.toInt()
        val boss = GameCatalog.bosses.first()
        val bossViewModel = BossViewModel().apply {
            initializeEncounter(boss)
        }
        val weatherManager = WeatherManager()

        composeRule.setContent {
            val weatherState = weatherManager.weatherState.collectAsStateWithLifecycle().value
            AshenCrownTheme(weatherCondition = weatherState.condition) {
                WeatherFilterOverlay(weatherState = weatherState)
                CombatHudOverlay(
                    staminaViewModel = staminaViewModel,
                    bossViewModel = bossViewModel,
                    weatherState = weatherState,
                    playerHp = 240f,
                    playerMaxHp = 260f,
                    flaskCharges = 3,
                    combatEnded = false,
                    onExitArena = {},
                    onHealClick = {}
                )
            }
        }

        // Initial idle state
        composeRule.onNodeWithTag("combat_hud_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_weather_pill").assertTextContains("Ashfall")
        composeRule.onNodeWithTag("arena_combo_pill").assertTextContains("1.00x COMBO")
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("STAMINA $initialStaminaInt/$initialStaminaInt")
        composeRule.onNodeWithTag("hud_stamina_bar").assertIsDisplayed()

        // Perform combo chain: Light -> Light -> Heavy (Ashen Cleave) & shift weather to Storm
        var afterComboStaminaInt = initialStaminaInt
        composeRule.runOnIdle {
            staminaViewModel.performComboAttack(CombatActionType.LIGHT_ATTACK)
            staminaViewModel.performComboAttack(CombatActionType.LIGHT_ATTACK)
            staminaViewModel.performComboAttack(CombatActionType.HEAVY_ATTACK)
            afterComboStaminaInt = staminaViewModel.staminaState.value.currentStamina.toInt()
            bossViewModel.applyPlayerAttack(damage = 195f, poiseDamage = 35f)
            weatherManager.setCondition(EnvironmentalCondition.STORM)
        }
        composeRule.waitForIdle()
        assertTrue(afterComboStaminaInt < initialStaminaInt)

        // Verify live updates across HUD overlay
        composeRule.onNodeWithTag("hud_weather_pill").assertTextContains("Storm", substring = true)
        composeRule.onNodeWithTag("arena_combo_pill").assertTextContains("1.91x COMBO", substring = true)
        composeRule.onNodeWithTag("arena_combo_pill").assertTextContains("Ashen Cleave", substring = true)
        composeRule.onNodeWithTag("hud_combo_status").assertTextContains("HIT x3", substring = true)
        composeRule.onNodeWithTag("hud_combo_status").assertTextContains("Ashen Cleave", substring = true)
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("$afterComboStaminaInt/$initialStaminaInt", substring = true)
        composeRule.onNodeWithTag("boss_hp_text").assertTextContains("655 / 850", substring = true)

        // Tick stamina regeneration past regen delay and verify bar text recovers in real time
        var recoveredStaminaInt = afterComboStaminaInt
        composeRule.runOnIdle {
            staminaViewModel.tick(1.0f)
            staminaViewModel.tick(0.5f)
            recoveredStaminaInt = staminaViewModel.staminaState.value.currentStamina.toInt()
        }
        composeRule.waitForIdle()
        assertTrue(recoveredStaminaInt > afterComboStaminaInt)
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("$recoveredStaminaInt/$initialStaminaInt", substring = true)
    }
}
