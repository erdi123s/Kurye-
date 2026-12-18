package com.example.data

import android.content.Context
import com.example.R
import com.example.model.EntryCategory
import com.example.model.EntryType
import com.example.model.LedgerEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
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

class CourierLedgerRepository(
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
            ?: throw IllegalStateException("Devam etmek için Google hesabınızla giriş yapmalısınız.")
    }

    fun observeEntries(userId: String): Flow<List<LedgerEntry>> = flow {
        val activeUid = requireUserId()
        check(activeUid == userId) { "Oturum değişti; başka kullanıcı verisine erişilemez." }
        val path = "users/$userId/ledger_entries"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("ledger_entries")
                .orderBy("entryDateEpochMs", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    suspend fun addEntry(entry: LedgerEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ledger_entries"
        return try {
            val uid = requireUserId()
            validateEntry(entry)
            val docRef = db.collection("users")
                .document(uid)
                .collection("ledger_entries")
                .document()
            docPath = docRef.path
            docRef.set(entry.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateEntry(entry: LedgerEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ledger_entries/${entry.id}"
        return try {
            val uid = requireUserId()
            require(entry.id.isNotBlank()) { "Güncellenecek kayıt kimliği boş olamaz." }
            validateEntry(entry)
            val docRef = db.collection("users")
                .document(uid)
                .collection("ledger_entries")
                .document(entry.id)
            docPath = docRef.path
            docRef.update(entry.toUpdateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEntry(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ledger_entries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Silinecek kayıt kimliği boş olamaz." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("ledger_entries")
                .document(entryId)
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

    suspend fun deleteAllUserData(userId: String): Result<Unit> {
        var currentPath = "users/$userId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == userId) { "Oturum değişti; başka kullanıcı verisi silinemez." }

            // 1. Delete daily_stats (aligned with allow list rule: dayEpochMs > 0)
            currentPath = "leaderboard/$userId/daily_stats"
            val dailyDocs = db.collection("leaderboard")
                .document(userId)
                .collection("daily_stats")
                .whereGreaterThan("dayEpochMs", 0L)
                .get()
                .await()
            dailyDocs.documents.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            // 2. Delete leaderboard summary doc
            currentPath = "leaderboard/$userId"
            db.collection("leaderboard").document(userId).delete().await()

            // 3. Delete all user ledger entries
            currentPath = "users/$userId/ledger_entries"
            val ledgerDocs = db.collection("users")
                .document(userId)
                .collection("ledger_entries")
                .get()
                .await()
            ledgerDocs.documents.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            // 4. Delete user directory entry
            currentPath = "user_directory/$userId"
            db.collection("user_directory").document(userId).delete().await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, currentPath)
            Result.failure(e)
        }
    }

    private fun validateEntry(entry: LedgerEntry) {
        val type = EntryType.fromRaw(entry.type)
        val category = EntryCategory.fromRaw(entry.category)
        require(category.entryType == type) {
            "Kategori (${category.labelTr}) kayıt türü (${type.labelTr}) ile uyuşmuyor."
        }
        require(entry.amount > 0.0 && entry.amount <= 1_000_000.0) {
            "Tutar 0 TL'den büyük ve 1.000.000 TL'den küçük olmalıdır."
        }
        require(entry.entryDateEpochMs > 0L) {
            "Geçerli bir tarih seçilmelidir."
        }
        require(entry.packageCount in 0L..10_000L) {
            "Paket sayısı 0 ile 10.000 arasında olmalıdır."
        }
        require(entry.odometerKm in 0L..2_000_000L) {
            "Kilometre bilgisi 0 ile 2.000.000 km arasında olmalıdır."
        }
        require(entry.fuelLiters in 0.0..500.0) {
            "Yakıt miktarı 0 ile 500 litre arasında olmalıdır."
        }
        require(entry.nextServiceKm in 0L..2_000_000L) {
            "Sonraki bakım kilometresi 0 ile 2.000.000 km arasında olmalıdır."
        }
    }

    private companion object {
        const val MAX_BATCH_OPS = 450
    }
}
