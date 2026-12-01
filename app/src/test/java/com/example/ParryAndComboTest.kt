package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.data.model.GameCatalog
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.combat.BossAIState
import com.example.ui.combat.CombatEngine
import com.example.ui.combat.CombatHudOverlay
import com.example.ui.combat.CombatTextType
import com.example.ui.combat.PlayerActionState
import com.example.ui.theme.AshenCrownTheme
import com.example.ui.viewmodel.BossViewModel
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import com.example.weather.WeatherState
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
class ParryAndComboTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val profile = UserProfile()
    private val boss = GameCatalog.bosses.first()

    @Test
    fun `timed parry triggers PARRY_DEFLECT animation opens counter window and staggers boss`() {
        val base = CombatEngine.createInitialState(profile, boss, WeatherType.ASHFALL, hasPhantomAlly = false)
            .copy(
                playerX = 480f,
                bossX = 590f,
                bossState = BossAIState.STRIKE,
                bossTimer = 0.20f,
                bossHitApplied = false
            )

        val stanced = CombatEngine.triggerParry(base, profile)
        assertEquals(PlayerActionState.PARRY_STANCE, stanced.actionState)
        assertTrue(stanced.parryWindowTimer > 0f)

        val deflected = CombatEngine.stepCombat(stanced, 0.05f, profile, boss, WeatherType.ASHFALL)
        assertEquals(PlayerActionState.PARRY_DEFLECT, deflected.actionState)
        assertEquals(1, deflected.parriesLanded)
        assertTrue(deflected.counterWindowTimer > 1.5f)
        assertTrue(deflected.parryImpactFlash > 0f)
        assertEquals(deflected.playerMaxHp, deflected.playerHp, 0.01f)
        assertTrue(deflected.bossState == BossAIState.RECOVERY || deflected.bossState == BossAIState.STAGGERED)
        assertTrue(deflected.floatingTexts.any { it.textType == CombatTextType.PARRY && it.text.contains("PARRY") })
        assertTrue(deflected.floatingTexts.any { it.text.contains("COUNTER READY") })
    }

    @Test
    fun `mistimed parry whose active window expires takes full damage`() {
        val base = CombatEngine.createInitialState(profile, boss, WeatherType.ASHFALL, hasPhantomAlly = false)
            .copy(
                playerX = 480f,
                bossX = 590f,
                bossState = BossAIState.WINDUP,
                bossTimer = 0.25f,
                bossHitApplied = false
            )

        var state = CombatEngine.triggerParry(base, profile)
        assertEquals(PlayerActionState.PARRY_STANCE, state.actionState)

        // Step past the 0.22f active parry window before boss strike lands
        repeat(8) {
            state = CombatEngine.stepCombat(state, 0.05f, profile, boss, WeatherType.ASHFALL)
        }

        assertEquals(0, state.parriesLanded)
        assertEquals(0f, state.counterWindowTimer, 0.001f)
        assertTrue(state.playerHp < state.playerMaxHp)
    }

    @Test
    fun `critical counter attack chains from PARRY_DEFLECT and deals amplified counter crit damage`() {
        val base = CombatEngine.createInitialState(profile, boss, WeatherType.ASHFALL, hasPhantomAlly = false)
            .copy(
                playerX = 500f,
                bossX = 595f,
                bossState = BossAIState.STRIKE,
                bossTimer = 0.20f,
                bossHitApplied = false
            )

        // Normal light attack baseline damage
        var normal = CombatEngine.triggerLightAttack(base.copy(bossState = BossAIState.APPROACH, bossTimer = 2.0f), profile)
        repeat(6) {
            normal = CombatEngine.stepCombat(normal, 0.05f, profile, boss, WeatherType.ASHFALL)
        }
        val normalDamage = normal.bossMaxHp - normal.bossHp

        // Timed parry -> immediate counter light attack during PARRY_DEFLECT
        val parried = CombatEngine.stepCombat(
            CombatEngine.triggerParry(base, profile),
            0.05f,
            profile,
            boss,
            WeatherType.ASHFALL
        )
        assertEquals(PlayerActionState.PARRY_DEFLECT, parried.actionState)
        assertTrue(parried.counterWindowTimer > 0f)

        var countered = CombatEngine.triggerLightAttack(parried, profile)
        assertEquals(PlayerActionState.LIGHT_ATTACK, countered.actionState)
        repeat(6) {
            countered = CombatEngine.stepCombat(countered, 0.05f, profile, boss, WeatherType.ASHFALL)
        }
        val counterDamage = countered.bossMaxHp - countered.bossHp

        assertEquals(1, countered.countersLanded)
        assertEquals(0f, countered.counterWindowTimer, 0.001f)
        assertTrue(
            "Expected counter damage ($counterDamage) > 2x normal damage ($normalDamage)",
            counterDamage > normalDamage * 2f
        )
        assertTrue(countered.floatingTexts.any { it.textType == CombatTextType.CRITICAL_HIT && it.text.startsWith("COUNTER CRIT!") })
    }

    @Test
    fun `combo multiplier increases only on landed consecutive unharmed hits and resets on damage`() {
        // 1) Whiffed attack out of range does NOT advance consecutive hits or multiplier
        var whiffState = CombatEngine.createInitialState(profile, boss, WeatherType.ASHFALL, hasPhantomAlly = false)
            .copy(playerX = 120f, bossX = 880f, bossState = BossAIState.APPROACH, bossTimer = 5f)
        whiffState = CombatEngine.triggerLightAttack(whiffState, profile)
        repeat(7) {
            whiffState = CombatEngine.stepCombat(whiffState, 0.05f, profile, boss, WeatherType.ASHFALL)
        }
        assertEquals(0, whiffState.consecutiveHits)
        assertEquals(0, whiffState.successfulHitCounter)
        assertEquals(1.0f, whiffState.comboMultiplier, 0.001f)

        // 2) Landed hits in range increase consecutiveHits and multiplier
        var hitState = CombatEngine.createInitialState(profile, boss, WeatherType.ASHFALL, hasPhantomAlly = false)
            .copy(playerX = 500f, bossX = 590f, bossState = BossAIState.RECOVERY, bossTimer = 4f)
        hitState = CombatEngine.triggerLightAttack(hitState, profile)
        repeat(7) {
            hitState = CombatEngine.stepCombat(hitState, 0.05f, profile, boss, WeatherType.ASHFALL)
        }
        assertEquals(1, hitState.consecutiveHits)
        assertTrue(hitState.comboMultiplier > 1.0f)
        val firstHitDamage = hitState.bossMaxHp - hitState.bossHp
        val hpBeforeSecondHit = hitState.bossHp

        hitState = CombatEngine.triggerLightAttack(hitState, profile)
        repeat(7) {
            hitState = CombatEngine.stepCombat(hitState, 0.05f, profile, boss, WeatherType.ASHFALL)
        }
        assertEquals(2, hitState.consecutiveHits)
        assertTrue(hitState.comboMultiplier > 1.25f)
        val secondHitDamage = hpBeforeSecondHit - hitState.bossHp
        assertTrue(
            "Second unharmed hit ($secondHitDamage) should deal more than first hit ($firstHitDamage)",
            secondHitDamage > firstHitDamage
        )

        // 3) Taking damage breaks the streak and resets multiplier back to 1.0x
        val hitByBoss = hitState.copy(
            bossState = BossAIState.STRIKE,
            bossTimer = 0.2f,
            bossHitApplied = false,
            iFrameTimer = 0f,
            parryWindowTimer = 0f
        )
        val damaged = CombatEngine.stepCombat(hitByBoss, 0.05f, profile, boss, WeatherType.ASHFALL)
        assertTrue(damaged.playerHp < hitState.playerHp)
        assertEquals(0, damaged.consecutiveHits)
        assertEquals(1.0f, damaged.comboMultiplier, 0.001f)
    }

    @Test
    fun `staminaViewModel records unharmed hits and resets combo when taking damage`() {
        val vm = StaminaViewModel().apply {
            resetForEncounter(profile, WeatherType.ASHFALL)
        }
        vm.recordSuccessfulHit(CombatActionType.LIGHT_ATTACK)
        vm.recordSuccessfulHit(CombatActionType.LIGHT_ATTACK)
        vm.recordSuccessfulHit(CombatActionType.HEAVY_ATTACK, isCounterAttack = true)

        val active = vm.comboState.value
        assertEquals(3, active.consecutiveHits)
        assertTrue(active.damageMultiplier > 1.8f)
        assertFalse(active.wasBrokenByDamage)

        vm.onDamageTaken()
        val broken = vm.comboState.value
        assertEquals(0, broken.consecutiveHits)
        assertEquals(1.0f, broken.damageMultiplier, 0.001f)
        assertTrue(broken.wasBrokenByDamage)
        assertTrue(broken.peakHitCount >= 3)
    }

    @Test
    fun `combatHudOverlay displays counter window banner and unharmed hit streak`() {
        val staminaViewModel = StaminaViewModel().apply {
            resetForEncounter(profile, WeatherType.ASHFALL)
            recordSuccessfulHit(CombatActionType.LIGHT_ATTACK)
            recordSuccessfulHit(CombatActionType.HEAVY_ATTACK)
        }
        val bossViewModel = BossViewModel().apply {
            initializeEncounter(boss)
        }

        composeRule.setContent {
            AshenCrownTheme {
                CombatHudOverlay(
                    staminaViewModel = staminaViewModel,
                    bossViewModel = bossViewModel,
                    weatherState = WeatherState(),
                    playerHp = 220f,
                    playerMaxHp = 240f,
                    flaskCharges = 3,
                    combatEnded = false,
                    onExitArena = {},
                    onHealClick = {},
                    counterWindowRemaining = 1.8f,
                    counterWindowDuration = 2.2f,
                    parryWindowActive = true
                )
            }
        }

        composeRule.onNodeWithTag("hud_counter_window").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_counter_window").assertTextContains("RIPOSTE READY", substring = true)
        composeRule.onNodeWithTag("hud_combo_status").assertTextContains("HIT x2 UNHARMED", substring = true)
    }
}
