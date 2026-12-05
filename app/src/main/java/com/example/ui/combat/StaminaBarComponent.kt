package com.example.ui.combat

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MistCyan
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PoiseAmber
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.StormIndigo
import com.example.ui.theme.TarnishedGold
import com.example.ui.viewmodel.StaminaState
import com.example.ui.viewmodel.StaminaViewModel
import java.util.Locale

/**
 * Reusable Compose stamina bar component bound directly to [StaminaViewModel],
 * visualizing real-time stamina depletion trails, regen delay countdowns,
 * exhaustion recovery thresholds, and active regeneration pulses during combat.
 */
@Composable
fun StaminaBarComponent(
    staminaViewModel: StaminaViewModel,
    modifier: Modifier = Modifier,
    parryWindowActive: Boolean = false,
    showHeaderRow: Boolean = true,
    showActionDetails: Boolean = false,
    barHeight: Dp = 10.dp,
    containerTag: String = "stamina_bar_component",
    textTag: String = "hud_stamina_text",
    barTag: String = "hud_stamina_bar",
    statusTag: String = "hud_stamina_status"
) {
    val staminaState by staminaViewModel.staminaState.collectAsStateWithLifecycle()

    StaminaBarDisplay(
        staminaState = staminaState,
        modifier = modifier,
        parryWindowActive = parryWindowActive,
        showHeaderRow = showHeaderRow,
        showActionDetails = showActionDetails,
        barHeight = barHeight,
        containerTag = containerTag,
        textTag = textTag,
        barTag = barTag,
        statusTag = statusTag
    )
}

