package com.example.ui.combat

import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ComboPattern(
    val displayName: String,
    val bonusMultiplier: Float,
    val patternSteps: List<CombatActionType>
) {
    ASHEN_CLEAVE(
        displayName = "Ashen Cleave",
        bonusMultiplier = 0.35f,
        patternSteps = listOf(
            CombatActionType.LIGHT_ATTACK,
            CombatActionType.LIGHT_ATTACK,
            CombatActionType.HEAVY_ATTACK
        )
    ),
    RELENTLESS_FLURRY(
        displayName = "Relentless Flurry",
        bonusMultiplier = 0.25f,
        patternSteps = listOf(
            CombatActionType.LIGHT_ATTACK,
            CombatActionType.LIGHT_ATTACK,
            CombatActionType.LIGHT_ATTACK
        )
    ),
    EXECUTION_CRUSH(
        displayName = "Execution Crush",
        bonusMultiplier = 0.30f,
        patternSteps = listOf(
            CombatActionType.HEAVY_ATTACK,
            CombatActionType.HEAVY_ATTACK
        )
    ),
    LUNGE_PIERCE(
        displayName = "Lunge Pierce",
        bonusMultiplier = 0.20f,
        patternSteps = listOf(
            CombatActionType.LIGHT_ATTACK,
            CombatActionType.HEAVY_ATTACK
        )
    )
}

data class ComboState(
    val sequence: List<CombatActionType> = emptyList(),
    val hitCount: Int = 0,
    val consecutiveHits: Int = 0,
    val damageMultiplier: Float = 1.0f,
    val patternBonusMultiplier: Float = 0f,
    val activeChainName: String? = null,
    val peakHitCount: Int = 0,
    val peakMultiplier: Float = 1.0f,
    val decayRemaining: Float = 0f,
    val decayWindowSeconds: Float = ComboManager.DEFAULT_DECAY_WINDOW_SECONDS,
    val lastAttackAction: CombatActionType? = null,
    val lastStaminaCost: Float = 0f,
    val isFrenzyActive: Boolean = false,
    val wasBrokenByDamage: Boolean = false
) {
    val isComboActive: Boolean
        get() = hitCount > 0 && sequence.isNotEmpty()

    val decayProgress: Float
        get() = if (decayWindowSeconds > 0f && isComboActive) {
            (decayRemaining / decayWindowSeconds).coerceIn(0f, 1f)
        } else {
            0f
        }

    fun sequenceNotation(): String {
        if (sequence.isEmpty()) return ""
        return sequence.joinToString(" → ") { action ->
            when (action) {
                CombatActionType.LIGHT_ATTACK -> "L"
                CombatActionType.HEAVY_ATTACK -> "H"
                else -> action.label.take(1)
            }
        }
    }
}

data class ComboEvaluation(
    val damageMultiplier: Float,
    val matchedPattern: ComboPattern?,
    val patternBonus: Float
)

/**
 * Tracks ordered player attack chains, detects named Soulslike combo finishers,
 * computes damage multipliers, and enforces stamina consumption through [StaminaViewModel].
 */
