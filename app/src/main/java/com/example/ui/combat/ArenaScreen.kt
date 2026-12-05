package com.example.ui.combat

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.data.model.BossDefinition
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.example.data.model.WeatherType
import com.example.audio.AudioCue
import com.example.audio.SoundManager
import com.example.ui.components.WeatherFilterOverlay
import com.example.ui.viewmodel.BossViewModel
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MistCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PhantomGold
import com.example.ui.theme.StormIndigo
import com.example.ui.theme.TarnishedGold
import com.example.weather.EnvironmentalCondition
import com.example.weather.WeatherState
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun ArenaScreen(
    profile: UserProfile,
    boss: BossDefinition,
    weather: WeatherType,
    hasPhantomAlly: Boolean,
    staminaViewModel: StaminaViewModel,
    bossViewModel: BossViewModel,
    weatherState: WeatherState = WeatherState(condition = EnvironmentalCondition.fromWeatherType(weather)),
    soundManager: SoundManager? = null,
    onCombatCompleted: (victory: Boolean, earnedEmbers: Long, peakCombo: Int, staggersLanded: Int, parriesLanded: Int) -> Unit,
    onExitArena: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    var encounterAttempt by remember(boss.id, weather) { androidx.compose.runtime.mutableIntStateOf(0) }
    var state by remember(boss.id, weather, encounterAttempt) {
        mutableStateOf(CombatEngine.createInitialState(profile, boss, weather, hasPhantomAlly))
    }
    var outcomeRecorded by remember(boss.id, weather, encounterAttempt) { mutableStateOf(false) }

    val dispatchLightAttack = {
        val canChainFromParry = state.actionState == PlayerActionState.PARRY_DEFLECT && state.counterWindowTimer > 0f
        if (!state.combatEnded &&
            (state.actionState == PlayerActionState.IDLE ||
                state.actionState == PlayerActionState.GUARDING ||
                canChainFromParry)
        ) {
            val allowed = staminaViewModel.consumeStamina(CombatActionType.LIGHT_ATTACK)
            val updatedStam = staminaViewModel.staminaState.value.currentStamina
            val updatedCombo = staminaViewModel.comboState.value
            if (allowed) soundManager?.playCue(AudioCue.LIGHT_ATTACK)
            state = if (allowed) {
                CombatEngine.triggerLightAttack(state.copy(playerStamina = Float.MAX_VALUE), profile)
                    .copy(
                        playerStamina = updatedStam,
                        comboMultiplier = updatedCombo.damageMultiplier,
                        comboDecayTimer = updatedCombo.decayRemaining
                    )
            } else {
                CombatEngine.triggerLightAttack(state.copy(playerStamina = 0f), profile)
                    .copy(playerStamina = updatedStam)
            }
        }
    }

    val dispatchHeavyAttack = {
        val canChainFromParry = state.actionState == PlayerActionState.PARRY_DEFLECT && state.counterWindowTimer > 0f
        if (!state.combatEnded &&
            (state.actionState == PlayerActionState.IDLE ||
                state.actionState == PlayerActionState.GUARDING ||
                canChainFromParry)
        ) {
            val allowed = staminaViewModel.consumeStamina(CombatActionType.HEAVY_ATTACK)
            val updatedStam = staminaViewModel.staminaState.value.currentStamina
            val updatedCombo = staminaViewModel.comboState.value
            if (allowed) soundManager?.playCue(AudioCue.HEAVY_ATTACK)
            state = if (allowed) {
                CombatEngine.triggerHeavyAttack(state.copy(playerStamina = Float.MAX_VALUE), profile)
                    .copy(
                        playerStamina = updatedStam,
                        comboMultiplier = updatedCombo.damageMultiplier,
                        comboDecayTimer = updatedCombo.decayRemaining
                    )
            } else {
                CombatEngine.triggerHeavyAttack(state.copy(playerStamina = 0f), profile)
                    .copy(playerStamina = updatedStam)
            }
        }
    }

    val dispatchParry = {
        if (!state.combatEnded &&
            (state.actionState == PlayerActionState.IDLE || state.actionState == PlayerActionState.GUARDING)
        ) {
            val allowed = staminaViewModel.consumeStamina(CombatActionType.PARRY)
            val updatedStam = staminaViewModel.staminaState.value.currentStamina
            if (allowed) soundManager?.playCue(AudioCue.GUARD_PARRY)
            state = if (allowed) {
                CombatEngine.triggerParry(state.copy(playerStamina = Float.MAX_VALUE), profile)
                    .copy(playerStamina = updatedStam)
            } else {
                CombatEngine.triggerParry(state.copy(playerStamina = 0f), profile)
                    .copy(playerStamina = updatedStam)
            }
        }
    }

    val dispatchDodge = {
        if (!state.combatEnded && state.actionState != PlayerActionState.DODGE_ROLL && state.actionState != PlayerActionState.HIT_STUN) {
            val allowed = staminaViewModel.consumeStamina(CombatActionType.DODGE_ROLL)
            val updatedStam = staminaViewModel.staminaState.value.currentStamina
            if (allowed) soundManager?.playCue(AudioCue.DODGE_ROLL)
            state = if (allowed) {
                CombatEngine.triggerDodge(state.copy(playerStamina = Float.MAX_VALUE), profile)
                    .copy(playerStamina = updatedStam)
            } else {
                CombatEngine.triggerDodge(state.copy(playerStamina = 0f), profile)
                    .copy(playerStamina = updatedStam)
            }
        }
    }

    val dispatchDash = {
        if (!state.combatEnded &&
            state.actionState != PlayerActionState.DODGE_ROLL &&
            state.actionState != PlayerActionState.DASH &&
            state.actionState != PlayerActionState.HIT_STUN
        ) {
            val allowed = staminaViewModel.performDash()
            val updatedStam = staminaViewModel.staminaState.value.currentStamina
            val iFrameTime = staminaViewModel.staminaState.value.iFrameRemaining
            if (allowed) soundManager?.playCue(AudioCue.DODGE_ROLL)
            state = if (allowed) {
                CombatEngine.triggerDash(state.copy(playerStamina = Float.MAX_VALUE), profile)
                    .copy(
                        playerStamina = updatedStam,
                        iFrameTimer = maxOf(state.iFrameTimer, iFrameTime)
                    )
            } else {
                CombatEngine.triggerDash(state.copy(playerStamina = 0f), profile)
                    .copy(playerStamina = updatedStam)
            }
        }
    }

    BackHandler {
        onExitArena()
    }

    DisposableEffect(Unit) {
        onDispose {
            staminaViewModel.startAutoRegenLoop()
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // Real-time 60fps combat loop powered by StaminaViewModel and BossViewModel
    LaunchedEffect(boss.id, weather, encounterAttempt) {
        staminaViewModel.stopAutoRegenLoop()
        staminaViewModel.resetForEncounter(profile, weather)
        bossViewModel.initializeEncounter(boss)
        soundManager?.playCue(AudioCue.BOSS_ENCOUNTER)
        var lastTime = withFrameNanos { it }
        while (!state.combatEnded) {
            val now = withFrameNanos { it }
            val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastTime = now

            staminaViewModel.setAttacking(
                state.actionState == PlayerActionState.LIGHT_ATTACK ||
                    state.actionState == PlayerActionState.HEAVY_ATTACK
            )
            staminaViewModel.setGuardActive(state.actionState == PlayerActionState.GUARDING)
            staminaViewModel.tick(dt)

            val preStepStamina = state.playerStamina
            val preActionState = state.actionState
            val prePlayerHp = state.playerHp
            val preParries = state.parriesLanded
            val preHitCount = state.successfulHitCounter
            val stepped = CombatEngine.stepCombat(
                current = state,
                dtRaw = dt,
                profile = profile,
                boss = boss,
                weather = weather,
                externalStamina = true,
                externalCombo = true
            )
            if (stepped.playerStamina < preStepStamina) {
                val guardDrain = preStepStamina - stepped.playerStamina
                staminaViewModel.consumeStamina(CombatActionType.GUARD_BLOCK, customCost = guardDrain)
                soundManager?.playCue(AudioCue.GUARD_PARRY)
            }
            if (stepped.parriesLanded > preParries) {
                staminaViewModel.refundParryStamina(18f)
                soundManager?.playCue(AudioCue.GUARD_PARRY)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            if (stepped.successfulHitCounter > preHitCount) {
                stepped.lastSuccessfulAttackAction?.let { actionType ->
                    staminaViewModel.recordSuccessfulHit(actionType, stepped.lastHitWasCounter)
                }
            }
            if (stepped.playerHp < prePlayerHp) {
                staminaViewModel.onDamageTaken()
            }
            if (stepped.actionState == PlayerActionState.HIT_STUN && preActionState != PlayerActionState.HIT_STUN) {
                soundManager?.playCue(AudioCue.PLAYER_HIT)
            }
            val latestStamina = staminaViewModel.staminaState.value
            val latestCombo = staminaViewModel.comboState.value
            val guardExhausted = latestStamina.isExhausted && stepped.actionState == PlayerActionState.GUARDING
            state = stepped.copy(
                playerStamina = latestStamina.currentStamina,
                playerMaxStamina = latestStamina.maxStamina,
                isHoldingGuard = if (latestStamina.isExhausted) false else stepped.isHoldingGuard,
                actionState = if (guardExhausted) PlayerActionState.IDLE else stepped.actionState,
                comboMultiplier = latestCombo.damageMultiplier,
                comboDecayTimer = latestCombo.decayRemaining,
                consecutiveHits = latestCombo.consecutiveHits,
                peakComboReached = maxOf(stepped.peakComboReached, latestCombo.peakMultiplier.toInt())
            )
            bossViewModel.syncFromCombatState(
                boss = boss,
                bossHp = stepped.bossHp,
                bossMaxHp = stepped.bossMaxHp,
                bossPoise = stepped.bossPoise,
                bossMaxPoise = stepped.bossMaxPoise,
                bossAiState = stepped.bossState,
                isPhaseTwo = stepped.bossPhaseTwo,
                bossPhase = stepped.bossPhase,
                bossPattern = stepped.bossPattern,
                bossPatternTimer = stepped.bossPatternTimer
            )
        }
    }

    // Save outcome once when combat ends
    LaunchedEffect(state.combatEnded) {
        if (state.combatEnded && !outcomeRecorded) {
            outcomeRecorded = true
            if (state.victory) {
                soundManager?.playCue(AudioCue.BOSS_DEFEAT)
            }
            val earned = if (state.victory) {
                (boss.rewardEmbers * (1f + (state.peakComboReached - 1) * 0.1f)).toLong()
            } else {
                25L
            }
            onCombatCompleted(
                state.victory,
                earned,
                state.peakComboReached,
                state.staggersLanded,
                state.parriesLanded
            )
        }
    }

    val armorColor = remember(profile.armorColorHex) {
        runCatching { Color(profile.armorColorHex.toColorInt()) }
            .getOrDefault(Color(0xFF3A3644))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { keyEvent ->
                val nativeCode = keyEvent.nativeKeyEvent.keyCode
                when (keyEvent.type) {
                    KeyEventType.KeyDown -> {
                        when (nativeCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                                state = state.copy(moveInput = -1f); true
                            }
                            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                                state = state.copy(moveInput = 1f); true
                            }
                            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_J -> {
                                dispatchLightAttack(); true
                            }
                            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_K -> {
                                dispatchHeavyAttack(); true
                            }
                            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_SPACE -> {
                                dispatchDodge(); true
                            }
                            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> {
                                dispatchDash(); true
                            }
                            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_L -> {
                                state = CombatEngine.setGuard(state, true); true
                            }
                            KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_Q -> {
                                dispatchParry(); true
                            }
                            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_H -> {
                                state = CombatEngine.triggerHeal(state, profile); true
                            }
                            else -> false
                        }
                    }
                    KeyEventType.KeyUp -> {
                        when (nativeCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A,
                            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                                state = state.copy(moveInput = 0f); true
                            }
                            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_L -> {
                                state = CombatEngine.setGuard(state, false); true
                            }
                            else -> false
                        }
                    }
                    else -> false
                }
            }
    ) {
        // Real-time Combat Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val shakeX = if (state.screenShake > 0f) (Random.nextFloat() - 0.5f) * state.screenShake else 0f
            val shakeY = if (state.screenShake > 0f) (Random.nextFloat() - 0.5f) * state.screenShake else 0f
            val groundY = h * 0.68f
            val scaleX = w / state.arenaWidth

            // Weather sky gradient
            val skyColors = when (weather) {
                WeatherType.ASHFALL -> listOf(Color(0xFF171219), Color(0xFF2B1C1E), Color(0xFF100E13))
                WeatherType.BLOOD_GALE -> listOf(Color(0xFF200A10), Color(0xFF3E1418), Color(0xFF110B0E))
                WeatherType.THUNDERSTORM -> listOf(Color(0xFF0A0F1F), Color(0xFF18243E), Color(0xFF0B0C14))
                WeatherType.BLIZZARD -> listOf(Color(0xFF111C24), Color(0xFF223744), Color(0xFF0E1318))
            }
            drawRect(brush = Brush.verticalGradient(skyColors))

            // Lightning & Parry impact flash
            if (state.lightningFlash > 0f) {
                drawRect(color = Color.White.copy(alpha = state.lightningFlash * 0.35f))
            }
            if (state.parryImpactFlash > 0f) {
                drawRect(color = TarnishedGold.copy(alpha = state.parryImpactFlash * 0.26f))
            }

            // Moon / Eclipse glow
            val moonColor = when (weather) {
                WeatherType.BLOOD_GALE -> CrimsonBlood.copy(alpha = 0.45f)
                WeatherType.THUNDERSTORM -> StormIndigo.copy(alpha = 0.35f)
                WeatherType.BLIZZARD -> MistCyan.copy(alpha = 0.35f)
                WeatherType.ASHFALL -> BrightEmber.copy(alpha = 0.28f)
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(moonColor, Color.Transparent),
                    center = Offset(w * 0.72f + shakeX * 0.2f, h * 0.24f + shakeY * 0.2f),
                    radius = w * 0.26f
                ),
                center = Offset(w * 0.72f + shakeX * 0.2f, h * 0.24f + shakeY * 0.2f),
                radius = w * 0.26f
            )

            // Gothic Cathedral Ruin Pillars in background
            val pillarPositions = listOf(0.12f, 0.34f, 0.58f, 0.84f)
            pillarPositions.forEachIndexed { idx, p ->
                val px = w * p + shakeX * 0.4f
                val pillarH = h * (0.28f + (idx % 2) * 0.08f)
                drawRect(
                    color = Color(0xFF121017),
                    topLeft = Offset(px - 18f, groundY - pillarH),
                    size = Size(36f, pillarH)
                )
            }

            // Arena stone floor
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1F1B26), Color(0xFF0B0A0E)),
                    startY = groundY,
                    endY = h
                ),
                topLeft = Offset(0f, groundY),
                size = Size(w, h - groundY)
            )
            drawLine(
                color = TarnishedGold.copy(alpha = 0.35f),
                start = Offset(0f, groundY),
                end = Offset(w, groundY),
                strokeWidth = 3f
            )

            // Phantom Co-op Ally (if active)
            if (state.phantomActive) {
                val ax = state.phantomX * scaleX + shakeX
                val ay = groundY + shakeY
                drawCircle(
                    color = PhantomGold.copy(alpha = 0.22f),
                    radius = 52f,
                    center = Offset(ax, ay - 52f)
                )
                drawRect(
                    color = PhantomGold.copy(alpha = 0.75f),
                    topLeft = Offset(ax - 15f, ay - 88f),
                    size = Size(30f, 68f)
                )
                drawCircle(
                    color = PhantomGold,
                    radius = 13f,
                    center = Offset(ax, ay - 100f)
                )
            }

            // Player Knight
            val px = state.playerX * scaleX + shakeX
            val py = groundY + shakeY
            val isDodging = state.actionState == PlayerActionState.DODGE_ROLL || state.actionState == PlayerActionState.DASH
            val knightAlpha = if (state.iFrameTimer > 0f) 0.52f else 1f

            // Knight shadow
            drawOval(
                color = Color.Black.copy(alpha = 0.55f),
                topLeft = Offset(px - 32f, py - 8f),
                size = Size(64f, 16f)
            )

            // Dodge / Dash ghost trail
            if (isDodging) {
                val isDash = state.actionState == PlayerActionState.DASH
                val trailColor = if (isDash) StormIndigo.copy(alpha = 0.45f) else MistCyan.copy(alpha = 0.3f)
                drawCircle(
                    color = trailColor,
                    radius = if (isDash) 52f else 42f,
                    center = Offset(px - state.playerFacing * (if (isDash) 36f else 28f), py - 48f)
                )
                if (isDash) {
                    drawCircle(
                        color = BrightEmber.copy(alpha = 0.35f),
                        radius = 38f,
                        center = Offset(px - state.playerFacing * 64f, py - 48f)
                    )
                }
            }

            // Knight torso & cloak
            val bodyBob = if (state.actionState == PlayerActionState.IDLE) sin(state.elapsedTime * 5f) * 3f else 0f
            drawRect(
                color = armorColor.copy(alpha = knightAlpha),
                topLeft = Offset(px - 18f, py - 92f + bodyBob),
                size = Size(36f, 70f)
            )
            // Knight helmet & visor glow
            drawCircle(
                color = armorColor.copy(alpha = knightAlpha),
                radius = 16f,
                center = Offset(px, py - 106f + bodyBob)
            )
            drawLine(
                color = TarnishedGold.copy(alpha = knightAlpha),
                start = Offset(px + state.playerFacing * 3f, py - 106f + bodyBob),
                end = Offset(px + state.playerFacing * 13f, py - 106f + bodyBob),
                strokeWidth = 3f
            )

            // Guard shield / Parry Stance & Deflect Shockwave visuals
            if (state.actionState == PlayerActionState.GUARDING) {
                val shieldColor = if (state.parryWindowTimer > 0f) TarnishedGold else StormIndigo
                drawArc(
                    color = shieldColor.copy(alpha = 0.75f),
                    startAngle = if (state.playerFacing > 0f) -70f else 110f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(px - 44f, py - 110f),
                    size = Size(88f, 96f),
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
            } else if (state.actionState == PlayerActionState.PARRY_STANCE) {
                val timingFrac = (state.parryWindowTimer / state.parryWindowDuration.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                val ringRadius = 46f + (1f - timingFrac) * 18f
                drawCircle(
                    color = if (state.parryWindowTimer > 0f) TarnishedGold.copy(alpha = 0.85f) else MistCyan.copy(alpha = 0.35f),
                    radius = ringRadius,
                    center = Offset(px + state.playerFacing * 10f, py - 68f),
                    style = Stroke(width = if (state.parryWindowTimer > 0f) 5f else 2.5f)
                )
                drawArc(
                    color = TarnishedGold.copy(alpha = 0.90f),
                    startAngle = if (state.playerFacing > 0f) -85f else 95f,
                    sweepAngle = 170f * timingFrac,
                    useCenter = false,
                    topLeft = Offset(px - 48f, py - 116f),
                    size = Size(96f, 96f),
                    style = Stroke(width = 7f, cap = StrokeCap.Round)
                )
            } else if (state.actionState == PlayerActionState.PARRY_DEFLECT) {
                val deflectProgress = 1f - (state.actionTimer / state.actionDuration.coerceAtLeast(0.01f))
                val shockRadius = 42f + deflectProgress * 95f
                val shockAlpha = (1f - deflectProgress).coerceIn(0f, 1f)
                val clashX = px + state.playerFacing * 28f
                val clashY = py - 72f
                drawCircle(
                    color = TarnishedGold.copy(alpha = shockAlpha * 0.90f),
                    radius = shockRadius,
                    center = Offset(clashX, clashY),
                    style = Stroke(width = 8f * shockAlpha + 2f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = shockAlpha * 0.75f),
                    radius = shockRadius * 0.55f,
                    center = Offset(clashX, clashY)
                )
                for (i in 0 until 8) {
                    val sparkAngle = Math.toRadians((i * 45.0) + deflectProgress * 28.0)
                    val innerR = shockRadius * 0.45f
                    val outerR = shockRadius * 1.15f
                    drawLine(
                        color = BrightEmber.copy(alpha = shockAlpha),
                        start = Offset(
                            clashX + (cos(sparkAngle) * innerR).toFloat(),
                            clashY + (sin(sparkAngle) * innerR).toFloat()
                        ),
                        end = Offset(
                            clashX + (cos(sparkAngle) * outerR).toFloat(),
                            clashY + (sin(sparkAngle) * outerR).toFloat()
                        ),
                        strokeWidth = 4f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Player weapon swing arc & Counter-Ready aura
            val weaponLen = when (profile.weaponEnum()) {
                WeaponType.GREATSWORD -> 92f
                WeaponType.TWIN_DAGGERS -> 56f
                WeaponType.HALBERD -> 108f
                WeaponType.RUNIC_MACE -> 74f
            }
            val isCounterReady = state.counterWindowTimer > 0f
            val isSwinging = state.actionState == PlayerActionState.LIGHT_ATTACK || state.actionState == PlayerActionState.HEAVY_ATTACK
            if (isSwinging) {
                val progress = 1f - (state.actionTimer / state.actionDuration.coerceAtLeast(0.01f))
                val angle = (-85f + progress * 155f) * state.playerFacing
                val rad = Math.toRadians(angle.toDouble())
                val handX = px + state.playerFacing * 14f
                val handY = py - 68f
                val tipX = handX + (cos(rad) * weaponLen * state.playerFacing).toFloat()
                val tipY = handY + (sin(rad) * weaponLen).toFloat()
                val slashColor = when {
                    isCounterReady -> TarnishedGold
                    state.actionState == PlayerActionState.HEAVY_ATTACK -> BrightEmber
                    else -> AshenBone
                }
                drawLine(
                    color = slashColor,
                    start = Offset(handX, handY),
                    end = Offset(tipX, tipY),
                    strokeWidth = if (state.actionState == PlayerActionState.HEAVY_ATTACK || isCounterReady) 9f else 6f,
                    cap = StrokeCap.Round
                )
                drawArc(
                    color = slashColor.copy(alpha = 0.38f),
                    startAngle = if (state.playerFacing > 0f) -65f else 115f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(px - weaponLen * 0.7f, py - 125f),
                    size = Size(weaponLen * 1.4f, 120f),
                    style = Stroke(width = 14f)
                )
            } else if (state.actionState == PlayerActionState.PARRY_STANCE) {
                // Raised diagonal deflection blade
                drawLine(
                    color = TarnishedGold,
                    start = Offset(px + state.playerFacing * 12f, py - 52f),
                    end = Offset(px + state.playerFacing * 44f, py - 112f),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            } else {
                val weaponColor = if (isCounterReady) BrightEmber else TarnishedGold
                val tipX = px + state.playerFacing * (14f + weaponLen * 0.55f)
                val tipY = py - 95f
                if (isCounterReady) {
                    drawCircle(
                        color = TarnishedGold.copy(alpha = 0.36f),
                        radius = 22f,
                        center = Offset(tipX, tipY)
                    )
                }
                drawLine(
                    color = weaponColor,
                    start = Offset(px + state.playerFacing * 14f, py - 62f),
                    end = Offset(tipX, tipY),
                    strokeWidth = if (isCounterReady) 7f else 5f,
                    cap = StrokeCap.Round
                )
            }

            // Boss Entity
            val bx = state.bossX * scaleX + shakeX
            val by = groundY + shakeY
            val bossScale = if (boss.id == "malakor_wyrm") 1.32f else 1.12f

            // Boss ground shadow
            drawOval(
                color = Color.Black.copy(alpha = 0.65f),
                topLeft = Offset(bx - 56f * bossScale, by - 12f),
                size = Size(112f * bossScale, 24f)
            )

            // Boss Tactical Pattern & Telegraph Warning Aura
            if (state.bossState == BossAIState.WINDUP) {
                drawCircle(
                    color = CrimsonBlood.copy(alpha = 0.35f),
                    radius = 96f * bossScale,
                    center = Offset(bx, by - 78f * bossScale),
                    style = Stroke(width = 5f)
                )
            } else if (state.bossState == BossAIState.STAGGERED) {
                drawCircle(
                    color = TarnishedGold.copy(alpha = 0.45f),
                    radius = 86f * bossScale,
                    center = Offset(bx, by - 72f * bossScale),
                    style = Stroke(width = 6f)
                )
            } else if (state.bossPattern == BossCombatPattern.DEFENSIVE) {
                drawArc(
                    color = MistCyan.copy(alpha = 0.65f),
                    startAngle = if (state.bossFacing > 0f) -75f else 105f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(bx - 66f * bossScale, by - 142f * bossScale),
                    size = Size(132f * bossScale, 132f * bossScale),
                    style = Stroke(width = 8f, cap = StrokeCap.Round)
                )
            } else if (state.bossPattern == BossCombatPattern.ENRAGED_ASSAULT) {
                drawCircle(
                    color = BrightEmber.copy(alpha = 0.28f),
                    radius = 84f * bossScale,
                    center = Offset(bx, by - 72f * bossScale),
                    style = Stroke(width = 4f)
                )
            }

            // Boss Body
            val bossBodyColor = when {
                state.bossState == BossAIState.STAGGERED -> Color(0xFF544B3A)
                state.bossPattern == BossCombatPattern.DEFENSIVE -> Color(0xFF1F2D3A)
                state.bossPhaseTwo -> Color(0xFF42151B)
                else -> Color(0xFF231F2D)
            }
            val bossHeight = 132f * bossScale
            val bossWidth = 56f * bossScale
            val bossPath = Path().apply {
                moveTo(bx - bossWidth * 0.6f, by - 10f)
                lineTo(bx - bossWidth * 0.45f, by - bossHeight * 0.78f)
                lineTo(bx, by - bossHeight)
                lineTo(bx + bossWidth * 0.45f, by - bossHeight * 0.78f)
                lineTo(bx + bossWidth * 0.6f, by - 10f)
                close()
            }
            drawPath(bossPath, color = bossBodyColor)

            // Glowing Boss Eyes / Crown
            drawCircle(
                color = if (state.bossPhaseTwo) BrightEmber else CrimsonBlood,
                radius = 7f,
                center = Offset(bx + state.bossFacing * 10f, by - bossHeight * 0.84f)
            )

            // Boss Greatsword / Strike Slash
            if (state.bossState == BossAIState.STRIKE) {
                drawArc(
                    color = CrimsonBlood.copy(alpha = 0.75f),
                    startAngle = if (state.bossFacing > 0f) -60f else 120f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(bx - 135f, by - 165f),
                    size = Size(270f, 160f),
                    style = Stroke(width = 18f, cap = StrokeCap.Round)
                )
            } else {
                val windupOffset = if (state.bossState == BossAIState.WINDUP) -45f else 15f
                drawLine(
                    color = if (state.bossPhaseTwo) BrightEmber else Color(0xFF9C94A8),
                    start = Offset(bx + state.bossFacing * 18f, by - bossHeight * 0.62f),
                    end = Offset(bx + state.bossFacing * 78f, by - bossHeight * 0.9f + windupOffset),
                    strokeWidth = 9f,
                    cap = StrokeCap.Round
                )
            }

            // Weather Particles Overlay
            val particleColor = when (weather) {
                WeatherType.ASHFALL -> BrightEmber
                WeatherType.BLOOD_GALE -> CrimsonBlood
                WeatherType.THUNDERSTORM -> Color(0xFF9AB8FF)
                WeatherType.BLIZZARD -> Color(0xFFD6F0F5)
            }
            state.particles.forEach { p ->
                val pxPos = p.x * w
                val pyPos = p.y * h
                if (weather == WeatherType.THUNDERSTORM || weather == WeatherType.BLOOD_GALE) {
                    drawLine(
                        color = particleColor.copy(alpha = p.alpha),
                        start = Offset(pxPos, pyPos),
                        end = Offset(pxPos + p.vx * 24f, pyPos + p.vy * 24f),
                        strokeWidth = p.size
                    )
                } else {
                    drawCircle(
                        color = particleColor.copy(alpha = p.alpha),
                        radius = p.size,
                        center = Offset(pxPos, pyPos)
                    )
                }
            }
        }

        // Floating Combat Text System Overlay (Damage Numbers & Critical Hits)
        FloatingCombatTextOverlay(
            floatingTexts = state.floatingTexts,
            arenaWidth = state.arenaWidth
        )

        // Dynamic Weather Atmospheric Filter Layer
        WeatherFilterOverlay(
            weatherState = weatherState,
            particleOpacityScale = 0.70f
        )

        // Real-time Combat HUD Overlay (Boss Health, Combo Multipliers, Player HP, Stamina Bar & Controls)
        CombatHudOverlay(
            staminaViewModel = staminaViewModel,
            bossViewModel = bossViewModel,
            weatherState = weatherState,
            playerHp = state.playerHp,
            playerMaxHp = state.playerMaxHp,
            flaskCharges = state.flaskCharges,
            combatEnded = state.combatEnded,
            onExitArena = onExitArena,
            onHealClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                state = CombatEngine.triggerHeal(state, profile)
            },
            counterWindowRemaining = state.counterWindowTimer,
            counterWindowDuration = state.counterWindowDuration,
            parryWindowActive = state.parryWindowTimer > 0f
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Tactile Soulslike Touch Controls (2 compact rows: Guard/Parry/Dodge/Dash & Move/Light/Heavy)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoldControlPad(
                            label = "Guard",
                            activeColor = if (state.isHoldingGuard) StormIndigo else IronSurface,
                            onPressChanged = { pressed ->
                                state = CombatEngine.setGuard(state, pressed)
                            },
                            testTag = "arena_guard_button"
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = "Guard Stance", tint = StormIndigo, modifier = Modifier.size(24.dp))
                        }
                        ActionCombatButton(
                            label = "PARRY",
                            containerColor = if (state.parryWindowTimer > 0f) TarnishedGold.copy(alpha = 0.45f) else TarnishedGold.copy(alpha = 0.22f),
                            borderColor = TarnishedGold,
                            testTag = "arena_parry_button"
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dispatchParry()
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionCombatButton(
                            label = "DODGE",
                            containerColor = MistCyan.copy(alpha = 0.25f),
                            borderColor = MistCyan,
                            testTag = "arena_dodge_button"
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dispatchDodge()
                        }
                        ActionCombatButton(
                            label = "DASH",
                            containerColor = StormIndigo.copy(alpha = 0.35f),
                            borderColor = StormIndigo,
                            testTag = "arena_dash_button"
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            dispatchDash()
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoldControlPad(
                            label = "Left",
                            onPressChanged = { pressed ->
                                state = state.copy(moveInput = if (pressed) -1f else 0f)
                            },
                            testTag = "arena_move_left"
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move Left", tint = AshenBone, modifier = Modifier.size(28.dp))
                        }
                        HoldControlPad(
                            label = "Right",
                            onPressChanged = { pressed ->
                                state = state.copy(moveInput = if (pressed) 1f else 0f)
                            },
                            testTag = "arena_move_right"
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move Right", tint = AshenBone, modifier = Modifier.size(28.dp))
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionCombatButton(
                            label = if (state.counterWindowTimer > 0f) "COUNTER" else "LIGHT",
                            containerColor = if (state.counterWindowTimer > 0f) TarnishedGold.copy(alpha = 0.42f) else TarnishedGold.copy(alpha = 0.25f),
                            borderColor = TarnishedGold,
                            testTag = "arena_light_button"
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dispatchLightAttack()
                        }
                        ActionCombatButton(
                            label = if (state.counterWindowTimer > 0f) "RIPOSTE" else "HEAVY",
                            containerColor = if (state.counterWindowTimer > 0f) BrightEmber.copy(alpha = 0.48f) else BrightEmber.copy(alpha = 0.30f),
                            borderColor = BrightEmber,
                            testTag = "arena_heavy_button"
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            dispatchHeavyAttack()
                        }
                    }
                }
            }
        }

        // Victory / Defeat Overlay
        AnimatedVisibility(
            visible = state.combatEnded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .padding(28.dp)
                        .background(IronSurface, RoundedCornerShape(16.dp))
                        .border(
                            1.5.dp,
                            if (state.victory) TarnishedGold else CrimsonBlood,
                            RoundedCornerShape(16.dp)
                        )
                        .padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsMartialArts,
                        contentDescription = null,
                        tint = if (state.victory) TarnishedGold else CrimsonBlood,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (state.victory) "HEIR OF ASHES SLAIN" else "YOU DIED",
                        style = MaterialTheme.typography.displayMedium,
                        color = if (state.victory) TarnishedGold else CrimsonBlood,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val earned = if (state.victory) {
                        (boss.rewardEmbers * (1f + (state.peakComboReached - 1) * 0.1f)).toLong()
                    } else 25L
                    Text(
                        text = if (state.victory) {
                            "Peak Combo: ${state.peakComboReached}x • Staggers: ${state.staggersLanded}\n+$earned Embers & +1 Skill Point"
                        } else {
                            "The storm claims you, yet your embers endure.\n+$earned Embers salvaged"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = AshenBone,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onExitArena,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = IronSurface,
                                contentColor = AshenBone
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .border(1.dp, CharcoalBorder, RoundedCornerShape(10.dp))
                                .testTag("arena_return_sanctum")
                        ) {
                            Text("Sanctum")
                        }
                        Button(
                            onClick = {
                                outcomeRecorded = false
                                encounterAttempt += 1
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TarnishedGold,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("arena_retry_button")
                        ) {
                            Text("Challenge Again")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldControlPad(
    label: String,
    activeColor: Color = IronSurface,
    onPressChanged: (Boolean) -> Unit,
    testTag: String,
    icon: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(activeColor.copy(alpha = 0.88f))
            .border(1.dp, CharcoalBorder, RoundedCornerShape(14.dp))
            .testTag(testTag)
            .pointerInput(label) {
                detectTapGestures(
                    onPress = {
                        onPressChanged(true)
                        tryAwaitRelease()
                        onPressChanged(false)
                    }
                )
            }
    ) {
        icon()
    }
}

@Composable
private fun ActionCombatButton(
    label: String,
    containerColor: Color,
    borderColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = AshenBone
        ),
        shape = RoundedCornerShape(14.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
        modifier = Modifier
            .height(54.dp)
            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
            .testTag(testTag)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = AshenBone)
    }
}
