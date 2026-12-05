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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.data.model.GameCatalog
import com.example.data.model.InventoryItem
import com.example.data.model.ItemCategory
import com.example.data.model.MarketCatalogItem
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(
    profile: UserProfile,
    activeWeather: WeatherType,
    inventory: List<InventoryItem>,
    isMutating: Boolean,
    onSellItem: (MarketCatalogItem, InventoryItem) -> Unit,
    onDiscardItem: (InventoryItem) -> Unit,
    onOpenMarket: () -> Unit,
    onOpenCharacter: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<ItemCategory?>(null) }

    val catalogByKey = remember { GameCatalog.marketItems.associateBy { it.key } }
    val filteredItems = remember(inventory, selectedCategory) {
        val nonZero = inventory.filter { it.quantity > 0L }
        if (selectedCategory == null) nonZero else nonZero.filter { it.categoryEnum() == selectedCategory }
    }
    val armorColor = remember(profile.armorColorHex) {
        runCatching { Color(profile.armorColorHex.toColorInt()) }
            .getOrDefault(Color(0xFF3A3644))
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
            // Equipped Loadout Summary Card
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
                            Text("EQUIPPED LOADOUT", style = MaterialTheme.typography.titleLarge, color = TarnishedGold)
                            OutlinedButton(
                                onClick = onOpenCharacter,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("inventory_customize_button")
                            ) {
                                Text("Customize", color = TarnishedGold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LoadoutSlotCard(
                                title = profile.weaponEnum().displayName,
                                subtitle = "+${profile.weaponLevel} • ATK ${profile.effectiveAttackPower()}",
                                accent = BrightEmber,
                                icon = {
                                    Icon(Icons.Filled.SportsMartialArts, contentDescription = null, tint = BrightEmber, modifier = Modifier.size(20.dp))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            LoadoutSlotCard(
                                title = "Tempered Plate",
                                subtitle = "+${profile.armorLevel} • Poise ${profile.effectivePoise()}",
                                accent = TarnishedGold,
                                icon = {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(armorColor)
                                            .border(1.5.dp, TarnishedGold, CircleShape)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            color = IronSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, CharcoalBorder, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.LocalDrink, contentDescription = null, tint = CrimsonBlood)
                                    Column {
                                        Text("Crimson Vials", style = MaterialTheme.typography.titleMedium, color = AshenBone)
                                        Text("Replenishes 42% HP per charge in Arena combat", style = MaterialTheme.typography.bodyMedium, color = MutedParchment)
                                    }
                                }
                                Text(
                                    text = "${profile.flaskCharges()}x",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CrimsonBlood
                                )
                            }
                        }
                    }
                }
            }

            // Satchel Header & Category Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ASHEN SATCHEL", style = MaterialTheme.typography.titleLarge, color = AshenBone)
                            Text(
                                text = "${inventory.sumOf { it.quantity }} total items carried",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedParchment
                            )
                        }
                        Button(
                            onClick = onOpenMarket,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TarnishedGold,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("inventory_open_market")
                        ) {
                            Icon(Icons.Filled.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Market")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TarnishedGold,
                                selectedLabelColor = ObsidianBg,
                                containerColor = IronSurface,
                                labelColor = AshenBone
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                        ItemCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TarnishedGold,
                                    selectedLabelColor = ObsidianBg,
                                    containerColor = IronSurface,
                                    labelColor = AshenBone
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
            }

            if (filteredItems.isEmpty()) {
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
                                imageVector = Icons.Filled.Backpack,
                                contentDescription = null,
                                tint = TarnishedGold,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = if (selectedCategory == null) "Your satchel is empty" else "No ${selectedCategory?.displayName} items",
                                style = MaterialTheme.typography.titleMedium,
                                color = AshenBone
                            )
                            Text(
                                text = "Acquire shards, relics, and elixirs in the Reactive World Market to prepare for higher-tier hunts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedParchment
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.itemKey }) { item ->
                    val catalogItem = catalogByKey[item.itemKey]
                    val currentMarketPrice = catalogItem?.let {
                        GameCatalog.computeReactiveMarketPrice(
                            item = it,
                            activeWeather = activeWeather,
                            totalKills = profile.totalBossKills.toInt()
                        ).first
                    } ?: item.avgPurchasePrice.toInt()
                    val sellValue = (currentMarketPrice * 0.85f).toInt().coerceAtLeast(15)

                    InventorySlotCard(
                        item = item,
                        catalogItem = catalogItem,
                        sellValue = sellValue,
                        isMutating = isMutating,
                        onSellOne = {
                            if (catalogItem != null) {
                                onSellItem(catalogItem, item)
                            }
                        },
                        onDiscard = { onDiscardItem(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadoutSlotCard(
    title: String,
    subtitle: String,
    accent: Color,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(IronSurface, RoundedCornerShape(12.dp))
            .border(1.dp, CharcoalBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            icon()
            Text(title, style = MaterialTheme.typography.titleMedium, color = AshenBone, maxLines = 1)
        }
        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = accent)
    }
}

@Composable
private fun InventorySlotCard(
    item: InventoryItem,
    catalogItem: MarketCatalogItem?,
    sellValue: Int,
    isMutating: Boolean,
    onSellOne: () -> Unit,
    onDiscard: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CharcoalBorder, RoundedCornerShape(14.dp))
            .testTag("inventory_card_${item.itemKey}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.itemName, style = MaterialTheme.typography.titleMedium, color = AshenBone)
                    Text(
                        text = "${item.categoryEnum().displayName} • Avg Cost ${item.avgPurchasePrice} Embers",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedParchment
                    )
                }
                Surface(
                    color = TarnishedGold.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(1.dp, TarnishedGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = "x${item.quantity}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TarnishedGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (catalogItem != null) {
                Text(catalogItem.description, style = MaterialTheme.typography.bodyMedium, color = MutedParchment)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (catalogItem != null) {
                    Button(
                        onClick = onSellOne,
                        enabled = !isMutating && item.quantity > 0L,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StaminaEmerald,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("inventory_sell_${item.itemKey}")
                    ) {
                        Icon(Icons.Filled.Sell, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sell 1 (+$sellValue)")
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                IconButton(
                    onClick = onDiscard,
                    enabled = !isMutating,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("inventory_discard_${item.itemKey}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Discard ${item.itemName}",
                        tint = CrimsonBlood
                    )
                }
            }
        }
    }
}
