package com.example.ui.combat

import com.example.data.model.BossDefinition
import com.example.data.model.GameCatalog
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

/**
 * Multi-phase progression tiers driven by boss remaining health percentage.
 */
enum class BossPhase(
    val phaseNumber: Int,
    val label: String,
    val speedMultiplier: Float,
    val damageMultiplier: Float,
    val minHpFraction: Float
) {
    PHASE_ONE(
        phaseNumber = 1,
        label = "Phase I",
        speedMultiplier = 1.0f,
        damageMultiplier = 1.0f,
        minHpFraction = 0.50f
    ),
    PHASE_TWO(
        phaseNumber = 2,
        label = "Phase II • Wrath",
        speedMultiplier = 1.24f,
        damageMultiplier = 1.25f,
        minHpFraction = 0.25f
    ),
    PHASE_THREE(
        phaseNumber = 3,
        label = "Phase III • Final Frenzy",
        speedMultiplier = 1.38f,
        damageMultiplier = 1.40f,
        minHpFraction = 0.0f
    );

    companion object {
        fun forHealthProgress(healthProgress: Float, currentPhase: BossPhase = PHASE_ONE): BossPhase {
            val target = when {
                healthProgress <= PHASE_TWO.minHpFraction -> PHASE_THREE
                healthProgress <= PHASE_ONE.minHpFraction -> PHASE_TWO
                else -> PHASE_ONE
            }
            return if (target.phaseNumber > currentPhase.phaseNumber) target else currentPhase
        }
    }
}

/**
 * Tactical combat behavior patterns governing boss aggression, defensive mitigation,
 * spacing, windup cadence, and strike lethality.
 */
enum class BossCombatPattern(
    val displayName: String,
    val speedFactor: Float,
    val damageFactor: Float,
    val defenseMitigation: Float,
    val windupFactor: Float,
    val preferredRangePx: Float,
    val baseDurationSeconds: Float
) {
    AGGRESSIVE(
        displayName = "Aggressive",
        speedFactor = 1.15f,
        damageFactor = 1.15f,
        defenseMitigation = 0.0f,
        windupFactor = 0.86f,
        preferredRangePx = 122f,
        baseDurationSeconds = 5.5f
    ),
    DEFENSIVE(
        displayName = "Defensive",
        speedFactor = 0.78f,
        damageFactor = 0.85f,
        defenseMitigation = 0.38f,
        windupFactor = 1.24f,
        preferredRangePx = 220f,
        baseDurationSeconds = 3.8f
    ),
    ENRAGED_ASSAULT(
        displayName = "Enraged Assault",
        speedFactor = 1.32f,
        damageFactor = 1.28f,
        defenseMitigation = 0.0f,
        windupFactor = 0.74f,
        preferredRangePx = 112f,
        baseDurationSeconds = 5.0f
    ),
    STAGGERED(
        displayName = "Posture Broken",
        speedFactor = 0.0f,
        damageFactor = 0.0f,
        defenseMitigation = -0.35f,
        windupFactor = 1.0f,
        preferredRangePx = 125f,
        baseDurationSeconds = 2.4f
    );

    val isAggressive: Boolean
        get() = this == AGGRESSIVE || this == ENRAGED_ASSAULT

    val isDefensive: Boolean
        get() = this == DEFENSIVE

    val damageTakenMultiplier: Float
        get() = (1.0f - defenseMitigation).coerceIn(0.45f, 1.50f)
}

/**
 * Emitted whenever the boss changes combat phase or shifts between aggressive/defensive patterns.
 */
data class BossPatternTransitionEvent(
    val bossId: String,
    val previousPhase: BossPhase,
    val newPhase: BossPhase,
    val previousPattern: BossCombatPattern,
    val newPattern: BossCombatPattern,
    val reason: String
)

/**
 * Result returned when applying player damage through [BossStateManager].
 */
data class BossDamageOutcome(
    val effectiveDamage: Float,
    val mitigatedDamage: Float,
    val phaseChanged: Boolean,
    val patternChanged: Boolean,
    val staggeredNow: Boolean,
    val defeatedNow: Boolean,
    val state: BossManagedState
)

/**
 * Full multi-phase and tactical pattern state for an active boss encounter.
 */
