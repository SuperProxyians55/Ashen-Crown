package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.combat.ComboManager
import com.example.ui.combat.ComboState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

enum class CombatActionType(
    val label: String,
    val baseStaminaCost: Float,
    val regenDelaySeconds: Float
) {
    LIGHT_ATTACK("Light Strike", 15f, 0.55f),
    HEAVY_ATTACK("Heavy Cleave", 28f, 0.80f),
    DODGE_ROLL("Dodge Roll", 20f, 0.50f),
    DASH("Dash", 36f, 0.65f),
    GUARD_BLOCK("Guard Block", 22f, 0.45f),
    PARRY("Parry", 12f, 0.40f)
}

data class StaminaState(
    val currentStamina: Float = 110f,
    val maxStamina: Float = 110f,
    val regenRatePerSecond: Float = 32f,
    val regenDelayRemaining: Float = 0f,
    val isExhausted: Boolean = false,
    val isGuardActive: Boolean = false,
    val isAttacking: Boolean = false,
    val iFrameRemaining: Float = 0f,
    val weatherRegenMultiplier: Float = 1.0f,
    val skillRegenMultiplier: Float = 1.0f,
    val weaponCostFactor: Float = 1.0f,
    val guardCostReduction: Float = 1.0f,
    val lastActionLabel: String? = null,
    val totalActionsConsumed: Int = 0
) {
    val isInvulnerable: Boolean
        get() = iFrameRemaining > 0f

    val progress: Float
        get() = if (maxStamina > 0f) (currentStamina / maxStamina).coerceIn(0f, 1f) else 0f

    val effectiveRegenPerSecond: Float
        get() {
            if (isAttacking || regenDelayRemaining > 0f) return 0f
            val guardFactor = if (isGuardActive) GUARD_REGEN_FACTOR else 1.0f
            return regenRatePerSecond * weatherRegenMultiplier * skillRegenMultiplier * guardFactor
        }

    val isRegenerating: Boolean
        get() = effectiveRegenPerSecond > 0f && currentStamina < maxStamina

    fun actionCost(action: CombatActionType): Float {
        return when (action) {
            CombatActionType.LIGHT_ATTACK,
            CombatActionType.HEAVY_ATTACK -> action.baseStaminaCost * weaponCostFactor
            CombatActionType.GUARD_BLOCK -> action.baseStaminaCost * guardCostReduction
            CombatActionType.DODGE_ROLL,
            CombatActionType.DASH,
            CombatActionType.PARRY -> action.baseStaminaCost
        }
    }

    fun canPerform(action: CombatActionType): Boolean {
        if (isExhausted) return false
        return currentStamina >= actionCost(action)
    }

    companion object {
        const val GUARD_REGEN_FACTOR = 0.35f
        const val EXHAUSTION_RECOVERY_RATIO = 0.25f
        const val EXHAUSTION_EXTRA_DELAY = 0.45f
        const val DEFAULT_DASH_IFRAME_DURATION = 0.55f
    }
}

