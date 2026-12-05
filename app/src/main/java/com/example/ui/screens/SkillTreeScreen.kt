package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import com.example.data.model.GameCatalog
import com.example.data.model.PassiveAbilityBonuses
import com.example.data.model.SkillBranch
import com.example.data.model.SkillNode
import com.example.data.model.SkillNodeStatus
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
import com.example.ui.viewmodel.BranchProgressionSummary
import com.example.ui.viewmodel.SkillNodeUiModel
import com.example.ui.viewmodel.SkillTreeStateMapper
import com.example.ui.viewmodel.SkillTreeUiState
import com.example.ui.viewmodel.SkillTreeViewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class AmbientParticleSeed(
    val xFraction: Float,
    val phaseOffset: Float,
    val speedFactor: Float,
    val radiusDp: Float,
    val swayAmplitudeDp: Float,
    val peakAlpha: Float
)

private val READY_NODE_PARTICLES = listOf(
    AmbientParticleSeed(0.08f, 0.05f, 1.0f, 2.4f, 6f, 0.72f),
    AmbientParticleSeed(0.18f, 0.32f, 1.3f, 1.8f, 8f, 0.60f),
    AmbientParticleSeed(0.29f, 0.68f, 0.9f, 2.6f, 5f, 0.80f),
    AmbientParticleSeed(0.41f, 0.19f, 1.15f, 2.0f, 7f, 0.65f),
    AmbientParticleSeed(0.53f, 0.51f, 1.4f, 2.3f, 9f, 0.75f),
    AmbientParticleSeed(0.64f, 0.84f, 0.95f, 1.7f, 6f, 0.58f),
    AmbientParticleSeed(0.75f, 0.42f, 1.25f, 2.5f, 8f, 0.78f),
    AmbientParticleSeed(0.86f, 0.14f, 1.05f, 2.1f, 6f, 0.68f),
    AmbientParticleSeed(0.93f, 0.73f, 1.35f, 1.9f, 5f, 0.62f),
    AmbientParticleSeed(0.48f, 0.91f, 1.1f, 2.7f, 7f, 0.82f)
)

private val BADGE_PARTICLES = listOf(
    AmbientParticleSeed(0.15f, 0.10f, 1.1f, 2.0f, 4f, 0.80f),
    AmbientParticleSeed(0.35f, 0.45f, 1.35f, 2.4f, 5f, 0.85f),
    AmbientParticleSeed(0.55f, 0.78f, 0.95f, 1.8f, 4f, 0.70f),
    AmbientParticleSeed(0.76f, 0.28f, 1.20f, 2.2f, 5f, 0.82f),
    AmbientParticleSeed(0.88f, 0.62f, 1.05f, 1.9f, 3f, 0.72f)
)

@Composable
fun SkillTreeScreen(
    skillTreeViewModel: SkillTreeViewModel,
    onToggleSkill: (SkillNode) -> Unit = { skillTreeViewModel.toggleSkill(it) },
    onRespecSkills: () -> Unit = { skillTreeViewModel.respecAll() },
    modifier: Modifier = Modifier
) {
    val uiState by skillTreeViewModel.uiState.collectAsStateWithLifecycle()
    SkillTreeContent(
        uiState = uiState,
        onSelectBranch = skillTreeViewModel::selectBranch,
        onSelectNode = { node -> skillTreeViewModel.selectNode(node.id) },
        onToggleSkill = { node ->
            skillTreeViewModel.selectNode(node.id)
            onToggleSkill(node)
        },
        onRespecSkills = onRespecSkills,
        modifier = modifier
    )
}

