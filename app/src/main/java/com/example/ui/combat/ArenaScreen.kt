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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BossDefinition
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.example.data.model.WeatherType
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import com.example.ui.theme.AshenBone
import com.example.ui.theme.BrightEmber
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CrimsonBlood
import com.example.ui.theme.IronSurface
import com.example.ui.theme.MistCyan
import com.example.ui.theme.MutedParchment
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PhantomGold
import com.example.ui.theme.PoiseAmber
import com.example.ui.theme.StaminaEmerald
import com.example.ui.theme.StormIndigo
import com.example.ui.theme.TarnishedGold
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
    onCombatCompleted: (victory: Boolean, earnedEmbers: Long, peakCombo: Int, staggersLanded: Int) -> Unit,
    onExitArena: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    val staminaState by staminaViewModel.staminaState.collectAsStateWithLifecycle()
    val comboState by staminaViewModel.comboState.collectAsStateWithLifecycle()
    var state by remember(boss.id, weather) {
        mutableStateOf(CombatEngine.createInitialState(profile, boss, weather, hasPhantomAlly))
    }
    var outcomeRecorded by remember(boss.id, weather) { mutableStateOf(false) }

    val dispatchLightAttack = {
        if (!state.combatEnded && (state.actionState == PlayerActionState.IDLE || state.actionState == PlayerActionState.GUARDING)) {
            val allowed = staminaViewModel.performComboAttack(CombatActionType.LIGHT_ATTACK)
            val updatedStam = staminaViewModel.staminaState.value.currentStamina
            val updatedCombo = staminaViewModel.comboState.value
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
        if (!state.combatEnded && (state.actionState == PlayerActionState.IDLE || state.actionState == PlayerActionState.GUARDING)) {
            val allowed = staminaViewModel.performComboAttack(CombatActionType.HEAVY_ATTACK)
            val updatedStam = staminaViewModel.staminaState.value.currentStamina
            val updatedCombo = staminaViewModel.comboState.value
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

    val dispatchDodge = {
        if (!state.combatEnded && state.actionState != PlayerActionState.DODGE_ROLL && state.actionState != PlayerActionState.HIT_STUN) {
            val allowed = staminaViewModel.consumeStamina(CombatActionType.DODGE_ROLL)
            val updatedStam = staminaViewModel.staminaState.value.currentStamina
            state = if (allowed) {
                CombatEngine.triggerDodge(state.copy(playerStamina = Float.MAX_VALUE), profile)
                    .copy(playerStamina = updatedStam)
            } else {
                CombatEngine.triggerDodge(state.copy(playerStamina = 0f), profile)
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

    // Real-time 60fps combat loop powered by StaminaViewModel
    LaunchedEffect(boss.id, weather) {
        staminaViewModel.stopAutoRegenLoop()
        staminaViewModel.resetForEncounter(profile, weather)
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
            }
            if (stepped.actionState == PlayerActionState.HIT_STUN && preActionState != PlayerActionState.HIT_STUN) {
                staminaViewModel.breakCombo()
            }
            val latestStamina = staminaViewModel.staminaState.value
            val latestCombo = staminaViewModel.comboState.value
            state = stepped.copy(
                playerStamina = latestStamina.currentStamina,
                playerMaxStamina = latestStamina.maxStamina,
                comboMultiplier = latestCombo.damageMultiplier,
                comboDecayTimer = latestCombo.decayRemaining,
                peakComboReached = maxOf(stepped.peakComboReached, latestCombo.peakMultiplier.toInt())
            )
        }
    }

    // Save outcome once when combat ends
    LaunchedEffect(state.combatEnded) {
        if (state.combatEnded && !outcomeRecorded) {
            outcomeRecorded = true
            val earned = if (state.victory) {
                (boss.rewardEmbers * (1f + (state.peakComboReached - 1) * 0.1f)).toLong()
            } else {
                25L
            }
            onCombatCompleted(state.victory, earned, state.peakComboReached, state.staggersLanded)
        }
    }

    val armorColor = remember(profile.armorColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(profile.armorColorHex)) }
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
                            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_L -> {
                                state = CombatEngine.setGuard(state, true); true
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

            // Lightning flash
            if (state.lightningFlash > 0f) {
                drawRect(color = Color.White.copy(alpha = state.lightningFlash * 0.35f))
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
            val isDodging = state.actionState == PlayerActionState.DODGE_ROLL
            val knightAlpha = if (state.iFrameTimer > 0f) 0.52f else 1f

            // Knight shadow
            drawOval(
                color = Color.Black.copy(alpha = 0.55f),
                topLeft = Offset(px - 32f, py - 8f),
                size = Size(64f, 16f)
            )

            // Dodge ghost trail
            if (isDodging) {
                drawCircle(
                    color = MistCyan.copy(alpha = 0.3f),
                    radius = 42f,
                    center = Offset(px - state.playerFacing * 28f, py - 48f)
                )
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

            // Guard shield aura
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
            }

            // Player weapon swing arc
            val weaponLen = when (profile.weaponEnum()) {
                WeaponType.GREATSWORD -> 92f
                WeaponType.TWIN_DAGGERS -> 56f
                WeaponType.HALBERD -> 108f
                WeaponType.RUNIC_MACE -> 74f
            }
            val isSwinging = state.actionState == PlayerActionState.LIGHT_ATTACK || state.actionState == PlayerActionState.HEAVY_ATTACK
            if (isSwinging) {
                val progress = 1f - (state.actionTimer / state.actionDuration.coerceAtLeast(0.01f))
                val angle = (-85f + progress * 155f) * state.playerFacing
                val rad = Math.toRadians(angle.toDouble())
                val handX = px + state.playerFacing * 14f
                val handY = py - 68f
                val tipX = handX + (cos(rad) * weaponLen * state.playerFacing).toFloat()
                val tipY = handY + (sin(rad) * weaponLen).toFloat()
                val slashColor = if (state.actionState == PlayerActionState.HEAVY_ATTACK) BrightEmber else AshenBone
                drawLine(
                    color = slashColor,
                    start = Offset(handX, handY),
                    end = Offset(tipX, tipY),
                    strokeWidth = if (state.actionState == PlayerActionState.HEAVY_ATTACK) 9f else 6f,
                    cap = StrokeCap.Round
                )
                drawArc(
                    color = slashColor.copy(alpha = 0.35f),
                    startAngle = if (state.playerFacing > 0f) -65f else 115f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(px - weaponLen * 0.7f, py - 125f),
                    size = Size(weaponLen * 1.4f, 120f),
                    style = Stroke(width = 14f)
                )
            } else {
                drawLine(
                    color = TarnishedGold,
                    start = Offset(px + state.playerFacing * 14f, py - 62f),
                    end = Offset(px + state.playerFacing * (14f + weaponLen * 0.55f), py - 95f),
                    strokeWidth = 5f,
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

            // Boss Telegraph Warning Ring during WINDUP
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
            }

            // Boss Body
            val bossBodyColor = when {
                state.bossState == BossAIState.STAGGERED -> Color(0xFF544B3A)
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

        // Floating Damage Numbers Layer
        Box(modifier = Modifier.fillMaxSize()) {
            state.floatingTexts.forEach { ft ->
                val xFrac = (ft.x / state.arenaWidth).coerceIn(0.08f, 0.92f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = ft.text,
                        style = if (ft.isCritical) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
                        color = when {
                            ft.isPlayerHit -> CrimsonBlood
                            ft.isCritical -> BrightEmber
                            else -> AshenBone
                        },
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(
                                start = (xFrac * 300).dp,
                                top = (ft.y * 520).dp
                            )
                    )
                }
            }
        }

        // Top Boss & Weather HUD
        Column(
            modifier = Modifier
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
                        .background(IronSurface.copy(alpha = 0.8f), CircleShape)
                        .testTag("arena_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retreat from Arena",
                        tint = AshenBone
                    )
                }

                Surface(
                    color = IronSurface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.border(1.dp, CharcoalBorder, RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Weather",
                            tint = TarnishedGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = weather.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = AshenBone
                        )
                    }
                }

                // Combo Multiplier Pill
                Surface(
                    color = if (comboState.damageMultiplier >= 1.75f) BrightEmber.copy(alpha = 0.22f) else IronSurface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (comboState.damageMultiplier >= 1.75f) BrightEmber else CharcoalBorder,
                            RoundedCornerShape(12.dp)
                        )
                        .testTag("arena_combo_pill")
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = String.format(java.util.Locale.US, "%.2fx COMBO", comboState.damageMultiplier),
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

            // Boss Name & Health / Poise Bars
            Text(
                text = "${boss.name}, ${boss.title}" + if (state.bossPhaseTwo) " • PHASE II" else "",
                style = MaterialTheme.typography.titleMedium,
                color = AshenBone
            )
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { (state.bossHp / state.bossMaxHp).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp)),
                color = CrimsonBlood,
                trackColor = IronSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { (state.bossPoise / state.bossMaxPoise).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = PoiseAmber,
                trackColor = IronSurface
            )
        }

        // Bottom Player Vitals & Soulslike Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // Player HP & Stamina
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HP ${state.playerHp.toInt()}/${state.playerMaxHp.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AshenBone
                    )
                    LinearProgressIndicator(
                        progress = { (state.playerHp / state.playerMaxHp).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = CrimsonBlood,
                        trackColor = IronSurface
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = if (staminaState.isExhausted) {
                            "STAMINA ${staminaState.currentStamina.toInt()}/${staminaState.maxStamina.toInt()} • EXHAUSTED"
                        } else {
                            "STAMINA ${staminaState.currentStamina.toInt()}/${staminaState.maxStamina.toInt()}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (staminaState.isExhausted) PoiseAmber else MutedParchment
                    )
                    LinearProgressIndicator(
                        progress = { staminaState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (staminaState.isExhausted) PoiseAmber else StaminaEmerald,
                        trackColor = IronSurface
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                // Crimson Vial Button
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        state = CombatEngine.triggerHeal(state, profile)
                    },
                    enabled = state.flaskCharges > 0 && !state.combatEnded,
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
                    Text("Vial (${state.flaskCharges})", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tactile Soulslike Touch Controls (Left: Move + Guard | Right: Dodge + Light + Heavy)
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
                    HoldControlPad(
                        label = "Parry",
                        activeColor = if (state.isHoldingGuard) StormIndigo else IronSurface,
                        onPressChanged = { pressed ->
                            state = CombatEngine.setGuard(state, pressed)
                        },
                        testTag = "arena_guard_button"
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = "Guard and Parry", tint = TarnishedGold, modifier = Modifier.size(24.dp))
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
                        label = "LIGHT",
                        containerColor = TarnishedGold.copy(alpha = 0.25f),
                        borderColor = TarnishedGold,
                        testTag = "arena_light_button"
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        dispatchLightAttack()
                    }
                    ActionCombatButton(
                        label = "HEAVY",
                        containerColor = BrightEmber.copy(alpha = 0.30f),
                        borderColor = BrightEmber,
                        testTag = "arena_heavy_button"
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dispatchHeavyAttack()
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
                                staminaViewModel.resetForEncounter(profile, weather)
                                state = CombatEngine.createInitialState(profile, boss, weather, hasPhantomAlly)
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
