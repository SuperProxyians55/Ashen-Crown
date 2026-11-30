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
}
