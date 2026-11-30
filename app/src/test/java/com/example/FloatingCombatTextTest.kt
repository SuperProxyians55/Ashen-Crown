package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.data.model.GameCatalog
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.combat.CombatEngine
import com.example.ui.combat.CombatTextType
import com.example.ui.combat.FloatingCombatTextOverlay
import com.example.ui.combat.FloatingDamageText
import com.example.ui.combat.PlayerActionState
import com.example.ui.theme.AshenCrownTheme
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
class FloatingCombatTextTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `floatingCombatTextOverlay renders normal damage critical hits and player damage`() {
        val testTexts = listOf(
            FloatingDamageText(
                id = 101L,
                x = 350f,
                y = 0.38f,
                text = "115",
                isCritical = false,
                isPlayerHit = false,
                textType = CombatTextType.DAMAGE
            ),
            FloatingDamageText(
                id = 102L,
                x = 650f,
                y = 0.32f,
                text = "CRIT! 285",
                isCritical = true,
                isPlayerHit = false,
                textType = CombatTextType.CRITICAL_HIT
            ),
            FloatingDamageText(
                id = 103L,
                x = 220f,
                y = 0.48f,
                text = "-52 HP",
                isCritical = false,
                isPlayerHit = true,
                textType = CombatTextType.PLAYER_HIT
            )
        )

        composeRule.setContent {
            AshenCrownTheme {
                FloatingCombatTextOverlay(
                    floatingTexts = testTexts,
                    arenaWidth = 1000f
                )
            }
        }

        // Overlay root container
        composeRule.onNodeWithTag("floating_combat_text_overlay").assertIsDisplayed()

        // Normal damage badge
        composeRule.onNodeWithTag("floating_text_damage").assertIsDisplayed()
        composeRule.onNodeWithTag("floating_text_damage").assertTextContains("115", substring = true)

        // Critical hit badge with distinct styling & CRIT text
        composeRule.onNodeWithTag("floating_text_crit").assertIsDisplayed()
        composeRule.onNodeWithTag("floating_text_crit").assertTextContains("CRIT! 285", substring = true)

        // Player damage badge
        composeRule.onNodeWithTag("floating_text_player_hit").assertIsDisplayed()
        composeRule.onNodeWithTag("floating_text_player_hit").assertTextContains("-52 HP", substring = true)
    }

    @Test
    fun `combatEngine attack connect generates critical hit floating combat text`() {
        val profile = UserProfile()
        val boss = GameCatalog.bosses.first()
        val initial = CombatEngine.createInitialState(profile, boss, WeatherType.ASHFALL, hasPhantomAlly = false)

        // Trigger heavy attack and place player within strike range
        val heavyState = CombatEngine.triggerHeavyAttack(initial, profile).copy(
            playerX = 640f,
            bossX = 700f,
            actionTimer = 0.28f, // progress ~ 50%
            attackDidConnect = false
        )

        val stepped = CombatEngine.stepCombat(
            current = heavyState,
            dtRaw = 0.016f,
            profile = profile,
            boss = boss,
            weather = WeatherType.ASHFALL
        )

        assertTrue("Attack connected successfully", stepped.attackDidConnect)
        assertTrue("Boss received damage", stepped.bossHp < initial.bossHp)

        val critText = stepped.floatingTexts.firstOrNull { it.isCritical }
        assertTrue("Floating text includes a critical hit", critText != null)
        assertEquals(CombatTextType.CRITICAL_HIT, critText?.textType)
        assertTrue(critText?.text?.startsWith("CRIT!") == true)
    }

    @Test
    fun `floating combat text advances upward trajectory and expires after duration`() {
        val profile = UserProfile()
        val boss = GameCatalog.bosses.first()
        val initial = CombatEngine.createInitialState(profile, boss, WeatherType.ASHFALL, hasPhantomAlly = false)

        val withText = CombatEngine.addFloatingText(
            state = initial,
            x = 500f,
            yNorm = 0.40f,
            text = "95",
            isCritical = false,
            isPlayerHit = false
        )
        val initialFt = withText.floatingTexts.first()
        assertEquals(0.40f, initialFt.y, 0.001f)

        // Step combat by 0.15s -> text moves upward (y decreases) and life decreases
        val stepped1 = CombatEngine.stepCombat(withText, dtRaw = 0.15f, profile, boss, WeatherType.ASHFALL)
        val updatedFt1 = stepped1.floatingTexts.first()
        assertTrue(updatedFt1.y < initialFt.y)
        assertTrue(updatedFt1.life < initialFt.life)

        // Step combat frames until lifetime expires -> expired text is pruned
        var stepped2 = stepped1
        repeat(30) {
            stepped2 = CombatEngine.stepCombat(stepped2, dtRaw = 0.05f, profile, boss, WeatherType.ASHFALL)
        }
        assertFalse("Expired floating texts are removed from active list", stepped2.floatingTexts.any { it.id == initialFt.id })
    }
}
