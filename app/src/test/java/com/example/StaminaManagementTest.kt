package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.screens.CombatScreen
import com.example.ui.theme.AshenCrownTheme
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StaminaManagementTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `combatScreen drill buttons consume stamina on attack dodge and block and recover over time`() {
        val staminaViewModel = StaminaViewModel().apply {
            resetForEncounter(UserProfile(), WeatherType.ASHFALL)
        }
        val initialStamina = staminaViewModel.staminaState.value.currentStamina

        composeRule.setContent {
            AshenCrownTheme {
                CombatScreen(
                    profile = UserProfile(),
                    activeWeather = WeatherType.ASHFALL,
                    openBeacons = emptyList(),
                    myBeacons = emptyList(),
                    staminaViewModel = staminaViewModel,
                    onCycleWeather = {},
                    onChallengeBoss = { _, _ -> },
                    onPostBeacon = {},
                    onJoinBeacon = {},
                    onDismissBeacon = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Freeze wall-clock auto-regen loop so Compose waitForIdle() doesn't race stamina recovery
        composeRule.runOnIdle {
            staminaViewModel.stopAutoRegenLoop()
        }

        composeRule.onNodeWithTag("combat_stamina_bar").performScrollTo().assertIsDisplayed()

        // Attack consumes stamina
        composeRule.onNodeWithTag("drill_light_attack").performScrollTo().performClick()
        composeRule.waitForIdle()
        val afterAttack = staminaViewModel.staminaState.value.currentStamina
        assertEquals(
            initialStamina - staminaViewModel.staminaState.value.actionCost(CombatActionType.LIGHT_ATTACK),
            afterAttack,
            0.05f
        )

        // Dodge consumes stamina
        composeRule.onNodeWithTag("drill_dodge").performScrollTo().performClick()
        composeRule.waitForIdle()
        val afterDodge = staminaViewModel.staminaState.value.currentStamina
        assertEquals(
            afterAttack - staminaViewModel.staminaState.value.actionCost(CombatActionType.DODGE_ROLL),
            afterDodge,
            0.05f
        )

        // Block consumes stamina
        composeRule.onNodeWithTag("drill_guard_block").performScrollTo().performClick()
        composeRule.waitForIdle()
        val afterBlock = staminaViewModel.staminaState.value.currentStamina
        assertEquals(
            afterDodge - staminaViewModel.staminaState.value.actionCost(CombatActionType.GUARD_BLOCK),
            afterBlock,
            0.05f
        )
        assertEquals(3, staminaViewModel.staminaState.value.totalActionsConsumed)

        // Guard toggle activates guard stance
        composeRule.onNodeWithTag("drill_guard_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(staminaViewModel.staminaState.value.isGuardActive)
        composeRule.onNodeWithTag("drill_guard_toggle").assertTextContains("Guarding", substring = true)
        composeRule.onNodeWithTag("drill_guard_toggle").performClick()
        composeRule.waitForIdle()

        // Advance simulation time -> stamina recovers over time
        composeRule.runOnIdle {
            staminaViewModel.tick(1.5f)
            staminaViewModel.tick(1.5f)
        }
        composeRule.waitForIdle()
        val recovered = staminaViewModel.staminaState.value.currentStamina
        assertTrue("Expected stamina ($recovered) to recover above ($afterBlock)", recovered > afterBlock)
    }
}
