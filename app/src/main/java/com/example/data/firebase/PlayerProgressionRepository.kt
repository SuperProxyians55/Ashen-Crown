package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.OriginClass
import com.example.data.model.PreferredWeather
import com.example.data.model.SkillNode
import com.example.data.model.UserProfile
import com.example.data.model.WeaponType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Coroutine-based Firestore repository managing CRUD operations for player character
 * progression, customization, forge upgrades, and skill tree unlocks.
 */
class PlayerProgressionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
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

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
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

    suspend fun getProfile(userId: String): Result<UserProfile?> {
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

    suspend fun createOrInitializeProfile(defaultDisplayName: String?): Result<Unit> {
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
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            require(node.id !in profile.unlockedSkills) { "Skill already unlocked." }
            require(node.prerequisiteId == null || node.prerequisiteId in profile.unlockedSkills) {
                "Prerequisite skill required."
            }
            require(profile.skillPoints >= node.costPoints) { "Not enough Skill Points." }
            require(profile.unlockedSkills.size < 30) { "Skill cap reached." }

            val updatedSkills = profile.unlockedSkills + node.id
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "level" to profile.level,
                    "embers" to profile.embers,
                    "skillPoints" to (profile.skillPoints - node.costPoints).coerceAtLeast(0L),
                    "weaponLevel" to profile.weaponLevel,
                    "armorLevel" to profile.armorLevel,
                    "maxHealthBonus" to profile.maxHealthBonus,
                    "maxStaminaBonus" to profile.maxStaminaBonus,
                    "unlockedSkills" to updatedSkills,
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

    suspend fun updateEmbersBalance(newEmbers: Long): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "embers" to newEmbers.coerceIn(0L, 100000000L),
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

    suspend fun deleteProfile(userId: String): Result<Unit> {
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
}
