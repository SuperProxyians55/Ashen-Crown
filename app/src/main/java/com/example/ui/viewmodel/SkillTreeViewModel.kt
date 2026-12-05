package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.data.model.GameCatalog
import com.example.data.model.OriginClass
import com.example.data.model.PassiveAbilityBonuses
import com.example.data.model.SkillBranch
import com.example.data.model.SkillNode
import com.example.data.model.SkillNodeStatus
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt

/**
 * Snapshot of player character progression relevant to skill mastery and combat stats.
 */
data class PlayerSkillProgression(
    val userId: String = "",
    val knightName: String = "Ashen Wanderer",
    val originClass: OriginClass = OriginClass.VANGUARD,
    val weaponType: WeaponType = WeaponType.GREATSWORD,
    val level: Long = 1L,
    val totalBossKills: Long = 0L,
    val defeatedBossCount: Int = 0,
    val availableSkillPoints: Long = 0L,
    val investedSkillPoints: Int = 0,
    val unlockedSkillCount: Int = 0,
    val totalSkillCount: Int = GameCatalog.skills.size,
    val completionFraction: Float = 0f,
    val completionPercent: Int = 0,
    val effectiveMaxHealth: Int = 220,
    val effectiveMaxStamina: Int = 110,
    val effectiveAttackPower: Int = 28,
    val effectivePoise: Int = 45,
    val flaskCharges: Int = 3
)

/**
 * Resolved UI and dependency state for a single [SkillNode].
 */
data class SkillNodeUiModel(
    val node: SkillNode,
    val status: SkillNodeStatus,
    val isUnlocked: Boolean,
    val prereqName: String?,
    val prereqMet: Boolean,
    val hasEnoughPoints: Boolean,
    val canToggle: Boolean,
    val dependentUnlockedIds: List<String> = emptyList(),
    val refundPointsIfToggledOff: Int = 0
)

/**
 * Aggregated progression summary and passive bonuses for one [SkillBranch].
 */
data class BranchProgressionSummary(
    val branch: SkillBranch,
    val nodes: List<SkillNodeUiModel>,
    val unlockedCount: Int,
    val totalCount: Int,
    val investedPoints: Int,
    val progressFraction: Float,
    val isMastered: Boolean,
    val activePassiveBonuses: PassiveAbilityBonuses
)

/**
 * Immutable UI state exposed by [SkillTreeViewModel].
 */
data class SkillTreeUiState(
    val profile: UserProfile = UserProfile(),
    val progression: PlayerSkillProgression = PlayerSkillProgression(),
    val selectedBranch: SkillBranch? = null,
    val selectedNodeId: String = GameCatalog.skills.first().id,
    val nodes: List<SkillNodeUiModel> = emptyList(),
    val allBranches: List<BranchProgressionSummary> = emptyList(),
    val visibleBranches: List<BranchProgressionSummary> = emptyList(),
    val passiveBonuses: PassiveAbilityBonuses = PassiveAbilityBonuses(),
    val activeBonusLabels: List<String> = emptyList(),
    val hasUnlockableNode: Boolean = false,
    val isMutating: Boolean = false,
    val lastStatusMessage: String? = null
) {
    fun nodeState(nodeId: String): SkillNodeUiModel? = nodes.firstOrNull { it.node.id == nodeId }

    fun selectedNodeState(): SkillNodeUiModel =
        nodeState(selectedNodeId) ?: nodes.firstOrNull() ?: SkillTreeStateMapper.buildNodeUiModel(
            node = GameCatalog.skills.first(),
            profile = profile,
            isMutating = isMutating
        )

    fun branchSummary(branch: SkillBranch): BranchProgressionSummary? =
        allBranches.firstOrNull { it.branch == branch }
}

/**
 * Maps a [UserProfile] + view selection into a complete [SkillTreeUiState].
 */
object SkillTreeStateMapper {

    fun defaultSelectedNodeId(profile: UserProfile): String {
        return GameCatalog.skills.firstOrNull { node ->
            node.id !in profile.unlockedSkills &&
                (node.prerequisiteId == null || node.prerequisiteId in profile.unlockedSkills) &&
                profile.skillPoints >= node.costPoints
        }?.id ?: GameCatalog.skills.first().id
    }

