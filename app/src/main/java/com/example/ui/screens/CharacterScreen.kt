package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.data.model.OriginClass
import com.example.data.model.PreferredWeather
import com.example.data.model.ProceduralQuest
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.example.ui.components.CloudSyncCard
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.TarnishedGold
import com.example.ui.viewmodel.CloudSyncUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterScreen(
    profile: UserProfile,
    isMutating: Boolean,
    onSaveCustomization: (String, OriginClass, WeaponType, String, PreferredWeather) -> Unit,
    onUpgradeWeapon: () -> Unit,
    onUpgradeArmor: () -> Unit,
    modifier: Modifier = Modifier,
    cloudSyncState: CloudSyncUiState? = null,
    activeQuests: List<ProceduralQuest> = emptyList(),
    onSaveToCloud: () -> Unit = {},
    onLoadFromCloud: () -> Unit = {}
) {
    var knightName by remember(profile.knightName) { mutableStateOf(profile.knightName) }
    var selectedOrigin by remember(profile.originClass) { mutableStateOf(profile.originEnum()) }
    var selectedWeapon by remember(profile.weaponType) { mutableStateOf(profile.weaponEnum()) }
    var selectedColor by remember(profile.armorColorHex) { mutableStateOf(profile.armorColorHex) }
    var selectedWeather by remember(profile.preferredWeather) { mutableStateOf(profile.preferredWeatherEnum()) }

    val parsedArmorColor = remember(selectedColor) {
        runCatching { Color(android.graphics.Color.parseColor(selectedColor)) }
            .getOrDefault(Color(0xFF3A3644))
    }

    val weaponCost = 100L + (profile.weaponLevel * 85L)
    val armorCost = 90L + (profile.armorLevel * 75L)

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
            // Live Knight Preview + Derived Stats
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Stylized Live Knight Canvas Preview
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(IronSurface, ObsidianBg)
                                    )
                                )
                                .border(1.dp, TarnishedGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                val baseY = size.height * 0.88f
                                // Ember aura based on weapon upgrade level
                                if (profile.weaponLevel > 0) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            listOf(
                                                BrightEmber.copy(alpha = (0.15f + profile.weaponLevel * 0.04f).coerceAtMost(0.6f)),
                                                Color.Transparent
                                            )
                                        ),
                                        radius = size.width * 0.45f,
                                        center = Offset(cx, size.height * 0.52f)
                                    )
                                }
                                // Torso
                                drawRect(
                                    color = parsedArmorColor,
                                    topLeft = Offset(cx - 22f, baseY - 82f),
                                    size = Size(44f, 66f)
                                )
                                // Shoulder pauldrons
                                drawCircle(
                                    color = parsedArmorColor,
                                    radius = 13f,
                                    center = Offset(cx - 24f, baseY - 74f)
                                )
                                drawCircle(
                                    color = parsedArmorColor,
                                    radius = 13f,
                                    center = Offset(cx + 24f, baseY - 74f)
                                )
                                // Helmet
                                drawCircle(
                                    color = parsedArmorColor,
                                    radius = 18f,
                                    center = Offset(cx, baseY - 98f)
                                )
                                // Visor slit
                                drawLine(
                                    color = TarnishedGold,
                                    start = Offset(cx - 9f, baseY - 98f),
                                    end = Offset(cx + 9f, baseY - 98f),
                                    strokeWidth = 3.5f
                                )
                                // Weapon silhouette
                                val wLen = when (selectedWeapon) {
                                    WeaponType.GREATSWORD -> 78f
                                    WeaponType.TWIN_DAGGERS -> 46f
                                    WeaponType.HALBERD -> 88f
                                    WeaponType.RUNIC_MACE -> 60f
                                }
                                drawLine(
                                    color = if (profile.weaponLevel >= 5) BrightEmber else AshenBone,
                                    start = Offset(cx + 24f, baseY - 52f),
                                    end = Offset(cx + 48f, baseY - 52f - wLen * 0.72f),
                                    strokeWidth = if (selectedWeapon == WeaponType.TWIN_DAGGERS) 4f else 7f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "KNIGHT ATTRIBUTES",
                                style = MaterialTheme.typography.titleMedium,
                                color = TarnishedGold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Health: ${profile.effectiveMaxHealth()}", style = MaterialTheme.typography.bodyMedium, color = AshenBone)
                            Text("Stamina: ${profile.effectiveMaxStamina()}", style = MaterialTheme.typography.bodyMedium, color = StaminaEmerald)
                            Text("Attack Power: ${profile.effectiveAttackPower()}", style = MaterialTheme.typography.bodyMedium, color = BrightEmber)
                            Text("Poise: ${profile.effectivePoise()} • Vials: ${profile.flaskCharges()}", style = MaterialTheme.typography.bodyMedium, color = MutedParchment)
                        }
                    }
                }
            }

            if (cloudSyncState != null) {
                item(key = "character_cloud_sync") {
                    CloudSyncCard(
                        syncState = cloudSyncState,
                        currentSkillPoints = profile.skillPoints,
                        currentUnlockedSkillsCount = profile.unlockedSkills.size,
                        activeQuests = activeQuests,
                        isBusy = isMutating,
                        onSaveToCloud = onSaveToCloud,
                        onLoadFromCloud = onLoadFromCloud
                    )
                }
            }

            // Blacksmith Forge Upgrades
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
                            Text("ASHEN FORGE", style = MaterialTheme.typography.titleLarge, color = TarnishedGold)
                            Text("${profile.embers} Embers", style = MaterialTheme.typography.labelMedium, color = BrightEmber)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onUpgradeWeapon,
                                enabled = !isMutating && profile.weaponLevel < 10L && profile.embers >= weaponCost,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = IronSurface,
                                    contentColor = AshenBone
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .border(1.dp, TarnishedGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                    .testTag("forge_upgrade_weapon")
                            ) {
                                Icon(Icons.Filled.Build, contentDescription = null, tint = BrightEmber, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (profile.weaponLevel >= 10L) "Weapon +10" else "Blade +${profile.weaponLevel + 1} ($weaponCost)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            Button(
                                onClick = onUpgradeArmor,
                                enabled = !isMutating && profile.armorLevel < 10L && profile.embers >= armorCost,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = IronSurface,
                                    contentColor = AshenBone
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .border(1.dp, CharcoalBorder, RoundedCornerShape(10.dp))
                                    .testTag("forge_upgrade_armor")
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = TarnishedGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (profile.armorLevel >= 10L) "Armor +10" else "Plate +${profile.armorLevel + 1} ($armorCost)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            // Deep Character Customization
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
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("CHARACTER CUSTOMIZATION", style = MaterialTheme.typography.titleLarge, color = AshenBone)

                        OutlinedTextField(
                            value = knightName,
                            onValueChange = { if (it.length <= 24) knightName = it },
                            label = { Text("Knight Name") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TarnishedGold,
                                unfocusedBorderColor = CharcoalBorder,
                                focusedTextColor = AshenBone,
                                unfocusedTextColor = AshenBone
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customize_name_input")
                        )

                        Text("Origin Class", style = MaterialTheme.typography.titleMedium, color = TarnishedGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OriginClass.entries.forEach { origin ->
                                FilterChip(
                                    selected = selectedOrigin == origin,
                                    onClick = { selectedOrigin = origin },
                                    label = { Text(origin.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TarnishedGold,
                                        selectedLabelColor = ObsidianBg,
                                        containerColor = IronSurface,
                                        labelColor = AshenBone
                                    )
                                )
                            }
                        }

                        Text("Weapon Archetype", style = MaterialTheme.typography.titleMedium, color = TarnishedGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WeaponType.entries.forEach { weapon ->
                                FilterChip(
                                    selected = selectedWeapon == weapon,
                                    onClick = { selectedWeapon = weapon },
                                    label = { Text(weapon.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrightEmber,
                                        selectedLabelColor = ObsidianBg,
                                        containerColor = IronSurface,
                                        labelColor = AshenBone
                                    )
                                )
                            }
                        }

                        Text("Armor Enamel", style = MaterialTheme.typography.titleMedium, color = TarnishedGold)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GameCatalog.armorColors.forEach { (hex, _) ->
                                val swatchColor = Color(android.graphics.Color.parseColor(hex))
                                val isSelected = selectedColor == hex
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) TarnishedGold else CharcoalBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColor = hex }
                                ) {
                                    if (isSelected) {
                                        Icon(Icons.Filled.Check, contentDescription = "Selected armor tint", tint = TarnishedGold)
                                    }
                                }
                            }
                        }

                        Text("Preferred Weather", style = MaterialTheme.typography.titleMedium, color = TarnishedGold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PreferredWeather.entries.forEach { pref ->
                                FilterChip(
                                    selected = selectedWeather == pref,
                                    onClick = { selectedWeather = pref },
                                    label = { Text(pref.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TarnishedGold,
                                        selectedLabelColor = ObsidianBg,
                                        containerColor = IronSurface,
                                        labelColor = AshenBone
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onSaveCustomization(knightName, selectedOrigin, selectedWeapon, selectedColor, selectedWeather)
                            },
                            enabled = !isMutating && knightName.trim().isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TarnishedGold,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_customization_button")
                        ) {
                            Text("Inscribe Knight Build", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
