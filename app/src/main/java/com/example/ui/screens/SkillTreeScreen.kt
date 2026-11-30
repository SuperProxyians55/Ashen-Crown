package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.data.model.SkillBranch
import com.example.data.model.SkillNode
import com.example.data.model.UserProfile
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillTreeScreen(
    profile: UserProfile,
    isMutating: Boolean,
    onToggleSkill: (SkillNode) -> Unit,
    onRespecSkills: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedBranch by remember { mutableStateOf<SkillBranch?>(null) }

    val visibleBranches = remember(selectedBranch) {
        selectedBranch?.let { listOf(it) } ?: SkillBranch.entries
    }
    val totalInvestedPoints = remember(profile.unlockedSkills) {
        GameCatalog.skills
            .filter { it.id in profile.unlockedSkills }
            .sumOf { it.costPoints }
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
            // Attribute Points & Live Bonuses Header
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
                                    text = "SKILL PROGRESSION TREE",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TarnishedGold
                                )
                                Text(
                                    text = "Toggle disciplines using Attribute Points earned from Wardens.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedParchment
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = TarnishedGold.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .border(1.dp, TarnishedGold, RoundedCornerShape(12.dp))
                                    .testTag("attribute_points_badge")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "${profile.skillPoints} AP",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TarnishedGold
                                    )
                                    Text(
                                        text = "$totalInvestedPoints spent",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedParchment
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SkillBonusPill("HP", "${profile.effectiveMaxHealth()}", CrimsonBlood, Modifier.weight(1f))
                            SkillBonusPill("STAMINA", "${profile.effectiveMaxStamina()}", StaminaEmerald, Modifier.weight(1f))
                            SkillBonusPill("ATK", "${profile.effectiveAttackPower()}", BrightEmber, Modifier.weight(1f))
                            SkillBonusPill("VIALS", "${profile.flaskCharges()}", TarnishedGold, Modifier.weight(1f))
                        }

                        if (profile.unlockedSkills.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onRespecSkills,
                                enabled = !isMutating,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("skill_tree_respec")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RestartAlt,
                                    contentDescription = null,
                                    tint = TarnishedGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reforge & Refund All ($totalInvestedPoints AP)", color = TarnishedGold)
                            }
                        }
                    }
                }
            }

            // Branch Filter Chips
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedBranch == null,
                        onClick = { selectedBranch = null },
                        label = { Text("All Paths") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TarnishedGold,
                            selectedLabelColor = ObsidianBg,
                            containerColor = IronSurface,
                            labelColor = AshenBone
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("branch_filter_all")
                    )
                    SkillBranch.entries.forEach { branch ->
                        val accent = branchAccentColor(branch)
                        FilterChip(
                            selected = selectedBranch == branch,
                            onClick = { selectedBranch = branch },
                            label = { Text(branch.title.removePrefix("Path of ")) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent,
                                selectedLabelColor = ObsidianBg,
                                containerColor = IronSurface,
                                labelColor = AshenBone
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("branch_filter_${branch.name.lowercase()}")
                        )
                    }
                }
            }

            // Branch Cards with Toggleable Skill Nodes
            visibleBranches.forEach { branch ->
                item(key = branch.name) {
                    val branchAccent = branchAccentColor(branch)
                    val nodes = GameCatalog.skills.filter { it.branch == branch }.sortedBy { it.tier }
                    val unlockedCount = nodes.count { it.id in profile.unlockedSkills }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(branch.title, style = MaterialTheme.typography.titleLarge, color = branchAccent)
                                    Text(branch.subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedParchment)
                                }
                                Surface(
                                    color = branchAccent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "$unlockedCount/${nodes.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = branchAccent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = {
                                    if (nodes.isEmpty()) 0f else unlockedCount.toFloat() / nodes.size.toFloat()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = branchAccent,
                                trackColor = IronSurface
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            nodes.forEachIndexed { idx, node ->
                                val isUnlocked = node.id in profile.unlockedSkills
                                val prereqNode = node.prerequisiteId?.let { prereqId ->
                                    GameCatalog.skills.firstOrNull { it.id == prereqId }
                                }
                                val prereqMet = prereqNode == null || prereqNode.id in profile.unlockedSkills
                                val hasEnoughPoints = profile.skillPoints >= node.costPoints
                                val canToggle = !isMutating && (isUnlocked || (prereqMet && hasEnoughPoints))

                                if (idx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 24.dp)
                                            .width(2.dp)
                                            .height(14.dp)
                                            .background(if (prereqMet) branchAccent else CharcoalBorder)
                                    )
                                }

                                SkillToggleRow(
                                    node = node,
                                    prereqName = prereqNode?.name,
                                    accent = branchAccent,
                                    isUnlocked = isUnlocked,
                                    prereqMet = prereqMet,
                                    hasEnoughPoints = hasEnoughPoints,
                                    canToggle = canToggle,
                                    onToggle = { onToggleSkill(node) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillBonusPill(
    label: String,
    value: String,
    accent: Color,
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
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = accent)
    }
}

@Composable
private fun SkillToggleRow(
    node: SkillNode,
    prereqName: String?,
    accent: Color,
    isUnlocked: Boolean,
    prereqMet: Boolean,
    hasEnoughPoints: Boolean,
    canToggle: Boolean,
    onToggle: () -> Unit
) {
    val targetBorderColor = when {
        isUnlocked -> StaminaEmerald
        prereqMet && hasEnoughPoints -> accent.copy(alpha = 0.75f)
        else -> CharcoalBorder
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = spring(stiffness = 450f),
        label = "skill_border_${node.id}"
    )

    val statusHint = when {
        isUnlocked -> "Active • ${node.costPoints} AP invested"
        !prereqMet -> "Requires ${prereqName ?: "previous tier"}"
        !hasEnoughPoints -> "Needs ${node.costPoints} AP"
        else -> "Ready to unlock • ${node.costPoints} AP"
    }
    val statusColor = when {
        isUnlocked -> StaminaEmerald
        !prereqMet || !hasEnoughPoints -> CrimsonBlood.copy(alpha = 0.9f)
        else -> accent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(IronSurface)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(
                enabled = canToggle,
                role = Role.Switch,
                onClick = onToggle
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = when {
                        isUnlocked -> Icons.Filled.CheckCircle
                        prereqMet && hasEnoughPoints -> Icons.Filled.AutoAwesome
                        else -> Icons.Filled.Lock
                    },
                    contentDescription = null,
                    tint = if (isUnlocked) StaminaEmerald else if (prereqMet && hasEnoughPoints) accent else MutedParchment,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Tier ${node.tier}: ${node.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isUnlocked || prereqMet) AshenBone else MutedParchment
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = node.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedParchment
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = statusColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = statusHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Switch(
            checked = isUnlocked,
            onCheckedChange = { onToggle() },
            enabled = canToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = StaminaEmerald,
                uncheckedThumbColor = if (canToggle) accent else MutedParchment,
                uncheckedTrackColor = SlateSurface,
                uncheckedBorderColor = if (canToggle) accent else CharcoalBorder,
                disabledUncheckedThumbColor = MutedParchment.copy(alpha = 0.5f),
                disabledUncheckedTrackColor = ObsidianBg.copy(alpha = 0.6f),
                disabledCheckedThumbColor = ObsidianBg.copy(alpha = 0.7f),
                disabledCheckedTrackColor = StaminaEmerald.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("toggle_skill_${node.id}")
        )
    }
}

private fun branchAccentColor(branch: SkillBranch): Color = when (branch) {
    SkillBranch.IRON -> TarnishedGold
    SkillBranch.CINDER -> BrightEmber
    SkillBranch.MIST -> MistCyan
}
