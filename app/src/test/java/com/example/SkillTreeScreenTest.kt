package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToKey
import com.example.data.model.GameCatalog
import com.example.data.model.SkillBranch
import com.example.data.model.UserProfile
import com.example.ui.screens.SkillTreeScreen
import com.example.ui.theme.AshenCrownTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SkillTreeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `particle effects show when attribute points are available and disappear on spend`() {
        var profile by mutableStateOf(
            UserProfile(
                userId = "skill_ui_uid",
                knightName = "Test Knight",
                skillPoints = 1L,
                unlockedSkills = emptyList()
            )
        )

        composeRule.setContent {
            AshenCrownTheme {
                SkillTreeScreen(
                    profile = profile,
                    isMutating = false,
                    onToggleSkill = { node ->
                        val plan = GameCatalog.computeSkillToggle(profile, node).getOrThrow()
                        profile = profile.copy(
                            unlockedSkills = plan.updatedSkills,
                            skillPoints = plan.updatedAttributePoints
                        )
                    },
                    onRespecSkills = {
                        val plan = GameCatalog.computeSkillRespec(profile)
                        profile = profile.copy(
                            unlockedSkills = plan.updatedSkills,
                            skillPoints = plan.updatedAttributePoints
                        )
                    }
                )
            }
        }

        // Particles active on AP badge and tier-1 Iron skill when 1 AP is available
        composeRule.onNodeWithTag("attribute_points_particles").assertIsDisplayed()
        composeRule.onNodeWithTag("skill_tree_list").performScrollToKey(SkillBranch.IRON.name)
        composeRule.onNodeWithTag("skill_particles_iron_vitality", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Unlock tier-1 skill, spending the 1 available AP
        composeRule.onNodeWithTag("toggle_skill_iron_vitality").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("toggle_skill_iron_vitality").assertIsOn()
        composeRule.onNodeWithTag("skill_particles_iron_vitality", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("skill_tree_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("attribute_points_particles").assertDoesNotExist()
    }

    @Test
    fun `canvas constellation visualizes acquisition states unlocks nodes and updates dependent tiers`() {
        var profile by mutableStateOf(
            UserProfile(
                userId = "constellation_uid",
                knightName = "Vanguard",
                skillPoints = 2L,
                unlockedSkills = emptyList()
            )
        )

        composeRule.setContent {
            AshenCrownTheme {
                SkillTreeScreen(
                    profile = profile,
                    isMutating = false,
                    onToggleSkill = { node ->
                        val plan = GameCatalog.computeSkillToggle(profile, node).getOrThrow()
                        profile = profile.copy(
                            unlockedSkills = plan.updatedSkills,
                            skillPoints = plan.updatedAttributePoints
                        )
                    },
                    onRespecSkills = {
                        val plan = GameCatalog.computeSkillRespec(profile)
                        profile = profile.copy(
                            unlockedSkills = plan.updatedSkills,
                            skillPoints = plan.updatedAttributePoints
                        )
                    }
                )
            }
        }

        composeRule.onNodeWithTag("skill_tree_list").performScrollToKey("skill_constellation_canvas")
        composeRule.onNodeWithTag("skill_tree_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("skill_state_legend").assertIsDisplayed()

        // Tier 2 node starts locked before prerequisite Tier 1 is unlocked
        composeRule.onNodeWithTag("canvas_node_iron_bastion")
            .assertContentDescriptionContains("LOCKED", substring = true)
        composeRule.onNodeWithTag("canvas_node_iron_bastion").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("canvas_unlock_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("canvas_unlock_button").assertTextContains("Locked", substring = true)

        // Select Tier 1 Iron node -> AVAILABLE, unlock directly from Canvas inspector
        composeRule.onNodeWithTag("canvas_node_iron_vitality")
            .assertContentDescriptionContains("AVAILABLE", substring = true)
        composeRule.onNodeWithTag("canvas_node_iron_vitality").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("canvas_unlock_button").assertIsEnabled()
        composeRule.onNodeWithTag("canvas_unlock_button").assertTextContains("Unlock", substring = true)
        composeRule.onNodeWithTag("canvas_unlock_button").performClick()
        composeRule.waitForIdle()

        // UI reflects UNLOCKED on Canvas, inspector, and LazyColumn toggle, while Tier 2 becomes AVAILABLE
        composeRule.onNodeWithTag("canvas_node_iron_vitality")
            .assertContentDescriptionContains("UNLOCKED", substring = true)
        composeRule.onNodeWithTag("canvas_node_iron_bastion")
            .assertContentDescriptionContains("AVAILABLE", substring = true)
        composeRule.onNodeWithTag("canvas_unlock_button").assertTextContains("Refund", substring = true)

        composeRule.onNodeWithTag("skill_tree_list").performScrollToKey(SkillBranch.IRON.name)
        composeRule.onNodeWithTag("toggle_skill_iron_vitality").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("skill_node_state_iron_vitality", useUnmergedTree = true)
            .assertTextContains("Active", substring = true)

        // Respec refunds AP and resets node acquisition state
        composeRule.onNodeWithTag("skill_tree_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("skill_tree_respec").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("skill_tree_list").performScrollToKey(SkillBranch.IRON.name)
        composeRule.onNodeWithTag("toggle_skill_iron_vitality").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("skill_tree_list").performScrollToKey("skill_constellation_canvas")
        composeRule.onNodeWithTag("canvas_node_iron_vitality")
            .assertContentDescriptionContains("AVAILABLE", substring = true)
        composeRule.onNodeWithTag("canvas_node_iron_bastion")
            .assertContentDescriptionContains("LOCKED", substring = true)
    }

    @Test
    fun `skill tree viewmodel updates passive bonuses card and progression summary dynamically`() {
        val viewModel = com.example.ui.viewmodel.SkillTreeViewModel(
            initialProfile = UserProfile(
                userId = "vm_screen_uid",
                knightName = "Cinder Knight",
                level = 3L,
                skillPoints = 2L,
                unlockedSkills = emptyList()
            )
        )

        composeRule.setContent {
            AshenCrownTheme {
                SkillTreeScreen(skillTreeViewModel = viewModel)
            }
        }

        composeRule.onNodeWithTag("skill_progression_summary")
            .assertIsDisplayed()
            .assertTextContains("Lvl 3", substring = true)
            .assertTextContains("0/9 Disciplines", substring = true)

        composeRule.onNodeWithTag("skill_tree_list").performScrollToKey("skill_passive_bonuses")
        composeRule.onNodeWithTag("skill_passive_bonuses_card").assertIsDisplayed()
        composeRule.onNodeWithTag("passive_bonus_count").assertTextContains("0 Active", substring = true)

        // Unlock Ironblood Vessel (+50 Max HP & +10 Poise) -> adds 2 passive bonus badges
        composeRule.onNodeWithTag("skill_tree_list").performScrollToKey(SkillBranch.IRON.name)
        composeRule.onNodeWithTag("toggle_skill_iron_vitality").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("skill_tree_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("skill_progression_summary")
            .assertTextContains("1/9 Disciplines", substring = true)
        composeRule.onNodeWithTag("skill_tree_list").performScrollToKey("skill_passive_bonuses")
        composeRule.onNodeWithTag("passive_bonus_count").assertTextContains("2 Active", substring = true)
        composeRule.onNodeWithTag("passive_bonus_chip_0").assertTextContains("+50 Max HP", substring = true)
        composeRule.onNodeWithTag("passive_bonus_chip_1").assertTextContains("+10 Poise", substring = true)
    }
}
