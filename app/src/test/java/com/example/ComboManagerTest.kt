package com.example

import com.example.data.model.OriginClass
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.example.data.model.WeatherType
import com.example.ui.combat.ComboManager
import com.example.ui.combat.ComboPattern
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComboManagerTest {

    private fun testProfile(
        weapon: WeaponType = WeaponType.TWIN_DAGGERS,
        skills: List<String> = emptyList(),
        maxStaminaBonus: Long = 0L
    ) = UserProfile(
        userId = "combo_test_uid",
        knightName = "Ashborne",
        originClass = OriginClass.VANGUARD.name,
        weaponType = weapon.name,
        maxStaminaBonus = maxStaminaBonus,
        unlockedSkills = skills
    )

    @Test
    fun `combo chain consumes stamina and detects Ashen Cleave pattern`() {
        val vm = StaminaViewModel()
        val profile = testProfile(weapon = WeaponType.TWIN_DAGGERS)
        vm.resetForEncounter(profile, WeatherType.ASHFALL)

        val initialStamina = vm.staminaState.value.currentStamina
        val lightCost = 15f * WeaponType.TWIN_DAGGERS.staminaCostFactor
        val heavyCost = 28f * WeaponType.TWIN_DAGGERS.staminaCostFactor

        assertTrue(vm.performComboAttack(CombatActionType.LIGHT_ATTACK))
        assertEquals(1.00f, vm.comboState.value.damageMultiplier, 0.01f)
        assertEquals("L", vm.comboState.value.sequenceNotation())

        assertTrue(vm.performComboAttack(CombatActionType.LIGHT_ATTACK))
        assertEquals(1.22f, vm.comboState.value.damageMultiplier, 0.01f)

        assertTrue(vm.performComboAttack(CombatActionType.HEAVY_ATTACK))
        val combo = vm.comboState.value
        assertEquals(3, combo.hitCount)
        assertEquals("L → L → H", combo.sequenceNotation())
        assertEquals(ComboPattern.ASHEN_CLEAVE.displayName, combo.activeChainName)
        // 1.00 + 0.22 (2nd light) + 0.34 (3rd heavy) + 0.35 (Ashen Cleave bonus) = 1.91x
        assertEquals(1.91f, combo.damageMultiplier, 0.01f)

        val expectedRemainingStamina = initialStamina - (lightCost * 2f + heavyCost)
        assertEquals(expectedRemainingStamina, vm.staminaState.value.currentStamina, 0.1f)
    }

    @Test
    fun `combo rejects extension when stamina is exhausted or insufficient`() {
        val vm = StaminaViewModel()
        val profile = testProfile(weapon = WeaponType.GREATSWORD, maxStaminaBonus = -20L)
        vm.resetForEncounter(profile, WeatherType.BLIZZARD)

        // Greatsword Heavy costs 28 * 1.15 = 32.2; max stamina is 110 - 20 = 90
        assertTrue(vm.performComboAttack(CombatActionType.HEAVY_ATTACK))
        assertTrue(vm.performComboAttack(CombatActionType.HEAVY_ATTACK))
        assertEquals(ComboPattern.EXECUTION_CRUSH.displayName, vm.comboState.value.activeChainName)
        val multBeforeReject = vm.comboState.value.damageMultiplier
        val staminaBeforeReject = vm.staminaState.value.currentStamina

        // Remaining stamina ~25.6 < 32.2: Heavy must fail and NOT advance sequence
        assertFalse(vm.performComboAttack(CombatActionType.HEAVY_ATTACK))
        assertEquals(2, vm.comboState.value.hitCount)
        assertEquals(multBeforeReject, vm.comboState.value.damageMultiplier, 0.01f)
        assertEquals(staminaBeforeReject, vm.staminaState.value.currentStamina, 0.01f)

        // Drain to exhaustion and verify light attack is also blocked
        assertTrue(vm.consumeStamina(CombatActionType.DODGE_ROLL))
        assertFalse(vm.performComboAttack(CombatActionType.LIGHT_ATTACK))
        assertEquals(2, vm.comboState.value.hitCount)
    }

    @Test
    fun `cinder_frenzy accelerates combo multiplier and caps at max`() {
        val vm = StaminaViewModel()
        val profile = testProfile(
            weapon = WeaponType.TWIN_DAGGERS,
            skills = listOf("cinder_frenzy"),
            maxStaminaBonus = 60L
        )
        vm.resetForEncounter(profile, WeatherType.BLOOD_GALE)

        assertTrue(vm.performComboAttack(CombatActionType.LIGHT_ATTACK))
        assertTrue(vm.performComboAttack(CombatActionType.LIGHT_ATTACK))
        assertTrue(vm.performComboAttack(CombatActionType.LIGHT_ATTACK))

        val combo = vm.comboState.value
        assertEquals(ComboPattern.RELENTLESS_FLURRY.displayName, combo.activeChainName)
        // 1.00 + 0.32 + 0.32 + 0.25 (Relentless Flurry) = 1.89x
        assertEquals(1.89f, combo.damageMultiplier, 0.01f)

        // Direct evaluation check for multiplier cap
        val longSequence = List(16) { CombatActionType.HEAVY_ATTACK }
        val eval = vm.comboManager.computeDamageMultiplier(longSequence, frenzyUnlocked = true)
        assertEquals(ComboManager.MAX_MULTIPLIER, eval.damageMultiplier, 0.01f)
    }

    @Test
    fun `combo decays via tick and breaks on hit while preserving peak stats`() {
        val vm = StaminaViewModel()
        val profile = testProfile(weapon = WeaponType.TWIN_DAGGERS)
        vm.resetForEncounter(profile, WeatherType.ASHFALL)

        assertTrue(vm.performComboAttack(CombatActionType.LIGHT_ATTACK))
        assertTrue(vm.performComboAttack(CombatActionType.HEAVY_ATTACK))
        assertEquals(ComboPattern.LUNGE_PIERCE.displayName, vm.comboState.value.activeChainName)
        val peakMult = vm.comboState.value.peakMultiplier

        // Partial tick keeps combo alive
        vm.tick(2.0f)
        assertTrue(vm.comboState.value.isComboActive)
        assertTrue(vm.comboState.value.decayRemaining > 0f)

        // Remaining tick expires combo window
        vm.tick(2.5f)
        assertFalse(vm.comboState.value.isComboActive)
        assertEquals(1.00f, vm.comboState.value.damageMultiplier, 0.01f)
        assertNull(vm.comboState.value.activeChainName)
        assertEquals(peakMult, vm.comboState.value.peakMultiplier, 0.01f)
        assertEquals(2, vm.comboState.value.peakHitCount)

        // Re-build and break manually
        assertTrue(vm.performComboAttack(CombatActionType.LIGHT_ATTACK))
        assertTrue(vm.comboState.value.isComboActive)
        vm.breakCombo()
        assertFalse(vm.comboState.value.isComboActive)
        assertEquals(1.00f, vm.comboState.value.damageMultiplier, 0.01f)
    }

    @Test
    fun `non attack actions are ignored by ComboManager`() {
        val vm = StaminaViewModel()
        vm.resetForEncounter(testProfile(), WeatherType.ASHFALL)
        val initialStamina = vm.staminaState.value.currentStamina

        assertFalse(vm.performComboAttack(CombatActionType.DODGE_ROLL))
        assertEquals(0, vm.comboState.value.hitCount)
        assertEquals(initialStamina, vm.staminaState.value.currentStamina, 0.01f)
    }
}