class StaminaViewModel @JvmOverloads constructor(
    val comboManager: ComboManager = ComboManager()
) : ViewModel() {

    private val _staminaState = MutableStateFlow(StaminaState())
    val staminaState: StateFlow<StaminaState> = _staminaState.asStateFlow()

    val comboState: StateFlow<ComboState> = comboManager.comboState

    private val _staminaEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val staminaEvents: SharedFlow<String> = _staminaEvents.asSharedFlow()

    private var regenJob: Job? = null

    fun syncModifiers(profile: UserProfile, weather: WeatherType) {
        val maxStam = profile.effectiveMaxStamina().toFloat().coerceAtLeast(40f)
        val skillRegen = if ("mist_lungs" in profile.unlockedSkills) 1.18f else 1.0f
        val guardFactor = if ("iron_bastion" in profile.unlockedSkills) 0.64f else 1.0f
        val weaponFactor = profile.weaponEnum().staminaCostFactor
        comboManager.setFrenzyUnlocked("cinder_frenzy" in profile.unlockedSkills)

        _staminaState.update { state ->
            val wasFull = state.currentStamina >= state.maxStamina - 0.5f
            val adjustedCurrent = if (wasFull) maxStam else min(maxStam, state.currentStamina)
            state.copy(
                currentStamina = adjustedCurrent,
                maxStamina = maxStam,
                weatherRegenMultiplier = weather.staminaRegenMult,
                skillRegenMultiplier = skillRegen,
                weaponCostFactor = weaponFactor,
                guardCostReduction = guardFactor
            )
        }
    }

    fun resetForEncounter(profile: UserProfile, weather: WeatherType) {
        val maxStam = profile.effectiveMaxStamina().toFloat().coerceAtLeast(40f)
        val skillRegen = if ("mist_lungs" in profile.unlockedSkills) 1.18f else 1.0f
        val guardFactor = if ("iron_bastion" in profile.unlockedSkills) 0.64f else 1.0f
        val weaponFactor = profile.weaponEnum().staminaCostFactor
        comboManager.setFrenzyUnlocked("cinder_frenzy" in profile.unlockedSkills)
        comboManager.resetAll()

        _staminaState.value = StaminaState(
            currentStamina = maxStam,
            maxStamina = maxStam,
            regenDelayRemaining = 0f,
            isExhausted = false,
            isGuardActive = false,
            isAttacking = false,
            iFrameRemaining = 0f,
            weatherRegenMultiplier = weather.staminaRegenMult,
            skillRegenMultiplier = skillRegen,
            weaponCostFactor = weaponFactor,
            guardCostReduction = guardFactor
        )
    }

    /**
     * Executes a high-mobility Dash maneuver consuming a larger amount of stamina ([CombatActionType.DASH])
     * while granting temporary invulnerability frames (i-frames) during combat.
     */
    fun performDash(
        customCost: Float? = null,
        iFrameDuration: Float = StaminaState.DEFAULT_DASH_IFRAME_DURATION
    ): Boolean {
        val cost = (customCost ?: _staminaState.value.actionCost(CombatActionType.DASH)).coerceAtLeast(0f)
        val success = consumeStamina(CombatActionType.DASH, customCost = cost)
        if (success) {
            _staminaState.update { state ->
                state.copy(
                    iFrameRemaining = max(state.iFrameRemaining, iFrameDuration),
                    lastActionLabel = "${CombatActionType.DASH.label} (-${cost.toInt()}) [i-frames]"
                )
            }
            _staminaEvents.tryEmit("Dash! Temporary invulnerability active.")
        }
        return success
    }

    /**
     * Executes an attack step through [ComboManager], consuming stamina via [consumeStamina]
     * and advancing the active combo sequence and damage multiplier on success.
     */
    fun performComboAttack(action: CombatActionType, customCost: Float? = null): Boolean {
        val executed = comboManager.registerAttack(action, this, customCost)
        if (executed) {
            val activeCombo = comboManager.comboState.value
            val chainTag = activeCombo.activeChainName?.let { " • $it" }.orEmpty()
            val multStr = String.format(java.util.Locale.US, "%.2fx", activeCombo.damageMultiplier)
            _staminaState.update { state ->
                state.copy(
                    lastActionLabel = "${action.label} (-${activeCombo.lastStaminaCost.toInt()}) • $multStr$chainTag"
                )
            }
            if (activeCombo.activeChainName != null) {
                _staminaEvents.tryEmit("${activeCombo.activeChainName}! $multStr combo")
            }
        }
        return executed
    }

    fun recordSuccessfulHit(action: CombatActionType, isCounterAttack: Boolean = false) {
        val updated = comboManager.recordSuccessfulHit(action, isCounterAttack)
        val chainTag = updated.activeChainName?.let { " • $it" }.orEmpty()
        val multStr = String.format(java.util.Locale.US, "%.2fx", updated.damageMultiplier)
        _staminaState.update { state ->
            state.copy(lastActionLabel = "Hit x${updated.consecutiveHits} • $multStr$chainTag")
        }
        if (updated.activeChainName != null) {
            _staminaEvents.tryEmit("${updated.activeChainName}! $multStr combo")
        }
    }

    fun onDamageTaken() {
        if (comboManager.onDamageTaken()) {
            _staminaState.update { state ->
                state.copy(lastActionLabel = "Combo broken by damage!")
            }
            _staminaEvents.tryEmit("Took damage — combo multiplier reset!")
        }
    }

    fun refundParryStamina(amount: Float = 18f) {
        if (amount <= 0f) return
        _staminaState.update { current ->
            val nextStam = min(current.maxStamina, current.currentStamina + amount)
            current.copy(
                currentStamina = nextStam,
                regenDelayRemaining = 0f,
                isExhausted = false,
                lastActionLabel = "Parry Deflect! (+${amount.toInt()} Stamina)"
            )
        }
        _staminaEvents.tryEmit("Perfect Parry! Counter window open.")
    }

    fun breakCombo() {
        comboManager.breakCombo()
    }

    fun consumeStamina(action: CombatActionType, customCost: Float? = null): Boolean {
        val current = _staminaState.value
        val cost = (customCost ?: current.actionCost(action)).coerceAtLeast(0f)

        // Guard impact absorbs remaining stamina and triggers guard break if depleted
        if (action == CombatActionType.GUARD_BLOCK) {
            val nextStamina = max(0f, current.currentStamina - cost)
            val exhausted = nextStamina <= 0.5f
            val delaySec = action.regenDelaySeconds + if (exhausted) StaminaState.EXHAUSTION_EXTRA_DELAY else 0f
            _staminaState.value = current.copy(
                currentStamina = nextStamina,
                regenDelayRemaining = max(current.regenDelayRemaining, delaySec),
                isExhausted = current.isExhausted || exhausted,
                lastActionLabel = if (exhausted) "Guard Broken!" else action.label,
                totalActionsConsumed = current.totalActionsConsumed + 1
            )
            if (exhausted) {
                _staminaEvents.tryEmit("Stamina depleted — Guard broken!")
            }
            return true
        }

        if (current.isExhausted || current.currentStamina < cost) {
            val reason = if (current.isExhausted) "Exhausted — recovering breath" else "Not enough stamina for ${action.label}"
            _staminaState.update { it.copy(lastActionLabel = reason) }
            _staminaEvents.tryEmit(reason)
            return false
        }

        val nextStamina = max(0f, current.currentStamina - cost)
        val enteredExhaustion = nextStamina <= 0.5f
        val delaySec = action.regenDelaySeconds + if (enteredExhaustion) StaminaState.EXHAUSTION_EXTRA_DELAY else 0f
        val isDash = action == CombatActionType.DASH
        val dashIFrames = if (isDash) max(current.iFrameRemaining, StaminaState.DEFAULT_DASH_IFRAME_DURATION) else current.iFrameRemaining
        val actionLabel = if (isDash) "${action.label} (-${cost.toInt()}) [i-frames]" else "${action.label} (-${cost.toInt()})"

        _staminaState.value = current.copy(
            currentStamina = nextStamina,
            regenDelayRemaining = max(current.regenDelayRemaining, delaySec),
            iFrameRemaining = dashIFrames,
            isExhausted = enteredExhaustion,
            lastActionLabel = actionLabel,
            totalActionsConsumed = current.totalActionsConsumed + 1
        )
        if (enteredExhaustion) {
            _staminaEvents.tryEmit("Stamina exhausted — wait for recovery.")
        } else if (isDash) {
            _staminaEvents.tryEmit("Dash! Temporary invulnerability active.")
        }
        return true
    }

    fun setGuardActive(active: Boolean) {
        _staminaState.update { state ->
            if (state.isGuardActive == active) state else state.copy(isGuardActive = active)
        }
    }

    fun setAttacking(attacking: Boolean) {
        _staminaState.update { state ->
            if (state.isAttacking == attacking) state else state.copy(isAttacking = attacking)
        }
    }

    fun tick(deltaSeconds: Float) {
        val dt = deltaSeconds.coerceAtLeast(0f)
        if (dt <= 0f) return
        comboManager.tick(dt)

        _staminaState.update { current ->
            val nextDelay = max(0f, current.regenDelayRemaining - dt)
            val nextIFrame = max(0f, current.iFrameRemaining - dt)
            val regenTime = if (!current.isAttacking) {
                max(0f, dt - current.regenDelayRemaining)
            } else {
                0f
            }
            val guardFactor = if (current.isGuardActive) StaminaState.GUARD_REGEN_FACTOR else 1.0f
            val regenAmount = if (regenTime > 0f) {
                current.regenRatePerSecond *
                    current.weatherRegenMultiplier *
                    current.skillRegenMultiplier *
                    guardFactor *
                    regenTime
            } else {
                0f
            }
            val nextStamina = min(current.maxStamina, current.currentStamina + regenAmount)
            val recoveryThreshold = current.maxStamina * StaminaState.EXHAUSTION_RECOVERY_RATIO
            val stillExhausted = current.isExhausted && nextStamina < recoveryThreshold

            if (nextStamina == current.currentStamina &&
                nextDelay == current.regenDelayRemaining &&
                nextIFrame == current.iFrameRemaining &&
                stillExhausted == current.isExhausted
            ) {
                current
            } else {
                current.copy(
                    currentStamina = nextStamina,
                    regenDelayRemaining = nextDelay,
                    iFrameRemaining = nextIFrame,
                    isExhausted = stillExhausted
                )
            }
        }
    }

    fun startAutoRegenLoop() {
        if (regenJob?.isActive == true) return
        regenJob = viewModelScope.launch {
            var lastTickNs = System.nanoTime()
            while (isActive) {
                delay(33L)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastTickNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastTickNs = nowNs
                tick(dt)
            }
        }
    }

    fun stopAutoRegenLoop() {
        regenJob?.cancel()
        regenJob = null
    }

    override fun onCleared() {
        stopAutoRegenLoop()
        super.onCleared()
    }
}
