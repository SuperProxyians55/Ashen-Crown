package com.example

import com.example.data.model.GameCatalog
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.combat.BossCombatPattern
import com.example.ui.combat.BossPhase
import com.example.ui.combat.BossStateManager
import com.example.ui.combat.CombatEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BossStateManagerTest {

    @Test
    fun `initializes in phase one aggressive pattern and alternates timed defensive and aggressive cycles`() {
        val boss = GameCatalog.bosses.first() // Vaelor: 850 HP, 90 Poise
        val manager = BossStateManager(boss)
        val initial = manager.state.value

        assertEquals(BossPhase.PHASE_ONE, initial.phase)
        assertEquals(BossCombatPattern.AGGRESSIVE, initial.pattern)
        assertTrue(initial.isAggressivePattern)
        assertFalse(initial.isDefensivePattern)

        // Tick past initial aggressive window (5.5s) -> transitions to DEFENSIVE
        val defensive = manager.tick(6.0f, distanceToPlayerPx = 180f)
        assertEquals(BossCombatPattern.DEFENSIVE, defensive.pattern)
        assertTrue(defensive.isDefensivePattern)
        assertEquals(1, defensive.patternTransitionCount)

        // Tick past defensive window (3.8s) -> transitions back to AGGRESSIVE in Phase I
        val aggressiveAgain = manager.tick(4.0f, distanceToPlayerPx = 180f)
        assertEquals(BossCombatPattern.AGGRESSIVE, aggressiveAgain.pattern)
        assertTrue(aggressiveAgain.isAggressivePattern)
        assertEquals(2, aggressiveAgain.patternTransitionCount)
    }

    @Test
    fun `defensive pattern regenerates poise, mitigates light damage, and shatters on heavy hit`() {
        val boss = GameCatalog.bosses.first() // 850 HP, 90 Poise
        val manager = BossStateManager(boss)

        // Chip 30 poise while aggressive, then shift into defensive stance
        manager.applyDamage(rawDamage = 60f, poiseDamage = 30f)
        assertEquals(60f, manager.state.value.currentPoise, 0.01f)

        manager.transitionToPattern(BossCombatPattern.DEFENSIVE, "Manual defensive guard test")
        assertEquals(BossCombatPattern.DEFENSIVE, manager.state.value.pattern)

        // Ticking while defensive recovers poise cleanly without exceeding maxPoise
        manager.tick(1.0f, distanceToPlayerPx = 200f)
        assertEquals(66f, manager.state.value.currentPoise, 0.05f)

        // Light attack with pattern mitigation enabled is mitigated by 38%
        val lightOutcome = manager.applyDamage(
            rawDamage = 100f,
            poiseDamage = 10f,
            isHeavyOrCounter = false,
            applyPatternMitigation = true
        )
        assertEquals(62f, lightOutcome.effectiveDamage, 0.5f)
        assertEquals(38f, lightOutcome.mitigatedDamage, 0.5f)
        assertEquals(BossCombatPattern.DEFENSIVE, lightOutcome.state.pattern)

        // Heavy strike shatters defensive stance back to offensive pattern and bypasses mitigation
        val heavyOutcome = manager.applyDamage(
            rawDamage = 100f,
            poiseDamage = 15f,
            isHeavyOrCounter = true,
            applyPatternMitigation = true
        )
        assertEquals(100f, heavyOutcome.effectiveDamage, 0.01f)
        assertEquals(0f, heavyOutcome.mitigatedDamage, 0.01f)
        assertTrue(heavyOutcome.patternChanged)
        assertEquals(BossCombatPattern.AGGRESSIVE, heavyOutcome.state.pattern)
    }

    @Test
    fun `burst pressure shifts boss defensively while health thresholds escalate phases one two three`() {
        val boss = GameCatalog.bosses.first() // 850 HP, 90 Poise
        val manager = BossStateManager(boss)

        // 4 consecutive light hits under aggressive stance trigger reactive DEFENSIVE shift
        repeat(3) {
            manager.applyDamage(rawDamage = 30f, poiseDamage = 5f)
            assertEquals(BossCombatPattern.AGGRESSIVE, manager.state.value.pattern)
        }
        val fourth = manager.applyDamage(rawDamage = 30f, poiseDamage = 5f)
        assertTrue(fourth.patternChanged)
        assertEquals(BossCombatPattern.DEFENSIVE, fourth.state.pattern)

        // Dropping HP <= 50% (<= 425) triggers PHASE_TWO and ENRAGED_ASSAULT
        val phaseTwoOutcome = manager.applyDamage(rawDamage = 330f, poiseDamage = 10f)
        assertTrue(phaseTwoOutcome.phaseChanged)
        assertEquals(BossPhase.PHASE_TWO, phaseTwoOutcome.state.phase)
        assertTrue(phaseTwoOutcome.state.isPhaseTwo)
        assertEquals(BossCombatPattern.ENRAGED_ASSAULT, phaseTwoOutcome.state.pattern)

        // Dropping HP <= 25% (<= 212.5) triggers PHASE_THREE
        val phaseThreeOutcome = manager.applyDamage(rawDamage = 220f, poiseDamage = 10f)
        assertTrue(phaseThreeOutcome.phaseChanged)
        assertEquals(BossPhase.PHASE_THREE, phaseThreeOutcome.state.phase)
        assertTrue(phaseThreeOutcome.state.isPhaseThree)
        assertEquals(BossCombatPattern.ENRAGED_ASSAULT, phaseThreeOutcome.state.pattern)

        // Breaking remaining poise triggers STAGGERED, and recover restores ENRAGED_ASSAULT
        val staggerOutcome = manager.applyDamage(rawDamage = 20f, poiseDamage = 80f)
        assertTrue(staggerOutcome.staggeredNow)
        assertEquals(BossCombatPattern.STAGGERED, staggerOutcome.state.pattern)

        val recovered = manager.recoverFromStagger()
        assertFalse(recovered.isStaggered)
        assertEquals(BossCombatPattern.ENRAGED_ASSAULT, recovered.pattern)
    }

    @Test
    fun `combatEngine alternates boss aggressive and defensive patterns over battle duration`() {
        val boss = GameCatalog.bosses.first()
        val profile = UserProfile(userId = "bsm_engine_uid")
        var state = CombatEngine.createInitialState(
            profile = profile,
            boss = boss,
            weather = WeatherType.ASHFALL,
            hasPhantomAlly = false
        )

        assertEquals(BossPhase.PHASE_ONE, state.bossPhase)
        assertEquals(BossCombatPattern.AGGRESSIVE, state.bossPattern)

        // Advance simulation 6.0 seconds using small valid stepCombat slices -> switches to DEFENSIVE
        repeat(120) {
            state = CombatEngine.stepCombat(state, 0.05f, profile, boss, WeatherType.ASHFALL)
        }
        assertEquals(BossCombatPattern.DEFENSIVE, state.bossPattern)

        // Advance another 4.0 seconds -> switches back to AGGRESSIVE
        repeat(80) {
            state = CombatEngine.stepCombat(state, 0.05f, profile, boss, WeatherType.ASHFALL)
        }
        assertEquals(BossCombatPattern.AGGRESSIVE, state.bossPattern)
    }
}
