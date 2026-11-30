package com.example.ui.screens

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
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Storefront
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
    READY("Claimable")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestsScreen(
    profile: UserProfile,
    quests: List<ProceduralQuest>,
    inventory: List<InventoryItem>,
    isMutating: Boolean,
    onGenerateQuest: (QuestGenerator.TaskArchetype?) -> Unit,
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
    val filteredQuests = remember(openQuests, selectedFilter) {
        when (selectedFilter) {
            QuestFilter.ALL -> openQuests
            QuestFilter.FETCH -> openQuests.filter { it.objectiveEnum().isFetchTask() }
            QuestFilter.DEFEAT -> openQuests.filter { it.objectiveEnum().isDefeatTask() }
            QuestFilter.READY -> openQuests.filter { it.statusEnum() == QuestStatus.COMPLETED }
        }
    }
    val claimedCount = remember(quests) {
        quests.count { it.statusEnum() == QuestStatus.CLAIMED }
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
        ) {
            // Quest Generator Command Card
            item {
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
                                    text = "${openQuests.size} active • $claimedCount completed • ${profile.embers} Embers",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedParchment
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
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuestFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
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
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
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
                                text = "No matching contracts posted",
                                style = MaterialTheme.typography.titleMedium,
                                color = AshenBone
                            )
                            Text(
                                text = "Use Random Task, Fetch, or Defeat above to generate a new Firestore-backed quest.",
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

@Composable
private fun GeneratedQuestCard(
    quest: ProceduralQuest,
    ownedItem: InventoryItem?,
    isMutating: Boolean,
    onDeliverItem: () -> Unit,
    onClaim: () -> Unit,
    onAbandon: () -> Unit,
    onOpenCombat: () -> Unit,
    onOpenMarket: () -> Unit
) {
    val isFetch = quest.objectiveEnum().isFetchTask()
    val isReady = quest.statusEnum() == QuestStatus.COMPLETED
    val accent = when {
        isReady -> StaminaEmerald
        isFetch -> MistCyan
        else -> BrightEmber
    }
    val typeBadge = if (isFetch) "FETCH" else "DEFEAT"
    val targetLabel = if (isFetch) {
        val itemName = GameCatalog.marketItems.firstOrNull { it.key == quest.targetBossId }?.name ?: quest.targetBossId
        val ownedQty = ownedItem?.quantity ?: 0L
        "Target: $itemName (Satchel: $ownedQty)"
    } else {
        val bossName = GameCatalog.bosses.firstOrNull { it.id == quest.targetBossId }?.name ?: quest.targetBossId
        "Warden: $bossName • ${quest.weatherEnum().displayName}"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (isReady) StaminaEmerald else CharcoalBorder, RoundedCornerShape(14.dp))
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

                Text(
                    text = "+${quest.rewardEmbers} Embers",
                    style = MaterialTheme.typography.labelMedium,
                    color = TarnishedGold
                )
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
                    text = "Progress ${quest.progressValue}/${quest.requiredValue}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isReady) StaminaEmerald else MutedParchment
                )
                Text(
                    text = quest.objectiveEnum().label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedParchment
                )
            }

            LinearProgressIndicator(
                progress = {
                    (quest.progressValue.toFloat() / quest.requiredValue.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = IronSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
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
                        contentDescription = "Abandon contract",
                        tint = CrimsonBlood
                    )
                }
            }
        }
    }
}
