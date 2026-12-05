package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioCue
import com.example.data.firebase.AshenRepository
import com.example.data.firebase.ProgressionRepository
import com.example.data.model.BeaconStatus
import com.example.data.model.CloudProgressionMapper
import com.example.data.model.CloudProgressionSnapshot
import com.example.data.model.CloudQuestSnapshot
import com.example.data.model.CoopBeacon
import com.example.data.model.GameCatalog
import com.example.data.model.InventoryItem
import com.example.data.model.MarketCatalogItem
import com.example.data.model.OriginClass
import com.example.data.model.PreferredWeather
import com.example.data.model.ProceduralQuest
import com.example.data.model.SkillNode
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.example.data.model.WeatherType
import com.example.data.quest.QuestGenerator
import com.example.weather.WeatherManager
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class CloudSyncPhase {
    IDLE,
    SYNCING,
    SYNCED,
    ERROR
}

data class CloudSyncUiState(
    val phase: CloudSyncPhase = CloudSyncPhase.IDLE,
    val lastSyncedAtMillis: Long? = null,
    val syncedSkillPoints: Long = 0L,
    val syncedUnlockedSkills: List<String> = emptyList(),
    val activeQuestStates: List<CloudQuestSnapshot> = emptyList(),
    val statusMessage: String = "Sanctum cloud ready",
    val lastLoadedFromServer: Boolean = false
) {
    val unlockedSkillsCount: Int get() = syncedUnlockedSkills.size
    val activeQuestsCount: Int get() = activeQuestStates.size
}

