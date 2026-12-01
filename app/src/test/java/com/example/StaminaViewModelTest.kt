package com.example

import com.example.data.model.OriginClass
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.example.data.model.WeatherType
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaminaViewModelTest {

    private fun testProfile(
        origin: OriginClass = OriginClass.VANGUARD,
        weapon: WeaponType = WeaponType.TWIN_DAGGERS,
        skills: List<String> = emptyList()
    ) = UserProfile(
        userId = "test_uid",
        knightName = "Test Knight",
        originClass = origin.name,
        weaponType = weapon.name,
        unlockedSkills = skills
    )

    @Test
    fun `consumeStamina deducts weapon-scaled cost and starts regen delay`() {
        val vm = StaminaViewModel()
        val profile = testProfile(origin = OriginClass.VANGUARD, weapon = WeaponType.TWIN_DAGGERS)
        vm.resetForEncounter(profile, WeatherType.BLOOD_GALE)

        val initial = vm.staminaState.value
        assertEquals(110f, initial.maxStamina, 0.01f)
        assertEquals(110f, initial.currentStamina, 0.01f)

        val expectedCost = 15f * WeaponType.TWIN_DAGGERS.staminaCostFactor
        assertTrue(vm.consumeStamina(CombatActionType.LIGHT_ATTACK))

        val afterAttack = vm.staminaState.value
        assertEquals(110f - expectedCost, afterAttack.currentStamina, 0.05f)
        assertEquals(CombatActionType.LIGHT_ATTACK.regenDelaySeconds, afterAttack.regenDelayRemaining, 0.01f)
    }

    @Test
    fun `stamina regenerates after delay expires and pauses while attacking`() {
        val vm = StaminaViewModel()
        val profile = testProfile(origin = OriginClass.VANGUARD, weapon = WeaponType.GREATSWORD)
        vm.resetForEncounter(profile, WeatherType.BLOOD_GALE)

        assertTrue(vm.consumeStamina(CombatActionType.HEAVY_ATTACK))
        val afterHeavy = vm.staminaState.value.currentStamina

        // Still inside regen delay (0.80s) -> stamina should not increase yet
        vm.tick(0.40f)
        assertEquals(afterHeavy, vm.staminaState.value.currentStamina, 0.01f)

        // Attacking suspends regen even after delay expires
        vm.setAttacking(true)
        vm.tick(0.60f)
        assertEquals(afterHeavy, vm.staminaState.value.currentStamina, 0.01f)

        // End attack -> stamina regenerates
        vm.setAttacking(false)
        vm.tick(1.0f)
        assertTrue(vm.staminaState.value.currentStamina > afterHeavy)
    }

    @Test
    fun `guarding reduces regeneration rate and exhaustion requires 25 percent recovery`() {
        val vm = StaminaViewModel()
        val profile = testProfile(origin = OriginClass.VANGUARD, weapon = WeaponType.GREATSWORD)
        vm.resetForEncounter(profile, WeatherType.BLIZZARD)

        // Drain stamina to exhaustion
        repeat(4) {
            vm.consumeStamina(CombatActionType.HEAVY_ATTACK)
        }
        // Final dodge or custom drain to hit 0
        vm.consumeStamina(CombatActionType.GUARD_BLOCK, customCost = 200f)
        assertTrue(vm.staminaState.value.isExhausted)
        assertFalse(vm.consumeStamina(CombatActionType.LIGHT_ATTACK))

        // Guarding slows regen
        vm.setGuardActive(true)
        val guardRegen = vm.staminaState.value.copy(regenDelayRemaining = 0f).effectiveRegenPerSecond
        vm.setGuardActive(false)
        val normalRegen = vm.staminaState.value.copy(regenDelayRemaining = 0f).effectiveRegenPerSecond
        assertTrue(guardRegen < normalRegen)

        // Tick past delay and past 25% recovery threshold
        vm.tick(1.5f)
        vm.tick(1.5f)
        assertFalse(vm.staminaState.value.isExhausted)
        assertTrue(vm.consumeStamina(CombatActionType.LIGHT_ATTACK))
    }

    @Test
    fun `attacking dodging and blocking all consume stamina and recover over time`() {
        val vm = StaminaViewModel()
        val profile = testProfile(origin = OriginClass.VANGUARD, weapon = WeaponType.GREATSWORD)
        vm.resetForEncounter(profile, WeatherType.ASHFALL)
        val maxStam = vm.staminaState.value.maxStamina

        // Attacking consumes stamina
        val atkCost = vm.staminaState.value.actionCost(CombatActionType.LIGHT_ATTACK)
        assertTrue(vm.consumeStamina(CombatActionType.LIGHT_ATTACK))
        assertEquals(maxStam - atkCost, vm.staminaState.value.currentStamina, 0.05f)

        // Dodging consumes stamina
        val afterAtk = vm.staminaState.value.currentStamina
        val dodgeCost = vm.staminaState.value.actionCost(CombatActionType.DODGE_ROLL)
        assertTrue(vm.consumeStamina(CombatActionType.DODGE_ROLL))
        assertEquals(afterAtk - dodgeCost, vm.staminaState.value.currentStamina, 0.05f)

        // Blocking a strike consumes stamina
        val afterDodge = vm.staminaState.value.currentStamina
        val blockCost = vm.staminaState.value.actionCost(CombatActionType.GUARD_BLOCK)
        assertTrue(vm.consumeStamina(CombatActionType.GUARD_BLOCK))
        assertEquals(afterDodge - blockCost, vm.staminaState.value.currentStamina, 0.05f)

        // Stamina recovers over time once regen delay expires
        val afterBlock = vm.staminaState.value.currentStamina
        vm.tick(1.0f)
        assertTrue(vm.staminaState.value.currentStamina > afterBlock)
        vm.tick(4.0f)
        assertEquals(maxStam, vm.staminaState.value.currentStamina, 0.05f)
    }

    @Test
    fun `combatEngine blocking consumes stamina sets regen delay and breaks guard on depletion`() {
        val profile = testProfile(origin = OriginClass.VANGUARD, weapon = WeaponType.GREATSWORD)
        val boss = com.example.data.model.GameCatalog.bosses.first()
        val base = com.example.ui.combat.CombatEngine.createInitialState(
            profile = profile,
            boss = boss,
            weather = WeatherType.ASHFALL,
            hasPhantomAlly = false
        ).copy(
            playerX = 480f,
            bossX = 580f,
            bossState = com.example.ui.combat.BossAIState.STRIKE,
            bossTimer = 0.20f,
            bossHitApplied = false
        )

        // Guard and let timing parry window expire so strike is blocked rather than parried
        var guarded = com.example.ui.combat.CombatEngine.setGuard(base, true).copy(parryWindowTimer = 0f)
        val beforeBlockStam = guarded.playerStamina
        guarded = com.example.ui.combat.CombatEngine.stepCombat(guarded, 0.05f, profile, boss, WeatherType.ASHFALL)

        assertEquals(beforeBlockStam - 22f, guarded.playerStamina, 0.05f)
        assertTrue(guarded.staminaRegenDelay > 0f)
        assertTrue(guarded.floatingTexts.any { it.textType == com.example.ui.combat.CombatTextType.BLOCKED })

        // Advance time until stamina recovers above beforeBlockStam - 22f
        val postBlockStam = guarded.playerStamina
        repeat(20) {
            guarded = com.example.ui.combat.CombatEngine.stepCombat(guarded, 0.05f, profile, boss, WeatherType.ASHFALL)
        }
        assertTrue(guarded.playerStamina > postBlockStam)

        // Blocking with low stamina triggers GUARD BROKEN! and drops guard
        val lowStamGuard = com.example.ui.combat.CombatEngine.setGuard(
            base.copy(playerStamina = 10f),
            true
        ).copy(parryWindowTimer = 0f)
        val broken = com.example.ui.combat.CombatEngine.stepCombat(lowStamGuard, 0.05f, profile, boss, WeatherType.ASHFALL)
        assertEquals(0f, broken.playerStamina, 0.01f)
        assertFalse(broken.isHoldingGuard)
        assertEquals(com.example.ui.combat.PlayerActionState.HIT_STUN, broken.actionState)
        assertTrue(broken.floatingTexts.any { it.text == "GUARD BROKEN!" })
    }
}
