package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AlertConditionType
import com.example.data.model.AlertStatus
import com.example.data.model.PortfolioHolding
import com.example.data.model.StockAlert
import com.example.data.model.WatchlistItem
import com.example.data.remote.NseUniverse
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

class UserPortfolioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val MAX_PORTFOLIO_HOLDINGS = 25
    }

    private fun requireUserId(expectedUserId: String): String {
        val currentUid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your watchlist and alerts.")
        check(currentUid == expectedUserId) {
            "Signed-in account changed; refusing cross-user write."
        }
        return currentUid
    }

    fun observeWatchlist(userId: String): Flow<List<WatchlistItem>> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "users/$userId/watchlist"
        emitAll(
            db.collection("users").document(userId).collection("watchlist")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchlistItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.symbol }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAlerts(userId: String): Flow<List<StockAlert>> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "users/$userId/alerts"
        emitAll(
            db.collection("users").document(userId).collection("alerts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StockAlert::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeHoldings(userId: String): Flow<List<PortfolioHolding>> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "users/$userId/holdings"
        emitAll(
            db.collection("users").document(userId).collection("holdings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PortfolioHolding::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.symbol }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addToWatchlist(
        userId: String,
        symbol: String,
        displayName: String,
        sector: String,
        notes: String = ""
    ): Result<Unit> {
        val docId = NseUniverse.sanitizeFirestoreDocId(symbol)
        val path = "users/$userId/watchlist/$docId"
        return try {
            val uid = requireUserId(userId)
            val cleanSym = symbol.trim().take(32)
            val cleanName = displayName.trim().take(120)
            require(cleanSym.isNotBlank() && cleanName.isNotBlank()) {
                "Symbol and company name are required."
            }
            val cleanSector = sector.trim().ifBlank { "NSE" }.take(64)
            val cleanNotes = notes.trim().take(500)
            val payload = mapOf(
                "userId" to uid,
                "symbol" to cleanSym,
                "displayName" to cleanName,
                "sector" to cleanSector,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("watchlist").document(docId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWatchlistNotes(
        userId: String,
        docId: String,
        notes: String
    ): Result<Unit> {
        val path = "users/$userId/watchlist/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank()) { "Watchlist document ID required" }
            db.collection("users").document(uid).collection("watchlist").document(docId)
                .update(
                    mapOf(
                        "notes" to notes.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFromWatchlist(userId: String, docId: String): Result<Unit> {
        val path = "users/$userId/watchlist/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank()) { "Watchlist document ID required" }
            db.collection("users").document(uid).collection("watchlist").document(docId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createAlert(
        userId: String,
        symbol: String,
        displayName: String,
        conditionType: AlertConditionType,
        targetValue: Double,
        note: String = ""
    ): Result<Unit> {
        var path = "users/$userId/alerts"
        return try {
            val uid = requireUserId(userId)
            val cleanSym = symbol.trim().take(32)
            val cleanName = displayName.trim().take(120)
            require(cleanSym.isNotBlank() && cleanName.isNotBlank()) {
                "Symbol and company name are required."
            }
            require(targetValue >= 0.0 && targetValue <= 10_000_000.0) {
                "Target value must be between 0 and 10,000,000."
            }
            val docRef = db.collection("users").document(uid).collection("alerts").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "symbol" to cleanSym,
                "displayName" to cleanName,
                "conditionType" to conditionType.name,
                "targetValue" to targetValue,
                "status" to AlertStatus.ACTIVE.name,
                "note" to note.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAlert(
        userId: String,
        alertId: String,
        conditionType: AlertConditionType,
        targetValue: Double,
        status: AlertStatus,
        note: String = ""
    ): Result<Unit> {
        val path = "users/$userId/alerts/$alertId"
        return try {
            val uid = requireUserId(userId)
            require(alertId.isNotBlank()) { "Alert ID is required" }
            require(targetValue >= 0.0 && targetValue <= 10_000_000.0) {
                "Target value must be between 0 and 10,000,000."
            }
            db.collection("users").document(uid).collection("alerts").document(alertId)
                .update(
                    mapOf(
                        "conditionType" to conditionType.name,
                        "targetValue" to targetValue,
                        "status" to status.name,
                        "note" to note.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAlertTriggered(
        userId: String,
        alertId: String,
        triggeredPrice: Double
    ): Result<Unit> {
        val path = "users/$userId/alerts/$alertId"
        return try {
            val uid = requireUserId(userId)
            require(alertId.isNotBlank()) { "Alert ID is required" }
            db.collection("users").document(uid).collection("alerts").document(alertId)
                .update(
                    mapOf(
                        "status" to AlertStatus.TRIGGERED.name,
                        "triggeredPrice" to triggeredPrice.coerceIn(0.0, 10_000_000.0),
                        "triggeredAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(userId: String, alertId: String): Result<Unit> {
        val path = "users/$userId/alerts/$alertId"
        return try {
            val uid = requireUserId(userId)
            require(alertId.isNotBlank()) { "Alert ID is required" }
            db.collection("users").document(uid).collection("alerts").document(alertId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertHolding(
        userId: String,
        symbol: String,
        displayName: String,
        sector: String,
        quantity: Double,
        avgBuyPrice: Double
    ): Result<Unit> {
        val docId = NseUniverse.sanitizeFirestoreDocId(symbol)
        val path = "users/$userId/holdings/$docId"
        return try {
            val uid = requireUserId(userId)
            val cleanSym = symbol.trim().take(32)
            val cleanName = displayName.trim().take(120)
            require(cleanSym.isNotBlank() && cleanName.isNotBlank()) {
                "Stock symbol and name are required."
            }
            require(quantity > 0.0 && quantity <= 100_000_000.0) {
                "Quantity must be greater than 0."
            }
            require(avgBuyPrice >= 0.0 && avgBuyPrice <= 10_000_000.0) {
                "Average buy price must be greater than 0."
            }
            val cleanSector = sector.trim().ifBlank { "NSE" }.take(64)
            val holdingsCollection = db.collection("users").document(uid).collection("holdings")
            val docRef = holdingsCollection.document(docId)
            val existingSnapshot = docRef.get().await()

            if (existingSnapshot.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "sector" to cleanSector,
                        "quantity" to quantity,
                        "avgBuyPrice" to avgBuyPrice,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val countSnapshot = holdingsCollection.get().await()
                if (countSnapshot.size() >= MAX_PORTFOLIO_HOLDINGS) {
                    return Result.failure(
                        IllegalStateException("Portfolio limit reached: maximum $MAX_PORTFOLIO_HOLDINGS stocks allowed.")
                    )
                }
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "symbol" to cleanSym,
                        "displayName" to cleanName,
                        "sector" to cleanSector,
                        "quantity" to quantity,
                        "avgBuyPrice" to avgBuyPrice,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHolding(userId: String, docId: String): Result<Unit> {
        val path = "users/$userId/holdings/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank()) { "Holding document ID required" }
            db.collection("users").document(uid).collection("holdings").document(docId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