data class BossManagedState(
    val bossId: String = GameCatalog.bosses.first().id,
    val bossName: String = GameCatalog.bosses.first().name,
    val bossTitle: String = GameCatalog.bosses.first().title,
    val region: String = GameCatalog.bosses.first().region,
    val currentHp: Float = GameCatalog.bosses.first().maxHp.toFloat(),
    val maxHp: Float = GameCatalog.bosses.first().maxHp.toFloat(),
    val currentPoise: Float = GameCatalog.bosses.first().maxPoise.toFloat(),
    val maxPoise: Float = GameCatalog.bosses.first().maxPoise.toFloat(),
    val phase: BossPhase = BossPhase.PHASE_ONE,
    val pattern: BossCombatPattern = BossCombatPattern.AGGRESSIVE,
    val aiState: BossAIState = BossAIState.APPROACH,
    val patternTimerRemaining: Float = BossCombatPattern.AGGRESSIVE.baseDurationSeconds,
    val patternDuration: Float = BossCombatPattern.AGGRESSIVE.baseDurationSeconds,
    val hitsTakenInPattern: Int = 0,
    val damageTakenInPattern: Float = 0f,
    val phaseTransitionCount: Int = 0,
    val patternTransitionCount: Int = 0,
    val lastDamageTaken: Float = 0f,
    val hitsTaken: Int = 0,
    val isStaggered: Boolean = false,
    val isDefeated: Boolean = false,
    val statusBannerText: String? = null,
    val lastTransitionReason: String? = null
) {
    val healthProgress: Float
        get() = if (maxHp > 0f) (currentHp / maxHp).coerceIn(0f, 1f) else 0f

    val poiseProgress: Float
        get() = if (maxPoise > 0f) (currentPoise / maxPoise).coerceIn(0f, 1f) else 0f

    val isPhaseTwo: Boolean
        get() = phase.phaseNumber >= BossPhase.PHASE_TWO.phaseNumber

    val isPhaseThree: Boolean
        get() = phase.phaseNumber >= BossPhase.PHASE_THREE.phaseNumber

    val isAggressivePattern: Boolean
        get() = pattern.isAggressive

    val isDefensivePattern: Boolean
        get() = pattern.isDefensive

    val effectiveAttackSpeedFactor: Float
        get() = phase.speedMultiplier * pattern.speedFactor

    val effectiveStrikeDamageFactor: Float
        get() = phase.damageMultiplier * pattern.damageFactor
}

/**
 * Orchestrates multi-phase boss combat behavior, including phase escalations
 * (Phase I -> Phase II -> Phase III) and reactive + timed transitions between
 * aggressive assaults and defensive posture-recovery patterns.
 */
