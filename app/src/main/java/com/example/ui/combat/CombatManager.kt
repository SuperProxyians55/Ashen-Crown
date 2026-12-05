package com.example.ui.combat

import com.example.data.model.BossDefinition
import com.example.data.model.GameCatalog
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
import com.example.ui.viewmodel.BossViewModel
import com.example.ui.viewmodel.CombatActionType
import com.example.ui.viewmodel.StaminaViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

enum class CombatPhase {
    READY,
    ENGAGED,
    VICTORY,
    DEFEAT
}

data class AttackDamageResult(
    val baseAttackPower: Float,
    val weaponDamageFactor: Float,
    val comboMultiplier: Float,
    val weatherDamageFactor: Float,
    val staggerFactor: Float,
    val counterFactor: Float,
    val critMultiplier: Float,
    val finalDamage: Float,
    val poiseDamage: Float,
    val isCritical: Boolean
)

data class AttackExecutionResult(
    val executed: Boolean,
    val damageResult: AttackDamageResult? = null,
    val staminaSpent: Float = 0f,
    val remainingStamina: Float = 0f,
    val comboMultiplierUsed: Float = 1.0f,
    val failureReason: String? = null
)

data class CombatGameState(
    val bossId: String = GameCatalog.bosses.first().id,
    val bossName: String = GameCatalog.bosses.first().name,
    val bossHp: Float = GameCatalog.bosses.first().maxHp.toFloat(),
    val bossMaxHp: Float = GameCatalog.bosses.first().maxHp.toFloat(),
    val bossPoise: Float = GameCatalog.bosses.first().maxPoise.toFloat(),
    val bossMaxPoise: Float = GameCatalog.bosses.first().maxPoise.toFloat(),
    val isBossStaggered: Boolean = false,
    val isBossDefeated: Boolean = false,
    val playerHp: Float = 220f,
    val playerMaxHp: Float = 220f,
    val currentStamina: Float = 110f,
    val maxStamina: Float = 110f,
    val isExhausted: Boolean = false,
    val comboMultiplier: Float = 1.0f,
    val consecutiveHits: Int = 0,
    val totalAttacksLanded: Int = 0,
    val totalDamageDealt: Float = 0f,
    val lastAttackDamage: Float = 0f,
    val lastStaminaCost: Float = 0f,
    val lastHitWasCritical: Boolean = false,
    val lastActionSummary: String = "Ready for combat",
    val activeWeather: WeatherType = WeatherType.ASHFALL,
    val phase: CombatPhase = CombatPhase.READY
) {
    val bossHealthProgress: Float
        get() = if (bossMaxHp > 0f) (bossHp / bossMaxHp).coerceIn(0f, 1f) else 0f

    val staminaProgress: Float
        get() = if (maxStamina > 0f) (currentStamina / maxStamina).coerceIn(0f, 1f) else 0f
}

/**
 * Coordinates player attack damage calculation using active combo multipliers,
 * stamina draining via [StaminaViewModel], boss vitals via [BossViewModel],
 * and unified [CombatGameState] updates.
 */
