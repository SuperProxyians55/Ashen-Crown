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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
    val hasUnlockableNode = remember(profile.unlockedSkills, profile.skillPoints) {
        GameCatalog.skills.any { node ->
            val unlocked = node.id in profile.unlockedSkills
            val prereqMet = node.prerequisiteId == null || node.prerequisiteId in profile.unlockedSkills
            !unlocked && prereqMet && profile.skillPoints >= node.costPoints
        }
    }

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
        targetValue = profile.effectiveMaxHealth(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "stat_hp"
    )
    val animatedStam by animateIntAsState(
        targetValue = profile.effectiveMaxStamina(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "stat_stam"
    )
    val animatedAtk by animateIntAsState(
        targetValue = profile.effectiveAttackPower(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "stat_atk"
    )
    val animatedVials by animateIntAsState(
        targetValue = profile.flaskCharges(),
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
                    val branchProgress by animateFloatAsState(
                        targetValue = if (nodes.isEmpty()) 0f else unlockedCount.toFloat() / nodes.size.toFloat(),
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
                                        text = "$unlockedCount/${nodes.size}",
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

                            nodes.forEachIndexed { idx, node ->
                                val isUnlocked = node.id in profile.unlockedSkills
                                val prereqNode = node.prerequisiteId?.let { prereqId ->
                                    GameCatalog.skills.firstOrNull { it.id == prereqId }
                                }
                                val prereqMet = prereqNode == null || prereqNode.id in profile.unlockedSkills
                                val hasEnoughPoints = profile.skillPoints >= node.costPoints
                                val canToggle = !isMutating && (isUnlocked || (prereqMet && hasEnoughPoints))

                                if (idx > 0) {
                                    val connectorColor by animateColorAsState(
                                        targetValue = when {
                                            isUnlocked -> StaminaEmerald
                                            prereqMet && hasEnoughPoints -> branchAccent
                                            prereqMet -> branchAccent.copy(alpha = 0.55f)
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
                                    prereqName = prereqNode?.name,
                                    accent = branchAccent,
                                    isUnlocked = isUnlocked,
                                    prereqMet = prereqMet,
                                    hasEnoughPoints = hasEnoughPoints,
                                    canToggle = canToggle,
                                    particleClock = particleClock,
                                    readyPulse = readyPulse,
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
    particleClock: Float,
    readyPulse: Float,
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
            .border(1.2.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(
                enabled = canToggle,
                role = Role.Switch,
                onClick = onToggle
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

private fun branchAccentColor(branch: SkillBranch): Color = when (branch) {
    SkillBranch.IRON -> TarnishedGold
    SkillBranch.CINDER -> BrightEmber
    SkillBranch.MIST -> MistCyan
}
