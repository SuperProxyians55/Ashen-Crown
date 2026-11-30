package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BossDefinition
import com.example.data.model.GameCatalog
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.combat.CombatEngine
import com.example.ui.combat.CombatHudOverlay
import com.example.ui.combat.PlayerActionState
import com.example.ui.theme.AshenCrownTheme
import com.example.ui.combat.BossAIState
import com.example.ui.viewmodel.BossViewModel
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaState
import com.example.ui.viewmodel.StaminaViewModel
import com.example.weather.WeatherManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StaminaDashTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `dash consumes larger stamina than standard dodge and grants temporary invulnerability frames`() {
        val vm = StaminaViewModel()
        val profile = UserProfile()
        vm.resetForEncounter(profile, WeatherType.ASHFALL)

        val initialStamina = vm.staminaState.value.currentStamina
        assertEquals(110f, initialStamina, 0.01f)
        assertFalse(vm.staminaState.value.isInvulnerable)
        assertEquals(0f, vm.staminaState.value.iFrameRemaining, 0.01f)

        // Dash cost is higher than dodge roll (36f vs 20f)
        assertTrue(CombatActionType.DASH.baseStaminaCost > CombatActionType.DODGE_ROLL.baseStaminaCost)
        val dashCost = vm.staminaState.value.actionCost(CombatActionType.DASH)
        assertEquals(36f, dashCost, 0.01f)

        // Execute Dash
        val dashSuccess = vm.performDash()
        assertTrue(dashSuccess)

        val afterDashState = vm.staminaState.value
        assertEquals(initialStamina - 36f, afterDashState.currentStamina, 0.01f)
        assertTrue("Player should have active invulnerability frames", afterDashState.isInvulnerable)
        assertEquals(StaminaState.DEFAULT_DASH_IFRAME_DURATION, afterDashState.iFrameRemaining, 0.01f)
        assertTrue(afterDashState.lastActionLabel?.contains("Dash") == true)
        assertTrue(afterDashState.lastActionLabel?.contains("i-frames") == true)

        // Advance simulation partially (0.25s) -> still invulnerable
        vm.tick(0.25f)
        assertTrue("Player remains invulnerable during active i-frames window", vm.staminaState.value.isInvulnerable)
        assertEquals(StaminaState.DEFAULT_DASH_IFRAME_DURATION - 0.25f, vm.staminaState.value.iFrameRemaining, 0.01f)

        // Advance simulation past i-frame duration -> invulnerability expires
        vm.tick(0.40f)
        assertFalse("Invulnerability frames expire after the duration completes", vm.staminaState.value.isInvulnerable)
        assertEquals(0f, vm.staminaState.value.iFrameRemaining, 0.01f)
    }

    @Test
    fun `insufficient stamina rejects dash and does not grant invulnerability`() {
        val vm = StaminaViewModel()
        val profile = UserProfile()
        vm.resetForEncounter(profile, WeatherType.ASHFALL)

        // Drain stamina until less than 36f is remaining (e.g., 3 heavy attacks = 3 * 28 = 84 stamina used -> 26 remaining)
        assertTrue(vm.consumeStamina(CombatActionType.HEAVY_ATTACK))
        assertTrue(vm.consumeStamina(CombatActionType.HEAVY_ATTACK))
        assertTrue(vm.consumeStamina(CombatActionType.HEAVY_ATTACK))
        val remaining = vm.staminaState.value.currentStamina
        assertTrue(remaining < CombatActionType.DASH.baseStaminaCost)

        // Attempt to Dash with insufficient stamina
        val dashResult = vm.performDash()
        assertFalse("Dash must be rejected when stamina is insufficient", dashResult)
        assertFalse(vm.staminaState.value.isInvulnerable)
        assertEquals(0f, vm.staminaState.value.iFrameRemaining, 0.01f)
    }

    @Test
    fun `combatEngine triggerDash moves player and evades boss strikes during i-frames`() {
        val profile = UserProfile()
        val boss = GameCatalog.bosses.first()
        val initialState = CombatEngine.createInitialState(profile, boss, WeatherType.ASHFALL, hasPhantomAlly = false)

        val dashedState = CombatEngine.triggerDash(initialState, profile)
        assertEquals(PlayerActionState.DASH, dashedState.actionState)
        assertEquals(initialState.playerStamina - 36f, dashedState.playerStamina, 0.01f)
        assertTrue("CombatEngine state receives i-frame timer", dashedState.iFrameTimer > 0f)

        // Simulate boss striking the player while within strike range during Dash i-frames
        val strikeState = dashedState.copy(
            playerX = 200f,
            bossX = 220f,
            bossState = BossAIState.STRIKE,
            bossHitApplied = false,
            bossTimer = 0.2f
        )
        val steppedState = CombatEngine.stepCombat(
            current = strikeState,
            dtRaw = 0.016f,
            profile = profile,
            boss = boss,
            weather = WeatherType.ASHFALL
        )

        // Player took 0 HP damage and DASH EVADE! floating text was created
        assertEquals(initialState.playerMaxHp, steppedState.playerHp, 0.01f)
        assertTrue(steppedState.floatingTexts.any { it.text == "DASH EVADE!" })
    }

    @Test
    fun `combatHudOverlay dynamically displays invulnerability indicator when dashing`() {
        val staminaViewModel = StaminaViewModel().apply {
            resetForEncounter(UserProfile(), WeatherType.ASHFALL)
        }
        val boss = GameCatalog.bosses.first()
        val bossViewModel = BossViewModel().apply {
            initializeEncounter(boss)
        }
        val weatherManager = WeatherManager()

        composeRule.setContent {
            val weatherState = weatherManager.weatherState.collectAsStateWithLifecycle().value
            val staminaState = staminaViewModel.staminaState.collectAsStateWithLifecycle().value
            val comboState = staminaViewModel.comboState.collectAsStateWithLifecycle().value
            val bossState = bossViewModel.bossState.collectAsStateWithLifecycle().value
            AshenCrownTheme(weatherCondition = weatherState.condition) {
                CombatHudOverlay(
                    staminaViewModel = staminaViewModel,
                    bossViewModel = bossViewModel,
                    weatherState = weatherState,
                    playerHp = 250f,
                    playerMaxHp = 250f,
                    flaskCharges = 3,
                    combatEnded = false,
                    onExitArena = {},
                    onHealClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("combat_hud_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("STAMINA 110/110")

        // Trigger Dash action on StaminaViewModel
        composeRule.runOnIdle {
            staminaViewModel.performDash()
        }
        composeRule.waitForIdle()

        // Verify HUD displays invulnerable indicator and i-frames status in real time
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("INVULNERABLE", substring = true)
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("74/110", substring = true)
        composeRule.onNodeWithTag("hud_stamina_bar").assertIsDisplayed()

        // Advance past i-frames
        composeRule.runOnIdle {
            staminaViewModel.tick(0.60f)
        }
        composeRule.waitForIdle()
        assertFalse(staminaViewModel.staminaState.value.isInvulnerable)
    }
}