class BossStateManager(
    initialBoss: BossDefinition = GameCatalog.bosses.first()
) {
    private var activeBoss: BossDefinition = initialBoss

    private val _state = MutableStateFlow(createInitialState(initialBoss))
    val state: StateFlow<BossManagedState> = _state.asStateFlow()

    private val _transitionEvents = MutableSharedFlow<BossPatternTransitionEvent>(extraBufferCapacity = 8)
    val transitionEvents: SharedFlow<BossPatternTransitionEvent> = _transitionEvents.asSharedFlow()

    fun initialize(boss: BossDefinition) {
        activeBoss = boss
        _state.value = createInitialState(boss)
    }

    fun reset() {
        _state.value = createInitialState(activeBoss)
    }

    /**
     * Advances phase/pattern timers, regenerates poise during defensive stances,
     * recovers from stagger, and transitions between aggressive and defensive patterns.
     */
    fun tick(
        deltaSeconds: Float,
        distanceToPlayerPx: Float = 140f
    ): BossManagedState {
        val dt = deltaSeconds.coerceAtLeast(0f)
        val current = _state.value
        if (dt <= 0f || current.isDefeated) return current

        val nextTimer = max(0f, current.patternTimerRemaining - dt)

        // Poise recovery while guarding defensively
        val recoveredPoise = if (current.pattern == BossCombatPattern.DEFENSIVE && !current.isStaggered) {
            (current.currentPoise + DEFENSIVE_POISE_REGEN_PER_SEC * dt).coerceAtMost(current.maxPoise)
        } else {
            current.currentPoise
        }

        if (nextTimer > 0f) {
            // In defensive pattern, if player crowds closely after guard has held briefly, counter with aggression
            val elapsedDefensive = current.patternDuration - nextTimer
            val shouldCounterRush = current.pattern == BossCombatPattern.DEFENSIVE &&
                elapsedDefensive >= MIN_DEFENSIVE_HOLD_SECONDS &&
                distanceToPlayerPx <= CLOSE_COUNTER_TRIGGER_PX

            if (!shouldCounterRush) {
                val updated = current.copy(
                    currentPoise = recoveredPoise,
                    patternTimerRemaining = nextTimer
                )
                _state.value = updated
                return updated
            }
            return transitionToPattern(
                targetPattern = aggressivePatternFor(current.phase),
                reason = "Close-range counter opening",
                overridePoise = recoveredPoise
            )
        }

        // Pattern timer elapsed -> execute scheduled transition
        return when {
            current.isStaggered -> recoverFromStagger()
            current.pattern.isAggressive -> transitionToPattern(
                targetPattern = BossCombatPattern.DEFENSIVE,
                reason = "Post-salvo defensive guard",
                overridePoise = recoveredPoise
            )
            current.pattern == BossCombatPattern.DEFENSIVE -> transitionToPattern(
                targetPattern = aggressivePatternFor(current.phase),
                reason = if (current.isPhaseTwo) "Enraged assault surge" else "Resuming offensive pressure",
                overridePoise = recoveredPoise
            )
            else -> transitionToPattern(
                targetPattern = aggressivePatternFor(current.phase),
                reason = "Opening offensive pattern",
                overridePoise = recoveredPoise
            )
        }
    }

    /**
     * Applies damage and poise shock to the boss, driving phase escalation,
     * stagger breaks, defeat transitions, and reactive pattern shifts.
     */
    fun applyDamage(
        rawDamage: Float,
        poiseDamage: Float = 0f,
        isHeavyOrCounter: Boolean = false,
        applyPatternMitigation: Boolean = false
    ): BossDamageOutcome {
        val current = _state.value
        if (current.isDefeated || rawDamage <= 0f) {
            return BossDamageOutcome(
                effectiveDamage = 0f,
                mitigatedDamage = 0f,
                phaseChanged = false,
                patternChanged = false,
                staggeredNow = false,
                defeatedNow = current.isDefeated,
                state = current
            )
        }

        val mitigationFactor = if (applyPatternMitigation && !(isHeavyOrCounter && current.isDefensivePattern)) {
            current.pattern.damageTakenMultiplier
        } else {
            1.0f
        }
        val effectiveDamage = (rawDamage * mitigationFactor).coerceAtLeast(1f)
        val mitigatedDamage = max(0f, rawDamage - effectiveDamage)

        val nextHp = max(0f, current.currentHp - effectiveDamage)
        val defeated = nextHp <= 0f
        val nextHealthProgress = if (current.maxHp > 0f) (nextHp / current.maxHp).coerceIn(0f, 1f) else 0f
        val nextPhase = if (defeated) {
            current.phase
        } else {
            BossPhase.forHealthProgress(nextHealthProgress, current.phase)
        }
        val phaseChanged = !defeated && nextPhase.phaseNumber > current.phase.phaseNumber

        var nextPoise = max(0f, current.currentPoise - poiseDamage.coerceAtLeast(0f))
        var staggeredNow = false
        var nextStaggered = current.isStaggered
        if (!defeated && poiseDamage > 0f && nextPoise <= 0f && !current.isStaggered) {
            nextStaggered = true
            staggeredNow = true
            nextPoise = current.maxPoise
        }
        if (defeated) {
            nextStaggered = false
            nextPoise = 0f
        }

        val nextHitsInPattern = current.hitsTakenInPattern + 1
        val nextDamageInPattern = current.damageTakenInPattern + effectiveDamage
        val burstThreshold = current.maxHp * BURST_DEFENSE_HP_FRACTION

        val (targetPattern, transitionReason) = when {
            defeated -> current.pattern to "Boss defeated"
            staggeredNow -> BossCombatPattern.STAGGERED to "Poise shattered — vulnerable"
            !nextStaggered && phaseChanged -> aggressivePatternFor(nextPhase) to "${nextPhase.label} unleashed"
            !nextStaggered && current.isDefensivePattern && isHeavyOrCounter -> {
                aggressivePatternFor(nextPhase) to "Heavy blow shattered guard"
            }
            !nextStaggered && current.isAggressivePattern &&
                (nextHitsInPattern >= BURST_DEFENSE_HIT_THRESHOLD || nextDamageInPattern >= burstThreshold) -> {
                BossCombatPattern.DEFENSIVE to "Sustained pressure triggered defensive guard"
            }
            else -> current.pattern to current.lastTransitionReason
        }

        val patternChanged = !defeated && targetPattern != current.pattern
        val nextDuration = durationFor(targetPattern, nextPhase)
        val nextTimer = if (patternChanged) nextDuration else current.patternTimerRemaining
        val nextAiState = when {
            defeated -> BossAIState.DEFEATED
            nextStaggered -> BossAIState.STAGGERED
            else -> current.aiState
        }

        val banner = when {
            defeated -> "${current.bossName}, ${current.bossTitle} has been vanquished"
            nextStaggered -> "POISE BROKEN — RIPOSTE WINDOW"
            phaseChanged && nextPhase == BossPhase.PHASE_THREE -> "PHASE III — FINAL FRENZY AWAKENED"
            phaseChanged && nextPhase == BossPhase.PHASE_TWO -> "PHASE II — WRATH AWAKENED"
            patternChanged && targetPattern == BossCombatPattern.DEFENSIVE -> "DEFENSIVE BASTION — GUARD RAISED"
            else -> current.statusBannerText
        }

        val updated = current.copy(
            currentHp = nextHp,
            currentPoise = nextPoise,
            phase = nextPhase,
            pattern = targetPattern,
            aiState = nextAiState,
            patternTimerRemaining = nextTimer,
            patternDuration = if (patternChanged) nextDuration else current.patternDuration,
            hitsTakenInPattern = if (patternChanged) 0 else nextHitsInPattern,
            damageTakenInPattern = if (patternChanged) 0f else nextDamageInPattern,
            phaseTransitionCount = current.phaseTransitionCount + if (phaseChanged) 1 else 0,
            patternTransitionCount = current.patternTransitionCount + if (patternChanged) 1 else 0,
            lastDamageTaken = effectiveDamage,
            hitsTaken = current.hitsTaken + 1,
            isStaggered = nextStaggered,
            isDefeated = defeated,
            statusBannerText = banner,
            lastTransitionReason = transitionReason
        )
        _state.value = updated

        if (phaseChanged || patternChanged) {
            _transitionEvents.tryEmit(
                BossPatternTransitionEvent(
                    bossId = current.bossId,
                    previousPhase = current.phase,
                    newPhase = nextPhase,
                    previousPattern = current.pattern,
                    newPattern = targetPattern,
                    reason = transitionReason ?: "Boss pattern updated"
                )
            )
        }

        return BossDamageOutcome(
            effectiveDamage = effectiveDamage,
            mitigatedDamage = mitigatedDamage,
            phaseChanged = phaseChanged,
            patternChanged = patternChanged,
            staggeredNow = staggeredNow,
            defeatedNow = defeated,
            state = updated
        )
    }

    fun recoverFromStagger(): BossManagedState {
        val current = _state.value
        if (current.isDefeated || !current.isStaggered) return current
        val nextPattern = aggressivePatternFor(current.phase)
        val nextDuration = durationFor(nextPattern, current.phase)
        val updated = current.copy(
            isStaggered = false,
            currentPoise = current.maxPoise,
            pattern = nextPattern,
            aiState = BossAIState.APPROACH,
            patternTimerRemaining = nextDuration,
            patternDuration = nextDuration,
            hitsTakenInPattern = 0,
            damageTakenInPattern = 0f,
            patternTransitionCount = current.patternTransitionCount + 1,
            statusBannerText = if (current.isPhaseTwo) "${current.phase.label.uppercase()} — WRATH AWAKENED" else null,
            lastTransitionReason = "Recovered posture into ${nextPattern.displayName}"
        )
        _state.value = updated
        _transitionEvents.tryEmit(
            BossPatternTransitionEvent(
                bossId = current.bossId,
                previousPhase = current.phase,
                newPhase = current.phase,
                previousPattern = current.pattern,
                newPattern = nextPattern,
                reason = "Posture recovered"
            )
        )
        return updated
    }

    fun transitionToPattern(
        targetPattern: BossCombatPattern,
        reason: String = "Tactical transition",
        overridePoise: Float? = null
    ): BossManagedState {
        val current = _state.value
        if (current.isDefeated) return current

        val duration = durationFor(targetPattern, current.phase)
        val changed = targetPattern != current.pattern
        val updated = current.copy(
            currentPoise = overridePoise ?: current.currentPoise,
            pattern = targetPattern,
            isStaggered = targetPattern == BossCombatPattern.STAGGERED,
            aiState = if (targetPattern == BossCombatPattern.STAGGERED) BossAIState.STAGGERED else current.aiState,
            patternTimerRemaining = duration,
            patternDuration = duration,
            hitsTakenInPattern = 0,
            damageTakenInPattern = 0f,
            patternTransitionCount = current.patternTransitionCount + if (changed) 1 else 0,
            statusBannerText = when {
                targetPattern == BossCombatPattern.DEFENSIVE -> "DEFENSIVE BASTION — GUARD RAISED"
                targetPattern == BossCombatPattern.STAGGERED -> "POISE BROKEN — RIPOSTE WINDOW"
                current.isPhaseTwo -> "${current.phase.label.uppercase()} — WRATH AWAKENED"
                else -> null
            },
            lastTransitionReason = reason
        )
        _state.value = updated
        if (changed) {
            _transitionEvents.tryEmit(
                BossPatternTransitionEvent(
                    bossId = current.bossId,
                    previousPhase = current.phase,
                    newPhase = current.phase,
                    previousPattern = current.pattern,
                    newPattern = targetPattern,
                    reason = reason
                )
            )
        }
        return updated
    }

    /**
     * Evaluates threshold rules on the current state and shifts between
     * aggressive and defensive patterns if warranted.
     */
    fun evaluatePatternTransition(): BossManagedState {
        val current = _state.value
        if (current.isDefeated || current.isStaggered) return current
        val nextPhase = BossPhase.forHealthProgress(current.healthProgress, current.phase)
        if (nextPhase.phaseNumber > current.phase.phaseNumber) {
            val nextPattern = aggressivePatternFor(nextPhase)
            val duration = durationFor(nextPattern, nextPhase)
            val updated = current.copy(
                phase = nextPhase,
                pattern = nextPattern,
                patternTimerRemaining = duration,
                patternDuration = duration,
                phaseTransitionCount = current.phaseTransitionCount + 1,
                patternTransitionCount = current.patternTransitionCount + if (nextPattern != current.pattern) 1 else 0,
                hitsTakenInPattern = 0,
                damageTakenInPattern = 0f,
                statusBannerText = "${nextPhase.label.uppercase()} — WRATH AWAKENED",
                lastTransitionReason = "${nextPhase.label} threshold reached"
            )
            _state.value = updated
            _transitionEvents.tryEmit(
                BossPatternTransitionEvent(
                    bossId = current.bossId,
                    previousPhase = current.phase,
                    newPhase = nextPhase,
                    previousPattern = current.pattern,
                    newPattern = nextPattern,
                    reason = updated.lastTransitionReason ?: "Phase escalated"
                )
            )
            return updated
        }
        if (current.patternTimerRemaining <= 0f) {
            return tick(0.01f)
        }
        return current
    }

    /**
     * Synchronizes [BossStateManager] from an external frame snapshot (such as [CombatEngine]).
     */
    fun syncFromExternalCombat(
        boss: BossDefinition,
        bossHp: Float,
        bossMaxHp: Float,
        bossPoise: Float,
        bossMaxPoise: Float,
        bossAiState: BossAIState,
        isPhaseTwo: Boolean,
        externalPhase: BossPhase? = null,
        externalPattern: BossCombatPattern? = null,
        externalPatternTimer: Float? = null
    ): BossManagedState {
        val current = _state.value
        if (current.bossId != boss.id) {
            activeBoss = boss
        }
        val safeMaxHp = bossMaxHp.coerceAtLeast(1f)
        val safeMaxPoise = bossMaxPoise.coerceAtLeast(1f)
        val clampedHp = bossHp.coerceIn(0f, safeMaxHp)
        val deltaDamage = if (clampedHp < current.currentHp) current.currentHp - clampedHp else 0f
        val defeated = clampedHp <= 0f || bossAiState == BossAIState.DEFEATED
        val staggered = !defeated && bossAiState == BossAIState.STAGGERED
        val computedPhase = when {
            externalPhase != null -> externalPhase
            !defeated && clampedHp <= safeMaxHp * 0.25f -> BossPhase.PHASE_THREE
            isPhaseTwo || (!defeated && clampedHp <= safeMaxHp * 0.50f) -> BossPhase.PHASE_TWO
            else -> BossPhase.PHASE_ONE
        }
        val resolvedPattern = when {
            staggered -> BossCombatPattern.STAGGERED
            externalPattern != null -> externalPattern
            computedPhase.phaseNumber >= 2 && current.pattern == BossCombatPattern.AGGRESSIVE -> BossCombatPattern.ENRAGED_ASSAULT
            else -> current.pattern
        }

        val phaseChanged = !defeated && computedPhase.phaseNumber > current.phase.phaseNumber
        val patternChanged = !defeated && resolvedPattern != current.pattern

        val banner = when {
            defeated -> "${boss.name}, ${boss.title} has been vanquished"
            staggered -> "POISE BROKEN — RIPOSTE WINDOW"
            resolvedPattern == BossCombatPattern.DEFENSIVE -> "DEFENSIVE BASTION — GUARD RAISED"
            computedPhase == BossPhase.PHASE_THREE -> "PHASE III — FINAL FRENZY AWAKENED"
            computedPhase.phaseNumber >= 2 -> "PHASE II — WRATH AWAKENED"
            else -> null
        }

        val updated = current.copy(
            bossId = boss.id,
            bossName = boss.name,
            bossTitle = boss.title,
            region = boss.region,
            currentHp = clampedHp,
            maxHp = safeMaxHp,
            currentPoise = if (defeated) 0f else bossPoise.coerceIn(0f, safeMaxPoise),
            maxPoise = safeMaxPoise,
            phase = computedPhase,
            pattern = resolvedPattern,
            aiState = bossAiState,
            patternTimerRemaining = externalPatternTimer ?: current.patternTimerRemaining,
            phaseTransitionCount = current.phaseTransitionCount + if (phaseChanged) 1 else 0,
            patternTransitionCount = current.patternTransitionCount + if (patternChanged) 1 else 0,
            lastDamageTaken = if (deltaDamage > 0f) deltaDamage else current.lastDamageTaken,
            hitsTaken = if (deltaDamage > 0f) current.hitsTaken + 1 else current.hitsTaken,
            isStaggered = staggered,
            isDefeated = defeated,
            statusBannerText = banner
        )
        if (updated != current) {
            _state.value = updated
            if (phaseChanged || patternChanged) {
                _transitionEvents.tryEmit(
                    BossPatternTransitionEvent(
                        bossId = boss.id,
                        previousPhase = current.phase,
                        newPhase = computedPhase,
                        previousPattern = current.pattern,
                        newPattern = resolvedPattern,
                        reason = if (phaseChanged) "${computedPhase.label} entered" else "Pattern shifted to ${resolvedPattern.displayName}"
                    )
                )
            }
        }
        return updated
    }

    private fun createInitialState(boss: BossDefinition): BossManagedState {
        val initialPattern = BossCombatPattern.AGGRESSIVE
        val initialDuration = durationFor(initialPattern, BossPhase.PHASE_ONE)
        return BossManagedState(
            bossId = boss.id,
            bossName = boss.name,
            bossTitle = boss.title,
            region = boss.region,
            currentHp = boss.maxHp.toFloat(),
            maxHp = boss.maxHp.toFloat(),
            currentPoise = boss.maxPoise.toFloat(),
            maxPoise = boss.maxPoise.toFloat(),
            phase = BossPhase.PHASE_ONE,
            pattern = initialPattern,
            aiState = BossAIState.APPROACH,
            patternTimerRemaining = initialDuration,
            patternDuration = initialDuration,
            lastTransitionReason = "Encounter opened in Aggressive stance"
        )
    }

    companion object {
        const val BURST_DEFENSE_HIT_THRESHOLD = 4
        const val BURST_DEFENSE_HP_FRACTION = 0.22f
        const val DEFENSIVE_POISE_REGEN_PER_SEC = 6.0f
        const val MIN_DEFENSIVE_HOLD_SECONDS = 1.4f
        const val CLOSE_COUNTER_TRIGGER_PX = 105f

        fun aggressivePatternFor(phase: BossPhase): BossCombatPattern {
            return if (phase.phaseNumber >= 2) BossCombatPattern.ENRAGED_ASSAULT else BossCombatPattern.AGGRESSIVE
        }

        fun durationFor(pattern: BossCombatPattern, phase: BossPhase): Float {
            return when (pattern) {
                BossCombatPattern.AGGRESSIVE -> if (phase == BossPhase.PHASE_ONE) 5.5f else 5.0f
                BossCombatPattern.ENRAGED_ASSAULT -> if (phase == BossPhase.PHASE_THREE) 5.5f else 5.0f
                BossCombatPattern.DEFENSIVE -> when (phase) {
                    BossPhase.PHASE_ONE -> 3.8f
                    BossPhase.PHASE_TWO -> 3.1f
                    BossPhase.PHASE_THREE -> 2.5f
                }
                BossCombatPattern.STAGGERED -> 2.4f
            }
        }
    }
}
