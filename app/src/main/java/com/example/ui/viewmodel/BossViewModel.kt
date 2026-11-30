package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.data.model.BossDefinition
import com.example.data.model.GameCatalog
import com.example.ui.combat.BossAIState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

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
    val statusBannerText: String? = null
) {
    val healthProgress: Float
        get() = if (maxHp > 0f) (currentHp / maxHp).coerceIn(0f, 1f) else 0f

    val poiseProgress: Float
        get() = if (maxPoise > 0f) (currentPoise / maxPoise).coerceIn(0f, 1f) else 0f

    val isCriticalHealth: Boolean
        get() = !isDefeated && healthProgress <= 0.25f

    val statusLabel: String
        get() = when {
            isDefeated -> "SLAIN"
            isStaggered -> "STAGGERED"
            isPhaseTwo -> "PHASE II • ENRAGED"
            else -> region.uppercase()
        }
}

class BossViewModel : ViewModel() {

    private var activeBoss: BossDefinition = GameCatalog.bosses.first()

    private val _bossState = MutableStateFlow(stateForBoss(activeBoss))
    val bossState: StateFlow<BossUiState> = _bossState.asStateFlow()

    private val _defeatEvents = MutableSharedFlow<BossUiState>(extraBufferCapacity = 2)
    val defeatEvents: SharedFlow<BossUiState> = _defeatEvents.asSharedFlow()

    fun initializeEncounter(boss: BossDefinition) {
        activeBoss = boss
        _bossState.value = stateForBoss(boss)
    }

    fun resetEncounter() {
        _bossState.value = stateForBoss(activeBoss)
    }

    /**
     * Applies direct player attack damage and poise shock to the boss,
     * advancing phase II, stagger, and defeat transitions reactively.
     */
    fun applyPlayerAttack(
        damage: Float,
        poiseDamage: Float = 0f
    ) {
        val current = _bossState.value
        if (current.isDefeated || damage <= 0f) return

        val nextHp = max(0f, current.currentHp - damage)
        val defeated = nextHp <= 0f
        val enteredPhaseTwo = !defeated && (current.isPhaseTwo || nextHp <= current.maxHp * 0.5f)

        var nextPoise = max(0f, current.currentPoise - poiseDamage.coerceAtLeast(0f))
        var nextStaggered = current.isStaggered
        if (!defeated && poiseDamage > 0f && nextPoise <= 0f && !current.isStaggered) {
            nextStaggered = true
            nextPoise = current.maxPoise
        }
        if (defeated) {
            nextStaggered = false
            nextPoise = 0f
        }

        val banner = when {
            defeated -> "${current.bossName}, ${current.bossTitle} has been vanquished"
            nextStaggered && !current.isStaggered -> "POISE BROKEN — RIPOSTE WINDOW"
            enteredPhaseTwo && !current.isPhaseTwo -> "PHASE II — WRATH AWAKENED"
            else -> current.statusBannerText
        }

        val updated = current.copy(
            currentHp = nextHp,
            currentPoise = nextPoise,
            lastDamageTaken = damage,
            hitsTaken = current.hitsTaken + 1,
            isPhaseTwo = enteredPhaseTwo,
            isStaggered = nextStaggered,
            isDefeated = defeated,
            statusBannerText = banner
        )
        _bossState.value = updated
        if (defeated && !current.isDefeated) {
            _defeatEvents.tryEmit(updated)
        }
    }

    fun recoverPoise() {
        val current = _bossState.value
        if (current.isDefeated || !current.isStaggered) return
        _bossState.value = current.copy(
            isStaggered = false,
            currentPoise = current.maxPoise,
            statusBannerText = if (current.isPhaseTwo) "PHASE II — WRATH AWAKENED" else null
        )
    }

    /**
     * Synchronizes [BossViewModel] with the real-time frame state produced by [CombatEngine].
     */
    fun syncFromCombatState(
        boss: BossDefinition,
        bossHp: Float,
        bossMaxHp: Float,
        bossPoise: Float,
        bossMaxPoise: Float,
        bossAiState: BossAIState,
        isPhaseTwo: Boolean
    ) {
        val current = _bossState.value
        if (current.bossId != boss.id) {
            activeBoss = boss
        }

        val clampedHp = bossHp.coerceIn(0f, bossMaxHp.coerceAtLeast(1f))
        val deltaDamage = if (clampedHp < current.currentHp) current.currentHp - clampedHp else 0f
        val defeated = clampedHp <= 0f || bossAiState == BossAIState.DEFEATED
        val staggered = !defeated && bossAiState == BossAIState.STAGGERED
        val phaseTwo = isPhaseTwo || (!defeated && clampedHp <= bossMaxHp * 0.5f)

        val nextLastDamage = if (deltaDamage > 0f) deltaDamage else current.lastDamageTaken
        val nextHits = if (deltaDamage > 0f) current.hitsTaken + 1 else current.hitsTaken
        val banner = when {
            defeated -> "${boss.name}, ${boss.title} has been vanquished"
            staggered -> "POISE BROKEN — RIPOSTE WINDOW"
            phaseTwo -> "PHASE II — WRATH AWAKENED"
            else -> null
        }

        val updated = current.copy(
            bossId = boss.id,
            bossName = boss.name,
            bossTitle = boss.title,
            region = boss.region,
            currentHp = clampedHp,
            maxHp = bossMaxHp.coerceAtLeast(1f),
            currentPoise = if (defeated) 0f else bossPoise.coerceIn(0f, bossMaxPoise.coerceAtLeast(1f)),
            maxPoise = bossMaxPoise.coerceAtLeast(1f),
            lastDamageTaken = nextLastDamage,
            hitsTaken = nextHits,
            isPhaseTwo = phaseTwo,
            isStaggered = staggered,
            isDefeated = defeated,
            statusBannerText = banner
        )

        if (updated != current) {
            _bossState.value = updated
            if (defeated && !current.isDefeated) {
                _defeatEvents.tryEmit(updated)
            }
        }
    }

    private fun stateForBoss(boss: BossDefinition): BossUiState {
        return BossUiState(
            bossId = boss.id,
            bossName = boss.name,
            bossTitle = boss.title,
            region = boss.region,
            currentHp = boss.maxHp.toFloat(),
            maxHp = boss.maxHp.toFloat(),
            currentPoise = boss.maxPoise.toFloat(),
            maxPoise = boss.maxPoise.toFloat()
        )
    }
}
