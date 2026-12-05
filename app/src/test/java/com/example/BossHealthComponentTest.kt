package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.data.model.GameCatalog
import com.example.ui.combat.BossHealthComponent
import com.example.ui.theme.AshenCrownTheme
import com.example.ui.viewmodel.BossViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BossHealthComponentTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `boss health bar reacts to player attacks and renders defeat state`() {
        val boss = GameCatalog.bosses.first()
        val bossViewModel = BossViewModel().apply {
            initializeEncounter(boss)
        }
        var defeatCallbackTriggered = false

        composeRule.setContent {
            AshenCrownTheme {
                BossHealthComponent(
                    bossViewModel = bossViewModel,
                    showDefeatBanner = true,
                    onBossDefeated = { defeatCallbackTriggered = true }
                )
            }
        }

        composeRule.onNodeWithTag("boss_health_component").assertIsDisplayed()
        composeRule.onNodeWithTag("boss_hp_text").assertTextContains("850 / 850")
        composeRule.onNodeWithTag("boss_pattern_badge").assertTextContains("AGGRESSIVE", substring = true)
        composeRule.onNodeWithTag("boss_defeat_banner").assertDoesNotExist()

        // Switch boss to Defensive pattern and confirm HUD reflects tactical shift
        composeRule.runOnIdle {
            bossViewModel.forcePattern(com.example.ui.combat.BossCombatPattern.DEFENSIVE, "Shield Wall")
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("boss_pattern_badge").assertTextContains("DEFENSIVE", substring = true)

        // Player lands an attack
        composeRule.runOnIdle {
            bossViewModel.applyPlayerAttack(damage = 300f, poiseDamage = 40f)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("boss_hp_text").assertTextContains("550 / 850")
        composeRule.onNodeWithTag("boss_last_damage").assertTextContains("-300 DMG")

        // Player lands lethal finishing blow -> triggers defeat state & banner
        composeRule.runOnIdle {
            bossViewModel.applyPlayerAttack(damage = 600f, poiseDamage = 50f)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("boss_hp_text").assertTextContains("0 / 850")
        composeRule.onNodeWithTag("boss_defeat_banner").assertIsDisplayed()
        assertTrue(defeatCallbackTriggered)
    }
}
