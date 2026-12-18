package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CourierDailyStat
import com.example.model.LeaderboardEntry
import com.example.util.LeaderboardSnapshot
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class LeaderboardRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Sıralamayı görmek için Google hesabınızla giriş yapmalısınız.")
    }

    fun observeLeaderboard(limit: Long = 100L): Flow<List<LeaderboardEntry>> = flow {
        val activeUid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("totalIncome", 0.0)
                .orderBy("totalIncome", Query.Direction.DESCENDING)
                .limit(limit)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    fun observeCourierDailyStats(
        targetUserId: String,
        limit: Long = 120L,
    ): Flow<List<CourierDailyStat>> = flow {
        val activeUid = requireUserId()
        require(targetUserId.isNotBlank()) { "Kurye kimliği boş olamaz." }
        val path = "leaderboard/$targetUserId/daily_stats"
        emitAll(
            db.collection("leaderboard")
                .document(targetUserId)
                .collection("daily_stats")
                .whereGreaterThan("dayEpochMs", 0L)
                .orderBy("dayEpochMs", Query.Direction.DESCENDING)
                .limit(limit)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CourierDailyStat::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    suspend fun syncMyStats(
        displayName: String,
        snapshot: LeaderboardSnapshot,
        dailyStats: List<CourierDailyStat>,
    ): Result<Unit> {
        var docPath = "leaderboard/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Kurye" }.take(40)
            val docRef = db.collection("leaderboard").document(uid)
            val dailyCol = docRef.collection("daily_stats")
            docPath = docRef.path

            val entry = LeaderboardEntry(
                userId = uid,
                displayName = cleanName,
                totalIncome = snapshot.totalIncome.coerceIn(0.0, 100_000_000.0),
                weeklyIncome = snapshot.weeklyIncome.coerceIn(0.0, 100_000_000.0),
                monthlyIncome = snapshot.monthlyIncome.coerceIn(0.0, 100_000_000.0),
                totalExpense = snapshot.totalExpense.coerceIn(0.0, 100_000_000.0),
                netProfit = snapshot.netProfit.coerceIn(-100_000_000.0, 100_000_000.0),
                totalPackages = snapshot.totalPackages.coerceIn(0L, 1_000_000L),
            )

            val existingParent = docRef.get().await()
            val existingDailySnapshot = dailyCol.whereGreaterThan("dayEpochMs", 0L).get().await()
            val existingDailyMap = existingDailySnapshot.documents.associate { doc ->
                doc.id to doc.toObject(CourierDailyStat::class.java)
            }
            val desiredDailyMap = dailyStats
                .filter { it.dayKey.isNotBlank() && it.dayEpochMs > 0L }
                .associateBy { it.dayKey }

            val pendingOps = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()

            if (!existingParent.exists()) {
                pendingOps.add { batch -> batch.set(docRef, entry.toCreateMap(uid)) }
            } else {
                val parsedParent = existingParent.toObject(LeaderboardEntry::class.java)
                if (parsedParent == null || !snapshot.matches(parsedParent) || parsedParent.displayName != cleanName) {
                    pendingOps.add { batch -> batch.update(docRef, entry.toUpdateMap()) }
                }
            }

            for ((dayKey, desired) in desiredDailyMap) {
                val existingStat = existingDailyMap[dayKey]
                val statRef = dailyCol.document(dayKey)
                if (existingStat == null) {
                    pendingOps.add { batch -> batch.set(statRef, desired.toCreateMap(uid)) }
                } else {
                    val changed = existingStat.dayEpochMs != desired.dayEpochMs ||
                        abs(existingStat.income - desired.income) >= 0.01 ||
                        existingStat.packageCount != desired.packageCount ||
                        existingStat.entryCount != desired.entryCount
                    if (changed) {
                        pendingOps.add { batch -> batch.update(statRef, desired.toUpdateMap()) }
                    }
                }
            }

            for (existingKey in existingDailyMap.keys) {
                if (existingKey !in desiredDailyMap) {
                    val staleRef = dailyCol.document(existingKey)
                    pendingOps.add { batch -> batch.delete(staleRef) }
                }
            }

            if (pendingOps.isEmpty()) {
                return Result.success(Unit)
            }

            pendingOps.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(
        newDisplayName: String,
        fallbackSnapshot: LeaderboardSnapshot,
    ): Result<Unit> {
        var docPath = "leaderboard/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = newDisplayName.trim()
            require(cleanName.length in 1..40) {
                "Görünen ad 1 ile 40 karakter arasında olmalıdır."
            }
            val docRef = db.collection("leaderboard").document(uid)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val entry = LeaderboardEntry(
                    userId = uid,
                    displayName = cleanName,
                    totalIncome = fallbackSnapshot.totalIncome,
                    weeklyIncome = fallbackSnapshot.weeklyIncome,
                    monthlyIncome = fallbackSnapshot.monthlyIncome,
                    totalExpense = fallbackSnapshot.totalExpense,
                    netProfit = fallbackSnapshot.netProfit,
                    totalPackages = fallbackSnapshot.totalPackages,
                )
                docRef.set(entry.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private companion object {
        const val MAX_BATCH_OPS = 450
    }
}
