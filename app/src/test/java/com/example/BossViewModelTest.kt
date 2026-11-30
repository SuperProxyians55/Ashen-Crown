package com.example

import com.example.data.model.GameCatalog
import com.example.ui.combat.BossAIState
import com.example.ui.viewmodel.BossViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BossViewModelTest {

    @Test
    fun `applyPlayerAttack updates HP, triggers phase two, stagger, and defeat`() {
        val boss = GameCatalog.bosses.first() // Vaelor: 850 HP, 90 Poise
        val vm = BossViewModel()
        vm.initializeEncounter(boss)

        assertEquals(boss.maxHp.toFloat(), vm.bossState.value.currentHp, 0.01f)
        assertFalse(vm.bossState.value.isPhaseTwo)
        assertFalse(vm.bossState.value.isDefeated)

        // Strike once for 200 dmg, 50 poise -> still Phase I
        vm.applyPlayerAttack(damage = 200f, poiseDamage = 50f)
        assertEquals(650f, vm.bossState.value.currentHp, 0.01f)
        assertEquals(40f, vm.bossState.value.currentPoise, 0.01f)
        assertEquals(200f, vm.bossState.value.lastDamageTaken, 0.01f)
        assertFalse(vm.bossState.value.isPhaseTwo)
        assertFalse(vm.bossState.value.isStaggered)

        // Second strike drops HP <= 50% (400 <= 425) and breaks poise (40 - 45 <= 0)
        vm.applyPlayerAttack(damage = 250f, poiseDamage = 45f)
        assertEquals(400f, vm.bossState.value.currentHp, 0.01f)
        assertTrue(vm.bossState.value.isPhaseTwo)
        assertTrue(vm.bossState.value.isStaggered)

        vm.recoverPoise()
        assertFalse(vm.bossState.value.isStaggered)

        // Fatal blow reduces HP to 0 and triggers defeat state
        vm.applyPlayerAttack(damage = 999f, poiseDamage = 30f)
        val defeatedState = vm.bossState.value
        assertEquals(0f, defeatedState.currentHp, 0.01f)
        assertEquals(0f, defeatedState.healthProgress, 0.001f)
        assertTrue(defeatedState.isDefeated)
        assertFalse(defeatedState.isStaggered)
        assertEquals("SLAIN", defeatedState.statusLabel)

        // Further attacks after defeat are ignored
        vm.applyPlayerAttack(damage = 100f)
        assertEquals(3, vm.bossState.value.hitsTaken)
    }

    @Test
    fun `syncFromCombatState tracks CombatEngine deltas and defeat transition`() {
        val boss = GameCatalog.bosses[1] // Seraphina: 1150 HP
        val vm = BossViewModel()
        vm.initializeEncounter(boss)

        vm.syncFromCombatState(
            boss = boss,
            bossHp = 500f,
            bossMaxHp = 1150f,
            bossPoise = 20f,
            bossMaxPoise = 75f,
            bossAiState = BossAIState.APPROACH,
            isPhaseTwo = true
        )
        assertEquals(650f, vm.bossState.value.lastDamageTaken, 0.01f)
        assertEquals(1, vm.bossState.value.hitsTaken)
        assertTrue(vm.bossState.value.isPhaseTwo)
        assertFalse(vm.bossState.value.isDefeated)

        vm.syncFromCombatState(
            boss = boss,
            bossHp = 0f,
            bossMaxHp = 1150f,
            bossPoise = 0f,
            bossMaxPoise = 75f,
            bossAiState = BossAIState.DEFEATED,
            isPhaseTwo = true
        )
        assertTrue(vm.bossState.value.isDefeated)
        assertEquals(0f, vm.bossState.value.currentHp, 0.01f)
    }
}
