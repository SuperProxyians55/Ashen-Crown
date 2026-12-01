package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import com.example.data.model.InventoryItem
import com.example.data.model.ItemCategory
import com.example.data.model.ProceduralQuest
import com.example.data.model.QuestObjectiveType
import com.example.data.model.QuestStatus
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.data.quest.QuestGenerator
import com.example.ui.screens.QuestsScreen
import com.example.ui.theme.AshenCrownTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuestsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `quests list scrolls through procedural quests and filters fetch defeat claimable and claimed states`() {
        val sampleQuests = (1..8).map { index ->
            val isFetch = index % 2 == 0
            val status = when (index) {
                1 -> QuestStatus.COMPLETED
                8 -> QuestStatus.CLAIMED
                else -> QuestStatus.ACTIVE
            }
            ProceduralQuest(
                id = "q_$index",
                userId = "knight_uid",
                title = if (isFetch) "Recover Cinder Shard #$index" else "Slay Vaelor Contract #$index",
                region = "Ashfall Keep",
                weather = WeatherType.ASHFALL.name,
                targetBossId = if (isFetch) "cinder_shard" else "vaelor_warden",
                objectiveType = if (isFetch) QuestObjectiveType.FETCH_ITEM.name else QuestObjectiveType.SLAY_BOSS.name,
                requiredValue = if (isFetch) 2L else 1L,
                progressValue = if (status == QuestStatus.COMPLETED || status == QuestStatus.CLAIMED) 1L else 0L,
                rewardEmbers = 200L + (index * 25L),
                status = status.name
            )
        }

        composeRule.setContent {
            AshenCrownTheme {
                QuestsScreen(
                    profile = UserProfile(userId = "knight_uid", embers = 500L),
                    quests = sampleQuests,
                    inventory = emptyList(),
                    isMutating = false,
                    onGenerateQuest = {},
                    onDeliverFetchItem = { _, _ -> },
                    onClaimQuest = {},
                    onAbandonQuest = {},
                    onOpenCombat = {},
                    onOpenMarket = {}
                )
            }
        }

        composeRule.onNodeWithTag("quests_list").assertIsDisplayed()
        composeRule.onNodeWithTag("quests_summary_text")
            .assertTextContains("7 open", substring = true)
            .assertTextContains("1 claimable", substring = true)
            .assertTextContains("1 claimed", substring = true)

        // Scroll down the LazyColumn to reach the 7th active quest card
        composeRule.onNodeWithTag("quests_list").performScrollToKey("q_7")
        composeRule.onNodeWithTag("quest_card_q_7").assertIsDisplayed()
        composeRule.onNodeWithTag("quest_reward_q_7", useUnmergedTree = true)
            .assertTextContains("+375 Embers", substring = true)

        // Filter: Fetch
        composeRule.onNodeWithTag("quests_list").performScrollToKey("quest_filter_row")
        composeRule.onNodeWithTag("quest_filter_fetch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quest_card_q_2").assertIsDisplayed()
        composeRule.onNodeWithTag("quest_card_q_1").assertDoesNotExist()

        // Filter: Defeat
        composeRule.onNodeWithTag("quest_filter_defeat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quest_card_q_1").assertIsDisplayed()
        composeRule.onNodeWithTag("quest_card_q_2").assertDoesNotExist()

        // Filter: Claimable
        composeRule.onNodeWithTag("quest_filter_ready").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quest_card_q_1").assertIsDisplayed()
        composeRule.onNodeWithTag("claim_quest_q_1").assertIsDisplayed()
        composeRule.onNodeWithTag("quest_card_q_3").assertDoesNotExist()

        // Filter: Claimed archive
        composeRule.onNodeWithTag("quest_filter_claimed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quest_card_q_8").assertIsDisplayed()
        composeRule.onNodeWithTag("claimed_badge_q_8", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `procedural quest generation delivery claim and abandon callbacks update objectives and rewards`() {
        var profile by mutableStateOf(UserProfile(userId = "knight_uid", embers = 300L))
        var quests by mutableStateOf(
            listOf(
                ProceduralQuest(
                    id = "q_fetch_1",
                    userId = "knight_uid",
                    title = "Gather 1x Cinder Titanite Shard in Ashfall Keep",
                    region = "Ashfall Keep",
                    weather = WeatherType.ASHFALL.name,
                    targetBossId = "cinder_shard",
                    objectiveType = QuestObjectiveType.FETCH_ITEM.name,
                    requiredValue = 1L,
                    progressValue = 0L,
                    rewardEmbers = 250L,
                    status = QuestStatus.ACTIVE.name
                ),
                ProceduralQuest(
                    id = "q_open_2",
                    userId = "knight_uid",
                    title = "Shatter Malakor's Poise (2x)",
                    region = "Cinder Spire",
                    weather = WeatherType.THUNDERSTORM.name,
                    targetBossId = "malakor_wyrm",
                    objectiveType = QuestObjectiveType.IRON_PARRY.name,
                    requiredValue = 2L,
                    progressValue = 0L,
                    rewardEmbers = 300L,
                    status = QuestStatus.AVAILABLE.name
                )
            )
        )
        var inventory by mutableStateOf(
            listOf(
                InventoryItem(
                    id = "cinder_shard",
                    userId = "knight_uid",
                    itemKey = "cinder_shard",
                    itemName = "Cinder Titanite Shard",
                    category = ItemCategory.SHARD.name,
                    quantity = 1L
                )
            )
        )
        val generatedTypes = mutableListOf<QuestGenerator.TaskArchetype?>()

        composeRule.setContent {
            AshenCrownTheme {
                QuestsScreen(
                    profile = profile,
                    quests = quests,
                    inventory = inventory,
                    isMutating = false,
                    onGenerateQuest = { archetype ->
                        generatedTypes.add(archetype)
                    },
                    onAcceptQuest = { accepted ->
                        quests = quests.map {
                            if (it.id == accepted.id) it.copy(status = QuestStatus.ACTIVE.name) else it
                        }
                    },
                    onDeliverFetchItem = { delivered, _ ->
                        inventory = emptyList()
                        quests = quests.map {
                            if (it.id == delivered.id) {
                                it.copy(progressValue = it.requiredValue, status = QuestStatus.COMPLETED.name)
                            } else {
                                it
                            }
                        }
                    },
                    onClaimQuest = { claimed ->
                        profile = profile.copy(embers = profile.embers + claimed.rewardEmbers)
                        quests = quests.map {
                            if (it.id == claimed.id) it.copy(status = QuestStatus.CLAIMED.name) else it
                        }
                    },
                    onAbandonQuest = { abandoned ->
                        quests = quests.filterNot { it.id == abandoned.id }
                    },
                    onOpenCombat = {},
                    onOpenMarket = {}
                )
            }
        }

        // Test generator buttons
        composeRule.onNodeWithTag("generate_random_quest_button").performClick()
        composeRule.onNodeWithTag("generate_fetch_quest_button").performClick()
        composeRule.onNodeWithTag("generate_defeat_quest_button").performClick()
        assertEquals(listOf(null, QuestGenerator.TaskArchetype.FETCH, QuestGenerator.TaskArchetype.DEFEAT), generatedTypes)

        // Deliver inventory item -> completes fetch quest -> Claim reward -> moves to Claimed & awards Embers
        composeRule.onNodeWithTag("quests_list").performScrollToKey("q_fetch_1")
        composeRule.onNodeWithTag("deliver_quest_q_fetch_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quest_progress_text_q_fetch_1", useUnmergedTree = true)
            .assertTextContains("Progress 1/1", substring = true)
        composeRule.onNodeWithTag("claim_quest_q_fetch_1").performClick()
        composeRule.waitForIdle()

        assertEquals(550L, profile.embers)
        composeRule.onNodeWithTag("quest_card_q_fetch_1").assertDoesNotExist()

        // Accept AVAILABLE quest and then abandon it
        composeRule.onNodeWithTag("quests_list").performScrollToKey("q_open_2")
        composeRule.onNodeWithTag("accept_quest_q_open_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quest_hunt_q_open_2").assertIsDisplayed()

        composeRule.onNodeWithTag("abandon_quest_q_open_2").performClick()
        composeRule.waitForIdle()
        assertTrue(quests.none { it.id == "q_open_2" })
    }
}
