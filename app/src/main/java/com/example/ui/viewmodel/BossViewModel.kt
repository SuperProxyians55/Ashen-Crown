package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.data.model.BossDefinition
import com.example.data.model.GameCatalog
import com.example.ui.combat.BossAIState
import com.example.ui.combat.BossCombatPattern
import com.example.ui.combat.BossManagedState
import com.example.ui.combat.BossPatternTransitionEvent
import com.example.ui.combat.BossPhase
import com.example.ui.combat.BossStateManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class BossUiState(
    val bossId: String = "vaelor_warden",
    val bossName: String = "Vaelor",
    val bossTitle: String = "The Ashen Warden",
    val region: String = "Ashfall Keep",
    val currentHp: Float = 850f,
    val maxHp: Float = 850f,
    val currentPoise: Float = 90f,
    val maxPoise: Float = 90f,
    val lastDamageTaken: Float = 0f,
    val hitsTaken: Int = 0,
    val isPhaseTwo: Boolean = false,
    val isStaggered: Boolean = false,
    val isDefeated: Boolean = false,
    val statusBannerText: String? = null,
    val bossPhase: BossPhase = BossPhase.PHASE_ONE,
    val bossPattern: BossCombatPattern = BossCombatPattern.AGGRESSIVE,
    val patternTimerRemaining: Float = BossCombatPattern.AGGRESSIVE.baseDurationSeconds,
    val transitionCount: Int = 0
) {
    val healthProgress: Float
        get() = if (maxHp > 0f) (currentHp / maxHp).coerceIn(0f, 1f) else 0f

    val poiseProgress: Float
        get() = if (maxPoise > 0f) (currentPoise / maxPoise).coerceIn(0f, 1f) else 0f

    val isCriticalHealth: Boolean
        get() = !isDefeated && healthProgress <= 0.25f

    val isPhaseThree: Boolean
        get() = bossPhase == BossPhase.PHASE_THREE

    val isDefensivePattern: Boolean
        get() = bossPattern.isDefensive

    val isAggressivePattern: Boolean
        get() = bossPattern.isAggressive

    val statusLabel: String
        get() = when {
            isDefeated -> "SLAIN"
            isStaggered -> "STAGGERED"
            isPhaseThree -> "PHASE III • FINAL FRENZY"
            isPhaseTwo -> "PHASE II • ENRAGED"
            else -> region.uppercase()
        }
}

class BossViewModel @JvmOverloads constructor(
    val stateManager: BossStateManager = BossStateManager()
) : ViewModel() {

    private val _bossState = MutableStateFlow(toUiState(stateManager.state.value))
    val bossState: StateFlow<BossUiState> = _bossState.asStateFlow()

    val transitionEvents: SharedFlow<BossPatternTransitionEvent> = stateManager.transitionEvents

    private val _defeatEvents = MutableSharedFlow<BossUiState>(extraBufferCapacity = 2)
    val defeatEvents: SharedFlow<BossUiState> = _defeatEvents.asSharedFlow()

    fun initializeEncounter(boss: BossDefinition) {
        stateManager.initialize(boss)
        _bossState.value = toUiState(stateManager.state.value)
    }

    fun resetEncounter() {
        stateManager.reset()
        _bossState.value = toUiState(stateManager.state.value)
    }

    fun tickBossBehavior(deltaSeconds: Float, distanceToPlayerPx: Float = 140f) {
        val managed = stateManager.tick(deltaSeconds, distanceToPlayerPx)
        _bossState.value = toUiState(managed)
    }

    fun forcePattern(pattern: BossCombatPattern, reason: String = "Tactical Shift") {
        val managed = stateManager.transitionToPattern(pattern, reason)
        _bossState.value = toUiState(managed)
    }

    /**
     * Applies direct player attack damage and poise shock to the boss through [BossStateManager],
     * advancing multi-phase, aggressive/defensive pattern, stagger, and defeat transitions reactively.
     */
    fun applyPlayerAttack(
        damage: Float,
        poiseDamage: Float = 0f,
        isHeavyOrCounter: Boolean = false,
        applyPatternMitigation: Boolean = false
    ) {
        val previous = _bossState.value
        val outcome = stateManager.applyDamage(
            rawDamage = damage,
            poiseDamage = poiseDamage,
            isHeavyOrCounter = isHeavyOrCounter,
            applyPatternMitigation = applyPatternMitigation
        )
        val updated = toUiState(outcome.state)
        _bossState.value = updated
        if (outcome.defeatedNow && !previous.isDefeated) {
            _defeatEvents.tryEmit(updated)
        }
    }

    fun recoverPoise() {
        val managed = stateManager.recoverFromStagger()
        _bossState.value = toUiState(managed)
    }

    /**
     * Synchronizes [BossViewModel] and [BossStateManager] with the real-time frame state
     * produced by [com.example.ui.combat.CombatEngine].
     */
    fun syncFromCombatState(
        boss: BossDefinition,
        bossHp: Float,
        bossMaxHp: Float,
        bossPoise: Float,
        bossMaxPoise: Float,
        bossAiState: BossAIState,
        isPhaseTwo: Boolean,
        bossPhase: BossPhase? = null,
        bossPattern: BossCombatPattern? = null,
        bossPatternTimer: Float? = null
    ) {
        val previous = _bossState.value
        val managed = stateManager.syncFromExternalCombat(
            boss = boss,
            bossHp = bossHp,
            bossMaxHp = bossMaxHp,
            bossPoise = bossPoise,
            bossMaxPoise = bossMaxPoise,
            bossAiState = bossAiState,
            isPhaseTwo = isPhaseTwo,
            externalPhase = bossPhase,
            externalPattern = bossPattern,
            externalPatternTimer = bossPatternTimer
        )
        val updated = toUiState(managed)
        if (updated != previous) {
            _bossState.value = updated
            if (updated.isDefeated && !previous.isDefeated) {
                _defeatEvents.tryEmit(updated)
            }
        }
    }

    private fun toUiState(managed: BossManagedState): BossUiState {
        return BossUiState(
            bossId = managed.bossId,
            bossName = managed.bossName,
            bossTitle = managed.bossTitle,
            region = managed.region,
            currentHp = managed.currentHp,
            maxHp = managed.maxHp,
            currentPoise = managed.currentPoise,
            maxPoise = managed.maxPoise,
            lastDamageTaken = managed.lastDamageTaken,
            hitsTaken = managed.hitsTaken,
            isPhaseTwo = managed.isPhaseTwo,
            isStaggered = managed.isStaggered,
            isDefeated = managed.isDefeated,
            statusBannerText = managed.statusBannerText,
            bossPhase = managed.phase,
            bossPattern = managed.pattern,
            patternTimerRemaining = managed.patternTimerRemaining,
            transitionCount = managed.patternTransitionCount + managed.phaseTransitionCount
        )
    }
}
