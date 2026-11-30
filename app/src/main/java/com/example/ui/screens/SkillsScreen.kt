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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GameCatalog
import com.example.data.model.SkillBranch
import com.example.data.model.SkillNode
import com.example.data.model.UserProfile
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MistCyan
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.TarnishedGold

@Composable
fun SkillsScreen(
    profile: UserProfile,
    isMutating: Boolean,
    onUnlockSkill: (SkillNode) -> Unit,
    modifier: Modifier = Modifier
) {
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SKILL PROGRESSION TREE", style = MaterialTheme.typography.titleLarge, color = TarnishedGold)
                            Text(
                                text = "Earn Skill Points by vanquishing Wardens in the Arena.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedParchment
                            )
                        }
                        Surface(
                            color = TarnishedGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.border(1.dp, TarnishedGold, RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = "${profile.skillPoints} SP",
                                style = MaterialTheme.typography.titleMedium,
                                color = TarnishedGold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            SkillBranch.entries.forEach { branch ->
                item(key = branch.name) {
                    val branchAccent = when (branch) {
                        SkillBranch.IRON -> TarnishedGold
                        SkillBranch.CINDER -> BrightEmber
                        SkillBranch.MIST -> MistCyan
                    }
                    val nodes = GameCatalog.skills.filter { it.branch == branch }.sortedBy { it.tier }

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
                            Text(branch.title, style = MaterialTheme.typography.titleLarge, color = branchAccent)
                            Text(branch.subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedParchment)

                            nodes.forEachIndexed { idx, node ->
                                val unlocked = node.id in profile.unlockedSkills
                                val prereqMet = node.prerequisiteId == null || node.prerequisiteId in profile.unlockedSkills
                                val canAfford = profile.skillPoints >= node.costPoints

                                if (idx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 24.dp)
                                            .width(2.dp)
                                            .height(14.dp)
                                            .background(if (prereqMet) branchAccent else CharcoalBorder)
                                    )
                                }

                                SkillNodeRow(
                                    node = node,
                                    accent = branchAccent,
                                    isUnlocked = unlocked,
                                    prereqMet = prereqMet,
                                    canAfford = canAfford,
                                    isMutating = isMutating,
                                    onUnlock = { onUnlockSkill(node) }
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
private fun SkillNodeRow(
    node: SkillNode,
    accent: androidx.compose.ui.graphics.Color,
    isUnlocked: Boolean,
    prereqMet: Boolean,
    canAfford: Boolean,
    isMutating: Boolean,
    onUnlock: () -> Unit
) {
    val borderColor = when {
        isUnlocked -> StaminaEmerald
        prereqMet -> accent.copy(alpha = 0.7f)
        else -> CharcoalBorder
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(IronSurface, RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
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
                        prereqMet -> Icons.Filled.AutoAwesome
                        else -> Icons.Filled.Lock
                    },
                    contentDescription = null,
                    tint = if (isUnlocked) StaminaEmerald else if (prereqMet) accent else MutedParchment,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Tier ${node.tier}: ${node.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (prereqMet || isUnlocked) AshenBone else MutedParchment
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = node.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedParchment
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        if (isUnlocked) {
            Text(
                text = "MASTERED",
                style = MaterialTheme.typography.labelMedium,
                color = StaminaEmerald
            )
        } else {
            Button(
                onClick = onUnlock,
                enabled = !isMutating && prereqMet && canAfford,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = ObsidianBg
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("unlock_skill_${node.id}")
            ) {
                Text("Unlock (${node.costPoints} SP)", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
