package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.data.model.InventoryItem
import com.example.data.model.MarketCatalogItem
import com.example.data.model.ProceduralQuest
import com.example.data.model.QuestStatus
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.TarnishedGold

@Composable
fun WorldScreen(
    profile: UserProfile,
    activeWeather: WeatherType,
    quests: List<ProceduralQuest>,
    inventory: List<InventoryItem>,
    isMutating: Boolean,
    onGenerateQuest: () -> Unit,
    onClaimQuest: (ProceduralQuest) -> Unit,
    onBuyItem: (MarketCatalogItem, InventoryItem?) -> Unit,
    onSellItem: (MarketCatalogItem, InventoryItem?) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAndCompleted = quests.filter { it.statusEnum() != QuestStatus.CLAIMED }
    val inventoryByKey = inventory.associateBy { it.itemKey }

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
            // Procedural Quests Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PROCEDURAL CONTRACTS", style = MaterialTheme.typography.titleLarge, color = TarnishedGold)
                        Text(
                            text = "Generate seeded bounties for extra Embers.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedParchment
                        )
                    }
                    Button(
                        onClick = onGenerateQuest,
                        enabled = !isMutating,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TarnishedGold,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("generate_quest_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Bounty")
                    }
                }
            }

            if (activeAndCompleted.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CharcoalBorder, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Explore, contentDescription = null, tint = TarnishedGold, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No active realm contracts. Tap 'New Bounty' to generate a procedural quest.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedParchment
                            )
                        }
                    }
                }
            }

            items(activeAndCompleted, key = { it.id }) { quest ->
                QuestCard(
                    quest = quest,
                    isMutating = isMutating,
                    onClaim = { onClaimQuest(quest) }
                )
            }

            // Reactive World Economy Header
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("REACTIVE WORLD ECONOMY", style = MaterialTheme.typography.titleLarge, color = BrightEmber)
                        Text(
                            text = "Prices shift with ${activeWeather.displayName} & your Warden victories.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedParchment
                        )
                    }
                    Surface(
                        color = IronSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, CharcoalBorder, RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = "${profile.embers} Embers",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrightEmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            items(GameCatalog.marketItems, key = { it.key }) { item ->
                val owned = inventoryByKey[item.key]
                val (unitPrice, demandIdx) = GameCatalog.computeReactiveMarketPrice(
                    item = item,
                    activeWeather = activeWeather,
                    totalKills = profile.totalBossKills.toInt()
                )
                MarketItemCard(
                    item = item,
                    owned = owned,
                    unitPrice = unitPrice,
                    demandIndex = demandIdx,
                    canAfford = profile.embers >= unitPrice,
                    isMutating = isMutating,
                    onBuy = { onBuyItem(item, owned) },
                    onSell = { onSellItem(item, owned) }
                )
            }
        }
    }
}

@Composable
private fun QuestCard(
    quest: ProceduralQuest,
    isMutating: Boolean,
    onClaim: () -> Unit
) {
    val isReady = quest.statusEnum() == QuestStatus.COMPLETED
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (isReady) StaminaEmerald else CharcoalBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(quest.title, style = MaterialTheme.typography.titleMedium, color = AshenBone)
                    Text(
                        text = "${quest.region} • ${quest.objectiveEnum().label} • +${quest.rewardEmbers} Embers",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedParchment
                    )
                }
                if (isReady) {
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
                        Text("Claim")
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (quest.progressValue.toFloat() / quest.requiredValue.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (isReady) StaminaEmerald else TarnishedGold,
                trackColor = IronSurface
            )
        }
    }
}

@Composable
private fun MarketItemCard(
    item: MarketCatalogItem,
    owned: InventoryItem?,
    unitPrice: Int,
    demandIndex: Int,
    canAfford: Boolean,
    isMutating: Boolean,
    onBuy: () -> Unit,
    onSell: () -> Unit
) {
    val ownedQty = owned?.quantity ?: 0L
    val sellPrice = (unitPrice * 0.85f).toInt().coerceAtLeast(15)
    val demandLabel = when {
        demandIndex >= 115 -> "SURGE $demandIndex%"
        demandIndex <= 90 -> "SURPLUS $demandIndex%"
        else -> "STEADY $demandIndex%"
    }
    val demandColor = when {
        demandIndex >= 115 -> CrimsonBlood
        demandIndex <= 90 -> StaminaEmerald
        else -> TarnishedGold
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CharcoalBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium, color = AshenBone)
                    Text(
                        text = "${item.category.displayName} • Owned: $ownedQty",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedParchment
                    )
                }
                Surface(
                    color = demandColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = demandColor, modifier = Modifier.size(14.dp))
                        Text(demandLabel, style = MaterialTheme.typography.labelSmall, color = demandColor)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(item.description, style = MaterialTheme.typography.bodyMedium, color = MutedParchment)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onBuy,
                    enabled = !isMutating && canAfford,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TarnishedGold,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("buy_item_${item.key}")
                ) {
                    Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buy ($unitPrice)")
                }

                OutlinedButton(
                    onClick = onSell,
                    enabled = !isMutating && ownedQty > 0L,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sell_item_${item.key}")
                ) {
                    Text("Sell (+$sellPrice)", color = if (ownedQty > 0L) AshenBone else MutedParchment)
                }
            }
        }
    }
}
