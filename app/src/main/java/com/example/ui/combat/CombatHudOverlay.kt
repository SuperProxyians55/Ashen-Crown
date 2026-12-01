package com.example.ui.combat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PoiseAmber
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.StormIndigo
import com.example.ui.theme.TarnishedGold
import com.example.ui.viewmodel.BossUiState
import com.example.ui.viewmodel.BossViewModel
import com.example.ui.viewmodel.StaminaState
import com.example.ui.viewmodel.StaminaViewModel
import com.example.weather.WeatherState
import java.util.Locale

/**
 * Real-time combat HUD overlay bound directly to [StaminaViewModel] and [BossViewModel],
 * displaying live combo multipliers, animated stamina & health bars, weather status, and boss vitals.
 */
@Composable
fun CombatHudOverlay(
    staminaViewModel: StaminaViewModel,
    bossViewModel: BossViewModel,
    weatherState: WeatherState,
    playerHp: Float,
    playerMaxHp: Float,
    flaskCharges: Int,
    combatEnded: Boolean,
    onExitArena: () -> Unit,
    onHealClick: () -> Unit,
    modifier: Modifier = Modifier,
    counterWindowRemaining: Float = 0f,
    counterWindowDuration: Float = 2.2f,
    parryWindowActive: Boolean = false,
    bottomControls: @Composable () -> Unit = {}
) {
    val staminaState by staminaViewModel.staminaState.collectAsStateWithLifecycle()
    val comboState by staminaViewModel.comboState.collectAsStateWithLifecycle()
    val bossState by bossViewModel.bossState.collectAsStateWithLifecycle()

    CombatHudOverlayContent(
        staminaState = staminaState,
        comboState = comboState,
        bossState = bossState,
        weatherState = weatherState,
        playerHp = playerHp,
        playerMaxHp = playerMaxHp,
        flaskCharges = flaskCharges,
        combatEnded = combatEnded,
        onExitArena = onExitArena,
        onHealClick = onHealClick,
        modifier = modifier,
        counterWindowRemaining = counterWindowRemaining,
        counterWindowDuration = counterWindowDuration,
        parryWindowActive = parryWindowActive,
        bottomControls = bottomControls
    )
}

