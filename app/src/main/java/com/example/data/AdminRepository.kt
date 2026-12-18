package com.example.data

import com.example.model.BannedUserRecord
import com.example.model.LeaderboardEntry
import com.example.model.UserDirectoryEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

object AdminConfig {
    const val ADMIN_EMAIL = "erdi123s@gmail.com"

    fun isVerifiedAdmin(user: FirebaseUser?): Boolean {
        if (user == null) return false
        return user.isEmailVerified &&
            user.email.equals(ADMIN_EMAIL, ignoreCase = true)
    }
}

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireSignedInUid(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Oturum açmanız gerekiyor.")
    }

    private fun requireVerifiedAdmin(): FirebaseUser {
        val user = auth.currentUser
            ?: throw IllegalStateException("Yönetici işlemi için giriş yapmalısınız.")
        if (!AdminConfig.isVerifiedAdmin(user)) {
            throw SecurityException("Bu işlem yalnızca yetkili yönetici hesabı tarafından yapılabilir.")
        }
        return user
    }

    fun observeBanStatus(userId: String): Flow<BannedUserRecord?> = flow {
        val activeUid = requireSignedInUid()
        if (activeUid != userId && !AdminConfig.isVerifiedAdmin(auth.currentUser)) {
            throw SecurityException("Bu engelleme durumuna erişim yetkiniz yok.")
        }
        val path = "banned_users/$userId"
        emitAll(
            db.collection("banned_users")
                .document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            BannedUserRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    suspend fun registerUserDirectory(
        displayName: String,
        email: String,
    ): Result<Unit> {
        var docPath = "user_directory/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireSignedInUid()
            val docRef = db.collection("user_directory").document(uid)
            docPath = docRef.path
            val cleanName = displayName.trim().ifBlank { "Kurye" }.take(40)
            val cleanEmail = email.trim().take(120)

            val existing = docRef.get().await()
            val record = UserDirectoryEntry(
                userId = uid,
                displayName = cleanName,
                email = cleanEmail,
            )
            if (existing.exists()) {
                val parsed = existing.toObject(UserDirectoryEntry::class.java)
                if (parsed == null || parsed.displayName != cleanName || parsed.email != cleanEmail) {
                    docRef.update(record.toUpdateMap()).await()
                }
            } else {
                docRef.set(record.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeDirectoryUsers(): Flow<List<UserDirectoryEntry>> = flow {
        requireVerifiedAdmin()
        val path = "user_directory"
        emitAll(
            db.collection(path)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserDirectoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    fun observeBannedUsers(): Flow<List<BannedUserRecord>> = flow {
        requireVerifiedAdmin()
        val path = "banned_users"
        emitAll(
            db.collection(path)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BannedUserRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    suspend fun banUser(
        targetUserId: String,
        displayName: String,
        reason: String,
        removeFromLeaderboard: Boolean = true,
    ): Result<Unit> {
        var docPath = "banned_users/$targetUserId"
        return try {
            val admin = requireVerifiedAdmin()
            require(targetUserId.isNotBlank()) { "Kullanıcı kimliği boş olamaz." }
            require(targetUserId != admin.uid) { "Yönetici kendi hesabını engelleyemez." }

            val banRef = db.collection("banned_users").document(targetUserId)
            docPath = banRef.path
            val record = BannedUserRecord(
                userId = targetUserId,
                displayName = displayName.trim().ifBlank { "Kurye" }.take(40),
                reason = reason.trim().take(200),
                bannedByEmail = AdminConfig.ADMIN_EMAIL,
            )

            val existing = banRef.get().await()
            if (existing.exists()) {
                banRef.update(
                    mapOf(
                        "displayName" to record.displayName,
                        "reason" to record.reason,
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                banRef.set(record.toCreateMap(AdminConfig.ADMIN_EMAIL)).await()
            }

            if (removeFromLeaderboard) {
                deleteLeaderboardDocs(targetUserId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unbanUser(targetUserId: String): Result<Unit> {
        val docPath = "banned_users/$targetUserId"
        return try {
            requireVerifiedAdmin()
            require(targetUserId.isNotBlank()) { "Kullanıcı kimliği boş olamaz." }
            db.collection("banned_users").document(targetUserId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccountData(
        targetUserId: String,
        alsoBanUser: Boolean,
        banDisplayName: String,
    ): Result<Unit> {
        val docPath = "users/$targetUserId"
        return try {
            val admin = requireVerifiedAdmin()
            require(targetUserId.isNotBlank()) { "Kullanıcı kimliği boş olamaz." }
            require(targetUserId != admin.uid) { "Yönetici kendi verilerini bu panelden silemez." }

            // 1. Delete leaderboard & daily_stats
            deleteLeaderboardDocs(targetUserId)

            // 2. Delete user's ledger entries
            val ledgerDocs = db.collection("users")
                .document(targetUserId)
                .collection("ledger_entries")
                .get()
                .await()
            ledgerDocs.documents.chunked(MAX_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            // 3. Delete directory entry
            db.collection("user_directory").document(targetUserId).delete().await()

            // 4. Optionally ban user so they cannot return
            if (alsoBanUser) {
                banUser(
                    targetUserId = targetUserId,
                    displayName = banDisplayName,
                    reason = "Hesap ve kayıtlar yönetici tarafından silindi.",
                    removeFromLeaderboard = false,
                ).getOrThrow()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun deleteLeaderboardDocs(targetUserId: String) {
        val dailyDocs = db.collection("leaderboard")
            .document(targetUserId)
            .collection("daily_stats")
            .whereGreaterThan("dayEpochMs", 0L)
            .get()
            .await()

        dailyDocs.documents.chunked(MAX_BATCH_OPS).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        db.collection("leaderboard").document(targetUserId).delete().await()
    }

    private companion object {
        const val MAX_BATCH_OPS = 450
    }
}

data class ManagedUserRow(
    val userId: String,
    val displayName: String,
    val email: String?,
    val leaderboardEntry: LeaderboardEntry?,
    val banRecord: BannedUserRecord?,
    val lastUpdatedEpochMs: Long,
    val isSelfAdmin: Boolean,
) {
    val isBanned: Boolean get() = banRecord != null
}
