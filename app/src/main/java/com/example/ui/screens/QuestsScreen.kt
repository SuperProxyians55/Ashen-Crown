package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.data.model.InventoryItem
import com.example.data.model.ProceduralQuest
import com.example.data.model.QuestStatus
import com.example.data.model.UserProfile
import com.example.data.quest.QuestGenerator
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

private enum class QuestFilter(val label: String) {
    ALL("All"),
    FETCH("Fetch"),
    DEFEAT("Defeat"),
    READY("Claimable"),
    CLAIMED("Claimed")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestsScreen(
    profile: UserProfile,
    quests: List<ProceduralQuest>,
    inventory: List<InventoryItem>,
    isMutating: Boolean,
    onGenerateQuest: (QuestGenerator.TaskArchetype?) -> Unit,
    onAcceptQuest: (ProceduralQuest) -> Unit = {},
    onDeliverFetchItem: (ProceduralQuest, InventoryItem) -> Unit,
    onClaimQuest: (ProceduralQuest) -> Unit,
    onAbandonQuest: (ProceduralQuest) -> Unit,
    onOpenCombat: () -> Unit,
    onOpenMarket: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(QuestFilter.ALL) }
    val inventoryByKey = remember(inventory) { inventory.associateBy { it.itemKey } }

    val openQuests = remember(quests) {
        quests.filter { it.statusEnum() != QuestStatus.CLAIMED }
    }
    val claimedQuests = remember(quests) {
        quests.filter { it.statusEnum() == QuestStatus.CLAIMED }
    }
    val readyCount = remember(openQuests) {
        openQuests.count { it.statusEnum() == QuestStatus.COMPLETED }
    }
    val filteredQuests = remember(openQuests, claimedQuests, selectedFilter) {
        when (selectedFilter) {
            QuestFilter.ALL -> openQuests
            QuestFilter.FETCH -> openQuests.filter { it.objectiveEnum().isFetchTask() }
            QuestFilter.DEFEAT -> openQuests.filter { it.objectiveEnum().isDefeatTask() }
            QuestFilter.READY -> openQuests.filter { it.statusEnum() == QuestStatus.COMPLETED }
            QuestFilter.CLAIMED -> claimedQuests
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("quests_list")
        ) {
            // Quest Generator Command Card
            item(key = "quest_board_header") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PROCEDURAL BOUNTY BOARD",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TarnishedGold
                                )
                                Text(
                                    text = "${openQuests.size} open • $readyCount claimable • ${claimedQuests.size} claimed • ${profile.embers} Embers",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedParchment,
                                    modifier = Modifier.testTag("quests_summary_text")
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onGenerateQuest(null) },
                                enabled = !isMutating,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TarnishedGold,
                                    contentColor = ObsidianBg
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("generate_random_quest_button")
                            ) {
                                Icon(Icons.Filled.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Random Task")
                            }

                            OutlinedButton(
                                onClick = { onGenerateQuest(QuestGenerator.TaskArchetype.FETCH) },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("generate_fetch_quest_button")
                            ) {
                                Icon(Icons.Filled.Backpack, contentDescription = null, tint = MistCyan, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Fetch", color = MistCyan)
                            }

                            OutlinedButton(
                                onClick = { onGenerateQuest(QuestGenerator.TaskArchetype.DEFEAT) },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("generate_defeat_quest_button")
                            ) {
                                Icon(Icons.Filled.SportsMartialArts, contentDescription = null, tint = BrightEmber, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Defeat", color = BrightEmber)
                            }
                        }
                    }
                }
            }

            // Filter Chips
            item(key = "quest_filter_row") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuestFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            QuestFilter.ALL -> openQuests.size
                            QuestFilter.FETCH -> openQuests.count { it.objectiveEnum().isFetchTask() }
                            QuestFilter.DEFEAT -> openQuests.count { it.objectiveEnum().isDefeatTask() }
                            QuestFilter.READY -> readyCount
                            QuestFilter.CLAIMED -> claimedQuests.size
                        }
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(if (count > 0) "${filter.label} ($count)" else filter.label)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TarnishedGold,
                                selectedLabelColor = ObsidianBg,
                                containerColor = IronSurface,
                                labelColor = AshenBone
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quest_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (filteredQuests.isEmpty()) {
                item(key = "quests_empty_state") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
                            .testTag("quests_empty_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Explore,
                                contentDescription = null,
                                tint = TarnishedGold,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = if (selectedFilter == QuestFilter.CLAIMED) {
                                    "No claimed contracts yet"
                                } else {
                                    "No matching contracts posted"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = AshenBone
                            )
                            Text(
                                text = if (selectedFilter == QuestFilter.CLAIMED) {
                                    "Complete active objectives and claim rewards to archive your deeds here."
                                } else {
                                    "Use Random Task, Fetch, or Defeat above to generate a new Firestore-backed quest."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedParchment
                            )
                        }
                    }
                }
            } else {
                items(filteredQuests, key = { it.id }) { quest ->
                    val ownedItem = if (quest.objectiveEnum().isFetchTask()) {
                        inventoryByKey[quest.targetBossId]
                    } else {
                        null
                    }
                    GeneratedQuestCard(
                        quest = quest,
                        ownedItem = ownedItem,
                        isMutating = isMutating,
                        onAccept = { onAcceptQuest(quest) },
                        onDeliverItem = {
                            if (ownedItem != null) {
                                onDeliverFetchItem(quest, ownedItem)
                            }
                        },
                        onClaim = { onClaimQuest(quest) },
                        onAbandon = { onAbandonQuest(quest) },
                        onOpenCombat = onOpenCombat,
                        onOpenMarket = onOpenMarket
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneratedQuestCard(
    quest: ProceduralQuest,
    ownedItem: InventoryItem?,
    isMutating: Boolean,
    onAccept: () -> Unit,
    onDeliverItem: () -> Unit,
    onClaim: () -> Unit,
    onAbandon: () -> Unit,
    onOpenCombat: () -> Unit,
    onOpenMarket: () -> Unit
) {
    val isFetch = quest.objectiveEnum().isFetchTask()
    val status = quest.statusEnum()
    val isReady = status == QuestStatus.COMPLETED
    val isClaimed = status == QuestStatus.CLAIMED
    val isAvailable = status == QuestStatus.AVAILABLE

    val accent = when {
        isClaimed -> TarnishedGold
        isReady -> StaminaEmerald
        isFetch -> MistCyan
        else -> BrightEmber
    }
    val typeBadge = if (isFetch) "FETCH" else "DEFEAT"
    val statusBadge = when (status) {
        QuestStatus.AVAILABLE -> "OPEN"
        QuestStatus.ACTIVE -> "ACTIVE"
        QuestStatus.COMPLETED -> "READY"
        QuestStatus.CLAIMED -> "CLAIMED"
    }
    val targetLabel = if (isFetch) {
        val itemName = GameCatalog.marketItems.firstOrNull { it.key == quest.targetBossId }?.name ?: quest.targetBossId
        val ownedQty = ownedItem?.quantity ?: 0L
        "Target: $itemName (Satchel: $ownedQty)"
    } else {
        val bossName = GameCatalog.bosses.firstOrNull { it.id == quest.targetBossId }?.name ?: quest.targetBossId
        "Warden: $bossName"
    }

    val rawProgress = (quest.progressValue.toFloat() / quest.requiredValue.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = if (isClaimed) 1f else rawProgress,
        animationSpec = tween(durationMillis = 360),
        label = "quest_progress_${quest.id}"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = when {
                    isReady -> StaminaEmerald
                    isClaimed -> TarnishedGold.copy(alpha = 0.55f)
                    else -> CharcoalBorder
                },
                shape = RoundedCornerShape(14.dp)
            )
            .testTag("quest_card_${quest.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = typeBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        color = IronSurface,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = statusBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isReady) StaminaEmerald else if (isClaimed) TarnishedGold else AshenBone,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        color = IronSurface,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = quest.weatherEnum().displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedParchment,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Whatshot,
                        contentDescription = null,
                        tint = TarnishedGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "+${quest.rewardEmbers} Embers",
                        style = MaterialTheme.typography.labelMedium,
                        color = TarnishedGold,
                        modifier = Modifier.testTag("quest_reward_${quest.id}")
                    )
                }
            }

            Text(quest.title, style = MaterialTheme.typography.titleMedium, color = AshenBone)
            Text(
                text = "${quest.region} • $targetLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedParchment
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isClaimed) {
                        "Completed ${quest.requiredValue}/${quest.requiredValue}"
                    } else {
                        "Progress ${quest.progressValue}/${quest.requiredValue}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isReady) StaminaEmerald else if (isClaimed) TarnishedGold else MutedParchment,
                    modifier = Modifier.testTag("quest_progress_text_${quest.id}")
                )
                Text(
                    text = quest.objectiveEnum().label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedParchment
                )
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .testTag("quest_progress_bar_${quest.id}"),
                color = accent,
                trackColor = IronSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isClaimed -> {
                        Surface(
                            color = TarnishedGold.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("claimed_badge_${quest.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = null,
                                    tint = TarnishedGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Reward Claimed",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TarnishedGold
                                )
                            }
                        }
                    }
                    isAvailable -> {
                        Button(
                            onClick = onAccept,
                            enabled = !isMutating,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TarnishedGold,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("accept_quest_${quest.id}")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Accept Contract")
                        }
                    }
                    isReady -> {
                        Button(
                            onClick = onClaim,
                            enabled = !isMutating,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StaminaEmerald,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("claim_quest_${quest.id}")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Claim +${quest.rewardEmbers}")
                        }
                    }
                    isFetch && (ownedItem?.quantity ?: 0L) > 0L -> {
                        Button(
                            onClick = onDeliverItem,
                            enabled = !isMutating,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MistCyan,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("deliver_quest_${quest.id}")
                        ) {
                            Icon(Icons.Filled.Backpack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Deliver Item")
                        }
                    }
                    isFetch -> {
                        OutlinedButton(
                            onClick = onOpenMarket,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quest_market_${quest.id}")
                        ) {
                            Icon(Icons.Filled.Storefront, contentDescription = null, tint = TarnishedGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Find in Market", color = TarnishedGold)
                        }
                    }
                    else -> {
                        OutlinedButton(
                            onClick = onOpenCombat,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quest_hunt_${quest.id}")
                        ) {
                            Icon(Icons.Filled.SportsMartialArts, contentDescription = null, tint = BrightEmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hunt Warden", color = BrightEmber)
                        }
                    }
                }

                IconButton(
                    onClick = onAbandon,
                    enabled = !isMutating,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("abandon_quest_${quest.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = if (isClaimed) "Clear contract" else "Abandon contract",
                        tint = CrimsonBlood
                    )
                }
            }
        }
    }
}