@Composable
fun CombatHudOverlayContent(
    staminaState: StaminaState,
    comboState: ComboState,
    bossState: BossUiState,
    weatherState: WeatherState,
    playerHp: Float,
    playerMaxHp: Float,
    flaskCharges: Int,
    combatEnded: Boolean,
    onExitArena: () -> Unit,
    onHealClick: () -> Unit,
    modifier: Modifier = Modifier,
    counterWindowRemaining: Float = 0f,
    counterWindowDuration: Float = 2.2f,
    parryWindowActive: Boolean = false,
    bottomControls: @Composable () -> Unit = {}
) {
    val comboPopScale = remember { Animatable(1f) }
    LaunchedEffect(comboState.hitCount) {
        if (comboState.hitCount > 0) {
            comboPopScale.snapTo(1.12f)
            comboPopScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val animatedHpProgress by animateFloatAsState(
        targetValue = if (playerMaxHp > 0f) (playerHp / playerMaxHp).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "hud_hp_progress"
    )
    val animatedStaminaProgress by animateFloatAsState(
        targetValue = staminaState.progress,
        animationSpec = spring(stiffness = 600f),
        label = "hud_stamina_progress"
    )
    val staminaColor by animateColorAsState(
        targetValue = when {
            staminaState.isInvulnerable -> BrightEmber
            staminaState.isExhausted -> PoiseAmber
            staminaState.isGuardActive -> StormIndigo
            else -> StaminaEmerald
        },
        animationSpec = tween(durationMillis = 180),
        label = "hud_stamina_color"
    )

    val weatherPalette = weatherState.themePalette

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("combat_hud_overlay")
    ) {
        // Top HUD: Back button, Dynamic Weather Pill, Active Combo Pill, and BossHealthDisplay
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onExitArena,
                    modifier = Modifier
                        .size(48.dp)
                        .background(IronSurface.copy(alpha = 0.85f), CircleShape)
                        .testTag("arena_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retreat from Arena",
                        tint = AshenBone
                    )
                }

                Surface(
                    color = weatherPalette.surfaceTint.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .border(1.dp, weatherPalette.borderTint, RoundedCornerShape(20.dp))
                        .semantics(mergeDescendants = true) {}
                        .testTag("hud_weather_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Weather Condition",
                            tint = weatherPalette.primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = weatherState.condition.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = AshenBone
                        )
                    }
                }

                // Active Combo Multiplier Pill
                Surface(
                    color = if (comboState.damageMultiplier >= 1.75f) {
                        BrightEmber.copy(alpha = 0.24f)
                    } else {
                        IronSurface.copy(alpha = 0.88f)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = comboPopScale.value
                            scaleY = comboPopScale.value
                        }
                        .border(
                            1.dp,
                            if (comboState.damageMultiplier >= 1.75f) BrightEmber else CharcoalBorder,
                            RoundedCornerShape(12.dp)
                        )
                        .semantics(mergeDescendants = true) {}
                        .testTag("arena_combo_pill")
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.2fx COMBO", comboState.damageMultiplier),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (comboState.damageMultiplier >= 1.75f) BrightEmber else TarnishedGold
                        )
                        if (comboState.isComboActive) {
                            Text(
                                text = buildString {
                                    append(comboState.sequenceNotation())
                                    comboState.activeChainName?.let { append(" • $it") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = AshenBone
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            LinearProgressIndicator(
                                progress = { comboState.decayProgress },
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = BrightEmber,
                                trackColor = ObsidianBg
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            BossHealthDisplay(
                state = bossState,
                showDefeatBanner = false
            )

            AnimatedVisibility(
                visible = counterWindowRemaining > 0f && !combatEnded,
                enter = fadeIn(tween(110)),
                exit = fadeOut(tween(150))
            ) {
                val counterProgress = (counterWindowRemaining / counterWindowDuration.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                Surface(
                    color = TarnishedGold.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .border(1.5.dp, TarnishedGold, RoundedCornerShape(12.dp))
                        .semantics(mergeDescendants = true) {}
                        .testTag("hud_counter_window")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = "Critical Counter Window",
                                    tint = TarnishedGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "RIPOSTE READY • CRITICAL COUNTER",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TarnishedGold
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%.1fs", counterWindowRemaining),
                                style = MaterialTheme.typography.labelMedium,
                                color = AshenBone
                            )
                        }
                        LinearProgressIndicator(
                            progress = { counterProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = TarnishedGold,
                            trackColor = ObsidianBg.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // Bottom HUD: Player Health, Real-Time Stamina Bar, Combo Banner, Vial Action, and Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            AnimatedVisibility(
                visible = comboState.isComboActive,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150))
            ) {
                Surface(
                    color = IronSurface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .border(1.dp, BrightEmber.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .semantics(mergeDescendants = true) {}
                        .testTag("hud_combo_status")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Whatshot,
                            contentDescription = "Active Combo",
                            tint = BrightEmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = buildString {
                                val hits = maxOf(comboState.hitCount, comboState.consecutiveHits)
                                append("HIT x$hits UNHARMED • ${String.format(Locale.US, "%.2fx", comboState.damageMultiplier)} DMG")
                                comboState.activeChainName?.let { append(" • $it") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AshenBone
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HP ${playerHp.toInt()}/${playerMaxHp.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AshenBone,
                        modifier = Modifier.testTag("hud_hp_text")
                    )
                    LinearProgressIndicator(
                        progress = { animatedHpProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .testTag("hud_hp_bar"),
                        color = CrimsonBlood,
                        trackColor = IronSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                staminaState.isInvulnerable -> "STAMINA ${staminaState.currentStamina.toInt()}/${staminaState.maxStamina.toInt()} • INVULNERABLE"
                                staminaState.isExhausted -> "STAMINA ${staminaState.currentStamina.toInt()}/${staminaState.maxStamina.toInt()} • EXHAUSTED"
                                else -> "STAMINA ${staminaState.currentStamina.toInt()}/${staminaState.maxStamina.toInt()}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                staminaState.isInvulnerable -> BrightEmber
                                staminaState.isExhausted -> PoiseAmber
                                else -> MutedParchment
                            },
                            modifier = Modifier.testTag("hud_stamina_text")
                        )
                        val regenStatus = when {
                            parryWindowActive -> "PARRY ACTIVE"
                            staminaState.isInvulnerable -> "I-FRAMES"
                            staminaState.isExhausted -> "RECOVERING"
                            staminaState.regenDelayRemaining > 0f -> String.format(Locale.US, "DELAY %.1fs", staminaState.regenDelayRemaining)
                            staminaState.isRegenerating -> String.format(Locale.US, "+%.0f/s", staminaState.effectiveRegenPerSecond)
                            else -> "READY"
                        }
                        Text(
                            text = regenStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (parryWindowActive) TarnishedGold else staminaColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animatedStaminaProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .testTag("hud_stamina_bar"),
                        color = staminaColor,
                        trackColor = IronSurface
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Button(
                    onClick = onHealClick,
                    enabled = flaskCharges > 0 && !combatEnded,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonBlood.copy(alpha = 0.85f),
                        contentColor = AshenBone
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("arena_heal_button")
                ) {
                    Icon(Icons.Filled.LocalDrink, contentDescription = "Drink Crimson Vial", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Vial ($flaskCharges)", style = MaterialTheme.typography.labelMedium)
                }
            }

            bottomControls()
        }
    }
}