    fun buildNodeUiModel(
        node: SkillNode,
        profile: UserProfile,
        isMutating: Boolean
    ): SkillNodeUiModel {
        val unlockedSet = profile.unlockedSkills.toSet()
        val isUnlocked = node.id in unlockedSet
        val prereqNode = node.prerequisiteId?.let { id -> GameCatalog.skills.firstOrNull { it.id == id } }
        val prereqMet = prereqNode == null || prereqNode.id in unlockedSet
        val hasEnoughPoints = profile.skillPoints >= node.costPoints
        val status = GameCatalog.nodeStatus(node, profile)
        val dependents = if (isUnlocked) {
            GameCatalog.dependentUnlockedSkillIds(node.id, unlockedSet)
        } else {
            emptyList()
        }
        val refundPoints = if (isUnlocked) {
            node.costPoints + GameCatalog.skills
                .filter { it.id in dependents }
                .sumOf { it.costPoints }
        } else {
            0
        }
        val canToggle = !isMutating && (isUnlocked || (prereqMet && hasEnoughPoints))
        return SkillNodeUiModel(
            node = node,
            status = status,
            isUnlocked = isUnlocked,
            prereqName = prereqNode?.name,
            prereqMet = prereqMet,
            hasEnoughPoints = hasEnoughPoints,
            canToggle = canToggle,
            dependentUnlockedIds = dependents,
            refundPointsIfToggledOff = refundPoints
        )
    }

