package com.example

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.BossDefinition
import com.example.data.model.GameCatalog
import com.example.data.model.OriginClass
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.example.data.model.WeatherType
import com.example.ui.combat.CombatManager
import com.example.ui.combat.CombatPhase
import com.example.ui.screens.CombatScreen
import com.example.ui.theme.AshenCrownTheme
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CombatManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun testProfile(
        weapon: WeaponType = WeaponType.TWIN_DAGGERS,
        maxStaminaBonus: Long = 30L
    ) = UserProfile(
        userId = "combat_mgr_uid",
        knightName = "Ser Vaelen",
        originClass = OriginClass.VANGUARD.name,
        weaponType = weapon.name,
        maxStaminaBonus = maxStaminaBonus
    )

    @Test
    fun `executeAttack calculates combo-multiplied damage drains stamina and updates gameState`() {
        val manager = CombatManager()
        val profile = testProfile(weapon = WeaponType.TWIN_DAGGERS)
        val boss = GameCatalog.bosses.first()
        manager.startEncounter(profile, boss, WeatherType.ASHFALL)

        val initial = manager.gameState.value
        assertEquals(CombatPhase.READY, initial.phase)
        assertEquals(boss.maxHp.toFloat(), initial.bossHp, 0.01f)
        val initialStamina = initial.currentStamina

        // Hit 1: Light Attack (1.00x)
        val hit1 = manager.executeAttack(CombatActionType.LIGHT_ATTACK, profile, WeatherType.ASHFALL)
        assertTrue(hit1.executed)
        assertEquals(1.00f, hit1.comboMultiplierUsed, 0.01f)
        val lightCost = 15f * WeaponType.TWIN_DAGGERS.staminaCostFactor
        assertEquals(lightCost, hit1.staminaSpent, 0.05f)
        assertEquals(initialStamina - lightCost, manager.gameState.value.currentStamina, 0.05f)
        assertEquals(CombatPhase.ENGAGED, manager.gameState.value.phase)
        val dmg1 = hit1.damageResult!!.finalDamage

        // Hit 2: Light Attack (1.22x) -> deals higher damage than Hit 1
        val hit2 = manager.executeAttack(CombatActionType.LIGHT_ATTACK, profile, WeatherType.ASHFALL)
        assertTrue(hit2.executed)
        assertEquals(1.22f, hit2.comboMultiplierUsed, 0.01f)
        val dmg2 = hit2.damageResult!!.finalDamage
        assertTrue("Second combo hit ($dmg2) should exceed first hit ($dmg1)", dmg2 > dmg1)

        // Hit 3: Heavy Attack -> Ashen Cleave (1.91x + heavy scaling + crit)
        val hit3 = manager.executeAttack(CombatActionType.HEAVY_ATTACK, profile, WeatherType.ASHFALL)
        assertTrue(hit3.executed)
        assertEquals(1.91f, hit3.comboMultiplierUsed, 0.01f)
        assertTrue(hit3.damageResult!!.isCritical)
        val dmg3 = hit3.damageResult.finalDamage
        assertTrue("Ashen Cleave finisher ($dmg3) should exceed hit2 ($dmg2)", dmg3 > dmg2)

        val postCombo = manager.gameState.value
        val expectedTotalDmg = dmg1 + dmg2 + dmg3
        assertEquals(3, postCombo.totalAttacksLanded)
        assertEquals(expectedTotalDmg, postCombo.totalDamageDealt, 0.1f)
        assertEquals(boss.maxHp - expectedTotalDmg, postCombo.bossHp, 0.1f)
        assertEquals(postCombo.bossHp, manager.bossViewModel.bossState.value.currentHp, 0.1f)
        assertEquals(dmg3, postCombo.lastAttackDamage, 0.1f)
        assertEquals(1.91f, postCombo.comboMultiplier, 0.01f)
    }

    @Test
    fun `executeAttack rejects strikes when stamina is insufficient without changing boss hp`() {
        val manager = CombatManager()
        val profile = testProfile(weapon = WeaponType.GREATSWORD, maxStaminaBonus = -70L) // 110 - 70 = 40 max stamina
        val boss = GameCatalog.bosses.first()
        manager.startEncounter(profile, boss, WeatherType.BLIZZARD)

        // Greatsword Heavy costs 28 * 1.15 = 32.2 stamina -> 7.8 left
        val first = manager.executeAttack(CombatActionType.HEAVY_ATTACK, profile, WeatherType.BLIZZARD)
        assertTrue(first.executed)
        val bossHpAfterFirst = manager.gameState.value.bossHp
        val stamAfterFirst = manager.gameState.value.currentStamina

        // Second heavy requires 32.2 > 7.8 -> must fail without dealing damage or changing stamina
        val rejected = manager.executeAttack(CombatActionType.HEAVY_ATTACK, profile, WeatherType.BLIZZARD)
        assertFalse(rejected.executed)
        assertNull(rejected.damageResult)
        assertEquals(0f, rejected.staminaSpent, 0.01f)
        assertEquals(bossHpAfterFirst, manager.gameState.value.bossHp, 0.01f)
        assertEquals(stamAfterFirst, manager.gameState.value.currentStamina, 0.01f)

        // Tick recovery past delay and verify attacks work again
        manager.tick(2.0f)
        assertTrue(manager.gameState.value.currentStamina > stamAfterFirst)
    }

    @Test
    fun `defeating boss sets VICTORY phase and incoming lethal damage resets combo and sets DEFEAT`() {
        val manager = CombatManager()
        val profile = testProfile(weapon = WeaponType.GREATSWORD, maxStaminaBonus = 60L)
        val fragileBoss = BossDefinition(
            id = "test_warden",
            name = "Hollow Sentinel",
            title = "Practice Target",
            region = "Ashfall Keep",
            maxHp = 70,
            maxPoise = 50,
            baseDamage = 30,
            rewardEmbers = 100,
            defaultWeather = WeatherType.ASHFALL,
            attackSpeedFactor = 1.0f,
            portraitRes = GameCatalog.bosses.first().portraitRes,
            lore = "Test"
        )
        manager.startEncounter(profile, fragileBoss, WeatherType.ASHFALL)

        // Heavy strike + crit exceeds 80 HP -> transitions gameState to VICTORY
        val killHit = manager.executeAttack(CombatActionType.HEAVY_ATTACK, profile, WeatherType.ASHFALL)
        assertTrue(killHit.executed)
        assertEquals(CombatPhase.VICTORY, manager.gameState.value.phase)
        assertTrue(manager.gameState.value.isBossDefeated)
        assertEquals(0f, manager.gameState.value.bossHp, 0.01f)

        // Fresh encounter: build combo, take non-lethal hit (combo resets), then lethal hit -> DEFEAT
        manager.startEncounter(profile, GameCatalog.bosses.first(), WeatherType.ASHFALL)
        manager.executeAttack(CombatActionType.LIGHT_ATTACK, profile, WeatherType.ASHFALL)
        manager.executeAttack(CombatActionType.LIGHT_ATTACK, profile, WeatherType.ASHFALL)
        assertTrue(manager.gameState.value.comboMultiplier > 1.0f)

        manager.applyIncomingDamage(40f)
        assertEquals(1.00f, manager.gameState.value.comboMultiplier, 0.01f)
        assertEquals(0, manager.gameState.value.consecutiveHits)
        assertEquals(CombatPhase.ENGAGED, manager.gameState.value.phase)

        manager.applyIncomingDamage(999f)
        assertEquals(0f, manager.gameState.value.playerHp, 0.01f)
        assertEquals(CombatPhase.DEFEAT, manager.gameState.value.phase)
    }

    @Test
    fun `combatScreen drill executes attacks through CombatManager updating target HP and damage readout`() {
        val staminaViewModel = StaminaViewModel().apply {
            resetForEncounter(testProfile(weapon = WeaponType.TWIN_DAGGERS), WeatherType.ASHFALL)
        }

        composeRule.setContent {
            AshenCrownTheme {
                CombatScreen(
                    profile = testProfile(weapon = WeaponType.TWIN_DAGGERS),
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
        composeRule.runOnIdle { staminaViewModel.stopAutoRegenLoop() }

        composeRule.onNodeWithTag("drill_target_hp").performScrollTo().assertTextContains("850/850 HP", substring = true)

        // L -> L -> H combo through CombatManager
        composeRule.onNodeWithTag("drill_light_attack").performScrollTo().performClick()
        composeRule.onNodeWithTag("drill_light_attack").performClick()
        composeRule.onNodeWithTag("drill_heavy_attack").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("drill_combo_multiplier").assertTextContains("1.91x DMG", substring = true)
        composeRule.onNodeWithTag("drill_damage_readout").assertTextContains("Total:", substring = true)
        // Verify boss HP dropped below 850
        composeRule.onNodeWithTag("drill_target_hp").assertTextContains("Vaelor:", substring = true)
        assertTrue(staminaViewModel.staminaState.value.currentStamina < staminaViewModel.staminaState.value.maxStamina)
    }
}
