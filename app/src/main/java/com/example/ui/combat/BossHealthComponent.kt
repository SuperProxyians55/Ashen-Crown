package com.example.ui.combat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MistCyan
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PoiseAmber
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.StormIndigo
import com.example.ui.theme.TarnishedGold
import com.example.ui.viewmodel.BossUiState
import com.example.ui.viewmodel.BossViewModel

@Composable
fun BossHealthComponent(
    bossViewModel: BossViewModel,
    modifier: Modifier = Modifier,
    showDefeatBanner: Boolean = true,
    onBossDefeated: ((BossUiState) -> Unit)? = null
) {
    val state by bossViewModel.bossState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isDefeated, state.bossId) {
        if (state.isDefeated) {
            onBossDefeated?.invoke(state)
        }
    }

    BossHealthDisplay(
        state = state,
        showDefeatBanner = showDefeatBanner,
        modifier = modifier
    )
}

@Composable
fun BossHealthDisplay(
    state: BossUiState,
    modifier: Modifier = Modifier,
    showDefeatBanner: Boolean = true
) {
    val instantHealthProgress by animateFloatAsState(
        targetValue = state.healthProgress,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "boss_hp_instant"
    )
    val trailingDamageProgress by animateFloatAsState(
        targetValue = state.healthProgress,
        animationSpec = tween(durationMillis = 700, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "boss_hp_trailing"
    )
    val poiseProgress by animateFloatAsState(
        targetValue = state.poiseProgress,
        animationSpec = tween(durationMillis = 180),
        label = "boss_poise"
    )

    val borderColor = when {
        state.isDefeated -> TarnishedGold
        state.isStaggered -> PoiseAmber
        state.isPhaseTwo -> BrightEmber
        else -> CharcoalBorder
    }

    val barBrush = when {
        state.isDefeated -> Brush.horizontalGradient(listOf(CharcoalBorder, CharcoalBorder))
        state.isPhaseTwo -> Brush.horizontalGradient(listOf(CrimsonBlood, BrightEmber))
        else -> Brush.horizontalGradient(listOf(CrimsonBlood, CrimsonBlood.copy(alpha = 0.85f)))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("boss_health_component")
            .semantics {
                contentDescription = "${state.bossName}, ${state.bossTitle}, Health ${state.currentHp.toInt()} of ${state.maxHp.toInt()}"
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${state.bossName}, ${state.bossTitle}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (state.isDefeated) TarnishedGold else AshenBone,
                    modifier = Modifier.testTag("boss_name_title")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = state.statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            state.isDefeated -> TarnishedGold
                            state.isStaggered -> PoiseAmber
                            state.isPhaseTwo -> BrightEmber
                            else -> MutedParchment
                        }
                    )
                    if (!state.isDefeated) {
                        val patternColor = when {
                            state.isStaggered -> PoiseAmber
                            state.isDefensivePattern -> MistCyan
                            state.bossPattern == BossCombatPattern.ENRAGED_ASSAULT -> BrightEmber
                            else -> CrimsonBlood
                        }
                        Surface(
                            color = patternColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .border(1.dp, patternColor.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = state.bossPattern.displayName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = patternColor,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("boss_pattern_badge")
                            )
                        }
                    }
                    if (state.lastDamageTaken > 0f && !state.isDefeated) {
                        Text(
                            text = "-${state.lastDamageTaken.toInt()} DMG",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrightEmber,
                            modifier = Modifier.testTag("boss_last_damage")
                        )
                    }
                }
            }

            Surface(
                color = IronSurface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.border(1.dp, borderColor, RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = "${state.currentHp.toInt()} / ${state.maxHp.toInt()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.isCriticalHealth) BrightEmber else AshenBone,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("boss_hp_text")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Dual-layer Soulslike Boss Health Bar (trailing ghost damage + active crimson fill)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(IronSurface)
                .border(1.dp, borderColor, RoundedCornerShape(6.dp))
                .testTag("boss_health_bar")
        ) {
            val trailFraction = maxOf(instantHealthProgress, trailingDamageProgress)
            if (trailFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(trailFraction)
                        .fillMaxHeight()
                        .background(PoiseAmber.copy(alpha = 0.65f))
                )
            }
            if (instantHealthProgress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(instantHealthProgress)
                        .fillMaxHeight()
                        .background(brush = barBrush)
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        // Boss Poise Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LinearProgressIndicator(
                progress = { if (state.isDefeated) 0f else poiseProgress },
                modifier = Modifier
                    .weight(0.6f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .testTag("boss_poise_bar"),
                color = if (state.isStaggered) BrightEmber else PoiseAmber,
                trackColor = IronSurface
            )
            if (state.isStaggered && !state.isDefeated) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Whatshot,
                        contentDescription = null,
                        tint = PoiseAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "RIPOSTE READY",
                        style = MaterialTheme.typography.labelSmall,
                        color = PoiseAmber
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(0.4f))
            }
        }

        AnimatedVisibility(
            visible = showDefeatBanner && state.isDefeated,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(150))
        ) {
            Surface(
                color = SlateSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .border(1.dp, TarnishedGold, RoundedCornerShape(10.dp))
                    .testTag("boss_defeat_banner")
            ) {
                Row(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(TarnishedGold.copy(alpha = 0.14f), ObsidianBg.copy(alpha = 0.4f))
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Boss Defeated",
                        tint = TarnishedGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = state.statusBannerText ?: "HEIR OF ASHES SLAIN",
                        style = MaterialTheme.typography.labelLarge,
                        color = TarnishedGold
                    )
                }
            }
        }
    }
}
