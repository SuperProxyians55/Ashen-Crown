package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.BeaconStatus
import com.example.data.model.CoopBeacon
import com.example.data.model.UserProfile
import com.example.data.model.WeatherType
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
import java.util.UUID

/**
 * Coroutine-based Firestore repository for shared Co-op Summon Beacons.
 */
class AshenRepository(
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

    fun observeOpenBeacons(): Flow<List<CoopBeacon>> = flow {
        val uid = requireUserId()
        val path = "coop_beacons"
        emitAll(
            db.collection("coop_beacons")
                .whereEqualTo("status", BeaconStatus.OPEN.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CoopBeacon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeMyBeacons(userId: String): Flow<List<CoopBeacon>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "coop_beacons"
        emitAll(
            db.collection("coop_beacons")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CoopBeacon::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun postCoopBeacon(
        profile: UserProfile,
        bossId: String,
        weather: WeatherType
    ): Result<Unit> {
        var docPath = "coop_beacons"
        return try {
            val uid = requireUserId()
            val beaconId = "beacon_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            val docRef = db.collection("coop_beacons").document(beaconId)
            docPath = docRef.path
            val payload = mapOf(
                "hostId" to uid,
                "hostName" to profile.knightName.take(24).ifBlank { "Ashen Wanderer" },
                "originClass" to profile.originClass,
                "weaponType" to profile.weaponType,
                "level" to profile.level.coerceIn(1L, 999L),
                "bossId" to bossId,
                "weather" to weather.name,
                "status" to BeaconStatus.OPEN.name,
                "allyId" to null,
                "allyName" to null,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinCoopBeacon(beacon: CoopBeacon, allyProfile: UserProfile): Result<Unit> {
        var docPath = "coop_beacons/${beacon.id}"
        return try {
            val uid = requireUserId()
            require(beacon.id.isNotBlank()) { "Invalid beacon ID." }
            require(beacon.hostId != uid) { "Cannot join your own summon sign." }
            require(beacon.statusEnum() == BeaconStatus.OPEN) { "Beacon is no longer open." }
            val docRef = db.collection("coop_beacons").document(beacon.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to BeaconStatus.SUMMONED.name,
                    "allyId" to uid,
                    "allyName" to allyProfile.knightName.take(24).ifBlank { "Phantom Ally" },
                    "memberUids" to listOf(beacon.hostId, uid),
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

    suspend fun updateBeaconStatus(beacon: CoopBeacon, newStatus: BeaconStatus): Result<Unit> {
        var docPath = "coop_beacons/${beacon.id}"
        return try {
            requireUserId()
            require(beacon.id.isNotBlank()) { "Invalid beacon ID." }
            require(newStatus == BeaconStatus.COMPLETED || newStatus == BeaconStatus.DISMISSED) {
                "Unsupported status transition."
            }
            val docRef = db.collection("coop_beacons").document(beacon.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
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
}