class ComboManager(
    private val decayWindowSeconds: Float = DEFAULT_DECAY_WINDOW_SECONDS,
    private val maxTrackedSequence: Int = DEFAULT_MAX_SEQUENCE
) {
    private val _comboState = MutableStateFlow(
        ComboState(decayWindowSeconds = decayWindowSeconds)
    )
    val comboState: StateFlow<ComboState> = _comboState.asStateFlow()

    fun setFrenzyUnlocked(unlocked: Boolean) {
        val current = _comboState.value
        if (current.isFrenzyActive == unlocked) return
        val evaluation = computeDamageMultiplier(current.sequence, unlocked)
        _comboState.value = current.copy(
            isFrenzyActive = unlocked,
            damageMultiplier = evaluation.damageMultiplier,
            patternBonusMultiplier = evaluation.patternBonus,
            activeChainName = evaluation.matchedPattern?.displayName,
            peakMultiplier = max(current.peakMultiplier, evaluation.damageMultiplier)
        )
    }

    /**
     * Attempts to execute [action] in the active combo chain.
     * Always deducts stamina via [staminaViewModel] first; if stamina is insufficient or
     * the player is exhausted, the combo does not advance and `false` is returned.
     */
    fun registerAttack(
        action: CombatActionType,
        staminaViewModel: StaminaViewModel,
        customCost: Float? = null
    ): Boolean {
        if (!isComboAttack(action)) return false

        val staminaBefore = staminaViewModel.staminaState.value.currentStamina
        val consumed = staminaViewModel.consumeStamina(action, customCost)
        if (!consumed) return false

        val staminaAfter = staminaViewModel.staminaState.value.currentStamina
        val spent = max(0f, staminaBefore - staminaAfter)

        val current = _comboState.value
        val nextSequence = (current.sequence + action).takeLast(maxTrackedSequence)
        val nextHitCount = current.hitCount + 1
        val nextConsecutive = current.consecutiveHits + 1
        val evaluation = computeDamageMultiplier(nextSequence, current.isFrenzyActive)
        val nextPeakHits = max(current.peakHitCount, nextHitCount)
        val nextPeakMult = max(current.peakMultiplier, evaluation.damageMultiplier)

        _comboState.value = current.copy(
            sequence = nextSequence,
            hitCount = nextHitCount,
            consecutiveHits = nextConsecutive,
            damageMultiplier = evaluation.damageMultiplier,
            patternBonusMultiplier = evaluation.patternBonus,
            activeChainName = evaluation.matchedPattern?.displayName,
            peakHitCount = nextPeakHits,
            peakMultiplier = nextPeakMult,
            decayRemaining = decayWindowSeconds,
            decayWindowSeconds = decayWindowSeconds,
            lastAttackAction = action,
            lastStaminaCost = spent,
            wasBrokenByDamage = false
        )
        return true
    }

    /**
     * Records a successful landed hit in combat without re-deducting stamina.
     * Increases the consecutive unharmed hit streak and updates the damage multiplier.
     */
    fun recordSuccessfulHit(
        action: CombatActionType,
        isCounterAttack: Boolean = false,
        staminaSpent: Float = 0f
    ): ComboState {
        if (!isComboAttack(action)) return _comboState.value
        val current = _comboState.value
        val nextSequence = (current.sequence + action).takeLast(maxTrackedSequence)
        val nextHitCount = current.hitCount + 1
        val nextConsecutive = current.consecutiveHits + 1
        val baseEval = computeDamageMultiplier(nextSequence, current.isFrenzyActive)
        val counterBonus = if (isCounterAttack) COUNTER_STREAK_BONUS else 0f
        val effectiveMult = ((min(MAX_MULTIPLIER, baseEval.damageMultiplier + counterBonus)) * 100f).roundToInt() / 100f
        val nextPeakHits = max(current.peakHitCount, nextHitCount)
        val nextPeakMult = max(current.peakMultiplier, effectiveMult)

        val updated = current.copy(
            sequence = nextSequence,
            hitCount = nextHitCount,
            consecutiveHits = nextConsecutive,
            damageMultiplier = effectiveMult,
            patternBonusMultiplier = baseEval.patternBonus,
            activeChainName = if (isCounterAttack) "Riposte Counter" else baseEval.matchedPattern?.displayName,
            peakHitCount = nextPeakHits,
            peakMultiplier = nextPeakMult,
            decayRemaining = decayWindowSeconds,
            decayWindowSeconds = decayWindowSeconds,
            lastAttackAction = action,
            lastStaminaCost = if (staminaSpent > 0f) staminaSpent else current.lastStaminaCost,
            wasBrokenByDamage = false
        )
        _comboState.value = updated
        return updated
    }

    fun tick(deltaSeconds: Float) {
        val dt = deltaSeconds.coerceAtLeast(0f)
        if (dt <= 0f) return

        val current = _comboState.value
        if (!current.isComboActive) return

        val nextDecay = current.decayRemaining - dt
        if (nextDecay <= 0f) {
            _comboState.value = current.copy(
                sequence = emptyList(),
                hitCount = 0,
                consecutiveHits = 0,
                damageMultiplier = 1.0f,
                patternBonusMultiplier = 0f,
                activeChainName = null,
                decayRemaining = 0f,
                lastAttackAction = null
            )
        } else {
            _comboState.value = current.copy(decayRemaining = nextDecay)
        }
    }

    /**
     * Breaks the active combo streak when the player takes damage, resetting consecutive hits
     * and multiplier back to 1.0x while preserving encounter peak stats.
     */
    fun onDamageTaken(): Boolean {
        val current = _comboState.value
        val hadActiveStreak = current.isComboActive || current.consecutiveHits > 0
        _comboState.value = current.copy(
            sequence = emptyList(),
            hitCount = 0,
            consecutiveHits = 0,
            damageMultiplier = 1.0f,
            patternBonusMultiplier = 0f,
            activeChainName = null,
            decayRemaining = 0f,
            lastAttackAction = null,
            wasBrokenByDamage = hadActiveStreak
        )
        return hadActiveStreak
    }

    fun breakCombo() {
        val current = _comboState.value
        if (!current.isComboActive && current.decayRemaining <= 0f && current.consecutiveHits == 0) return
        _comboState.value = current.copy(
            sequence = emptyList(),
            hitCount = 0,
            consecutiveHits = 0,
            damageMultiplier = 1.0f,
            patternBonusMultiplier = 0f,
            activeChainName = null,
            decayRemaining = 0f,
            lastAttackAction = null
        )
    }

    fun resetAll() {
        val frenzy = _comboState.value.isFrenzyActive
        _comboState.value = ComboState(
            decayWindowSeconds = decayWindowSeconds,
            isFrenzyActive = frenzy
        )
    }

    fun computeDamageMultiplier(
        sequence: List<CombatActionType>,
        frenzyUnlocked: Boolean
    ): ComboEvaluation {
        if (sequence.isEmpty()) {
            return ComboEvaluation(
                damageMultiplier = 1.0f,
                matchedPattern = null,
                patternBonus = 0f
            )
        }

        val lightStep = if (frenzyUnlocked) 0.32f else 0.22f
        val heavyStep = if (frenzyUnlocked) 0.44f else 0.34f

        var chainBonus = 0f
        sequence.forEachIndexed { index, action ->
            if (index > 0) {
                chainBonus += when (action) {
                    CombatActionType.LIGHT_ATTACK -> lightStep
                    CombatActionType.HEAVY_ATTACK -> heavyStep
                    else -> 0f
                }
            }
        }

        val matchedPattern = matchTrailingPattern(sequence)
        val patternBonus = matchedPattern?.bonusMultiplier ?: 0f
        val total = min(MAX_MULTIPLIER, 1.0f + chainBonus + patternBonus)
        val rounded = (total * 100f).roundToInt() / 100f

        return ComboEvaluation(
            damageMultiplier = rounded,
            matchedPattern = matchedPattern,
            patternBonus = patternBonus
        )
    }

    private fun matchTrailingPattern(sequence: List<CombatActionType>): ComboPattern? {
        if (sequence.size < 2) return null
        return ComboPattern.entries.firstOrNull { pattern ->
            val len = pattern.patternSteps.size
            sequence.size >= len && sequence.takeLast(len) == pattern.patternSteps
        }
    }

    companion object {
        const val DEFAULT_DECAY_WINDOW_SECONDS = 4.2f
        const val DEFAULT_MAX_SEQUENCE = 8
        const val MAX_MULTIPLIER = 5.0f
        const val COUNTER_STREAK_BONUS = 0.25f

        fun isComboAttack(action: CombatActionType): Boolean {
            return action == CombatActionType.LIGHT_ATTACK || action == CombatActionType.HEAVY_ATTACK
        }
    }
}
