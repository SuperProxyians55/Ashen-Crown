package com.example

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.example.data.model.OriginClass
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.example.data.model.WeatherType
import com.example.ui.combat.StaminaBarComponent
import com.example.ui.theme.AshenCrownTheme
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StaminaBarComponentTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `staminaBarComponent binds to StaminaViewModel and visualizes depletion delay and regeneration`() {
        val staminaViewModel = StaminaViewModel().apply {
            resetForEncounter(
                profile = UserProfile(
                    originClass = OriginClass.VANGUARD.name,
                    weaponType = WeaponType.GREATSWORD.name
                ),
                weather = WeatherType.ASHFALL
            )
        }

        composeRule.setContent {
            AshenCrownTheme {
                StaminaBarComponent(
                    staminaViewModel = staminaViewModel,
                    showActionDetails = true,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stamina_bar_component").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("STAMINA 110/110")
        composeRule.onNodeWithTag("hud_stamina_status").assertTextContains("READY")
        composeRule.onNodeWithTag("hud_stamina_bar").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo(current = 1.0f, range = 0f..1f)
            )
        )

        // Heavy attack depletes stamina and enters regen delay
        composeRule.runOnIdle {
            staminaViewModel.consumeStamina(CombatActionType.HEAVY_ATTACK)
        }
        composeRule.waitForIdle()
        val postHeavy = staminaViewModel.staminaState.value
        val postHeavyInt = postHeavy.currentStamina.toInt()
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("STAMINA $postHeavyInt/110")
        composeRule.onNodeWithTag("hud_stamina_status").assertTextContains("DELAY", substring = true)
        composeRule.onNodeWithTag("stamina_last_action").assertTextContains("Heavy Cleave", substring = true)
        composeRule.onNodeWithTag("hud_stamina_bar").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo,
                ProgressBarRangeInfo(current = postHeavy.progress, range = 0f..1f)
            )
        )

        // Tick past regen delay -> active regeneration rate displays and stamina climbs
        composeRule.runOnIdle {
            staminaViewModel.tick(1.0f)
        }
        composeRule.waitForIdle()
        val regenerating = staminaViewModel.staminaState.value
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("STAMINA ${regenerating.currentStamina.toInt()}/110")
        composeRule.onNodeWithTag("hud_stamina_status").assertTextContains("/s", substring = true)

        // Guarding lowers effective regen rate
        composeRule.runOnIdle {
            staminaViewModel.setGuardActive(true)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_stamina_status").assertTextContains("+10/s", substring = true)

        // Tick to full recovery -> returns to READY
        composeRule.runOnIdle {
            staminaViewModel.setGuardActive(false)
            staminaViewModel.tick(4.0f)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("STAMINA 110/110")
        composeRule.onNodeWithTag("hud_stamina_status").assertTextContains("READY")
    }

    @Test
    fun `staminaBarComponent displays exhaustion recovery threshold and dash invulnerability state`() {
        val staminaViewModel = StaminaViewModel().apply {
            resetForEncounter(UserProfile(), WeatherType.BLIZZARD)
        }

        composeRule.setContent {
            AshenCrownTheme {
                StaminaBarComponent(
                    staminaViewModel = staminaViewModel,
                    showActionDetails = true,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Dash triggers i-frames highlight
        composeRule.runOnIdle {
            staminaViewModel.performDash()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("INVULNERABLE", substring = true)
        composeRule.onNodeWithTag("hud_stamina_status").assertTextContains("I-FRAMES")

        // Deplete remaining stamina to trigger exhaustion threshold marker
        composeRule.runOnIdle {
            staminaViewModel.tick(1.5f)
            staminaViewModel.consumeStamina(CombatActionType.GUARD_BLOCK, customCost = 200f)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_stamina_text").assertTextContains("EXHAUSTED", substring = true)
        composeRule.onNodeWithTag("hud_stamina_status").assertTextContains("RECOVERING")
        composeRule.onNodeWithTag("stamina_exhausted_threshold", useUnmergedTree = true).assertIsDisplayed()

        // Recover past 25% threshold -> exhaustion clears
        composeRule.runOnIdle {
            staminaViewModel.tick(2.5f)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stamina_exhausted_threshold", useUnmergedTree = true).assertDoesNotExist()
    }
}
