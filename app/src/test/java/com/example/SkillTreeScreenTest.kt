package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.GameCatalog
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
        composeRule.onNodeWithTag("skill_particles_iron_vitality", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Unlock tier-1 skill, spending the 1 available AP
        composeRule.onNodeWithTag("toggle_skill_iron_vitality").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("toggle_skill_iron_vitality").assertIsOn()
        composeRule.onNodeWithTag("attribute_points_particles").assertDoesNotExist()
        composeRule.onNodeWithTag("skill_particles_iron_vitality", useUnmergedTree = true).assertDoesNotExist()
    }
}