    fun buildUiState(
        profile: UserProfile,
        selectedBranch: SkillBranch? = null,
        selectedNodeId: String = defaultSelectedNodeId(profile),
        isMutating: Boolean = false,
        lastStatusMessage: String? = null
    ): SkillTreeUiState {
        val nodeModels = GameCatalog.skills.map { buildNodeUiModel(it, profile, isMutating) }
        val unlockedSet = profile.unlockedSkills.toSet()
        val passiveBonuses = profile.passiveBonuses()
        val investedPoints = GameCatalog.skills
            .filter { it.id in unlockedSet }
            .sumOf { it.costPoints }
        val unlockedCount = nodeModels.count { it.isUnlocked }
        val totalCount = nodeModels.size.coerceAtLeast(1)
        val completionFraction = (unlockedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
        val completionPercent = (completionFraction * 100f).roundToInt()

        val allBranches = SkillBranch.entries.map { branch ->
            val branchNodes = nodeModels
                .filter { it.node.branch == branch }
                .sortedBy { it.node.tier }
            val branchUnlocked = branchNodes.count { it.isUnlocked }
            val branchTotal = branchNodes.size
            val branchInvested = branchNodes.filter { it.isUnlocked }.sumOf { it.node.costPoints }
            val branchFraction = if (branchTotal == 0) 0f else branchUnlocked.toFloat() / branchTotal.toFloat()
            val branchPassives = branchNodes
                .filter { it.isUnlocked }
                .fold(PassiveAbilityBonuses()) { acc, item -> acc + item.node.passiveBonuses }

            BranchProgressionSummary(
                branch = branch,
                nodes = branchNodes,
                unlockedCount = branchUnlocked,
                totalCount = branchTotal,
                investedPoints = branchInvested,
                progressFraction = branchFraction,
                isMastered = branchTotal > 0 && branchUnlocked == branchTotal,
                activePassiveBonuses = branchPassives
            )
        }

        val visibleBranches = if (selectedBranch == null) {
            allBranches
        } else {
            allBranches.filter { it.branch == selectedBranch }
        }

        val resolvedSelectedNodeId = if (nodeModels.any { it.node.id == selectedNodeId }) {
            selectedNodeId
        } else {
            defaultSelectedNodeId(profile)
        }

        val progression = PlayerSkillProgression(
            userId = profile.userId,
            knightName = profile.knightName,
            originClass = profile.originEnum(),
            weaponType = profile.weaponEnum(),
            level = profile.level,
            totalBossKills = profile.totalBossKills,
            defeatedBossCount = profile.defeatedBosses.size,
            availableSkillPoints = profile.skillPoints,
            investedSkillPoints = investedPoints,
            unlockedSkillCount = unlockedCount,
            totalSkillCount = GameCatalog.skills.size,
            completionFraction = completionFraction,
            completionPercent = completionPercent,
            effectiveMaxHealth = profile.effectiveMaxHealth(),
            effectiveMaxStamina = profile.effectiveMaxStamina(),
            effectiveAttackPower = profile.effectiveAttackPower(),
            effectivePoise = profile.effectivePoise(),
            flaskCharges = profile.flaskCharges()
        )

        return SkillTreeUiState(
            profile = profile,
            progression = progression,
            selectedBranch = selectedBranch,
            selectedNodeId = resolvedSelectedNodeId,
            nodes = nodeModels,
            allBranches = allBranches,
            visibleBranches = visibleBranches,
            passiveBonuses = passiveBonuses,
            activeBonusLabels = passiveBonuses.activeBonusLabels(),
            hasUnlockableNode = nodeModels.any { it.status == SkillNodeStatus.AVAILABLE },
            isMutating = isMutating,
            lastStatusMessage = lastStatusMessage
        )
    }
}

/**
 * ViewModel managing Skill Tree player progression, branch/node selection,
 * skill unlock/refund/respec validation, and aggregated [PassiveAbilityBonuses].
 */
class SkillTreeViewModel @JvmOverloads constructor(
    initialProfile: UserProfile = UserProfile()
) : ViewModel() {

    private var hasUserSelectedNode = false

    private val _uiState = MutableStateFlow(
        SkillTreeStateMapper.buildUiState(
            profile = initialProfile,
            selectedNodeId = SkillTreeStateMapper.defaultSelectedNodeId(initialProfile)
        )
    )
    val uiState: StateFlow<SkillTreeUiState> = _uiState.asStateFlow()

    private val _skillEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val skillEvents: SharedFlow<String> = _skillEvents.asSharedFlow()

    fun syncFromProfile(profile: UserProfile, isMutating: Boolean = _uiState.value.isMutating) {
        _uiState.update { current ->
            val nextSelected = if (hasUserSelectedNode) {
                current.selectedNodeId
            } else {
                SkillTreeStateMapper.defaultSelectedNodeId(profile)
            }
            SkillTreeStateMapper.buildUiState(
                profile = profile,
                selectedBranch = current.selectedBranch,
                selectedNodeId = nextSelected,
                isMutating = isMutating,
                lastStatusMessage = current.lastStatusMessage
            )
        }
    }

    fun setMutating(isMutating: Boolean) {
        _uiState.update { current ->
            if (current.isMutating == isMutating) {
                current
            } else {
                SkillTreeStateMapper.buildUiState(
                    profile = current.profile,
                    selectedBranch = current.selectedBranch,
                    selectedNodeId = current.selectedNodeId,
                    isMutating = isMutating,
                    lastStatusMessage = current.lastStatusMessage
                )
            }
        }
    }

    fun selectBranch(branch: SkillBranch?) {
        _uiState.update { current ->
            val nextSelectedNode = if (branch == null) {
                current.selectedNodeId
            } else {
                val currentInBranch = current.nodeState(current.selectedNodeId)?.node?.branch == branch
                if (currentInBranch) {
                    current.selectedNodeId
                } else {
                    current.nodes.firstOrNull { it.node.branch == branch && it.status == SkillNodeStatus.AVAILABLE }?.node?.id
                        ?: current.nodes.firstOrNull { it.node.branch == branch }?.node?.id
                        ?: current.selectedNodeId
                }
            }
            SkillTreeStateMapper.buildUiState(
                profile = current.profile,
                selectedBranch = branch,
                selectedNodeId = nextSelectedNode,
                isMutating = current.isMutating,
                lastStatusMessage = current.lastStatusMessage
            )
        }
    }

    fun selectNode(nodeId: String) {
        if (GameCatalog.skills.none { it.id == nodeId }) return
        hasUserSelectedNode = true
        _uiState.update { current ->
            if (current.selectedNodeId == nodeId) {
                current
            } else {
                SkillTreeStateMapper.buildUiState(
                    profile = current.profile,
                    selectedBranch = current.selectedBranch,
                    selectedNodeId = nodeId,
                    isMutating = current.isMutating,
                    lastStatusMessage = current.lastStatusMessage
                )
            }
        }
    }

    fun unlockSkill(
        nodeId: String,
        persistAction: ((SkillNode) -> Unit)? = null
    ): Boolean {
        val node = GameCatalog.skills.firstOrNull { it.id == nodeId } ?: return false
        if (node.id in _uiState.value.profile.unlockedSkills) {
            return false
        }
        return toggleSkill(node, persistAction)
    }

    fun refundSkill(
        nodeId: String,
        persistAction: ((SkillNode) -> Unit)? = null
    ): Boolean {
        val node = GameCatalog.skills.firstOrNull { it.id == nodeId } ?: return false
        if (node.id !in _uiState.value.profile.unlockedSkills) {
            return false
        }
        return toggleSkill(node, persistAction)
    }

    fun toggleSkill(
        node: SkillNode,
        persistAction: ((SkillNode) -> Unit)? = null
    ): Boolean {
        val current = _uiState.value
        if (current.isMutating) return false
        hasUserSelectedNode = true

        val planResult = GameCatalog.computeSkillToggle(current.profile, node)
        return planResult.fold(
            onSuccess = { plan ->
                val message = if (plan.unlockedNow) {
                    "Mastered ${node.name}!"
                } else if (plan.affectedSkillCount > 1) {
                    "Refunded ${node.name} and ${plan.affectedSkillCount - 1} dependent skill(s)."
                } else {
                    "Refunded ${node.name} — ${plan.updatedAttributePoints} AP available."
                }
                val updatedProfile = current.profile.copy(
                    unlockedSkills = plan.updatedSkills,
                    skillPoints = plan.updatedAttributePoints
                )
                _uiState.value = SkillTreeStateMapper.buildUiState(
                    profile = updatedProfile,
                    selectedBranch = current.selectedBranch,
                    selectedNodeId = node.id,
                    isMutating = current.isMutating,
                    lastStatusMessage = message
                )
                if (persistAction != null) {
                    persistAction(node)
                } else {
                    _skillEvents.tryEmit(message)
                }
                true
            },
            onFailure = { error ->
                val msg = error.localizedMessage ?: "Cannot update ${node.name}."
                _uiState.update { it.copy(selectedNodeId = node.id, lastStatusMessage = msg) }
                _skillEvents.tryEmit(msg)
                false
            }
        )
    }

    fun respecAll(persistAction: (() -> Unit)? = null): Boolean {
        val current = _uiState.value
        if (current.isMutating || current.profile.unlockedSkills.isEmpty()) return false

        val plan = GameCatalog.computeSkillRespec(current.profile)
        val message = "Reforged ${plan.affectedSkillCount} skill(s) — ${plan.updatedAttributePoints} AP available."
        val updatedProfile = current.profile.copy(
            unlockedSkills = plan.updatedSkills,
            skillPoints = plan.updatedAttributePoints
        )
        _uiState.value = SkillTreeStateMapper.buildUiState(
            profile = updatedProfile,
            selectedBranch = current.selectedBranch,
            selectedNodeId = current.selectedNodeId,
            isMutating = current.isMutating,
            lastStatusMessage = message
        )
        if (persistAction != null) {
            persistAction()
        } else {
            _skillEvents.tryEmit(message)
        }
        return true
    }

    fun awardProgression(
        levelsGained: Long = 0L,
        skillPointsEarned: Long = 0L,
        bossIdDefeated: String? = null
    ) {
        _uiState.update { current ->
            val p = current.profile
            val updatedDefeated = if (!bossIdDefeated.isNullOrBlank() && bossIdDefeated !in p.defeatedBosses) {
                p.defeatedBosses + bossIdDefeated
            } else {
                p.defeatedBosses
            }
            val nextProfile = p.copy(
                level = (p.level + levelsGained.coerceAtLeast(0L)).coerceAtLeast(1L),
                skillPoints = (p.skillPoints + skillPointsEarned.coerceAtLeast(0L)).coerceAtMost(999L),
                totalBossKills = p.totalBossKills + if (!bossIdDefeated.isNullOrBlank()) 1L else 0L,
                defeatedBosses = updatedDefeated
            )
            SkillTreeStateMapper.buildUiState(
                profile = nextProfile,
                selectedBranch = current.selectedBranch,
                selectedNodeId = current.selectedNodeId,
                isMutating = current.isMutating,
                lastStatusMessage = "Progression updated: Lvl ${nextProfile.level} • ${nextProfile.skillPoints} AP"
            )
        }
    }
}
