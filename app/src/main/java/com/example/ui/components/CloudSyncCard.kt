package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.data.model.ProceduralQuest
import com.example.data.model.QuestStatus
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MistCyan
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.TarnishedGold
import com.example.ui.viewmodel.CloudSyncPhase
import com.example.ui.viewmodel.CloudSyncUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CloudSyncCard(
    syncState: CloudSyncUiState,
    currentSkillPoints: Long,
    currentUnlockedSkillsCount: Int,
    activeQuests: List<ProceduralQuest>,
    isBusy: Boolean,
    onSaveToCloud: () -> Unit,
    onLoadFromCloud: () -> Unit,
    modifier: Modifier = Modifier
) {
    val openQuests = remember(activeQuests) {
        activeQuests.filter { it.statusEnum() != QuestStatus.CLAIMED }
    }
    val formattedTimestamp = remember(syncState.lastSyncedAtMillis) {
        val millis = syncState.lastSyncedAtMillis
        if (millis == null) {
            "No cloud checkpoint yet"
        } else {
            val fmt = SimpleDateFormat("MMM d • HH:mm:ss", Locale.US)
            "Last synced ${fmt.format(Date(millis))}"
        }
    }

    val (statusLabel, statusColor, statusIcon) = when (syncState.phase) {
        CloudSyncPhase.IDLE -> Triple("READY", MistCyan, Icons.Filled.CloudSync)
        CloudSyncPhase.SYNCING -> Triple("SYNCING", TarnishedGold, Icons.Filled.CloudSync)
        CloudSyncPhase.SYNCED -> Triple("SYNCED", StaminaEmerald, Icons.Filled.CloudDone)
        CloudSyncPhase.ERROR -> Triple("ERROR", CrimsonBlood, Icons.Filled.CloudOff)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
            .testTag("cloud_sync_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = "Cloud Sync Status",
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "SANCTUM CLOUD SYNC",
                            style = MaterialTheme.typography.titleMedium,
                            color = TarnishedGold
                        )
                        Text(
                            text = formattedTimestamp,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedParchment
                        )
                    }
                }

                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("cloud_sync_status_badge")
                    )
                }
            }

            Text(
                text = syncState.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (syncState.phase == CloudSyncPhase.ERROR) CrimsonBlood else MutedParchment,
                modifier = Modifier.testTag("cloud_sync_status_message")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SyncMetricPill(
                    label = "SKILL PTS",
                    value = "${currentSkillPoints} AP",
                    accent = TarnishedGold,
                    tag = "cloud_sync_skill_points",
                    modifier = Modifier.weight(1f)
                )
                SyncMetricPill(
                    label = "SKILLS",
                    value = "$currentUnlockedSkillsCount/${GameCatalog.skills.size}",
                    accent = StaminaEmerald,
                    tag = "cloud_sync_unlocked_skills",
                    modifier = Modifier.weight(1f)
                )
                SyncMetricPill(
                    label = "QUESTS",
                    value = "${openQuests.size} Open",
                    accent = MistCyan,
                    tag = "cloud_sync_active_quests",
                    modifier = Modifier.weight(1f)
                )
            }

            val previewQuests = if (openQuests.isNotEmpty()) {
                openQuests.take(3).map {
                    "${it.title} (${it.statusEnum().name} ${it.progressValue}/${it.requiredValue})"
                }
            } else {
                syncState.activeQuestStates.take(3).map {
                    "${it.title} (${it.statusEnum().name} ${it.progressValue}/${it.requiredValue})"
                }
            }
            if (previewQuests.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(IronSurface, RoundedCornerShape(10.dp))
                        .border(1.dp, CharcoalBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Synced Active Contracts",
                        style = MaterialTheme.typography.labelSmall,
                        color = TarnishedGold
                    )
                    previewQuests.forEach { summary ->
                        Text(
                            text = "• $summary",
                            style = MaterialTheme.typography.bodySmall,
                            color = AshenBone,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSaveToCloud,
                    enabled = !isBusy && syncState.phase != CloudSyncPhase.SYNCING,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TarnishedGold,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cloud_save_button")
                ) {
                    if (syncState.phase == CloudSyncPhase.SYNCING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = ObsidianBg,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Cloud", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onLoadFromCloud,
                    enabled = !isBusy && syncState.phase != CloudSyncPhase.SYNCING,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cloud_load_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = null,
                        tint = MistCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Load Cloud", color = MistCyan, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun CloudSyncDialog(
    syncState: CloudSyncUiState,
    currentSkillPoints: Long,
    currentUnlockedSkillsCount: Int,
    activeQuests: List<ProceduralQuest>,
    isBusy: Boolean,
    onSaveToCloud: () -> Unit,
    onLoadFromCloud: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianBg,
        titleContentColor = TarnishedGold,
        textContentColor = AshenBone,
        title = {
            Text("Firestore Progression Sync", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            CloudSyncCard(
                syncState = syncState,
                currentSkillPoints = currentSkillPoints,
                currentUnlockedSkillsCount = currentUnlockedSkillsCount,
                activeQuests = activeQuests,
                isBusy = isBusy,
                onSaveToCloud = onSaveToCloud,
                onLoadFromCloud = onLoadFromCloud
            )
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cloud_sync_close_button")
            ) {
                Text("Close", color = TarnishedGold)
            }
        }
    )
}

@Composable
private fun SyncMetricPill(
    label: String,
    value: String,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(IronSurface, RoundedCornerShape(10.dp))
            .border(1.dp, CharcoalBorder, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedParchment)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            modifier = Modifier.testTag(tag)
        )
    }
}
