package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CloudProgressionMapper
import com.example.data.model.CloudProgressionSnapshot
import com.example.data.model.CloudSyncRecord
import com.example.data.model.GameCatalog
import com.example.data.model.InventoryItem
import com.example.data.model.MarketCatalogItem
import com.example.data.model.OriginClass
import com.example.data.model.PreferredWeather
import com.example.data.model.ProceduralQuest
import com.example.data.model.QuestObjectiveType
import com.example.data.model.QuestStatus
import com.example.data.model.SkillNode
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.example.data.model.WeatherType
import com.example.data.quest.QuestGenerator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

/**
 * Coroutine-based Firestore repository performing CRUD operations for
 * player stats, inventory items, and quest status.
 */
class ProgressionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val questGenerator: QuestGenerator = QuestGenerator()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // =========================================================================
    // Player Stats & Character Progression CRUD
    // =========================================================================

    fun observePlayerStats(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getPlayerStats(userId: String): Result<UserProfile?> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            val profile = snapshot.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun createOrInitializePlayerStats(defaultDisplayName: String?): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = (defaultDisplayName?.trim()?.take(20) ?: "Ashen Wanderer")
                    .ifBlank { "Ashen Wanderer" }
                val payload = mapOf(
                    "userId" to uid,
                    "knightName" to safeName,
                    "originClass" to OriginClass.VANGUARD.name,
                    "weaponType" to WeaponType.GREATSWORD.name,
                    "armorColorHex" to "#3A3644",
                    "level" to 1L,
                    "embers" to 250L,
                    "skillPoints" to 2L,
                    "weaponLevel" to 0L,
                    "armorLevel" to 0L,
                    "maxHealthBonus" to 0L,
                    "maxStaminaBonus" to 0L,
                    "unlockedSkills" to emptyList<String>(),
                    "defeatedBosses" to emptyList<String>(),
                    "bestCombo" to 1L,
                    "totalBossKills" to 0L,
                    "preferredWeather" to PreferredWeather.AUTO.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun customizeKnight(
        knightName: String,
        originClass: OriginClass,
        weaponType: WeaponType,
        armorColorHex: String,
        preferredWeather: PreferredWeather
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val sanitizedName = knightName.trim().take(24)
            require(sanitizedName.isNotEmpty()) { "Knight name cannot be empty." }
            require(armorColorHex.length in 7..9) { "Invalid armor color." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "knightName" to sanitizedName,
                    "originClass" to originClass.name,
                    "weaponType" to weaponType.name,
                    "armorColorHex" to armorColorHex,
                    "preferredWeather" to preferredWeather.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upgradeForgeGear(
        profile: UserProfile,
        upgradeWeapon: Boolean,
        emberCost: Long
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            require(profile.embers >= emberCost) { "Insufficient Embers." }
            val newWeaponLvl = if (upgradeWeapon) (profile.weaponLevel + 1).coerceAtMost(10L) else profile.weaponLevel
            val newArmorLvl = if (!upgradeWeapon) (profile.armorLevel + 1).coerceAtMost(10L) else profile.armorLevel
            val newLevel = (profile.level + 1).coerceAtMost(999L)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "level" to newLevel,
                    "embers" to (profile.embers - emberCost).coerceAtLeast(0L),
                    "skillPoints" to profile.skillPoints,
                    "weaponLevel" to newWeaponLvl,
                    "armorLevel" to newArmorLvl,
                    "maxHealthBonus" to profile.maxHealthBonus,
                    "maxStaminaBonus" to profile.maxStaminaBonus,
                    "unlockedSkills" to profile.unlockedSkills,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unlockSkillNode(profile: UserProfile, node: SkillNode): Result<Unit> {
        if (node.id in profile.unlockedSkills) {
            return Result.failure(IllegalArgumentException("Skill already unlocked."))
        }
        return toggleSkillNode(profile, node).map { Unit }
    }

    suspend fun toggleSkillNode(
        profile: UserProfile,
        node: SkillNode
    ): Result<GameCatalog.SkillTogglePlan> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val plan = GameCatalog.computeSkillToggle(profile, node).getOrThrow()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "level" to profile.level,
                    "embers" to profile.embers,
                    "skillPoints" to plan.updatedAttributePoints,
                    "weaponLevel" to profile.weaponLevel,
                    "armorLevel" to profile.armorLevel,
                    "maxHealthBonus" to profile.maxHealthBonus,
                    "maxStaminaBonus" to profile.maxStaminaBonus,
                    "unlockedSkills" to plan.updatedSkills,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(plan)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetAllSkills(profile: UserProfile): Result<GameCatalog.SkillTogglePlan> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            require(profile.unlockedSkills.isNotEmpty()) { "No skills are currently unlocked." }
            val plan = GameCatalog.computeSkillRespec(profile)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "level" to profile.level,
                    "embers" to profile.embers,
                    "skillPoints" to plan.updatedAttributePoints,
                    "weaponLevel" to profile.weaponLevel,
                    "armorLevel" to profile.armorLevel,
                    "maxHealthBonus" to profile.maxHealthBonus,
                    "maxStaminaBonus" to profile.maxStaminaBonus,
                    "unlockedSkills" to plan.updatedSkills,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(plan)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordCombatOutcome(
        profile: UserProfile,
        bossId: String,
        victory: Boolean,
        earnedEmbers: Long,
        peakCombo: Int
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val updatedBosses = if (victory && bossId !in profile.defeatedBosses && profile.defeatedBosses.size < 20) {
                profile.defeatedBosses + bossId
            } else {
                profile.defeatedBosses
            }
            val newLevel = if (victory) (profile.level + 1).coerceAtMost(999L) else profile.level
            val newSkillPoints = if (victory) (profile.skillPoints + 1).coerceAtMost(999L) else profile.skillPoints
            val newKills = if (victory) profile.totalBossKills + 1 else profile.totalBossKills
            val newBestCombo = maxOf(profile.bestCombo, peakCombo.toLong()).coerceIn(1L, 999L)

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "level" to newLevel,
                    "embers" to (profile.embers + earnedEmbers).coerceIn(0L, 100000000L),
                    "skillPoints" to newSkillPoints,
                    "defeatedBosses" to updatedBosses,
                    "bestCombo" to newBestCombo,
                    "totalBossKills" to newKills,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePlayerStats(userId: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Inventory CRUD
    // =========================================================================

    fun observeInventory(userId: String): Flow<List<InventoryItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid/inventory"
        emitAll(
            db.collection("users").document(uid).collection("inventory")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(InventoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getInventoryItem(userId: String, itemKey: String): Result<InventoryItem?> {
        var docPath = "users/$userId/inventory/$itemKey"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            require(itemKey.isNotBlank()) { "Item key must not be blank." }
            val docRef = db.collection("users").document(uid).collection("inventory").document(itemKey)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            val item = snapshot.toObject(
                InventoryItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun createInventoryItem(
        itemKey: String,
        itemName: String,
        category: String,
        quantity: Long,
        avgPurchasePrice: Long,
        marketDemandIndex: Long
    ): Result<Unit> {
        var docPath = "users/unauthenticated/inventory/$itemKey"
        return try {
            val uid = requireUserId()
            require(itemKey.isNotBlank() && itemKey.length <= 40) { "Invalid itemKey." }
            require(itemName.length in 2..60) { "Invalid itemName." }
            val docRef = db.collection("users").document(uid).collection("inventory").document(itemKey)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "itemKey" to itemKey,
                    "itemName" to itemName,
                    "category" to category,
                    "quantity" to quantity.coerceIn(0L, 9999L),
                    "avgPurchasePrice" to avgPurchasePrice.coerceIn(1L, 100000L),
                    "marketDemandIndex" to marketDemandIndex.coerceIn(50L, 200L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateInventoryItem(
        itemKey: String,
        quantity: Long,
        avgPurchasePrice: Long,
        marketDemandIndex: Long
    ): Result<Unit> {
        var docPath = "users/unauthenticated/inventory/$itemKey"
        return try {
            val uid = requireUserId()
            require(itemKey.isNotBlank()) { "Item key must not be blank." }
            val docRef = db.collection("users").document(uid).collection("inventory").document(itemKey)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "quantity" to quantity.coerceIn(0L, 9999L),
                    "avgPurchasePrice" to avgPurchasePrice.coerceIn(1L, 100000L),
                    "marketDemandIndex" to marketDemandIndex.coerceIn(50L, 200L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInventoryItem(itemKey: String): Result<Unit> {
        var docPath = "users/unauthenticated/inventory/$itemKey"
        return try {
            val uid = requireUserId()
            require(itemKey.isNotBlank()) { "Item key must not be blank." }
            val docRef = db.collection("users").document(uid).collection("inventory").document(itemKey)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun buyMarketItem(
        profile: UserProfile,
        catalogItem: MarketCatalogItem,
        existingItem: InventoryItem?,
        unitPrice: Int,
        demandIndex: Int
    ): Result<Unit> {
        var docPath = "users/unauthenticated/inventory/${catalogItem.key}"
        return try {
            val uid = requireUserId()
            val cost = unitPrice.toLong()
            require(profile.embers >= cost) { "Insufficient Embers." }
            val itemRef = db.collection("users").document(uid).collection("inventory").document(catalogItem.key)
            docPath = itemRef.path

            if (existingItem == null) {
                itemRef.set(
                    mapOf(
                        "userId" to uid,
                        "itemKey" to catalogItem.key,
                        "itemName" to catalogItem.name,
                        "category" to catalogItem.category.name,
                        "quantity" to 1L,
                        "avgPurchasePrice" to cost.coerceIn(1L, 100000L),
                        "marketDemandIndex" to demandIndex.toLong().coerceIn(50L, 200L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val newQty = (existingItem.quantity + 1L).coerceAtMost(9999L)
                val newAvg = (((existingItem.avgPurchasePrice * existingItem.quantity) + cost) / newQty.coerceAtLeast(1L))
                    .coerceIn(1L, 100000L)
                itemRef.update(
                    mapOf(
                        "quantity" to newQty,
                        "avgPurchasePrice" to newAvg,
                        "marketDemandIndex" to demandIndex.toLong().coerceIn(50L, 200L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "embers" to (profile.embers - cost).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sellMarketItem(
        profile: UserProfile,
        existingItem: InventoryItem,
        unitPrice: Int,
        demandIndex: Int
    ): Result<Unit> {
        var docPath = "users/unauthenticated/inventory/${existingItem.itemKey}"
        return try {
            val uid = requireUserId()
            require(existingItem.quantity > 0L) { "None owned to sell." }
            val itemRef = db.collection("users").document(uid).collection("inventory").document(existingItem.itemKey)
            docPath = itemRef.path
            val nextQty = (existingItem.quantity - 1L).coerceAtLeast(0L)
            if (nextQty == 0L) {
                itemRef.delete().await()
            } else {
                itemRef.update(
                    mapOf(
                        "quantity" to nextQty,
                        "avgPurchasePrice" to existingItem.avgPurchasePrice.coerceIn(1L, 100000L),
                        "marketDemandIndex" to demandIndex.toLong().coerceIn(50L, 200L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "embers" to (profile.embers + unitPrice.toLong()).coerceIn(0L, 100000000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Quest Status CRUD
    // =========================================================================

    fun observeQuests(userId: String): Flow<List<ProceduralQuest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid/quests"
        emitAll(
            db.collection("users").document(uid).collection("quests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProceduralQuest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ProceduralQuest>(
                                { questSortPriority(it.statusEnum()) },
                                { -(it.createdAt?.toDate()?.time ?: Long.MAX_VALUE) },
                                { it.id }
                            )
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getQuest(userId: String, questId: String): Result<ProceduralQuest?> {
        var docPath = "users/$userId/quests/$questId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            require(questId.isNotBlank()) { "Quest ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("quests").document(questId)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            val quest = snapshot.toObject(
                ProceduralQuest::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(quest)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun createProceduralQuest(seedHint: Long): Result<Unit> {
        val seededGenerator = QuestGenerator(Random(seedHint))
        val spec = seededGenerator.generateRandomTask()
        return storeGeneratedQuest(spec).map { Unit }
    }

    suspend fun generateAndStoreQuest(
        archetype: QuestGenerator.TaskArchetype? = null,
        activeWeather: WeatherType? = null
    ): Result<ProceduralQuest> {
        val spec = questGenerator.generateRandomTask(
            preferredArchetype = archetype,
            activeWeather = activeWeather
        )
        return storeGeneratedQuest(spec)
    }

    suspend fun storeGeneratedQuest(spec: QuestGenerator.GeneratedQuestSpec): Result<ProceduralQuest> {
        var docPath = "users/unauthenticated/quests"
        return try {
            val uid = requireUserId()
            val sanitizedTitle = spec.title.trim().take(80)
            require(sanitizedTitle.length >= 3) { "Quest title too short." }
            require(spec.region.length in 3..40) { "Invalid quest region." }
            require(spec.targetId.length in 1..40) { "Invalid quest target." }
            val required = spec.requiredValue.coerceIn(1L, 50L)
            val reward = spec.rewardEmbers.coerceIn(10L, 50000L)

            val questId = "q_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val docRef = db.collection("users").document(uid).collection("quests").document(questId)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to sanitizedTitle,
                    "region" to spec.region,
                    "weather" to spec.weather.name,
                    "targetBossId" to spec.targetId,
                    "objectiveType" to spec.objectiveType.name,
                    "requiredValue" to required,
                    "progressValue" to 0L,
                    "rewardEmbers" to reward,
                    "status" to QuestStatus.ACTIVE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                ProceduralQuest(
                    id = questId,
                    userId = uid,
                    title = sanitizedTitle,
                    region = spec.region,
                    weather = spec.weather.name,
                    targetBossId = spec.targetId,
                    objectiveType = spec.objectiveType.name,
                    requiredValue = required,
                    progressValue = 0L,
                    rewardEmbers = reward,
                    status = QuestStatus.ACTIVE.name
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deliverFetchQuestItem(
        quest: ProceduralQuest,
        ownedItem: InventoryItem
    ): Result<Unit> {
        var docPath = "users/unauthenticated/quests/${quest.id}"
        return try {
            val uid = requireUserId()
            require(quest.objectiveEnum() == QuestObjectiveType.FETCH_ITEM) { "Not a fetch quest." }
            require(quest.statusEnum() == QuestStatus.ACTIVE) { "Quest is not active." }
            require(ownedItem.itemKey == quest.targetBossId && ownedItem.quantity > 0L) {
                "Required item not in satchel."
            }

            val remainingNeeded = (quest.requiredValue - quest.progressValue).coerceAtLeast(1L)
            val deliveredCount = minOf(ownedItem.quantity, remainingNeeded)
            val nextInventoryQty = (ownedItem.quantity - deliveredCount).coerceAtLeast(0L)
            val itemRef = db.collection("users").document(uid).collection("inventory").document(ownedItem.itemKey)
            val nextProgress = (quest.progressValue + deliveredCount).coerceAtMost(quest.requiredValue)
            val nextStatus = if (nextProgress >= quest.requiredValue) QuestStatus.COMPLETED.name else QuestStatus.ACTIVE.name
            val questRef = db.collection("users").document(uid).collection("quests").document(quest.id)
            docPath = questRef.path

            db.runBatch { batch ->
                if (nextInventoryQty == 0L) {
                    batch.delete(itemRef)
                } else {
                    batch.update(
                        itemRef,
                        mapOf(
                            "quantity" to nextInventoryQty,
                            "avgPurchasePrice" to ownedItem.avgPurchasePrice.coerceIn(1L, 100000L),
                            "marketDemandIndex" to ownedItem.marketDemandIndex.coerceIn(50L, 200L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.update(
                    questRef,
                    mapOf(
                        "progressValue" to nextProgress,
                        "status" to nextStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateQuestStatus(
        questId: String,
        status: QuestStatus,
        progressValue: Long? = null
    ): Result<Unit> {
        var docPath = "users/unauthenticated/quests/$questId"
        return try {
            val uid = requireUserId()
            require(questId.isNotBlank()) { "Quest ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("quests").document(questId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (progressValue != null) {
                updates["progressValue"] = progressValue.coerceIn(0L, 50L)
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun advanceQuestsAfterCombat(
        quests: List<ProceduralQuest>,
        bossId: String,
        victory: Boolean,
        peakCombo: Int,
        staggersLanded: Int,
        parriesLanded: Int = 0
    ): Result<Unit> {
        var docPath = "users/unauthenticated/quests"
        return try {
            val uid = requireUserId()
            val pendingUpdates = mutableListOf<Triple<String, Long, String>>()
            for (quest in quests) {
                if (quest.statusEnum() != QuestStatus.ACTIVE) continue
                if (quest.objectiveEnum().isFetchTask()) continue
                if (quest.targetBossId != bossId) continue

                val nextProgress = when (quest.objectiveEnum()) {
                    QuestObjectiveType.SLAY_BOSS -> {
                        if (victory) (quest.progressValue + 1L).coerceAtMost(quest.requiredValue) else quest.progressValue
                    }
                    QuestObjectiveType.COMBO_MASTERY -> {
                        if (peakCombo >= quest.requiredValue.toInt()) {
                            quest.requiredValue
                        } else if (peakCombo >= 2) {
                            maxOf(quest.progressValue, peakCombo.toLong()).coerceAtMost(quest.requiredValue)
                        } else {
                            quest.progressValue
                        }
                    }
                    QuestObjectiveType.IRON_PARRY -> {
                        val combined = (staggersLanded + parriesLanded).coerceAtLeast(0).toLong()
                        (quest.progressValue + combined).coerceAtMost(quest.requiredValue)
                    }
                    QuestObjectiveType.FETCH_ITEM -> quest.progressValue
                }
                if (nextProgress <= quest.progressValue) continue

                val nextStatus = if (nextProgress >= quest.requiredValue) QuestStatus.COMPLETED.name else QuestStatus.ACTIVE.name
                pendingUpdates.add(Triple(quest.id, nextProgress, nextStatus))
            }

            if (pendingUpdates.isNotEmpty()) {
                val questsCollection = db.collection("users").document(uid).collection("quests")
                docPath = questsCollection.path
                db.runBatch { batch ->
                    pendingUpdates.forEach { (questId, nextProgress, nextStatus) ->
                        batch.update(
                            questsCollection.document(questId),
                            mapOf(
                                "progressValue" to nextProgress,
                                "status" to nextStatus,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimQuestReward(profile: UserProfile, quest: ProceduralQuest): Result<Unit> {
        var docPath = "users/unauthenticated/quests/${quest.id}"
        return try {
            val uid = requireUserId()
            require(quest.statusEnum() == QuestStatus.COMPLETED) { "Quest not ready to claim." }
            val questRef = db.collection("users").document(uid).collection("quests").document(quest.id)
            val userRef = db.collection("users").document(uid)
            docPath = questRef.path

            db.runBatch { batch ->
                batch.update(
                    questRef,
                    mapOf(
                        "status" to QuestStatus.CLAIMED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    userRef,
                    mapOf(
                        "embers" to (profile.embers + quest.rewardEmbers).coerceIn(0L, 100000000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteQuest(questId: String): Result<Unit> {
        var docPath = "users/unauthenticated/quests/$questId"
        return try {
            val uid = requireUserId()
            require(questId.isNotBlank()) { "Quest ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("quests").document(questId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Cloud Progression Sync (Save & Load Skill Points, Skills & Active Quests)
    // =========================================================================

    fun observeCloudSyncSnapshot(userId: String): Flow<CloudSyncRecord?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid/cloud_sync/$CLOUD_SYNC_DOC_ID"
        emitAll(
            db.collection("users").document(uid)
                .collection("cloud_sync").document(CLOUD_SYNC_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(CloudSyncRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePlayerProgression(
        profile: UserProfile,
        quests: List<ProceduralQuest>
    ): Result<CloudProgressionSnapshot> {
        var docPath = "users/unauthenticated/cloud_sync/$CLOUD_SYNC_DOC_ID"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val syncRef = userRef.collection("cloud_sync").document(CLOUD_SYNC_DOC_ID)
            val questsCollection = userRef.collection("quests")
            docPath = syncRef.path

            val sanitizedSkills = profile.unlockedSkills
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && it.length <= 64 }
                .distinct()
                .take(30)
                .toList()
            val sanitizedBosses = profile.defeatedBosses
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && it.length <= 64 }
                .distinct()
                .take(20)
                .toList()
            val sanitizedLevel = profile.level.coerceIn(1L, 999L)
            val sanitizedEmbers = profile.embers.coerceIn(0L, 100000000L)
            val sanitizedSkillPoints = profile.skillPoints.coerceIn(0L, 999L)
            val sanitizedWeaponLevel = profile.weaponLevel.coerceIn(0L, 10L)
            val sanitizedArmorLevel = profile.armorLevel.coerceIn(0L, 10L)
            val sanitizedHealthBonus = profile.maxHealthBonus.coerceIn(0L, 5000L)
            val sanitizedStaminaBonus = profile.maxStaminaBonus.coerceIn(0L, 1000L)
            val sanitizedBestCombo = profile.bestCombo.coerceIn(1L, 999L)
            val sanitizedKills = profile.totalBossKills.coerceIn(0L, 100000L)
            val sanitizedName = profile.knightName.trim().take(24).ifBlank { "Ashen Wanderer" }

            val activeQuestSnapshots = CloudProgressionMapper.extractActiveQuestSnapshots(quests)
            val activeQuestMaps = activeQuestSnapshots.map { it.toFirestoreMap() }

            val userSnap = userRef.get().await()
            val syncSnap = syncRef.get().await()

            db.runBatch { batch ->
                if (!userSnap.exists()) {
                    batch.set(
                        userRef,
                        mapOf(
                            "userId" to uid,
                            "knightName" to sanitizedName,
                            "originClass" to profile.originEnum().name,
                            "weaponType" to profile.weaponEnum().name,
                            "armorColorHex" to profile.armorColorHex.take(9).ifBlank { "#3A3644" },
                            "level" to sanitizedLevel,
                            "embers" to sanitizedEmbers,
                            "skillPoints" to sanitizedSkillPoints,
                            "weaponLevel" to sanitizedWeaponLevel,
                            "armorLevel" to sanitizedArmorLevel,
                            "maxHealthBonus" to sanitizedHealthBonus,
                            "maxStaminaBonus" to sanitizedStaminaBonus,
                            "unlockedSkills" to sanitizedSkills,
                            "defeatedBosses" to sanitizedBosses,
                            "bestCombo" to sanitizedBestCombo,
                            "totalBossKills" to sanitizedKills,
                            "preferredWeather" to profile.preferredWeatherEnum().name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.update(
                        userRef,
                        mapOf(
                            "level" to sanitizedLevel,
                            "embers" to sanitizedEmbers,
                            "skillPoints" to sanitizedSkillPoints,
                            "weaponLevel" to sanitizedWeaponLevel,
                            "armorLevel" to sanitizedArmorLevel,
                            "maxHealthBonus" to sanitizedHealthBonus,
                            "maxStaminaBonus" to sanitizedStaminaBonus,
                            "unlockedSkills" to sanitizedSkills,
                            "defeatedBosses" to sanitizedBosses,
                            "bestCombo" to sanitizedBestCombo,
                            "totalBossKills" to sanitizedKills,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                quests.asSequence()
                    .filter { it.id.isNotBlank() && it.statusEnum() != QuestStatus.CLAIMED }
                    .take(30)
                    .forEach { quest ->
                        val questRef = questsCollection.document(quest.id)
                        val clampedProgress = quest.progressValue.coerceIn(0L, 50L)
                        val statusName = quest.statusEnum().name
                        if (quest.createdAt != null) {
                            batch.update(
                                questRef,
                                mapOf(
                                    "progressValue" to clampedProgress,
                                    "status" to statusName,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else if (quest.statusEnum() == QuestStatus.AVAILABLE || quest.statusEnum() == QuestStatus.ACTIVE) {
                            batch.set(
                                questRef,
                                mapOf(
                                    "userId" to uid,
                                    "title" to quest.title.trim().take(80).ifBlank { "Ashen Contract" },
                                    "region" to quest.region.trim().take(40).ifBlank { "Ashfall Keep" },
                                    "weather" to quest.weatherEnum().name,
                                    "targetBossId" to quest.targetBossId.trim().take(40).ifBlank { "vaelor_warden" },
                                    "objectiveType" to quest.objectiveEnum().name,
                                    "requiredValue" to quest.requiredValue.coerceIn(1L, 50L),
                                    "progressValue" to clampedProgress,
                                    "rewardEmbers" to quest.rewardEmbers.coerceIn(10L, 50000L),
                                    "status" to statusName,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }

                if (!syncSnap.exists()) {
                    batch.set(
                        syncRef,
                        mapOf(
                            "userId" to uid,
                            "level" to sanitizedLevel,
                            "embers" to sanitizedEmbers,
                            "skillPoints" to sanitizedSkillPoints,
                            "unlockedSkills" to sanitizedSkills,
                            "activeQuestCount" to activeQuestMaps.size.toLong(),
                            "activeQuestStates" to activeQuestMaps,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.update(
                        syncRef,
                        mapOf(
                            "level" to sanitizedLevel,
                            "embers" to sanitizedEmbers,
                            "skillPoints" to sanitizedSkillPoints,
                            "unlockedSkills" to sanitizedSkills,
                            "activeQuestCount" to activeQuestMaps.size.toLong(),
                            "activeQuestStates" to activeQuestMaps,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            val syncedProfile = profile.copy(
                id = uid,
                userId = uid,
                knightName = sanitizedName,
                level = sanitizedLevel,
                embers = sanitizedEmbers,
                skillPoints = sanitizedSkillPoints,
                weaponLevel = sanitizedWeaponLevel,
                armorLevel = sanitizedArmorLevel,
                maxHealthBonus = sanitizedHealthBonus,
                maxStaminaBonus = sanitizedStaminaBonus,
                unlockedSkills = sanitizedSkills,
                defeatedBosses = sanitizedBosses,
                bestCombo = sanitizedBestCombo,
                totalBossKills = sanitizedKills
            )

            Result.success(
                CloudProgressionSnapshot(
                    userId = uid,
                    profile = syncedProfile,
                    skillPoints = sanitizedSkillPoints,
                    unlockedSkills = sanitizedSkills,
                    quests = quests,
                    activeQuestStates = activeQuestSnapshots,
                    syncedAtMillis = System.currentTimeMillis(),
                    loadedFromServer = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun loadPlayerProgression(
        userId: String,
        source: Source = Source.SERVER
    ): Result<CloudProgressionSnapshot> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            val userRef = db.collection("users").document(uid)
            val questsRef = userRef.collection("quests")
            val syncRef = userRef.collection("cloud_sync").document(CLOUD_SYNC_DOC_ID)

            docPath = userRef.path
            val userSnap = userRef.get(source).await()
            val loadedProfile = userSnap.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            docPath = questsRef.path
            val questsSnap = questsRef.get(source).await()
            val loadedQuests = questsSnap
                .toObjects(ProceduralQuest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedWith(
                    compareBy<ProceduralQuest>(
                        { questSortPriority(it.statusEnum()) },
                        { -(it.createdAt?.toDate()?.time ?: Long.MAX_VALUE) },
                        { it.id }
                    )
                )

            docPath = syncRef.path
            val syncSnap = syncRef.get(source).await()
            val syncRecord = syncSnap.toObject(
                CloudSyncRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            Result.success(
                CloudProgressionMapper.reconcileLoadedProgression(
                    uid = uid,
                    profile = loadedProfile,
                    quests = loadedQuests,
                    syncRecord = syncRecord,
                    loadedFromServer = source == Source.SERVER
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    private fun questSortPriority(status: QuestStatus): Int = when (status) {
        QuestStatus.COMPLETED -> 0
        QuestStatus.ACTIVE -> 1
        QuestStatus.AVAILABLE -> 2
        QuestStatus.CLAIMED -> 3
    }

    companion object {
        const val CLOUD_SYNC_DOC_ID = "primary"
    }
}
