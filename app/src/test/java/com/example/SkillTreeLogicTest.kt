package com.example

import com.example.data.model.GameCatalog
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillTreeLogicTest {

    private fun skillById(id: String) = GameCatalog.skills.first { it.id == id }

    @Test
    fun `toggling tier 1 skill unlocks it when player has enough attribute points`() {
        val profile = UserProfile(userId = "u1", skillPoints = 2L, unlockedSkills = emptyList())
        val tier1 = skillById("iron_vitality")

        val result = GameCatalog.computeSkillToggle(profile, tier1)
        assertTrue(result.isSuccess)
        val plan = result.getOrThrow()
        assertTrue(plan.unlockedNow)
        assertEquals(listOf("iron_vitality"), plan.updatedSkills)
        assertEquals(1L, plan.updatedAttributePoints)
    }

    @Test
    fun `toggling skill fails when attribute points are insufficient or prerequisite is missing`() {
        val noPointsProfile = UserProfile(userId = "u1", skillPoints = 0L, unlockedSkills = emptyList())
        val tier1 = skillById("iron_vitality")
        assertTrue(GameCatalog.computeSkillToggle(noPointsProfile, tier1).isFailure)

        val missingPrereqProfile = UserProfile(userId = "u1", skillPoints = 3L, unlockedSkills = emptyList())
        val tier2 = skillById("iron_bastion")
        assertTrue(GameCatalog.computeSkillToggle(missingPrereqProfile, tier2).isFailure)
    }

    @Test
    fun `toggling off prerequisite refunds it and all dependent unlocked skills`() {
        val profile = UserProfile(
            userId = "u1",
            skillPoints = 1L,
            unlockedSkills = listOf("iron_vitality", "iron_bastion", "iron_riposte", "cinder_edge")
        )
        val tier1 = skillById("iron_vitality")

        val plan = GameCatalog.computeSkillToggle(profile, tier1).getOrThrow()
        assertFalse(plan.unlockedNow)
        assertEquals(listOf("cinder_edge"), plan.updatedSkills)
        assertEquals(4L, plan.updatedAttributePoints)
        assertEquals(3, plan.affectedSkillCount)
    }

    @Test
    fun `respec refunds all invested skill points`() {
        val profile = UserProfile(
            userId = "u1",
            skillPoints = 0L,
            unlockedSkills = listOf("iron_vitality", "cinder_edge", "mist_lungs")
        )
        val plan = GameCatalog.computeSkillRespec(profile)
        assertEquals(emptyList<String>(), plan.updatedSkills)
        assertEquals(3L, plan.updatedAttributePoints)
        assertEquals(3, plan.affectedSkillCount)
    }
}
