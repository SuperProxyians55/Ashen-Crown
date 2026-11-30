package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.InventoryItem
import com.example.data.model.MarketCatalogItem
import com.example.data.model.UserProfile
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
 * Coroutine-based Firestore repository managing asynchronous CRUD operations for
 * player inventory items and reactive world economy trades.
 */
class InventoryRepository(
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
}