class CombatManager(
    val staminaViewModel: StaminaViewModel = StaminaViewModel(),
    val bossViewModel: BossViewModel = BossViewModel()
) {
    private val _gameState = MutableStateFlow(CombatGameState())
    val gameState: StateFlow<CombatGameState> = _gameState.asStateFlow()

    private var activeProfile: UserProfile = UserProfile()
    private var activeBoss: BossDefinition = GameCatalog.bosses.first()

    fun startEncounter(
        profile: UserProfile,
        boss: BossDefinition = GameCatalog.bosses.first(),
        weather: WeatherType = WeatherType.ASHFALL
    ) {
        activeProfile = profile
        activeBoss = boss
        staminaViewModel.resetForEncounter(profile, weather)
        bossViewModel.initializeEncounter(boss)

        val maxHp = profile.effectiveMaxHealth().toFloat()
        val stam = staminaViewModel.staminaState.value
        val bossState = bossViewModel.bossState.value

        _gameState.value = CombatGameState(
            bossId = boss.id,
            bossName = boss.name,
            bossHp = bossState.currentHp,
            bossMaxHp = bossState.maxHp,
            bossPoise = bossState.currentPoise,
            bossMaxPoise = bossState.maxPoise,
            isBossStaggered = bossState.isStaggered,
            isBossDefeated = bossState.isDefeated,
            playerHp = maxHp,
            playerMaxHp = maxHp,
            currentStamina = stam.currentStamina,
            maxStamina = stam.maxStamina,
            isExhausted = stam.isExhausted,
            comboMultiplier = staminaViewModel.comboState.value.damageMultiplier,
            consecutiveHits = staminaViewModel.comboState.value.consecutiveHits,
            activeWeather = weather,
            lastActionSummary = "Engaging ${boss.name} under ${weather.displayName}",
            phase = CombatPhase.READY
        )
    }

    /**
     * Binds [CombatManager] to an already-configured [StaminaViewModel] without resetting stamina,
     * initializing the target boss vitals and synchronizing [gameState].
     */
    fun bindEncounterState(
        profile: UserProfile,
        boss: BossDefinition = GameCatalog.bosses.first(),
        weather: WeatherType = WeatherType.ASHFALL
    ) {
        activeProfile = profile
        activeBoss = boss
        bossViewModel.initializeEncounter(boss)
        val maxHp = profile.effectiveMaxHealth().toFloat()
        val stam = staminaViewModel.staminaState.value
        val combo = staminaViewModel.comboState.value
        val bossState = bossViewModel.bossState.value

        _gameState.value = CombatGameState(
            bossId = boss.id,
            bossName = boss.name,
            bossHp = bossState.currentHp,
            bossMaxHp = bossState.maxHp,
            bossPoise = bossState.currentPoise,
            bossMaxPoise = bossState.maxPoise,
            isBossStaggered = bossState.isStaggered,
            isBossDefeated = bossState.isDefeated,
            playerHp = maxHp,
            playerMaxHp = maxHp,
            currentStamina = stam.currentStamina,
            maxStamina = stam.maxStamina,
            isExhausted = stam.isExhausted,
            comboMultiplier = combo.damageMultiplier,
            consecutiveHits = combo.consecutiveHits,
            activeWeather = weather,
            lastActionSummary = "Engaging ${boss.name} under ${weather.displayName}",
            phase = CombatPhase.READY
        )
    }

    /**
     * Executes an attack action: drains stamina via [StaminaViewModel] + [ComboManager],
     * calculates combo-scaled damage, applies it to [BossViewModel], and updates [gameState].
     */
    fun executeAttack(
        action: CombatActionType,
        profile: UserProfile = activeProfile,
        weather: WeatherType = _gameState.value.activeWeather,
        isCounterAttack: Boolean = false
    ): AttackExecutionResult {
        activeProfile = profile
        if (!ComboManager.isComboAttack(action)) {
            return AttackExecutionResult(
                executed = false,
                remainingStamina = staminaViewModel.staminaState.value.currentStamina,
                comboMultiplierUsed = staminaViewModel.comboState.value.damageMultiplier,
                failureReason = "${action.label} is not an attack action."
            )
        }

        val currentGame = _gameState.value
        if (currentGame.phase == CombatPhase.VICTORY || currentGame.phase == CombatPhase.DEFEAT) {
            return AttackExecutionResult(
                executed = false,
                remainingStamina = staminaViewModel.staminaState.value.currentStamina,
                comboMultiplierUsed = staminaViewModel.comboState.value.damageMultiplier,
                failureReason = "Combat encounter has already ended."
            )
        }

        val staminaBefore = staminaViewModel.staminaState.value.currentStamina
        val staminaDrained = staminaViewModel.performComboAttack(action)
        val postStaminaState = staminaViewModel.staminaState.value
        val postComboState = staminaViewModel.comboState.value

        if (!staminaDrained) {
            val reason = postStaminaState.lastActionLabel ?: "Insufficient stamina for ${action.label}"
            _gameState.value = currentGame.copy(
                currentStamina = postStaminaState.currentStamina,
                maxStamina = postStaminaState.maxStamina,
                isExhausted = postStaminaState.isExhausted,
                lastStaminaCost = 0f,
                lastActionSummary = reason,
                activeWeather = weather
            )
            return AttackExecutionResult(
                executed = false,
                remainingStamina = postStaminaState.currentStamina,
                comboMultiplierUsed = postComboState.damageMultiplier,
                failureReason = reason
            )
        }

        val spentStamina = max(0f, staminaBefore - postStaminaState.currentStamina)
        val effectiveMultiplier = postComboState.damageMultiplier
        val bossBefore = bossViewModel.bossState.value

        val damageResult = calculateAttackDamage(
            profile = profile,
            action = action,
            comboMultiplier = effectiveMultiplier,
            weather = weather,
            isTargetStaggered = bossBefore.isStaggered,
            isCounterAttack = isCounterAttack
        )

        bossViewModel.applyPlayerAttack(
            damage = damageResult.finalDamage,
            poiseDamage = damageResult.poiseDamage
        )
        val bossAfter = bossViewModel.bossState.value
        val nextPhase = when {
            bossAfter.isDefeated -> CombatPhase.VICTORY
            else -> CombatPhase.ENGAGED
        }

        val summary = buildString {
            append("${action.label}: ${damageResult.finalDamage.toInt()} DMG")
            append(" (${String.format(java.util.Locale.US, "%.2fx", effectiveMultiplier)})")
            append(" • -${spentStamina.toInt()} Stamina")
        }

        _gameState.value = currentGame.copy(
            bossId = bossAfter.bossId,
            bossName = bossAfter.bossName,
            bossHp = bossAfter.currentHp,
            bossMaxHp = bossAfter.maxHp,
            bossPoise = bossAfter.currentPoise,
            bossMaxPoise = bossAfter.maxPoise,
            isBossStaggered = bossAfter.isStaggered,
            isBossDefeated = bossAfter.isDefeated,
            currentStamina = postStaminaState.currentStamina,
            maxStamina = postStaminaState.maxStamina,
            isExhausted = postStaminaState.isExhausted,
            comboMultiplier = effectiveMultiplier,
            consecutiveHits = postComboState.consecutiveHits,
            totalAttacksLanded = currentGame.totalAttacksLanded + 1,
            totalDamageDealt = currentGame.totalDamageDealt + damageResult.finalDamage,
            lastAttackDamage = damageResult.finalDamage,
            lastStaminaCost = spentStamina,
            lastHitWasCritical = damageResult.isCritical,
            lastActionSummary = summary,
            activeWeather = weather,
            phase = nextPhase
        )

        return AttackExecutionResult(
            executed = true,
            damageResult = damageResult,
            staminaSpent = spentStamina,
            remainingStamina = postStaminaState.currentStamina,
            comboMultiplierUsed = effectiveMultiplier
        )
    }

    /**
     * Executes non-attack combat actions (Dash, Dodge Roll, Parry, Guard Block),
     * draining stamina and synchronizing [gameState].
     */
    fun executeDefensiveAction(action: CombatActionType): Boolean {
        val currentGame = _gameState.value
        if (currentGame.phase == CombatPhase.VICTORY || currentGame.phase == CombatPhase.DEFEAT) {
            return false
        }
        val staminaBefore = staminaViewModel.staminaState.value.currentStamina
        val succeeded = when (action) {
            CombatActionType.DASH -> staminaViewModel.performDash()
            CombatActionType.DODGE_ROLL,
            CombatActionType.PARRY,
            CombatActionType.GUARD_BLOCK -> staminaViewModel.consumeStamina(action)
            CombatActionType.LIGHT_ATTACK,
            CombatActionType.HEAVY_ATTACK -> return executeAttack(action).executed
        }

        val postStam = staminaViewModel.staminaState.value
        val spent = max(0f, staminaBefore - postStam.currentStamina)
        _gameState.value = currentGame.copy(
            currentStamina = postStam.currentStamina,
            maxStamina = postStam.maxStamina,
            isExhausted = postStam.isExhausted,
            lastStaminaCost = if (succeeded) spent else 0f,
            lastActionSummary = postStam.lastActionLabel ?: action.label,
            phase = if (succeeded && currentGame.phase == CombatPhase.READY) CombatPhase.ENGAGED else currentGame.phase
        )
        return succeeded
    }

    fun applyIncomingDamage(rawDamage: Float) {
        val currentGame = _gameState.value
        if (rawDamage <= 0f || currentGame.phase == CombatPhase.VICTORY || currentGame.phase == CombatPhase.DEFEAT) {
            return
        }
        staminaViewModel.onDamageTaken()
        val nextHp = max(0f, currentGame.playerHp - rawDamage)
        val combo = staminaViewModel.comboState.value
        val stam = staminaViewModel.staminaState.value
        _gameState.value = currentGame.copy(
            playerHp = nextHp,
            currentStamina = stam.currentStamina,
            isExhausted = stam.isExhausted,
            comboMultiplier = combo.damageMultiplier,
            consecutiveHits = combo.consecutiveHits,
            lastActionSummary = "Took ${rawDamage.toInt()} DMG — combo reset",
            phase = if (nextHp <= 0f) CombatPhase.DEFEAT else CombatPhase.ENGAGED
        )
    }

    fun tick(deltaSeconds: Float) {
        staminaViewModel.tick(deltaSeconds)
        syncSnapshot()
    }

    fun syncSnapshot() {
        val stam = staminaViewModel.staminaState.value
        val combo = staminaViewModel.comboState.value
        val boss = bossViewModel.bossState.value
        _gameState.value = _gameState.value.copy(
            bossHp = boss.currentHp,
            bossMaxHp = boss.maxHp,
            bossPoise = boss.currentPoise,
            bossMaxPoise = boss.maxPoise,
            isBossStaggered = boss.isStaggered,
            isBossDefeated = boss.isDefeated,
            currentStamina = stam.currentStamina,
            maxStamina = stam.maxStamina,
            isExhausted = stam.isExhausted,
            comboMultiplier = combo.damageMultiplier,
            consecutiveHits = combo.consecutiveHits
        )
    }

    companion object {
        /**
         * Canonical Soulslike damage calculation shared between [CombatManager] and [CombatEngine].
         */
        fun calculateAttackDamage(
            profile: UserProfile,
            action: CombatActionType,
            comboMultiplier: Float,
            weather: WeatherType,
            isTargetStaggered: Boolean = false,
            isCounterAttack: Boolean = false
        ): AttackDamageResult {
            val isHeavy = action == CombatActionType.HEAVY_ATTACK
            val baseAtk = profile.effectiveAttackPower().toFloat()
            val weapon = profile.weaponEnum()
            val weaponFactor = if (isHeavy) weapon.heavyDamageFactor else weapon.lightDamageFactor
            val effectiveCombo = comboMultiplier.coerceAtLeast(1.0f)
            val staggerFactor = if (isTargetStaggered) {
                if ("cinder_execution" in profile.unlockedSkills) 1.95f else 1.55f
            } else {
                1.0f
            }
            val weatherFactor = if (isHeavy && weather == WeatherType.THUNDERSTORM) 1.18f else weather.damageMult
            val counterFactor = if (isCounterAttack) {
                if ("iron_riposte" in profile.unlockedSkills) 2.45f else 2.15f
            } else {
                1.0f
            }
            val isComboCrit = effectiveCombo >= 1.75f
            val isCrit = isCounterAttack || isHeavy || isTargetStaggered || isComboCrit
            val critMultiplier = if (isCrit) 1.35f else 1.0f

            val scaledBase = (baseAtk * weaponFactor * effectiveCombo * staggerFactor * weatherFactor).coerceAtLeast(10f)
            val finalDamage = (scaledBase * counterFactor * critMultiplier).coerceAtLeast(10f)
            val poiseDamage = weapon.poiseDamage *
                (if (isHeavy) 1.65f else 0.75f) *
                (if (isCounterAttack) 1.5f else 1.0f)

            return AttackDamageResult(
                baseAttackPower = baseAtk,
                weaponDamageFactor = weaponFactor,
                comboMultiplier = effectiveCombo,
                weatherDamageFactor = weatherFactor,
                staggerFactor = staggerFactor,
                counterFactor = counterFactor,
                critMultiplier = critMultiplier,
                finalDamage = finalDamage,
                poiseDamage = poiseDamage,
                isCritical = isCrit
            )
        }
    }
}
