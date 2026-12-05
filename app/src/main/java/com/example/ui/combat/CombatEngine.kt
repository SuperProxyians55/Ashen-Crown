package com.example.ui.combat

import com.example.data.model.BossDefinition
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

import com.example.ui.viewmodel.CombatActionType

enum class PlayerActionState {
    IDLE,
    LIGHT_ATTACK,
    HEAVY_ATTACK,
    DODGE_ROLL,
    DASH,
    GUARDING,
    PARRY_STANCE,
    PARRY_DEFLECT,
    HEALING,
    HIT_STUN
}

enum class BossAIState {
    APPROACH,
    WINDUP,
    STRIKE,
    RECOVERY,
    STAGGERED,
    DEFEATED
}

enum class CombatTextType {
    DAMAGE,
    CRITICAL_HIT,
    PLAYER_HIT,
    BLOCKED,
    PARRY,
    EVADED,
    HEAL,
    STATUS
}

data class FloatingDamageText(
    val id: Long,
    val x: Float,
    val y: Float,
    val text: String,
    val isCritical: Boolean,
    val isPlayerHit: Boolean,
    val life: Float = 0.95f,
    val maxLife: Float = 0.95f,
    val velocityX: Float = 0f,
    val textType: CombatTextType = when {
        isCritical -> CombatTextType.CRITICAL_HIT
        isPlayerHit -> CombatTextType.PLAYER_HIT
        text.startsWith("+") -> CombatTextType.HEAL
        text.contains("PARRY") -> CombatTextType.PARRY
        text.contains("BLOCK") -> CombatTextType.BLOCKED
        text.contains("DODGE") || text.contains("EVADE") -> CombatTextType.EVADED
        text.contains("STAGGER") || text.contains("PHASE") -> CombatTextType.STATUS
        else -> CombatTextType.DAMAGE
    }
)

data class WeatherParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val alpha: Float
)

data class CombatState(
    val arenaWidth: Float = 1000f,
    val playerX: Float = 260f,
    val playerFacing: Float = 1f,
    val playerHp: Float = 200f,
    val playerMaxHp: Float = 200f,
    val playerStamina: Float = 110f,
    val playerMaxStamina: Float = 110f,
    val actionState: PlayerActionState = PlayerActionState.IDLE,
    val actionTimer: Float = 0f,
    val actionDuration: Float = 0f,
    val iFrameTimer: Float = 0f,
    val parryWindowTimer: Float = 0f,
    val parryWindowDuration: Float = 0.22f,
    val counterWindowTimer: Float = 0f,
    val counterWindowDuration: Float = 2.2f,
    val parryImpactFlash: Float = 0f,
    val parriesLanded: Int = 0,
    val countersLanded: Int = 0,
    val consecutiveHits: Int = 0,
    val successfulHitCounter: Int = 0,
    val lastSuccessfulAttackAction: CombatActionType? = null,
    val lastHitWasCounter: Boolean = false,
    val attackDidConnect: Boolean = false,
    val staminaRegenDelay: Float = 0f,
    val comboMultiplier: Float = 1.0f,
    val comboDecayTimer: Float = 0f,
    val peakComboReached: Int = 1,
    val flaskCharges: Int = 3,
    val staggersLanded: Int = 0,
    val bossX: Float = 740f,
    val bossFacing: Float = -1f,
    val bossHp: Float = 850f,
    val bossMaxHp: Float = 850f,
    val bossPoise: Float = 90f,
    val bossMaxPoise: Float = 90f,
    val bossState: BossAIState = BossAIState.APPROACH,
    val bossTimer: Float = 0.6f,
    val bossAttackIndex: Int = 0,
    val bossHitApplied: Boolean = false,
    val bossPhaseTwo: Boolean = false,
    val bossPhase: BossPhase = BossPhase.PHASE_ONE,
    val bossPattern: BossCombatPattern = BossCombatPattern.AGGRESSIVE,
    val bossPatternTimer: Float = BossCombatPattern.AGGRESSIVE.baseDurationSeconds,
    val bossHitsInPattern: Int = 0,
    val phantomActive: Boolean = false,
    val phantomX: Float = 180f,
    val phantomCooldown: Float = 2.2f,
    val screenShake: Float = 0f,
    val lightningFlash: Float = 0f,
    val moveInput: Float = 0f,
    val isHoldingGuard: Boolean = false,
    val floatingTexts: List<FloatingDamageText> = emptyList(),
    val particles: List<WeatherParticle> = emptyList(),
    val elapsedTime: Float = 0f,
    val combatEnded: Boolean = false,
    val victory: Boolean = false,
    val nextTextId: Long = 1L
)

object CombatEngine {