@Composable
fun SkillTreeScreen(
    profile: UserProfile,
    isMutating: Boolean,
    onToggleSkill: (SkillNode) -> Unit,
    onRespecSkills: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedBranch by remember { mutableStateOf<SkillBranch?>(null) }
    var selectedNodeId by remember {
        mutableStateOf(SkillTreeStateMapper.defaultSelectedNodeId(profile))
    }

    val uiState = remember(profile, selectedBranch, selectedNodeId, isMutating) {
        SkillTreeStateMapper.buildUiState(
            profile = profile,
            selectedBranch = selectedBranch,
            selectedNodeId = selectedNodeId,
            isMutating = isMutating
        )
    }

    SkillTreeContent(
        uiState = uiState,
        onSelectBranch = { branch -> selectedBranch = branch },
        onSelectNode = { node -> selectedNodeId = node.id },
        onToggleSkill = { node ->
            selectedNodeId = node.id
            onToggleSkill(node)
        },
        onRespecSkills = onRespecSkills,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillTreeContent(
    uiState: SkillTreeUiState,
    onSelectBranch: (SkillBranch?) -> Unit,
    onSelectNode: (SkillNode) -> Unit,
    onToggleSkill: (SkillNode) -> Unit,
    onRespecSkills: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = uiState.profile
    val progression = uiState.progression
    val totalInvestedPoints = progression.investedSkillPoints
    val hasUnlockableNode = uiState.hasUnlockableNode

    val infiniteTransition = rememberInfiniteTransition(label = "skill_tree_ambient")
    val particleClock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skill_particle_clock"
    )
    val readyPulse by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skill_ready_pulse"
    )

    val animatedHp by animateIntAsState(
        targetValue = progression.effectiveMaxHealth,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "stat_hp"
    )
    val animatedStam by animateIntAsState(
        targetValue = progression.effectiveMaxStamina,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "stat_stam"
    )
    val animatedAtk by animateIntAsState(
        targetValue = progression.effectiveAttackPower,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "stat_atk"
    )
    val animatedVials by animateIntAsState(
        targetValue = progression.flaskCharges,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "stat_vials"
    )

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
                .testTag("skill_tree_list")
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
                                    text = "Lvl ${progression.level} • ${progression.unlockedSkillCount}/${progression.totalSkillCount} Disciplines (${progression.completionPercent}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StaminaEmerald,
                                    modifier = Modifier.testTag("skill_progression_summary")
                                )
                                Text(
                                    text = if (hasUnlockableNode) {
                                        "Attribute Points ready — ignite glowing disciplines below."
                                    } else {
                                        "Toggle disciplines using Attribute Points earned from Wardens."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (hasUnlockableNode) AshenBone else MutedParchment
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))

                            val badgeBorderColor by animateColorAsState(
                                targetValue = if (hasUnlockableNode) {
                                    TarnishedGold.copy(alpha = 0.65f + 0.35f * readyPulse)
                                } else {
                                    CharcoalBorder
                                },
                                animationSpec = tween(250),
                                label = "ap_badge_border"
                            )

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (hasUnlockableNode) {
                                            TarnishedGold.copy(alpha = 0.18f)
                                        } else {
                                            IronSurface
                                        }
                                    )
                                    .border(1.dp, badgeBorderColor, RoundedCornerShape(12.dp))
                                    .testTag("attribute_points_badge")
                            ) {
                                if (profile.skillPoints > 0L) {
                                    AmbientParticleCanvas(
                                        particles = BADGE_PARTICLES,
                                        particleClock = particleClock,
                                        primaryColor = TarnishedGold,
                                        secondaryColor = BrightEmber,
                                        alphaScale = if (hasUnlockableNode) 1f else 0.45f,
                                        modifier = Modifier
                                            .matchParentSize()
                                            .testTag("attribute_points_particles")
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "${profile.skillPoints} AP",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (profile.skillPoints > 0L) TarnishedGold else MutedParchment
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
                            SkillBonusPill("HP", "$animatedHp", CrimsonBlood, Modifier.weight(1f))
                            SkillBonusPill("STAMINA", "$animatedStam", StaminaEmerald, Modifier.weight(1f))
                            SkillBonusPill("ATK", "$animatedAtk", BrightEmber, Modifier.weight(1f))
                            SkillBonusPill("VIALS", "$animatedVials", TarnishedGold, Modifier.weight(1f))
                        }

                        AnimatedVisibility(
                            visible = profile.unlockedSkills.isNotEmpty(),
                            enter = fadeIn(tween(220)),
                            exit = fadeOut(tween(160))
                        ) {
                            OutlinedButton(
                                onClick = onRespecSkills,
                                enabled = !uiState.isMutating,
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

            // Aggregated Passive Ability Bonuses Panel
            item(key = "skill_passive_bonuses") {
                PassiveAbilityBonusesCard(
                    bonuses = uiState.passiveBonuses,
                    activeBonusLabels = uiState.activeBonusLabels,
                    effectivePoise = progression.effectivePoise
                )
            }

            // Branch Filter Chips
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.selectedBranch == null,
                        onClick = { onSelectBranch(null) },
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
                            selected = uiState.selectedBranch == branch,
                            onClick = { onSelectBranch(branch) },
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

            // Interactive Custom Canvas Skill Constellation Map
            item(key = "skill_constellation_canvas") {
                SkillConstellationCard(
                    uiState = uiState,
                    particleClock = particleClock,
                    readyPulse = readyPulse,
                    onSelectNode = onSelectNode,
                    onToggleSkill = onToggleSkill
                )
            }

            // Branch Cards with Toggleable Skill Nodes
            uiState.visibleBranches.forEach { branchSummary ->
                val branch = branchSummary.branch
                item(key = branch.name) {
                    val branchAccent = branchAccentColor(branch)
                    val branchProgress by animateFloatAsState(
                        targetValue = branchSummary.progressFraction,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "branch_progress_${branch.name}"
                    )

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
                                        text = if (branchSummary.isMastered) {
                                            "Mastered ${branchSummary.unlockedCount}/${branchSummary.totalCount}"
                                        } else {
                                            "${branchSummary.unlockedCount}/${branchSummary.totalCount}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = branchAccent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { branchProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = branchAccent,
                                trackColor = IronSurface
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            branchSummary.nodes.forEachIndexed { idx, nodeState ->
                                val node = nodeState.node
                                if (idx > 0) {
                                    val connectorColor by animateColorAsState(
                                        targetValue = when {
                                            nodeState.isUnlocked -> StaminaEmerald
                                            nodeState.prereqMet && nodeState.hasEnoughPoints -> branchAccent
                                            nodeState.prereqMet -> branchAccent.copy(alpha = 0.55f)
                                            else -> CharcoalBorder
                                        },
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "connector_${node.id}"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 24.dp)
                                            .width(2.5.dp)
                                            .height(14.dp)
                                            .background(connectorColor, RoundedCornerShape(2.dp))
                                    )
                                }

                                SkillToggleRow(
                                    node = node,
                                    prereqName = nodeState.prereqName,
                                    accent = branchAccent,
                                    isUnlocked = nodeState.isUnlocked,
                                    prereqMet = nodeState.prereqMet,
                                    hasEnoughPoints = nodeState.hasEnoughPoints,
                                    canToggle = nodeState.canToggle,
                                    isSelected = uiState.selectedNodeId == node.id,
                                    particleClock = particleClock,
                                    readyPulse = readyPulse,
                                    onSelect = { onSelectNode(node) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PassiveAbilityBonusesCard(
    bonuses: PassiveAbilityBonuses,
    activeBonusLabels: List<String>,
    effectivePoise: Int
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
            .testTag("skill_passive_bonuses_card")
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
                Text(
                    text = "ACTIVE PASSIVE BONUSES",
                    style = MaterialTheme.typography.titleMedium,
                    color = TarnishedGold
                )
                Surface(
                    color = if (activeBonusLabels.isNotEmpty()) StaminaEmerald.copy(alpha = 0.16f) else IronSurface,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${activeBonusLabels.size} Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeBonusLabels.isNotEmpty()) StaminaEmerald else MutedParchment,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("passive_bonus_count")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SkillBonusPill("POISE", "$effectivePoise", TarnishedGold, Modifier.weight(1f))
                SkillBonusPill(
                    "GUARD",
                    "${(bonuses.guardDamageAbsorption * 100f).roundToInt()}%",
                    MistCyan,
                    Modifier.weight(1f)
                )
                SkillBonusPill(
                    "REGEN",
                    "${(bonuses.staminaRegenMultiplier * 100f).roundToInt()}%",
                    StaminaEmerald,
                    Modifier.weight(1f)
                )
                SkillBonusPill(
                    "RIPOSTE",
                    String.format(java.util.Locale.US, "%.2fx", bonuses.counterDamageFactor),
                    BrightEmber,
                    Modifier.weight(1f)
                )
            }

            if (activeBonusLabels.isEmpty()) {
                Text(
                    text = "No discipline passives ignited yet. Unlock skills below to awaken combat bonuses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedParchment
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeBonusLabels.forEachIndexed { idx, bonusLabel ->
                        Surface(
                            color = IronSurface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(1.dp, StaminaEmerald.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = bonusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = AshenBone,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("passive_bonus_chip_$idx")
                            )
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
    isSelected: Boolean,
    particleClock: Float,
    readyPulse: Float,
    onSelect: () -> Unit,
    onToggle: () -> Unit
) {
    val isReadyToUnlock = !isUnlocked && prereqMet && hasEnoughPoints

    // Smooth unlock scale + shockwave burst when transitioning into unlocked state
    val unlockScale = remember(node.id) { Animatable(1f) }
    val unlockBurstProgress = remember(node.id) { Animatable(1f) }
    var previousUnlocked by remember(node.id) { mutableStateOf(isUnlocked) }

    LaunchedEffect(isUnlocked) {
        if (isUnlocked && !previousUnlocked) {
            coroutineScope {
                launch {
                    unlockBurstProgress.snapTo(0f)
                    unlockBurstProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                    )
                }
                launch {
                    unlockScale.snapTo(0.97f)
                    unlockScale.animateTo(
                        targetValue = 1.035f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                    unlockScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }
        previousUnlocked = isUnlocked
    }

    val targetBorderColor = when {
        isUnlocked -> StaminaEmerald
        isReadyToUnlock -> accent.copy(alpha = 0.55f + 0.45f * readyPulse)
        isSelected -> TarnishedGold.copy(alpha = 0.7f)
        else -> CharcoalBorder
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = spring(stiffness = 450f),
        label = "skill_border_${node.id}"
    )

    val containerBg by animateColorAsState(
        targetValue = when {
            isUnlocked -> Color(0xFF172620)
            isReadyToUnlock -> Color(0xFF1F1D26)
            else -> IronSurface
        },
        animationSpec = tween(durationMillis = 280),
        label = "skill_bg_${node.id}"
    )

    val statusHint = when {
        isUnlocked -> "Active • ${node.costPoints} AP invested"
        !prereqMet -> "Requires ${prereqName ?: "previous tier"}"
        !hasEnoughPoints -> "Needs ${node.costPoints} AP"
        else -> "Ready to unlock • ${node.costPoints} AP"
    }
    val statusColor by animateColorAsState(
        targetValue = when {
            isUnlocked -> StaminaEmerald
            !prereqMet || !hasEnoughPoints -> CrimsonBlood.copy(alpha = 0.9f)
            else -> accent
        },
        animationSpec = tween(durationMillis = 220),
        label = "skill_status_${node.id}"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = unlockScale.value
                scaleY = unlockScale.value
            }
            .clip(RoundedCornerShape(12.dp))
            .background(containerBg)
            .border(if (isSelected) 1.6.dp else 1.2.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(
                enabled = true,
                role = Role.Switch,
                onClick = {
                    if (canToggle) onToggle() else onSelect()
                }
            )
    ) {
        // Ambient rising ember particles when enough attribute points are available to unlock
        AnimatedVisibility(
            visible = isReadyToUnlock,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.matchParentSize()
        ) {
            AmbientParticleCanvas(
                particles = READY_NODE_PARTICLES,
                particleClock = particleClock,
                primaryColor = accent,
                secondaryColor = TarnishedGold,
                alphaScale = 0.75f + 0.25f * readyPulse,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("skill_particles_${node.id}")
            )
        }

        // One-shot radiant unlock burst ring & sparks
        if (unlockBurstProgress.value < 0.99f) {
            val burst = unlockBurstProgress.value
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .testTag("skill_unlock_burst_${node.id}")
            ) {
                val center = Offset(size.width * 0.85f, size.height * 0.5f)
                val maxRadius = size.width * 0.75f
                val ringAlpha = (1f - burst).coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            StaminaEmerald.copy(alpha = ringAlpha * 0.35f),
                            accent.copy(alpha = ringAlpha * 0.2f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = (maxRadius * (0.25f + burst)).coerceAtLeast(1f)
                    ),
                    radius = maxRadius * (0.25f + burst),
                    center = center
                )
                drawCircle(
                    color = StaminaEmerald.copy(alpha = ringAlpha * 0.8f),
                    radius = (maxRadius * burst * 0.85f).coerceAtLeast(1f),
                    center = center,
                    style = Stroke(width = (3.5.dp.toPx() * (1f - burst)).coerceAtLeast(0.5f))
                )
                for (i in 0 until 10) {
                    val angle = (i * (2f * PI / 10f)).toFloat()
                    val dist = (24.dp.toPx() + burst * 90.dp.toPx())
                    val sparkCenter = Offset(
                        x = center.x + cos(angle) * dist,
                        y = center.y + sin(angle) * dist * 0.55f
                    )
                    drawCircle(
                        color = if (i % 2 == 0) TarnishedGold.copy(alpha = ringAlpha) else StaminaEmerald.copy(alpha = ringAlpha),
                        radius = (3.2.dp.toPx() * (1f - burst * 0.6f)).coerceAtLeast(1f),
                        center = sparkCenter
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val nodeIconState = when {
                        isUnlocked -> 2
                        isReadyToUnlock -> 1
                        else -> 0
                    }
                    AnimatedContent(
                        targetState = nodeIconState,
                        transitionSpec = {
                            (fadeIn(tween(200)) + scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)))
                                .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.75f))
                        },
                        label = "skill_icon_${node.id}"
                    ) { iconState ->
                        Icon(
                            imageVector = when (iconState) {
                                2 -> Icons.Filled.CheckCircle
                                1 -> Icons.Filled.AutoAwesome
                                else -> Icons.Filled.Lock
                            },
                            contentDescription = null,
                            tint = when (iconState) {
                                2 -> StaminaEmerald
                                1 -> accent
                                else -> MutedParchment
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
                    AnimatedContent(
                        targetState = statusHint,
                        transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(140))) },
                        label = "skill_hint_${node.id}"
                    ) { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("skill_node_state_${node.id}")
                        )
                    }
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
}

@Composable
private fun AmbientParticleCanvas(
    particles: List<AmbientParticleSeed>,
    particleClock: Float,
    primaryColor: Color,
    secondaryColor: Color,
    alphaScale: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        particles.forEachIndexed { idx, seed ->
            val t = (particleClock * seed.speedFactor + seed.phaseOffset) % 1f
            val y = h * (1.05f - t * 1.15f)
            val sway = sin((t * 2f * PI + seed.phaseOffset * 6f).toDouble()).toFloat() *
                seed.swayAmplitudeDp.dp.toPx()
            val x = (w * seed.xFraction + sway).coerceIn(4f, w - 4f)

            val fadeEnvelope = when {
                t < 0.2f -> t / 0.2f
                t > 0.75f -> ((1f - t) / 0.25f).coerceAtLeast(0f)
                else -> 1f
            }
            val alpha = (fadeEnvelope * seed.peakAlpha * alphaScale).coerceIn(0f, 1f)
            val coreColor = if (idx % 2 == 0) primaryColor else secondaryColor
            val radius = seed.radiusDp.dp.toPx()

            drawCircle(
                color = coreColor.copy(alpha = alpha * 0.28f),
                radius = radius * 2.4f,
                center = Offset(x, y)
            )
            drawCircle(
                color = coreColor.copy(alpha = alpha),
                radius = radius,
                center = Offset(x, y)
            )
        }
    }
}

@Composable
private fun SkillConstellationCard(
    uiState: SkillTreeUiState,
    particleClock: Float,
    readyPulse: Float,
    onSelectNode: (SkillNode) -> Unit,
    onToggleSkill: (SkillNode) -> Unit
) {
    val profile = uiState.profile
    val selectedBranch = uiState.selectedBranch
    val selectedNodeId = uiState.selectedNodeId
    val selectedNodeModel = uiState.selectedNodeState()
    val selectedNode = selectedNodeModel.node
    val selectedState = selectedNodeModel.status
    val selectedAccent = branchAccentColor(selectedNode.branch)
    val prereqMet = selectedNodeModel.prereqMet
    val canToggleSelected = selectedNodeModel.canToggle

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CharcoalBorder, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CONSTELLATION MAP",
                    style = MaterialTheme.typography.titleMedium,
                    color = TarnishedGold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("skill_state_legend")
                ) {
                    LegendDot("Unlocked", StaminaEmerald)
                    LegendDot("Available", TarnishedGold)
                    LegendDot("Locked", MutedParchment.copy(alpha = 0.65f))
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(236.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1E1A26), ObsidianBg)
                        )
                    )
                    .border(1.dp, CharcoalBorder, RoundedCornerShape(14.dp))
                    .testTag("skill_tree_canvas")
            ) {
                val widthPx = constraints.maxWidth.toFloat()
                val heightPx = constraints.maxHeight.toFloat()
                val density = LocalDensity.current
                val tapTargetPx = with(density) { 48.dp.toPx() }

                val rootCenter = Offset(widthPx * 0.50f, heightPx * 0.13f)
                val branchXFractions = mapOf(
                    SkillBranch.IRON to 0.20f,
                    SkillBranch.CINDER to 0.50f,
                    SkillBranch.MIST to 0.80f
                )
                val tierYFractions = mapOf(
                    1 to 0.35f,
                    2 to 0.56f,
                    3 to 0.77f
                )

                val nodeOffsets = remember(widthPx, heightPx) {
                    GameCatalog.skills.associateWith { node ->
                        Offset(
                            x = widthPx * (branchXFractions[node.branch] ?: 0.5f),
                            y = heightPx * (tierYFractions[node.tier] ?: 0.5f)
                        )
                    }
                }
                val statusById = remember(uiState.nodes) {
                    uiState.nodes.associate { it.node.id to it.status }
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Subtle astronomical rings anchored at Ashen Crown Core
                    listOf(0.28f, 0.52f, 0.76f).forEach { frac ->
                        drawCircle(
                            color = CharcoalBorder.copy(alpha = 0.35f),
                            radius = size.width * frac * 0.55f,
                            center = rootCenter,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }

                    // Draw branch connection paths (Root -> Tier 1 -> Tier 2 -> Tier 3)
                    GameCatalog.skills.forEach { node ->
                        val start = if (node.prerequisiteId == null) {
                            rootCenter
                        } else {
                            val parent = GameCatalog.skills.first { it.id == node.prerequisiteId }
                            nodeOffsets[parent] ?: rootCenter
                        }
                        val end = nodeOffsets[node] ?: return@forEach
                        val nodeAcq = statusById[node.id] ?: SkillNodeStatus.LOCKED
                        val branchColor = branchAccentColor(node.branch)
                        val branchDimmed = selectedBranch != null && selectedBranch != node.branch
                        val alphaScale = if (branchDimmed) 0.28f else 1f

                        val path = Path().apply {
                            moveTo(start.x, start.y)
                            val midY = (start.y + end.y) * 0.5f
                            cubicTo(start.x, midY, end.x, midY, end.x, end.y)
                        }

                        when (nodeAcq) {
                            SkillNodeStatus.UNLOCKED -> {
                                drawPath(
                                    path = path,
                                    color = StaminaEmerald.copy(alpha = 0.28f * alphaScale),
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawPath(
                                    path = path,
                                    color = StaminaEmerald.copy(alpha = 0.95f * alphaScale),
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            SkillNodeStatus.AVAILABLE -> {
                                drawPath(
                                    path = path,
                                    color = branchColor.copy(alpha = (0.45f + 0.45f * readyPulse) * alphaScale),
                                    style = Stroke(
                                        width = 2.4.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        pathEffect = PathEffect.dashPathEffect(
                                            floatArrayOf(12f, 8f),
                                            phase = -particleClock * 40f
                                        )
                                    )
                                )
                            }
                            SkillNodeStatus.LOCKED -> {
                                val prereqDone = node.prerequisiteId == null || node.prerequisiteId in profile.unlockedSkills
                                val lineColor = if (prereqDone) {
                                    branchColor.copy(alpha = 0.35f * alphaScale)
                                } else {
                                    CharcoalBorder.copy(alpha = 0.65f * alphaScale)
                                }
                                drawPath(
                                    path = path,
                                    color = lineColor,
                                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                    }

                    // Draw Ashen Crown Root Emblem
                    drawCircle(
                        color = TarnishedGold.copy(alpha = 0.22f),
                        radius = 18.dp.toPx(),
                        center = rootCenter
                    )
                    drawCircle(
                        color = TarnishedGold,
                        radius = 10.dp.toPx(),
                        center = rootCenter
                    )
                    drawCircle(
                        color = ObsidianBg,
                        radius = 4.dp.toPx(),
                        center = rootCenter
                    )

                    // Draw Skill Nodes reflecting acquisition state
                    nodeOffsets.forEach { (node, pos) ->
                        val acq = statusById[node.id] ?: SkillNodeStatus.LOCKED
                        val branchColor = branchAccentColor(node.branch)
                        val isSelected = node.id == selectedNodeId
                        val dimmed = selectedBranch != null && selectedBranch != node.branch
                        val alphaScale = if (dimmed) 0.35f else 1f
                        val nodeRadius = 13.dp.toPx()

                        if (isSelected) {
                            drawCircle(
                                color = AshenBone.copy(alpha = 0.85f),
                                radius = nodeRadius + 6.dp.toPx(),
                                center = pos,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }

                        when (acq) {
                            SkillNodeStatus.UNLOCKED -> {
                                drawCircle(
                                    color = StaminaEmerald.copy(alpha = 0.24f * alphaScale),
                                    radius = nodeRadius + 8.dp.toPx(),
                                    center = pos
                                )
                                drawCircle(
                                    color = StaminaEmerald.copy(alpha = alphaScale),
                                    radius = nodeRadius,
                                    center = pos
                                )
                                drawCircle(
                                    color = AshenBone.copy(alpha = alphaScale),
                                    radius = 4.5.dp.toPx(),
                                    center = pos
                                )
                            }
                            SkillNodeStatus.AVAILABLE -> {
                                drawCircle(
                                    color = branchColor.copy(alpha = (0.20f + 0.22f * readyPulse) * alphaScale),
                                    radius = nodeRadius + (6f + 4f * readyPulse).dp.toPx(),
                                    center = pos
                                )
                                drawCircle(
                                    color = IronSurface,
                                    radius = nodeRadius,
                                    center = pos
                                )
                                drawCircle(
                                    color = branchColor.copy(alpha = alphaScale),
                                    radius = nodeRadius,
                                    center = pos,
                                    style = Stroke(width = 2.6.dp.toPx())
                                )
                                drawCircle(
                                    color = TarnishedGold.copy(alpha = alphaScale),
                                    radius = 4.dp.toPx(),
                                    center = pos
                                )
                            }
                            SkillNodeStatus.LOCKED -> {
                                drawCircle(
                                    color = ObsidianBg,
                                    radius = nodeRadius,
                                    center = pos
                                )
                                drawCircle(
                                    color = CharcoalBorder.copy(alpha = 0.9f * alphaScale),
                                    radius = nodeRadius,
                                    center = pos,
                                    style = Stroke(width = 1.8.dp.toPx())
                                )
                            }
                        }
                    }
                }

                // Accessible 48.dp touch targets aligned over each node on the Canvas
                nodeOffsets.forEach { (node, pos) ->
                    val acq = statusById[node.id] ?: SkillNodeStatus.LOCKED
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (pos.x - tapTargetPx * 0.5f).roundToInt(),
                                    y = (pos.y - tapTargetPx * 0.5f).roundToInt()
                                )
                            }
                            .size(48.dp)
                            .clip(CircleShape)
                            .semantics {
                                contentDescription = "Tier ${node.tier} ${node.name}, ${acq.label}"
                            }
                            .clickable { onSelectNode(node) }
                            .testTag("canvas_node_${node.id}")
                    )
                }

                // Branch Column Headers near the bottom of the Canvas
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 6.dp, start = 24.dp, end = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("IRON", style = MaterialTheme.typography.labelSmall, color = TarnishedGold)
                    Text("CINDER", style = MaterialTheme.typography.labelSmall, color = BrightEmber)
                    Text("MIST", style = MaterialTheme.typography.labelSmall, color = MistCyan)
                }
            }

            // Selected Skill Node Inspector & Direct Unlock Action
            Surface(
                color = IronSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        when (selectedState) {
                            SkillNodeStatus.UNLOCKED -> StaminaEmerald
                            SkillNodeStatus.AVAILABLE -> selectedAccent
                            SkillNodeStatus.LOCKED -> CharcoalBorder
                        },
                        RoundedCornerShape(12.dp)
                    )
                    .testTag("skill_canvas_inspector")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "T${selectedNode.tier} • ${selectedNode.name}",
                                style = MaterialTheme.typography.titleSmall,
                                color = AshenBone,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = when (selectedState) {
                                    SkillNodeStatus.UNLOCKED -> StaminaEmerald.copy(alpha = 0.2f)
                                    SkillNodeStatus.AVAILABLE -> selectedAccent.copy(alpha = 0.2f)
                                    SkillNodeStatus.LOCKED -> CrimsonBlood.copy(alpha = 0.18f)
                                },
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = selectedState.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (selectedState) {
                                        SkillNodeStatus.UNLOCKED -> StaminaEmerald
                                        SkillNodeStatus.AVAILABLE -> selectedAccent
                                        SkillNodeStatus.LOCKED -> CrimsonBlood
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (selectedState == SkillNodeStatus.LOCKED && !prereqMet) {
                                "${selectedNode.description} (Requires ${selectedNodeModel.prereqName ?: "previous tier"})"
                            } else {
                                selectedNode.description
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedParchment
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Button(
                        onClick = { onToggleSkill(selectedNode) },
                        enabled = canToggleSelected,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when (selectedState) {
                                SkillNodeStatus.UNLOCKED -> CharcoalBorder
                                SkillNodeStatus.AVAILABLE -> selectedAccent
                                SkillNodeStatus.LOCKED -> SlateSurface
                            },
                            contentColor = if (selectedState == SkillNodeStatus.AVAILABLE) ObsidianBg else AshenBone
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("canvas_unlock_button")
                    ) {
                        Text(
                            text = when (selectedState) {
                                SkillNodeStatus.UNLOCKED -> "Refund"
                                SkillNodeStatus.AVAILABLE -> "Unlock (${selectedNode.costPoints} AP)"
                                SkillNodeStatus.LOCKED -> "Locked"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedParchment
        )
    }
}

private fun branchAccentColor(branch: SkillBranch): Color = when (branch) {
    SkillBranch.IRON -> TarnishedGold
    SkillBranch.CINDER -> BrightEmber
    SkillBranch.MIST -> MistCyan
}