@Composable
fun StaminaBarDisplay(
    staminaState: StaminaState,
    modifier: Modifier = Modifier,
    parryWindowActive: Boolean = false,
    showHeaderRow: Boolean = true,
    showActionDetails: Boolean = false,
    barHeight: Dp = 10.dp,
    containerTag: String = "stamina_bar_component",
    textTag: String = "hud_stamina_text",
    barTag: String = "hud_stamina_bar",
    statusTag: String = "hud_stamina_status"
) {
    val targetProgress = staminaState.progress
    val instantProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(stiffness = 620f),
        label = "stamina_instant_progress"
    )
    val trailingDepletionProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 620, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "stamina_depletion_trail"
    )

    val regenTransition = rememberInfiniteTransition(label = "stamina_regen_pulse")
    val regenShimmerPhase by regenTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stamina_regen_shimmer"
    )

    val accentColor by animateColorAsState(
        targetValue = when {
            parryWindowActive -> TarnishedGold
            staminaState.isInvulnerable -> BrightEmber
            staminaState.isExhausted -> PoiseAmber
            staminaState.isGuardActive -> StormIndigo
            else -> StaminaEmerald
        },
        animationSpec = tween(durationMillis = 180),
        label = "stamina_accent_color"
    )

    val borderColor = when {
        staminaState.isInvulnerable -> BrightEmber
        staminaState.isExhausted -> PoiseAmber
        staminaState.isRegenerating -> StaminaEmerald.copy(alpha = 0.7f)
        else -> CharcoalBorder
    }

    val statusText = when {
        parryWindowActive -> "PARRY ACTIVE"
        staminaState.isInvulnerable -> "I-FRAMES"
        staminaState.isExhausted && staminaState.isRegenerating ->
            String.format(Locale.US, "RECOVERING +%.0f/s", staminaState.effectiveRegenPerSecond)
        staminaState.isExhausted -> "RECOVERING"
        staminaState.regenDelayRemaining > 0f ->
            String.format(Locale.US, "DELAY %.1fs", staminaState.regenDelayRemaining)
        staminaState.isRegenerating ->
            String.format(Locale.US, "+%.0f/s", staminaState.effectiveRegenPerSecond)
        else -> "READY"
    }

    val headerText = when {
        staminaState.isInvulnerable ->
            "STAMINA ${staminaState.currentStamina.toInt()}/${staminaState.maxStamina.toInt()} • INVULNERABLE"
        staminaState.isExhausted ->
            "STAMINA ${staminaState.currentStamina.toInt()}/${staminaState.maxStamina.toInt()} • EXHAUSTED"
        else ->
            "STAMINA ${staminaState.currentStamina.toInt()}/${staminaState.maxStamina.toInt()}"
    }

    val trailFraction = maxOf(instantProgress, trailingDepletionProgress)
    val hasActiveDepletionTrail = trailingDepletionProgress > instantProgress + 0.01f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(containerTag)
            .semantics {
                contentDescription = "$headerText, $statusText"
            }
    ) {
        if (showHeaderRow) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = headerText,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        staminaState.isInvulnerable -> BrightEmber
                        staminaState.isExhausted -> PoiseAmber
                        else -> MutedParchment
                    },
                    modifier = Modifier.testTag(textTag)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (staminaState.isRegenerating || staminaState.isInvulnerable) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.testTag(statusTag)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Soulslike dual-layer stamina bar: receding depletion trail + active gradient fill + regen shimmer + 25% exhaustion marker
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(5.dp))
                .background(IronSurface)
                .border(1.dp, borderColor, RoundedCornerShape(5.dp))
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = targetProgress,
                        range = 0f..1f
                    )
                }
                .testTag(barTag)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barW = size.width
                val barH = size.height

                // Depletion ghost trail showing recently spent stamina chunk
                if (trailFraction > instantProgress + 0.004f) {
                    val activeW = barW * instantProgress
                    val trailW = barW * trailFraction
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                BrightEmber.copy(alpha = 0.72f),
                                PoiseAmber.copy(alpha = 0.50f)
                            ),
                            startX = activeW,
                            endX = trailW
                        ),
                        topLeft = Offset(activeW, 0f),
                        size = Size((trailW - activeW).coerceAtLeast(0f), barH)
                    )
                }

                // Active stamina fill
                val fillW = barW * instantProgress
                if (fillW > 0f) {
                    val fillColors = when {
                        staminaState.isInvulnerable -> listOf(BrightEmber, TarnishedGold)
                        staminaState.isExhausted -> listOf(PoiseAmber.copy(alpha = 0.8f), PoiseAmber)
                        staminaState.isGuardActive -> listOf(StormIndigo, MistCyan.copy(alpha = 0.85f))
                        else -> listOf(StaminaEmerald.copy(alpha = 0.82f), StaminaEmerald)
                    }
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = fillColors,
                            startX = 0f,
                            endX = fillW.coerceAtLeast(1f)
                        ),
                        topLeft = Offset.Zero,
                        size = Size(fillW, barH)
                    )

                    // Animated regeneration shimmer sweep while recovering stamina
                    if (staminaState.isRegenerating) {
                        val pulseX = (regenShimmerPhase * fillW)
                        val shimmerWidth = (fillW * 0.28f).coerceAtLeast(14f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.32f),
                                    Color.Transparent
                                ),
                                startX = (pulseX - shimmerWidth).coerceAtLeast(0f),
                                endX = (pulseX + shimmerWidth).coerceAtMost(fillW)
                            ),
                            topLeft = Offset.Zero,
                            size = Size(fillW, barH)
                        )

                        // Leading recovery edge highlight
                        drawRect(
                            color = AshenBone.copy(alpha = 0.55f),
                            topLeft = Offset((fillW - 3f).coerceAtLeast(0f), 0f),
                            size = Size(3f.coerceAtMost(fillW), barH)
                        )
                    }
                }

                // Quarter-segment notch dividers for quick stamina-cost estimation
                for (segment in 1..3) {
                    val dividerX = barW * (segment * 0.25f)
                    drawLine(
                        color = ObsidianBg.copy(alpha = 0.45f),
                        start = Offset(dividerX, 0f),
                        end = Offset(dividerX, barH),
                        strokeWidth = 1.5f
                    )
                }

                // Exhaustion recovery threshold marker at 25% max stamina
                if (staminaState.isExhausted) {
                    val thresholdX = barW * StaminaState.EXHAUSTION_RECOVERY_RATIO
                    drawLine(
                        color = TarnishedGold,
                        start = Offset(thresholdX, 0f),
                        end = Offset(thresholdX, barH),
                        strokeWidth = 3f
                    )
                }
            }

            if (hasActiveDepletionTrail) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(trailFraction)
                        .fillMaxHeight()
                        .testTag("stamina_depletion_trail")
                )
            }
            if (staminaState.isExhausted) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(StaminaState.EXHAUSTION_RECOVERY_RATIO)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(TarnishedGold)
                            .testTag("stamina_exhausted_threshold")
                    )
                }
            }
        }

        if (showActionDetails) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = staminaState.lastActionLabel ?: "Stamina ready for combat actions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedParchment,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stamina_last_action")
                )
                if (staminaState.weatherRegenMultiplier != 1.0f || staminaState.skillRegenMultiplier != 1.0f) {
                    val combinedPct = ((staminaState.weatherRegenMultiplier * staminaState.skillRegenMultiplier) * 100f).toInt()
                    Surface(
                        color = IronSurface,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.border(1.dp, CharcoalBorder, RoundedCornerShape(6.dp))
                    ) {
                        Text(
                            text = "Regen $combinedPct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (combinedPct >= 100) StaminaEmerald else PoiseAmber,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
