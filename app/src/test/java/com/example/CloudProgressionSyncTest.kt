package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.model.CloudProgressionMapper
import com.example.data.model.CloudQuestSnapshot
import com.example.data.model.CloudSyncRecord
import com.example.data.model.GameCatalog
import com.example.data.model.ProceduralQuest
import com.example.data.model.QuestObjectiveType
import com.example.data.model.QuestStatus
import com.example.data.model.UserProfile
import com.example.ui.components.CloudSyncCard
import com.example.ui.theme.AshenCrownTheme
import com.example.ui.viewmodel.CloudSyncPhase
import com.example.ui.viewmodel.CloudSyncUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudProgressionSyncTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `cloud progression mapper extracts active quest states excludes claimed and preserves exact rule schema keys`() {
        val quests = listOf(
            ProceduralQuest(
                id = "q_active_1",
                userId = "u_sync",
                title = "Hunt Vaelor under Ashfall",
                objectiveType = QuestObjectiveType.SLAY_BOSS.name,
                requiredValue = 1L,
                progressValue = 0L,
                status = QuestStatus.ACTIVE.name
            ),
            ProceduralQuest(
                id = "q_ready_2",
                userId = "u_sync",
                title = "Land 3 Iron Parries",
                objectiveType = QuestObjectiveType.IRON_PARRY.name,
                requiredValue = 3L,
                progressValue = 3L,
                status = QuestStatus.COMPLETED.name
            ),
            ProceduralQuest(
                id = "q_claimed_3",
                userId = "u_sync",
                title = "Claimed Contract",
                objectiveType = QuestObjectiveType.FETCH_ITEM.name,
                requiredValue = 2L,
                progressValue = 2L,
                status = QuestStatus.CLAIMED.name
            )
        )

        val snapshots = CloudProgressionMapper.extractActiveQuestSnapshots(quests)
        assertEquals(2, snapshots.size)
        assertEquals(listOf("q_active_1", "q_ready_2"), snapshots.map { it.questId })

        val map = snapshots.first().toFirestoreMap()
        assertEquals(
            setOf("questId", "title", "objectiveType", "status", "progressValue", "requiredValue"),
            map.keys
        )
        assertEquals("ACTIVE", map["status"])
        assertEquals(0L, map["progressValue"])
        assertEquals(1L, map["requiredValue"])
    }

    @Test
    fun `reconcileLoadedProgression restores skill points unlocked skills and active quest states`() {
        val profile = UserProfile(
            id = "u_cloud",
            userId = "u_cloud",
            knightName = "Aldric",
            level = 6L,
            skillPoints = 4L,
            unlockedSkills = listOf("iron_vitality", "cinder_edge", "iron_vitality")
        )
        val quests = listOf(
            ProceduralQuest(
                id = "q_1",
                userId = "u_cloud",
                title = "Slay Vaelor",
                objectiveType = QuestObjectiveType.SLAY_BOSS.name,
                requiredValue = 1L,
                progressValue = 0L,
                status = QuestStatus.ACTIVE.name
            )
        )
        val record = CloudSyncRecord(
            id = "primary",
            userId = "u_cloud",
            level = 6L,
            embers = 800L,
            skillPoints = 4L,
            unlockedSkills = listOf("iron_vitality", "cinder_edge"),
            activeQuestCount = 1L,
            activeQuestStates = listOf(
                CloudQuestSnapshot(
                    questId = "q_1",
                    title = "Slay Vaelor",
                    objectiveType = QuestObjectiveType.SLAY_BOSS.name,
                    status = QuestStatus.ACTIVE.name,
                    progressValue = 0L,
                    requiredValue = 1L
                )
            )
        )

        val loaded = CloudProgressionMapper.reconcileLoadedProgression(
            uid = "u_cloud",
            profile = profile,
            quests = quests,
            syncRecord = record,
            loadedFromServer = true
        )

        assertEquals(4L, loaded.skillPoints)
        assertEquals(listOf("iron_vitality", "cinder_edge"), loaded.unlockedSkills)
        assertEquals(1, loaded.activeQuestCount)
        assertEquals("ACTIVE", loaded.activeQuestStates.first().status)
        assertTrue(loaded.loadedFromServer)
    }

    @Test
    fun `cloud sync card renders skill points unlocked skills active quests and triggers save load actions`() {
        var syncState by mutableStateOf(
            CloudSyncUiState(
                phase = CloudSyncPhase.IDLE,
                statusMessage = "Sanctum cloud ready"
            )
        )
        var skillPoints by mutableStateOf(3L)
        var unlockedCount by mutableStateOf(2)
        val quests = listOf(
            ProceduralQuest(
                id = "q_sync_1",
                userId = "u_ui",
                title = "Hunt Seraphina",
                status = QuestStatus.ACTIVE.name,
                progressValue = 0L,
                requiredValue = 1L
            ),
            ProceduralQuest(
                id = "q_sync_2",
                userId = "u_ui",
                title = "Already Claimed",
                status = QuestStatus.CLAIMED.name,
                progressValue = 1L,
                requiredValue = 1L
            )
        )
        var saveClicked = 0
        var loadClicked = 0

        composeRule.setContent {
            AshenCrownTheme {
                CloudSyncCard(
                    syncState = syncState,
                    currentSkillPoints = skillPoints,
                    currentUnlockedSkillsCount = unlockedCount,
                    activeQuests = quests,
                    isBusy = false,
                    onSaveToCloud = {
                        saveClicked++
                        syncState = CloudSyncUiState(
                            phase = CloudSyncPhase.SYNCED,
                            lastSyncedAtMillis = 1_760_000_000_000L,
                            syncedSkillPoints = skillPoints,
                            syncedUnlockedSkills = listOf("iron_vitality", "cinder_edge"),
                            statusMessage = "Saved 3 AP • 2 skills • 1 active quests"
                        )
                    },
                    onLoadFromCloud = {
                        loadClicked++
                        skillPoints = 5L
                        unlockedCount = 4
                        syncState = CloudSyncUiState(
                            phase = CloudSyncPhase.SYNCED,
                            lastSyncedAtMillis = 1_760_000_050_000L,
                            syncedSkillPoints = 5L,
                            syncedUnlockedSkills = listOf("iron_vitality", "iron_bastion", "cinder_edge", "mist_lungs"),
                            statusMessage = "Loaded 5 AP • 4 skills • 1 active quests",
                            lastLoadedFromServer = true
                        )
                    }
                )
            }
        }

        composeRule.onNodeWithTag("cloud_sync_card").assertIsDisplayed()
        composeRule.onNodeWithTag("cloud_sync_status_badge").assertTextContains("READY")
        composeRule.onNodeWithTag("cloud_sync_skill_points").assertTextContains("3 AP")
        composeRule.onNodeWithTag("cloud_sync_unlocked_skills").assertTextContains("2/${GameCatalog.skills.size}")
        composeRule.onNodeWithTag("cloud_sync_active_quests").assertTextContains("1 Open")

        composeRule.onNodeWithTag("cloud_save_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, saveClicked)
        composeRule.onNodeWithTag("cloud_sync_status_badge").assertTextContains("SYNCED")

        composeRule.onNodeWithTag("cloud_load_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, loadClicked)
        composeRule.onNodeWithTag("cloud_sync_skill_points").assertTextContains("5 AP")
        composeRule.onNodeWithTag("cloud_sync_unlocked_skills").assertTextContains("4/${GameCatalog.skills.size}")

        // Syncing phase disables buttons cleanly
        syncState = syncState.copy(phase = CloudSyncPhase.SYNCING)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cloud_sync_status_badge").assertTextContains("SYNCING")
        composeRule.onNodeWithTag("cloud_save_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("cloud_load_button").assertIsNotEnabled()
    }
}