class GameViewModel(
    private val progressionRepository: ProgressionRepository,
    private val coopRepository: AshenRepository,
    val currentUserId: String,
    defaultDisplayName: String?
) : ViewModel() {

    val weatherManager: WeatherManager = WeatherManager()

    val worldWeather: StateFlow<WeatherType> = weatherManager.weatherState
        .map { it.weatherType }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = weatherManager.weatherState.value.weatherType
        )

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents = _toastEvents.asSharedFlow()

    private val _audioCueEvents = MutableSharedFlow<AudioCue>(extraBufferCapacity = 4)
    val audioCueEvents = _audioCueEvents.asSharedFlow()

    private val _cloudLoadedEvents = MutableSharedFlow<CloudProgressionSnapshot>(extraBufferCapacity = 4)
    val cloudLoadedEvents = _cloudLoadedEvents.asSharedFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _cloudSyncState = MutableStateFlow(CloudSyncUiState())
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    init {
        weatherManager.startSimulationLoop(viewModelScope)
        viewModelScope.launch {
            progressionRepository.createOrInitializePlayerStats(defaultDisplayName)
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Failed to initialize knight profile.")
                }
        }
        viewModelScope.launch {
            progressionRepository.observeCloudSyncSnapshot(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing cloud checkpoint", rootError)
                }
                .collect { record ->
                    if (record != null) {
                        _cloudSyncState.value = CloudSyncUiState(
                            phase = CloudSyncPhase.SYNCED,
                            lastSyncedAtMillis = record.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                            syncedSkillPoints = record.skillPoints,
                            syncedUnlockedSkills = record.unlockedSkills,
                            activeQuestStates = record.activeQuestStates,
                            statusMessage = "Synced ${record.skillPoints} AP • ${record.unlockedSkills.size} skills • ${record.activeQuestStates.size} active quests",
                            lastLoadedFromServer = false
                        )
                    }
                }
        }
    }

    val profileState: StateFlow<UiState<UserProfile>> = progressionRepository.observePlayerStats(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) {
                val pref = profile.preferredWeatherEnum()
                if (pref != PreferredWeather.AUTO) {
                    weatherManager.setAutoCycle(false)
                    weatherManager.syncFromWeatherType(WeatherType.valueOf(pref.name))
                } else {
                    weatherManager.setAutoCycle(true)
                }
                UiState.Success(profile)
            } else {
                UiState.Loading
            }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync knight profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val questsState: StateFlow<UiState<List<ProceduralQuest>>> = progressionRepository.observeQuests(currentUserId)
        .map<List<ProceduralQuest>, UiState<List<ProceduralQuest>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing quests", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load contracts"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val inventoryState: StateFlow<UiState<List<InventoryItem>>> = progressionRepository.observeInventory(currentUserId)
        .map<List<InventoryItem>, UiState<List<InventoryItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing inventory", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load inventory"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val openBeaconsState: StateFlow<UiState<List<CoopBeacon>>> = coopRepository.observeOpenBeacons()
        .map<List<CoopBeacon>, UiState<List<CoopBeacon>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing open beacons", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load summon beacons"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val myBeaconsState: StateFlow<UiState<List<CoopBeacon>>> = coopRepository.observeMyBeacons(currentUserId)
        .map<List<CoopBeacon>, UiState<List<CoopBeacon>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user beacons", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load your beacons"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun cycleWeather() {
        weatherManager.cycleCondition()
    }

    fun customizeKnight(
        knightName: String,
        originClass: OriginClass,
        weaponType: WeaponType,
        armorColorHex: String,
        preferredWeather: PreferredWeather
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.customizeKnight(knightName, originClass, weaponType, armorColorHex, preferredWeather)
                .onSuccess { _toastEvents.tryEmit("Knight build inscribed to the Sanctum.") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Customization failed.") }
            _isMutating.value = false
        }
    }

    fun upgradeWeapon(profile: UserProfile) {
        val cost = 100L + (profile.weaponLevel * 85L)
        if (profile.weaponLevel >= 10L) {
            _toastEvents.tryEmit("Weapon already forged to +10 Mastery.")
            return
        }
        if (profile.embers < cost) {
            _toastEvents.tryEmit("Requires $cost Embers to temper weapon.")
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.upgradeForgeGear(profile, upgradeWeapon = true, emberCost = cost)
                .onSuccess { _toastEvents.tryEmit("Weapon tempered to +${profile.weaponLevel + 1}!") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Forge upgrade failed.") }
            _isMutating.value = false
        }
    }

    fun upgradeArmor(profile: UserProfile) {
        val cost = 90L + (profile.armorLevel * 75L)
        if (profile.armorLevel >= 10L) {
            _toastEvents.tryEmit("Armor already tempered to +10 Mastery.")
            return
        }
        if (profile.embers < cost) {
            _toastEvents.tryEmit("Requires $cost Embers to reinforce armor.")
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.upgradeForgeGear(profile, upgradeWeapon = false, emberCost = cost)
                .onSuccess { _toastEvents.tryEmit("Armor reinforced to +${profile.armorLevel + 1}!") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Forge upgrade failed.") }
            _isMutating.value = false
        }
    }

    fun unlockSkill(profile: UserProfile, node: SkillNode) {
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.unlockSkillNode(profile, node)
                .onSuccess { _toastEvents.tryEmit("Mastered ${node.name}!") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Cannot unlock skill.") }
            _isMutating.value = false
        }
    }

    fun toggleSkill(profile: UserProfile, node: SkillNode) {
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.toggleSkillNode(profile, node)
                .onSuccess { plan ->
                    val message = if (plan.unlockedNow) {
                        "Mastered ${node.name}!"
                    } else if (plan.affectedSkillCount > 1) {
                        "Untoggled ${node.name} and ${plan.affectedSkillCount - 1} dependent skill(s)."
                    } else {
                        "Untoggled ${node.name} — Attribute Points refunded."
                    }
                    _toastEvents.tryEmit(message)
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Cannot toggle skill.") }
            _isMutating.value = false
        }
    }

    fun respecSkillTree(profile: UserProfile) {
        if (profile.unlockedSkills.isEmpty()) return
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.resetAllSkills(profile)
                .onSuccess { plan ->
                    _toastEvents.tryEmit("Reforged ${plan.affectedSkillCount} skill(s) — ${plan.updatedAttributePoints} AP available.")
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Cannot reset skill tree.") }
            _isMutating.value = false
        }
    }

    fun generateNewQuest(archetype: QuestGenerator.TaskArchetype? = null) {
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.generateAndStoreQuest(
                archetype = archetype,
                activeWeather = worldWeather.value
            )
                .onSuccess { generated ->
                    val kind = if (generated.objectiveEnum().isFetchTask()) "Fetch" else "Defeat"
                    _toastEvents.tryEmit("New $kind Contract: ${generated.title}")
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to generate contract.") }
            _isMutating.value = false
        }
    }

    fun acceptQuest(quest: ProceduralQuest) {
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.updateQuestStatus(quest.id, com.example.data.model.QuestStatus.ACTIVE)
                .onSuccess { _toastEvents.tryEmit("Accepted contract: ${quest.title}") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to accept contract.") }
            _isMutating.value = false
        }
    }

    fun deliverFetchQuestItem(quest: ProceduralQuest, ownedItem: InventoryItem) {
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.deliverFetchQuestItem(quest, ownedItem)
                .onSuccess {
                    _toastEvents.tryEmit("Delivered ${ownedItem.itemName} toward contract.")
                    _audioCueEvents.tryEmit(AudioCue.QUEST_COMPLETE)
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not deliver item.") }
            _isMutating.value = false
        }
    }

    fun abandonQuest(quest: ProceduralQuest) {
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.deleteQuest(quest.id)
                .onSuccess { _toastEvents.tryEmit("Abandoned contract: ${quest.title}") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to abandon contract.") }
            _isMutating.value = false
        }
    }

    fun claimQuest(profile: UserProfile, quest: ProceduralQuest) {
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.claimQuestReward(profile, quest)
                .onSuccess {
                    _toastEvents.tryEmit("Claimed +${quest.rewardEmbers} Embers!")
                    _audioCueEvents.tryEmit(AudioCue.QUEST_COMPLETE)
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to claim reward.") }
            _isMutating.value = false
        }
    }

    fun buyItem(profile: UserProfile, item: MarketCatalogItem, existing: InventoryItem?) {
        val (price, demand) = GameCatalog.computeReactiveMarketPrice(
            item = item,
            activeWeather = worldWeather.value,
            totalKills = profile.totalBossKills.toInt()
        )
        if (profile.embers < price) {
            _toastEvents.tryEmit("Need $price Embers to buy ${item.name}.")
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.buyMarketItem(profile, item, existing, price, demand)
                .onSuccess { _toastEvents.tryEmit("Purchased ${item.name} for $price Embers.") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Market purchase failed.") }
            _isMutating.value = false
        }
    }

    fun sellItem(profile: UserProfile, item: MarketCatalogItem, existing: InventoryItem?) {
        if (existing == null || existing.quantity <= 0L) {
            _toastEvents.tryEmit("No ${item.name} owned to sell.")
            return
        }
        val (price, demand) = GameCatalog.computeReactiveMarketPrice(
            item = item,
            activeWeather = worldWeather.value,
            totalKills = profile.totalBossKills.toInt()
        )
        val sellPrice = (price * 0.85f).toInt().coerceAtLeast(15)
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.sellMarketItem(profile, existing, sellPrice, demand)
                .onSuccess { _toastEvents.tryEmit("Sold ${item.name} for +$sellPrice Embers.") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Market sale failed.") }
            _isMutating.value = false
        }
    }

    fun discardInventoryItem(item: InventoryItem) {
        viewModelScope.launch {
            _isMutating.value = true
            progressionRepository.deleteInventoryItem(item.itemKey)
                .onSuccess { _toastEvents.tryEmit("Discarded ${item.itemName} from satchel.") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to discard item.") }
            _isMutating.value = false
        }
    }

    fun postBeacon(profile: UserProfile, bossId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            coopRepository.postCoopBeacon(profile, bossId, worldWeather.value)
                .onSuccess { _toastEvents.tryEmit("Co-op Summon Sign inscribed.") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to post beacon.") }
            _isMutating.value = false
        }
    }

    fun joinBeacon(beacon: CoopBeacon, profile: UserProfile) {
        viewModelScope.launch {
            _isMutating.value = true
            coopRepository.joinCoopBeacon(beacon, profile)
                .onSuccess { _toastEvents.tryEmit("Answered ${beacon.hostName}'s summon sign!") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not join beacon.") }
            _isMutating.value = false
        }
    }

    fun dismissBeacon(beacon: CoopBeacon) {
        viewModelScope.launch {
            _isMutating.value = true
            coopRepository.updateBeaconStatus(beacon, BeaconStatus.DISMISSED)
                .onSuccess { _toastEvents.tryEmit("Summon sign extinguished.") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to dismiss beacon.") }
            _isMutating.value = false
        }
    }

    fun recordCombatResult(
        bossId: String,
        victory: Boolean,
        earnedEmbers: Long,
        peakCombo: Int,
        staggersLanded: Int,
        parriesLanded: Int = 0
    ) {
        val currentProfile = (profileState.value as? UiState.Success)?.data ?: return
        val quests = (questsState.value as? UiState.Success)?.data.orEmpty()
        val beacons = (myBeaconsState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            progressionRepository.recordCombatOutcome(currentProfile, bossId, victory, earnedEmbers, peakCombo)
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Failed to save combat outcome.") }
            if (quests.isNotEmpty()) {
                progressionRepository.advanceQuestsAfterCombat(
                    quests = quests,
                    bossId = bossId,
                    victory = victory,
                    peakCombo = peakCombo,
                    staggersLanded = staggersLanded,
                    parriesLanded = parriesLanded
                )
            }
            if (victory) {
                val activeSummon = beacons.firstOrNull {
                    it.bossId == bossId && it.statusEnum() == BeaconStatus.SUMMONED
                }
                if (activeSummon != null) {
                    coopRepository.updateBeaconStatus(activeSummon, BeaconStatus.COMPLETED)
                }
            }
        }
    }

    fun saveProgressionToCloud(
        overrideSkillPoints: Long? = null,
        overrideUnlockedSkills: List<String>? = null
    ) {
        val currentProfile = (profileState.value as? UiState.Success)?.data
        if (currentProfile == null) {
            _toastEvents.tryEmit("Knight profile not loaded yet.")
            return
        }
        val quests = (questsState.value as? UiState.Success)?.data.orEmpty()
        val profileToSave = currentProfile.copy(
            skillPoints = overrideSkillPoints ?: currentProfile.skillPoints,
            unlockedSkills = overrideUnlockedSkills ?: currentProfile.unlockedSkills
        )

        viewModelScope.launch {
            _isMutating.value = true
            _cloudSyncState.value = _cloudSyncState.value.copy(
                phase = CloudSyncPhase.SYNCING,
                statusMessage = "Saving skill points, unlocked skills & quests to Firestore..."
            )
            progressionRepository.savePlayerProgression(profileToSave, quests)
                .onSuccess { snapshot ->
                    _cloudSyncState.value = CloudSyncUiState(
                        phase = CloudSyncPhase.SYNCED,
                        lastSyncedAtMillis = snapshot.syncedAtMillis,
                        syncedSkillPoints = snapshot.skillPoints,
                        syncedUnlockedSkills = snapshot.unlockedSkills,
                        activeQuestStates = snapshot.activeQuestStates,
                        statusMessage = "Saved ${snapshot.skillPoints} AP • ${snapshot.unlockedSkills.size} skills • ${snapshot.activeQuestCount} active quests",
                        lastLoadedFromServer = false
                    )
                    _toastEvents.tryEmit(
                        "Cloud progression saved (${snapshot.skillPoints} AP, ${snapshot.unlockedSkills.size} skills, ${snapshot.activeQuestCount} quests)."
                    )
                }
                .onFailure { err ->
                    val message = err.localizedMessage ?: "Failed to save progression to cloud."
                    _cloudSyncState.value = _cloudSyncState.value.copy(
                        phase = CloudSyncPhase.ERROR,
                        statusMessage = message
                    )
                    _toastEvents.tryEmit(message)
                }
            _isMutating.value = false
        }
    }

    fun loadProgressionFromCloud(source: Source = Source.SERVER) {
        viewModelScope.launch {
            _isMutating.value = true
            _cloudSyncState.value = _cloudSyncState.value.copy(
                phase = CloudSyncPhase.SYNCING,
                statusMessage = "Loading progression from Firestore..."
            )
            progressionRepository.loadPlayerProgression(currentUserId, source)
                .onSuccess { snapshot ->
                    _cloudSyncState.value = CloudSyncUiState(
                        phase = CloudSyncPhase.SYNCED,
                        lastSyncedAtMillis = snapshot.syncedAtMillis,
                        syncedSkillPoints = snapshot.skillPoints,
                        syncedUnlockedSkills = snapshot.unlockedSkills,
                        activeQuestStates = snapshot.activeQuestStates,
                        statusMessage = "Loaded ${snapshot.skillPoints} AP • ${snapshot.unlockedSkills.size} skills • ${snapshot.activeQuestCount} active quests",
                        lastLoadedFromServer = true
                    )
                    _cloudLoadedEvents.tryEmit(snapshot)
                    _toastEvents.tryEmit(
                        "Loaded from cloud (${snapshot.skillPoints} AP, ${snapshot.unlockedSkills.size} skills, ${snapshot.activeQuestCount} active quests)."
                    )
                }
                .onFailure { err ->
                    val message = err.localizedMessage ?: "Cloud unreachable — using local realm state."
                    _cloudSyncState.value = _cloudSyncState.value.copy(
                        phase = CloudSyncPhase.ERROR,
                        statusMessage = message
                    )
                    _toastEvents.tryEmit(message)
                }
            _isMutating.value = false
        }
    }

    override fun onCleared() {
        weatherManager.stopSimulationLoop()
        super.onCleared()
    }

    private companion object {
        const val TAG = "GameViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