    fun createInitialState(
        profile: UserProfile,
        boss: BossDefinition,
        weather: WeatherType,
        hasPhantomAlly: Boolean
    ): CombatState {
        val maxHp = profile.effectiveMaxHealth().toFloat()
        val maxStam = profile.effectiveMaxStamina().toFloat()
        val particles = List(48) {
            WeatherParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                vx = when (weather) {
                    WeatherType.BLOOD_GALE -> -0.35f
                    WeatherType.THUNDERSTORM -> -0.22f
                    WeatherType.BLIZZARD -> -0.28f
                    WeatherType.ASHFALL -> -0.06f
                },
                vy = when (weather) {
                    WeatherType.ASHFALL -> 0.09f + Random.nextFloat() * 0.08f
                    WeatherType.BLOOD_GALE -> 0.14f + Random.nextFloat() * 0.12f
                    WeatherType.THUNDERSTORM -> 0.65f + Random.nextFloat() * 0.35f
                    WeatherType.BLIZZARD -> 0.28f + Random.nextFloat() * 0.16f
                },
                size = if (weather == WeatherType.THUNDERSTORM) 2.2f else 2.5f + Random.nextFloat() * 2.5f,
                alpha = 0.35f + Random.nextFloat() * 0.5f
            )
        }
        return CombatState(
            playerHp = maxHp,
            playerMaxHp = maxHp,
            playerStamina = maxStam,
            playerMaxStamina = maxStam,
            flaskCharges = profile.flaskCharges(),
            bossHp = boss.maxHp.toFloat(),
            bossMaxHp = boss.maxHp.toFloat(),
            bossPoise = boss.maxPoise.toFloat(),
            bossMaxPoise = boss.maxPoise.toFloat(),
            phantomActive = hasPhantomAlly,
            particles = particles
        )
    }

    fun triggerLightAttack(state: CombatState, profile: UserProfile): CombatState {
        if (state.combatEnded) return state
        val canChainFromParry = state.actionState == PlayerActionState.PARRY_DEFLECT && state.counterWindowTimer > 0f
        if (state.actionState != PlayerActionState.IDLE &&
            state.actionState != PlayerActionState.GUARDING &&
            !canChainFromParry
        ) return state
        val cost = 15f * profile.weaponEnum().staminaCostFactor
        if (state.playerStamina < cost) {
            return addFloatingText(state, state.playerX, 0.52f, "NO STAMINA", false, isPlayerHit = true)
        }
        return state.copy(
            playerStamina = state.playerStamina - cost,
            staminaRegenDelay = 0.55f,
            actionState = PlayerActionState.LIGHT_ATTACK,
            actionTimer = 0.34f,
            actionDuration = 0.34f,
            attackDidConnect = false,
            playerFacing = if (state.bossX >= state.playerX) 1f else -1f
        )
    }

    fun triggerHeavyAttack(state: CombatState, profile: UserProfile): CombatState {
        if (state.combatEnded) return state
        val canChainFromParry = state.actionState == PlayerActionState.PARRY_DEFLECT && state.counterWindowTimer > 0f
        if (state.actionState != PlayerActionState.IDLE &&
            state.actionState != PlayerActionState.GUARDING &&
            !canChainFromParry
        ) return state
        val cost = 28f * profile.weaponEnum().staminaCostFactor
        if (state.playerStamina < cost) {
            return addFloatingText(state, state.playerX, 0.52f, "NO STAMINA", false, isPlayerHit = true)
        }
        return state.copy(
            playerStamina = state.playerStamina - cost,
            staminaRegenDelay = 0.8f,
            actionState = PlayerActionState.HEAVY_ATTACK,
            actionTimer = 0.56f,
            actionDuration = 0.56f,
            attackDidConnect = false,
            playerFacing = if (state.bossX >= state.playerX) 1f else -1f
        )
    }

    fun triggerDodge(state: CombatState, profile: UserProfile): CombatState {
        if (state.combatEnded) return state
        if (state.actionState == PlayerActionState.DODGE_ROLL || state.actionState == PlayerActionState.DASH || state.actionState == PlayerActionState.HIT_STUN) return state
        val cost = 20f
        if (state.playerStamina < cost) {
            return addFloatingText(state, state.playerX, 0.52f, "EXHAUSTED", false, isPlayerHit = true)
        }
        val iFrameDur = profile.passiveBonuses().dodgeIFrameSeconds
        val dir = if (abs(state.moveInput) > 0.1f) (if (state.moveInput > 0f) 1f else -1f) else -state.playerFacing
        return state.copy(
            playerStamina = state.playerStamina - cost,
            staminaRegenDelay = 0.5f,
            actionState = PlayerActionState.DODGE_ROLL,
            actionTimer = 0.40f,
            actionDuration = 0.40f,
            iFrameTimer = iFrameDur,
            playerFacing = dir
        )
    }

    fun triggerDash(state: CombatState, profile: UserProfile): CombatState {
        if (state.combatEnded) return state
        if (state.actionState == PlayerActionState.DODGE_ROLL || state.actionState == PlayerActionState.DASH || state.actionState == PlayerActionState.HIT_STUN) return state
        val cost = 36f
        if (state.playerStamina < cost) {
            return addFloatingText(state, state.playerX, 0.52f, "EXHAUSTED", false, isPlayerHit = true)
        }
        val iFrameDur = profile.passiveBonuses().dashIFrameSeconds
        val dir = if (abs(state.moveInput) > 0.1f) (if (state.moveInput > 0f) 1f else -1f) else -state.playerFacing
        return state.copy(
            playerStamina = state.playerStamina - cost,
            staminaRegenDelay = 0.65f,
            actionState = PlayerActionState.DASH,
            actionTimer = 0.42f,
            actionDuration = 0.42f,
            iFrameTimer = iFrameDur,
            playerFacing = dir
        )
    }

    fun triggerHeal(state: CombatState, profile: UserProfile): CombatState {
        if (state.combatEnded || state.flaskCharges <= 0) return state
        if (state.actionState != PlayerActionState.IDLE && state.actionState != PlayerActionState.GUARDING) return state
        val healBonus = profile.passiveBonuses().flaskHealMultiplier
        val healAmt = (state.playerMaxHp * 0.42f * healBonus)
        val newHp = min(state.playerMaxHp, state.playerHp + healAmt)
        val updated = state.copy(
            playerHp = newHp,
            flaskCharges = state.flaskCharges - 1,
            actionState = PlayerActionState.HEALING,
            actionTimer = 0.35f,
            actionDuration = 0.35f
        )
        return addFloatingText(updated, state.playerX, 0.48f, "+${healAmt.toInt()} HP", true, isPlayerHit = false)
    }

    fun triggerParry(state: CombatState, profile: UserProfile): CombatState {
        if (state.combatEnded) return state
        if (state.actionState != PlayerActionState.IDLE && state.actionState != PlayerActionState.GUARDING) return state
        val cost = CombatActionType.PARRY.baseStaminaCost
        if (state.playerStamina < cost) {
            return addFloatingText(state, state.playerX, 0.52f, "NO STAMINA", false, isPlayerHit = true)
        }
        val activeWindow = profile.passiveBonuses().parryWindowSeconds
        return state.copy(
            playerStamina = state.playerStamina - cost,
            staminaRegenDelay = CombatActionType.PARRY.regenDelaySeconds,
            actionState = PlayerActionState.PARRY_STANCE,
            actionTimer = 0.38f,
            actionDuration = 0.38f,
            parryWindowTimer = activeWindow,
            parryWindowDuration = activeWindow,
            playerFacing = if (state.bossX >= state.playerX) 1f else -1f
        )
    }

    fun setGuard(state: CombatState, holding: Boolean): CombatState {
        if (state.combatEnded) return state
        val effectiveHold = holding && state.playerStamina > 0.5f
        val wasHolding = state.isHoldingGuard
        val parryTimer = if (effectiveHold && !wasHolding) 0.16f else state.parryWindowTimer
        val nextAction = if (effectiveHold && state.actionState == PlayerActionState.IDLE) {
            PlayerActionState.GUARDING
        } else if (!effectiveHold && state.actionState == PlayerActionState.GUARDING) {
            PlayerActionState.IDLE
        } else {
            state.actionState
        }
        return state.copy(
            isHoldingGuard = effectiveHold,
            parryWindowTimer = parryTimer,
            parryWindowDuration = if (effectiveHold && !wasHolding) 0.16f else state.parryWindowDuration,
            actionState = nextAction
        )
    }

    fun stepCombat(
        current: CombatState,
        dtRaw: Float,
        profile: UserProfile,
        boss: BossDefinition,
        weather: WeatherType,
        externalStamina: Boolean = false,
        externalCombo: Boolean = false
    ): CombatState {
        if (current.combatEnded) return current
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        var s = current.copy(
            elapsedTime = current.elapsedTime + dt,
            screenShake = max(0f, current.screenShake - dt * 28f),
            lightningFlash = max(0f, current.lightningFlash - dt * 2.5f),
            parryImpactFlash = max(0f, current.parryImpactFlash - dt * 3.2f)
        )

        // Random thunderstorm lightning flash
        if (weather == WeatherType.THUNDERSTORM && Random.nextFloat() < dt * 0.22f) {
            s = s.copy(lightningFlash = 0.55f)
        }

        // Update weather particles
        s = s.copy(
            particles = s.particles.map { p ->
                var nx = p.x + p.vx * dt
                var ny = p.y + p.vy * dt
                if (nx < 0f) nx += 1f
                if (nx > 1f) nx -= 1f
                if (ny > 1f) {
                    ny = 0f
                    nx = Random.nextFloat()
                }
                p.copy(x = nx, y = ny)
            }
        )

        // Update floating text lifetimes and movement
        s = s.copy(
            floatingTexts = s.floatingTexts.mapNotNull { ft ->
                val rem = ft.life - dt
                if (rem <= 0f) null else ft.copy(
                    x = ft.x + ft.velocityX * dt * 45f,
                    y = ft.y - dt * 0.10f,
                    life = rem
                )
            }
        )

        // Combo decay (delegated to ComboManager via StaminaViewModel when externalCombo = true)
        if (!externalCombo && s.comboMultiplier > 1.0f) {
            val nextDecay = s.comboDecayTimer - dt
            s = if (nextDecay <= 0f) {
                s.copy(comboMultiplier = 1.0f, comboDecayTimer = 0f)
            } else {
                s.copy(comboDecayTimer = nextDecay)
            }
        }

        // Timers
        if (s.iFrameTimer > 0f) s = s.copy(iFrameTimer = max(0f, s.iFrameTimer - dt))
        if (s.parryWindowTimer > 0f) s = s.copy(parryWindowTimer = max(0f, s.parryWindowTimer - dt))
        if (s.counterWindowTimer > 0f) s = s.copy(counterWindowTimer = max(0f, s.counterWindowTimer - dt))

        // Stamina regeneration (delegated to StaminaViewModel when externalStamina = true)
        if (!externalStamina) {
            val regenDelay = max(0f, s.staminaRegenDelay - dt)
            var stamina = s.playerStamina
            if (regenDelay <= 0f && s.actionState != PlayerActionState.LIGHT_ATTACK && s.actionState != PlayerActionState.HEAVY_ATTACK) {
                val skillMult = profile.passiveBonuses().staminaRegenMultiplier
                val guardMult = if (s.actionState == PlayerActionState.GUARDING) 0.35f else 1.0f
                val regenRate = 32f * weather.staminaRegenMult * skillMult * guardMult
                stamina = min(s.playerMaxStamina, stamina + regenRate * dt)
            }
            s = s.copy(staminaRegenDelay = regenDelay, playerStamina = stamina)
        }

        // Update Boss Pattern timers & defensive poise recovery
        if (s.bossState != BossAIState.STAGGERED && s.bossState != BossAIState.DEFEATED) {
            val nextPatternTimer = s.bossPatternTimer - dt
            val recoveredPoise = if (s.bossPattern == BossCombatPattern.DEFENSIVE) {
                min(s.bossMaxPoise, s.bossPoise + BossStateManager.DEFENSIVE_POISE_REGEN_PER_SEC * dt)
            } else {
                s.bossPoise
            }
            if (nextPatternTimer <= 0f) {
                val nextPattern = if (s.bossPattern.isAggressive) {
                    BossCombatPattern.DEFENSIVE
                } else {
                    BossStateManager.aggressivePatternFor(s.bossPhase)
                }
                val nextDur = BossStateManager.durationFor(nextPattern, s.bossPhase)
                s = s.copy(
                    bossPoise = recoveredPoise,
                    bossPattern = nextPattern,
                    bossPatternTimer = nextDur,
                    bossHitsInPattern = 0
                )
                val shiftLabel = if (nextPattern == BossCombatPattern.DEFENSIVE) {
                    "DEFENSIVE BASTION!"
                } else if (s.bossPhase.phaseNumber >= 2) {
                    "ENRAGED ASSAULT!"
                } else {
                    "AGGRESSIVE ASSAULT!"
                }
                s = addFloatingText(s, s.bossX, 0.28f, shiftLabel, false, isPlayerHit = false, type = CombatTextType.STATUS)
            } else {
                s = s.copy(bossPoise = recoveredPoise, bossPatternTimer = nextPatternTimer)
            }
        }

        // Player movement & action state progression
        var pX = s.playerX
        var pFacing = s.playerFacing
        when (s.actionState) {
            PlayerActionState.IDLE, PlayerActionState.GUARDING -> {
                val speed = if (s.actionState == PlayerActionState.GUARDING) 140f else 285f
                if (abs(s.moveInput) > 0.05f) {
                    pX += s.moveInput * speed * dt
                    pFacing = if (s.moveInput > 0f) 1f else -1f
                }
            }
            PlayerActionState.DODGE_ROLL -> {
                pX += pFacing * 470f * dt
            }
            PlayerActionState.DASH -> {
                pX += pFacing * 640f * dt
            }
            PlayerActionState.LIGHT_ATTACK, PlayerActionState.HEAVY_ATTACK -> {
                val progress = 1f - (s.actionTimer / max(0.01f, s.actionDuration))
                if (progress in 0.35f..0.72f && !s.attackDidConnect) {
                    val reach = profile.weaponEnum().reachPx
                    val dist = abs(s.bossX - pX)
                    if (dist <= reach + 36f) {
                        val isHeavy = s.actionState == PlayerActionState.HEAVY_ATTACK
                        val atkAction = if (isHeavy) CombatActionType.HEAVY_ATTACK else CombatActionType.LIGHT_ATTACK
                        val isCounterAttack = s.counterWindowTimer > 0f
                        val dmgResult = CombatManager.calculateAttackDamage(
                            profile = profile,
                            action = atkAction,
                            comboMultiplier = s.comboMultiplier,
                            weather = weather,
                            isTargetStaggered = s.bossState == BossAIState.STAGGERED,
                            isCounterAttack = isCounterAttack
                        )
                        val isCrit = dmgResult.isCritical
                        val bossWasDefending = s.bossPattern == BossCombatPattern.DEFENSIVE && s.bossState != BossAIState.STAGGERED
                        val guardBrokenByHit = bossWasDefending && (isHeavy || isCounterAttack)
                        val patternMitigation = if (bossWasDefending && !guardBrokenByHit) {
                            BossCombatPattern.DEFENSIVE.damageTakenMultiplier
                        } else {
                            1.0f
                        }
                        val finalDmg = (dmgResult.finalDamage * patternMitigation).coerceAtLeast(1f)
                        val poiseDmg = dmgResult.poiseDamage
                        val newBossHp = max(0f, s.bossHp - finalDmg)
                        var newBossPoise = max(0f, s.bossPoise - poiseDmg)
                        var nextBossState = s.bossState
                        var nextBossTimer = s.bossTimer
                        var staggers = s.staggersLanded

                        if (newBossPoise <= 0f && s.bossState != BossAIState.STAGGERED && newBossHp > 0f) {
                            nextBossState = BossAIState.STAGGERED
                            nextBossTimer = 2.4f
                            newBossPoise = s.bossMaxPoise
                            staggers += 1
                            s = addFloatingText(s, s.bossX, 0.32f, "STAGGERED!", true, isPlayerHit = false, type = CombatTextType.STATUS)
                        }

                        val nextHitsInPattern = s.bossHitsInPattern + 1
                        var nextBossPattern = s.bossPattern
                        var nextPatternTimer = s.bossPatternTimer
                        var resetHitsInPattern = nextHitsInPattern
                        if (nextBossState == BossAIState.STAGGERED) {
                            nextBossPattern = BossCombatPattern.STAGGERED
                            nextPatternTimer = 2.4f
                            resetHitsInPattern = 0
                        } else if (guardBrokenByHit) {
                            nextBossPattern = BossStateManager.aggressivePatternFor(s.bossPhase)
                            nextPatternTimer = BossStateManager.durationFor(nextBossPattern, s.bossPhase)
                            resetHitsInPattern = 0
                            s = addFloatingText(s, s.bossX, 0.28f, "GUARD SHATTER!", true, isPlayerHit = false, type = CombatTextType.STATUS)
                        } else if (s.bossPattern.isAggressive && nextHitsInPattern >= BossStateManager.BURST_DEFENSE_HIT_THRESHOLD && newBossHp > 0f) {
                            nextBossPattern = BossCombatPattern.DEFENSIVE
                            nextPatternTimer = BossStateManager.durationFor(BossCombatPattern.DEFENSIVE, s.bossPhase)
                            resetHitsInPattern = 0
                            s = addFloatingText(s, s.bossX, 0.28f, "DEFENSIVE STANCE!", false, isPlayerHit = false, type = CombatTextType.STATUS)
                        }

                        val nextConsecutiveHits = s.consecutiveHits + 1
                        val nextCombo = if (externalCombo) {
                            s.comboMultiplier
                        } else {
                            val comboStep = profile.passiveBonuses().comboStepPerHit
                            val counterBoost = if (isCounterAttack) 0.25f else 0f
                            min(5.0f, 1.0f + nextConsecutiveHits * comboStep + counterBoost)
                        }
                        val nextDecay = if (externalCombo) s.comboDecayTimer else 4.2f
                        val nextPeak = max(s.peakComboReached, nextCombo.toInt())

                        s = s.copy(
                            bossHp = newBossHp,
                            bossPoise = newBossPoise,
                            bossState = nextBossState,
                            bossTimer = nextBossTimer,
                            bossPattern = nextBossPattern,
                            bossPatternTimer = nextPatternTimer,
                            bossHitsInPattern = resetHitsInPattern,
                            staggersLanded = staggers,
                            consecutiveHits = nextConsecutiveHits,
                            successfulHitCounter = s.successfulHitCounter + 1,
                            lastSuccessfulAttackAction = atkAction,
                            lastHitWasCounter = isCounterAttack,
                            counterWindowTimer = if (isCounterAttack) 0f else s.counterWindowTimer,
                            countersLanded = if (isCounterAttack) s.countersLanded + 1 else s.countersLanded,
                            comboMultiplier = nextCombo,
                            comboDecayTimer = nextDecay,
                            peakComboReached = nextPeak,
                            attackDidConnect = true,
                            screenShake = if (isCounterAttack) 18f else if (isCrit) 14f else 5f
                        )
                        val hitText = when {
                            bossWasDefending && !guardBrokenByHit -> "GUARDED ${finalDmg.toInt()}"
                            isCounterAttack -> "COUNTER CRIT! ${finalDmg.toInt()}"
                            isCrit -> "CRIT! ${finalDmg.toInt()}"
                            else -> "${finalDmg.toInt()}"
                        }
                        s = addFloatingText(
                            state = s,
                            x = s.bossX + (Random.nextFloat() - 0.5f) * 35f,
                            yNorm = 0.38f,
                            text = hitText,
                            isCritical = isCrit && !(bossWasDefending && !guardBrokenByHit),
                            isPlayerHit = false,
                            type = when {
                                bossWasDefending && !guardBrokenByHit -> CombatTextType.BLOCKED
                                isCrit -> CombatTextType.CRITICAL_HIT
                                else -> CombatTextType.DAMAGE
                            }
                        )
                    } else {
                        s = s.copy(attackDidConnect = true)
                    }
                }
            }
            PlayerActionState.PARRY_STANCE, PlayerActionState.PARRY_DEFLECT, PlayerActionState.HEALING, PlayerActionState.HIT_STUN -> Unit
        }
        pX = pX.coerceIn(70f, s.arenaWidth - 70f)
        s = s.copy(playerX = pX, playerFacing = pFacing)

        if (s.actionState != PlayerActionState.IDLE && s.actionState != PlayerActionState.GUARDING) {
            val nextActionTimer = s.actionTimer - dt
            if (nextActionTimer <= 0f) {
                val fallback = if (s.isHoldingGuard) PlayerActionState.GUARDING else PlayerActionState.IDLE
                s = s.copy(actionState = fallback, actionTimer = 0f)
            } else {
                s = s.copy(actionTimer = nextActionTimer)
            }
        }

        // Check Boss Defeat
        if (s.bossHp <= 0f) {
            return s.copy(
                bossHp = 0f,
                bossState = BossAIState.DEFEATED,
                combatEnded = true,
                victory = true
            )
        }

        // Multi-phase escalation checks (Phase II <= 50% HP, Phase III <= 25% HP)
        val hpFraction = if (s.bossMaxHp > 0f) (s.bossHp / s.bossMaxHp).coerceIn(0f, 1f) else 0f
        val targetPhase = BossPhase.forHealthProgress(hpFraction, s.bossPhase)
        if (targetPhase.phaseNumber > s.bossPhase.phaseNumber) {
            val enragedPattern = BossStateManager.aggressivePatternFor(targetPhase)
            val enragedDuration = BossStateManager.durationFor(enragedPattern, targetPhase)
            s = s.copy(
                bossPhase = targetPhase,
                bossPhaseTwo = targetPhase.phaseNumber >= 2,
                bossPattern = if (s.bossState == BossAIState.STAGGERED) s.bossPattern else enragedPattern,
                bossPatternTimer = if (s.bossState == BossAIState.STAGGERED) s.bossPatternTimer else enragedDuration,
                bossHitsInPattern = 0,
                screenShake = 16f
            )
            val phaseText = if (targetPhase == BossPhase.PHASE_THREE) "PHASE III: FINAL FRENZY!" else "PHASE II: ENRAGED!"
            s = addFloatingText(s, s.bossX, 0.25f, phaseText, true, isPlayerHit = true)
        }

        // Phantom Co-op Ally AI
        if (s.phantomActive) {
            var phX = s.phantomX
            val targetX = s.bossX - 110f
            phX += (targetX - phX).coerceIn(-180f * dt, 180f * dt)
            var phCd = s.phantomCooldown - dt
            if (phCd <= 0f && abs(s.bossX - phX) < 165f) {
                val allyDmg = (profile.effectiveAttackPower() * 0.72f)
                s = s.copy(
                    bossHp = max(0f, s.bossHp - allyDmg),
                    bossPoise = max(0f, s.bossPoise - 12f)
                )
                s = addFloatingText(s, s.bossX - 24f, 0.44f, "ALLY ${allyDmg.toInt()}", false, isPlayerHit = false)
                phCd = 2.4f
            }
            s = s.copy(phantomX = phX.coerceIn(70f, s.arenaWidth - 70f), phantomCooldown = phCd)
        }

        // Boss AI state machine driven by BossPhase and BossCombatPattern
        val patternSpeed = if (s.bossPattern == BossCombatPattern.STAGGERED) 1.0f else s.bossPattern.speedFactor
        val aiSpeed = boss.attackSpeedFactor * s.bossPhase.speedMultiplier * patternSpeed
        var bX = s.bossX
        var bState = s.bossState
        var bTimer = s.bossTimer - dt
        var bHitApplied = s.bossHitApplied
        var bAtkIdx = s.bossAttackIndex
        var bPattern = s.bossPattern
        var bPatternTimer = s.bossPatternTimer
        val bFacing = if (s.playerX >= bX) 1f else -1f

        when (bState) {
            BossAIState.APPROACH -> {
                val dist = abs(s.playerX - bX)
                val desiredRange = bPattern.preferredRangePx
                if (bPattern == BossCombatPattern.DEFENSIVE && dist < desiredRange - 45f) {
                    // Tactical defensive spacing backward while maintaining guard
                    bX -= bFacing * 115f * dt
                } else if (dist > desiredRange) {
                    bX += bFacing * 175f * aiSpeed * dt
                } else {
                    bState = BossAIState.WINDUP
                    bTimer = ((0.78f * bPattern.windupFactor) / aiSpeed).coerceAtLeast(0.36f)
                    bHitApplied = false
                    bAtkIdx = (bAtkIdx + 1) % 3
                }
            }
            BossAIState.WINDUP -> {
                if (bTimer <= 0f) {
                    bState = BossAIState.STRIKE
                    bTimer = 0.24f
                    bHitApplied = false
                }
            }
            BossAIState.STRIKE -> {
                if (!bHitApplied) {
                    bHitApplied = true
                    val strikeReach = if (bAtkIdx == 2 && s.bossPhaseTwo) 185f else 148f
                    if (abs(s.playerX - bX) <= strikeReach) {
                        if (s.iFrameTimer > 0f) {
                            val evLabel = if (s.actionState == PlayerActionState.DASH) "DASH EVADE!" else "DODGED!"
                            s = addFloatingText(s, s.playerX, 0.42f, evLabel, true, isPlayerHit = false)
                        } else if (s.parryWindowTimer > 0f) {
                            // Perfect Timed Parry -> Unique deflect animation + opens Critical Counter-Attack window!
                            val passives = profile.passiveBonuses()
                            val poiseShock = passives.parryPoiseShock
                            val nextPoise = max(0f, s.bossPoise - poiseShock)
                            val counterDur = passives.counterWindowSeconds
                            val nextStamina = if (externalStamina) s.playerStamina else min(s.playerMaxStamina, s.playerStamina + 18f)
                            s = s.copy(
                                actionState = PlayerActionState.PARRY_DEFLECT,
                                actionTimer = 0.30f,
                                actionDuration = 0.30f,
                                iFrameTimer = max(s.iFrameTimer, 0.35f),
                                parryWindowTimer = 0f,
                                counterWindowTimer = counterDur,
                                counterWindowDuration = counterDur,
                                parryImpactFlash = 1.0f,
                                parriesLanded = s.parriesLanded + 1,
                                playerStamina = nextStamina,
                                screenShake = 12f
                            )
                            s = addFloatingText(s, s.playerX, 0.40f, "PARRY!", false, isPlayerHit = false, type = CombatTextType.PARRY)
                            s = addFloatingText(s, s.playerX, 0.32f, "COUNTER READY!", false, isPlayerHit = false, type = CombatTextType.STATUS)
                            if (nextPoise <= 0f) {
                                bState = BossAIState.STAGGERED
                                bTimer = 2.6f
                                bPattern = BossCombatPattern.STAGGERED
                                bPatternTimer = 2.6f
                                s = s.copy(bossPoise = s.bossMaxPoise, staggersLanded = s.staggersLanded + 1)
                                s = addFloatingText(s, bX, 0.28f, "RIPOSTE READY!", false, isPlayerHit = false, type = CombatTextType.STATUS)
                            } else {
                                bState = BossAIState.RECOVERY
                                bTimer = 1.15f
                                s = s.copy(bossPoise = nextPoise)
                            }
                        } else {
                            val patternDmgFactor = if (bPattern == BossCombatPattern.STAGGERED) 1.0f else bPattern.damageFactor
                            val rawDmg = boss.baseDamage * s.bossPhase.damageMultiplier * patternDmgFactor * (if (bAtkIdx == 2) 1.3f else 1.0f)
                            val hadComboStreak = s.consecutiveHits > 0 || s.comboMultiplier > 1.0f
                            if (s.actionState == PlayerActionState.GUARDING && s.playerStamina > 0.5f) {
                                val passives = profile.passiveBonuses()
                                val blockRatio = passives.guardDamageAbsorption
                                val chip = rawDmg * (1f - blockRatio)
                                val stamCost = passives.guardBlockEngineStaminaCost
                                val remainingStam = max(0f, s.playerStamina - stamCost)
                                val guardBroken = remainingStam <= 0.5f
                                s = s.copy(
                                    playerHp = max(0f, s.playerHp - chip),
                                    playerStamina = remainingStam,
                                    staminaRegenDelay = CombatActionType.GUARD_BLOCK.regenDelaySeconds + if (guardBroken) 0.45f else 0f,
                                    isHoldingGuard = if (guardBroken) false else s.isHoldingGuard,
                                    actionState = if (guardBroken) PlayerActionState.HIT_STUN else s.actionState,
                                    actionTimer = if (guardBroken) 0.25f else s.actionTimer,
                                    actionDuration = if (guardBroken) 0.25f else s.actionDuration,
                                    consecutiveHits = if (chip > 0f) 0 else s.consecutiveHits,
                                    comboMultiplier = if (chip > 0f) 1.0f else s.comboMultiplier,
                                    comboDecayTimer = if (chip > 0f) 0f else s.comboDecayTimer,
                                    screenShake = if (guardBroken) 12f else 6f
                                )
                                s = addFloatingText(
                                    state = s,
                                    x = s.playerX,
                                    yNorm = 0.44f,
                                    text = if (guardBroken) "GUARD BROKEN!" else "BLOCKED -${chip.toInt()}",
                                    isCritical = false,
                                    isPlayerHit = true,
                                    type = if (guardBroken) CombatTextType.PLAYER_HIT else CombatTextType.BLOCKED
                                )
                            } else {
                                s = s.copy(
                                    playerHp = max(0f, s.playerHp - rawDmg),
                                    isHoldingGuard = false,
                                    consecutiveHits = 0,
                                    comboMultiplier = 1.0f,
                                    comboDecayTimer = 0f,
                                    counterWindowTimer = 0f,
                                    actionState = PlayerActionState.HIT_STUN,
                                    actionTimer = 0.25f,
                                    actionDuration = 0.25f,
                                    screenShake = 14f
                                )
                                s = addFloatingText(s, s.playerX, 0.42f, "-${rawDmg.toInt()}", false, isPlayerHit = true)
                                if (hadComboStreak) {
                                    s = addFloatingText(s, s.playerX, 0.34f, "COMBO BROKEN", false, isPlayerHit = true, type = CombatTextType.PLAYER_HIT)
                                }
                            }
                        }
                    }
                }
                if (bTimer <= 0f && bState == BossAIState.STRIKE) {
                    bState = BossAIState.RECOVERY
                    bTimer = (0.85f / aiSpeed).coerceAtLeast(0.45f)
                }
            }
            BossAIState.RECOVERY -> {
                if (bTimer <= 0f) {
                    bState = BossAIState.APPROACH
                    bTimer = 0.3f
                }
            }
            BossAIState.STAGGERED -> {
                if (bTimer <= 0f) {
                    bState = BossAIState.APPROACH
                    bTimer = 0.4f
                    bPattern = BossStateManager.aggressivePatternFor(s.bossPhase)
                    bPatternTimer = BossStateManager.durationFor(bPattern, s.bossPhase)
                }
            }
            BossAIState.DEFEATED -> Unit
        }

        bX = bX.coerceIn(90f, s.arenaWidth - 90f)
        s = s.copy(
            bossX = bX,
            bossFacing = bFacing,
            bossState = bState,
            bossTimer = bTimer,
            bossHitApplied = bHitApplied,
            bossAttackIndex = bAtkIdx,
            bossPattern = bPattern,
            bossPatternTimer = bPatternTimer
        )

        if (s.playerHp <= 0f) {
            s = s.copy(
                playerHp = 0f,
                combatEnded = true,
                victory = false
            )
        }
        return s
    }

    fun addFloatingText(
        state: CombatState,
        x: Float,
        yNorm: Float,
        text: String,
        isCritical: Boolean,
        isPlayerHit: Boolean,
        type: CombatTextType? = null
    ): CombatState {
        val nextId = state.nextTextId + 1
        val computedType = type ?: when {
            isCritical -> CombatTextType.CRITICAL_HIT
            isPlayerHit -> CombatTextType.PLAYER_HIT
            text.startsWith("+") -> CombatTextType.HEAL
            text.contains("PARRY") -> CombatTextType.PARRY
            text.contains("BLOCK") -> CombatTextType.BLOCKED
            text.contains("DODGE") || text.contains("EVADE") -> CombatTextType.EVADED
            text.contains("STAGGER") || text.contains("PHASE") -> CombatTextType.STATUS
            else -> CombatTextType.DAMAGE
        }
        val maxLife = if (isCritical) 1.25f else 0.95f
        val scatterX = (Random.nextFloat() - 0.5f) * (if (isCritical) 0.65f else 0.40f)
        val item = FloatingDamageText(
            id = state.nextTextId,
            x = x,
            y = yNorm,
            text = text,
            isCritical = isCritical,
            isPlayerHit = isPlayerHit,
            life = maxLife,
            maxLife = maxLife,
            velocityX = scatterX,
            textType = computedType
        )
        return state.copy(
            floatingTexts = (state.floatingTexts + item).takeLast(12),
            nextTextId = nextId
        )
    }
}
