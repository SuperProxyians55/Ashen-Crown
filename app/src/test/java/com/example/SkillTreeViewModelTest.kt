package com.example

import com.example.data.model.GameCatalog
import com.example.data.model.OriginClass
import com.example.data.model.SkillBranch
import com.example.data.model.SkillNodeStatus
import com.example.data.model.UserProfile
import com.example.ui.viewmodel.SkillTreeViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillTreeViewModelTest {

    @Test
    fun `initial state maps player progression, node statuses, and empty passive bonuses`() {
        val profile = UserProfile(
            userId = "vm_u1",
            knightName = "Aldric",
            originClass = OriginClass.VANGUARD.name,
            level = 4L,
            skillPoints = 2L,
            totalBossKills = 3L,
            defeatedBosses = listOf("vaelor_warden"),
            unlockedSkills = emptyList()
        )
        val viewModel = SkillTreeViewModel(initialProfile = profile)
        val state = viewModel.uiState.value

        assertEquals("Aldric", state.progression.knightName)
        assertEquals(4L, state.progression.level)
        assertEquals(3L, state.progression.totalBossKills)
        assertEquals(1, state.progression.defeatedBossCount)
        assertEquals(2L, state.progression.availableSkillPoints)
        assertEquals(0, state.progression.investedSkillPoints)
        assertEquals(0, state.progression.unlockedSkillCount)
        assertEquals(9, state.progression.totalSkillCount)
        assertEquals(0, state.progression.completionPercent)
        assertTrue(state.hasUnlockableNode)
        assertTrue(state.activeBonusLabels.isEmpty())
        assertEquals(SkillNodeStatus.AVAILABLE, state.nodeState("iron_vitality")?.status)
        assertEquals(SkillNodeStatus.LOCKED, state.nodeState("iron_bastion")?.status)
        assertEquals(3, state.allBranches.size)
    }

    @Test
    fun `unlocking branch chain updates passive bonuses, effective stats, and branch mastery`() {
        val profile = UserProfile(
            userId = "vm_u2",
            originClass = OriginClass.VANGUARD.name,
            level = 5L,
            skillPoints = 4L,
            unlockedSkills = emptyList()
        )
        val viewModel = SkillTreeViewModel(initialProfile = profile)

        // Cannot skip Tier 1 to unlock Tier 2
        assertFalse(viewModel.unlockSkill("iron_bastion"))
        assertEquals(0, viewModel.uiState.value.progression.unlockedSkillCount)

        // Unlock Tier 1, Tier 2, Tier 3 in Iron branch
        assertTrue(viewModel.unlockSkill("iron_vitality"))
        assertTrue(viewModel.unlockSkill("iron_bastion"))
        assertTrue(viewModel.unlockSkill("iron_riposte"))

        val state = viewModel.uiState.value
        assertEquals(1L, state.progression.availableSkillPoints)
        assertEquals(3, state.progression.investedSkillPoints)
        assertEquals(3, state.progression.unlockedSkillCount)
        assertEquals(33, state.progression.completionPercent)

        // Check aggregated passive bonuses
        val passives = state.passiveBonuses
        assertEquals(50, passives.flatHealthBonus)
        assertEquals(10, passives.flatPoiseBonus)
        assertEquals(0.90f, passives.guardDamageAbsorption, 0.001f)
        assertEquals(0.64f, passives.guardStaminaCostFactor, 0.001f)
        assertEquals(75f, passives.parryPoiseShock, 0.001f)
        assertEquals(0.28f, passives.parryWindowSeconds, 0.001f)
        assertEquals(2.45f, passives.counterDamageFactor, 0.001f)

        // Verify UserProfile effective combat stats match passives
        assertEquals(profile.originEnum().baseHealth + 50, state.progression.effectiveMaxHealth)
        assertEquals(profile.originEnum().basePoise + 10, state.progression.effectivePoise)

        // Verify Iron branch marked mastered
        val ironSummary = state.branchSummary(SkillBranch.IRON)!!
        assertTrue(ironSummary.isMastered)
        assertEquals(3, ironSummary.unlockedCount)
        assertEquals(1f, ironSummary.progressFraction, 0.001f)
    }

    @Test
    fun `cascading refund and respec reset passive bonuses and return all AP`() {
        val profile = UserProfile(
            userId = "vm_u3",
            skillPoints = 6L,
            unlockedSkills = emptyList()
        )
        val viewModel = SkillTreeViewModel(initialProfile = profile)
        assertTrue(viewModel.unlockSkill("cinder_edge"))
        assertTrue(viewModel.unlockSkill("cinder_frenzy"))
        assertTrue(viewModel.unlockSkill("mist_lungs"))

        assertTrue(viewModel.uiState.value.passiveBonuses.comboFrenzyEnabled)
        assertEquals(1.12f, viewModel.uiState.value.passiveBonuses.attackMultiplier, 0.001f)
        assertEquals(25, viewModel.uiState.value.passiveBonuses.flatStaminaBonus)
        assertEquals(1.18f, viewModel.uiState.value.passiveBonuses.staminaRegenMultiplier, 0.001f)

        // Dependent tracking on cinder_edge should report cinder_frenzy
        assertEquals(listOf("cinder_frenzy"), viewModel.uiState.value.nodeState("cinder_edge")?.dependentUnlockedIds)
        assertEquals(2, viewModel.uiState.value.nodeState("cinder_edge")?.refundPointsIfToggledOff)

        // Refunding cinder_edge cascades to cinder_frenzy
        assertTrue(viewModel.refundSkill("cinder_edge"))
        val afterRefund = viewModel.uiState.value
        assertFalse(afterRefund.passiveBonuses.comboFrenzyEnabled)
        assertEquals(1.0f, afterRefund.passiveBonuses.attackMultiplier, 0.001f)
        assertEquals(5L, afterRefund.progression.availableSkillPoints)
        assertEquals(listOf("mist_lungs"), afterRefund.profile.unlockedSkills)

        // Respec clears remaining skills
        assertTrue(viewModel.respecAll())
        val afterRespec = viewModel.uiState.value
        assertTrue(afterRespec.profile.unlockedSkills.isEmpty())
        assertEquals(6L, afterRespec.progression.availableSkillPoints)
        assertEquals(0, afterRespec.passiveBonuses.flatStaminaBonus)
        assertTrue(afterRespec.activeBonusLabels.isEmpty())
    }

    @Test
    fun `branch filter and progression award update uiState consistently`() {
        val viewModel = SkillTreeViewModel(UserProfile(userId = "vm_u4", skillPoints = 1L))
        viewModel.selectBranch(SkillBranch.MIST)
        assertEquals(1, viewModel.uiState.value.visibleBranches.size)
        assertEquals(SkillBranch.MIST, viewModel.uiState.value.visibleBranches.first().branch)
        assertEquals("mist_lungs", viewModel.uiState.value.selectedNodeId)

        viewModel.awardProgression(levelsGained = 2L, skillPointsEarned = 3L, bossIdDefeated = "seraphina_mire")
        val prog = viewModel.uiState.value.progression
        assertEquals(3L, prog.level)
        assertEquals(4L, prog.availableSkillPoints)
        assertEquals(1L, prog.totalBossKills)
        assertEquals(1, prog.defeatedBossCount)
        assertEquals(GameCatalog.nodeStatus(GameCatalog.skills.first { it.id == "mist_lungs" }, viewModel.uiState.value.profile), SkillNodeStatus.AVAILABLE)
    }
}
