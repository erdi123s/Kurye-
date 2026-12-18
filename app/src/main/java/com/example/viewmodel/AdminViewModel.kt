package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminConfig
import com.example.data.AdminRepository
import com.example.data.LeaderboardRepository
import com.example.data.ManagedUserRow
import com.example.model.BannedUserRecord
import com.example.model.LeaderboardEntry
import com.example.model.UserDirectoryEntry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminFilter(val labelTr: String) {
    ALL("Tümü"),
    ACTIVE("İzinli"),
    BANNED("Banlı"),
}

data class AdminUiControls(
    val searchQuery: String = "",
    val filter: AdminFilter = AdminFilter.ALL,
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null,
)

class AdminViewModel(
    private val adminRepository: AdminRepository,
    leaderboardRepository: LeaderboardRepository,
    private val adminUserId: String,
) : ViewModel() {

    private val _controls = MutableStateFlow(AdminUiControls())
    val controls: StateFlow<AdminUiControls> = _controls.asStateFlow()

    private val directoryFlow = adminRepository.observeDirectoryUsers()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            Log.w(TAG, "Failed to observe user_directory", error)
            emit(emptyList())
        }

    private val bannedFlow = adminRepository.observeBannedUsers()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            Log.w(TAG, "Failed to observe banned_users", error)
            emit(emptyList())
        }

    private val leaderboardFlow = leaderboardRepository.observeLeaderboard(limit = 200L)
        .catch { error ->
            if (isPureCancellation(error)) throw error
            Log.w(TAG, "Failed to observe leaderboard for admin", error)
            emit(emptyList())
        }

    val usersState: StateFlow<UiState<List<ManagedUserRow>>> = combine(
        directoryFlow,
        leaderboardFlow,
        bannedFlow,
    ) { directory, leaderboard, banned ->
        UiState.Success(mergeUsers(directory, leaderboard, banned)) as UiState<List<ManagedUserRow>>
    }
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(UiState.Error(error.localizedMessage ?: "Kullanıcı listesi yüklenemedi."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private fun mergeUsers(
        directory: List<UserDirectoryEntry>,
        leaderboard: List<LeaderboardEntry>,
        banned: List<BannedUserRecord>,
    ): List<ManagedUserRow> {
        val dirById = directory.associateBy { it.userId }
        val lbById = leaderboard.associateBy { it.userId }
        val banById = banned.associateBy { it.userId }
        val allIds = (dirById.keys + lbById.keys + banById.keys).filter { it.isNotBlank() }

        return allIds.map { uid ->
            val dir = dirById[uid]
            val lb = lbById[uid]
            val ban = banById[uid]
            val displayName = dir?.displayName?.takeIf { it.isNotBlank() }
                ?: lb?.displayName?.takeIf { it.isNotBlank() }
                ?: ban?.displayName?.takeIf { it.isNotBlank() }
                ?: "Kurye #${uid.take(4).uppercase()}"
            val email = dir?.email?.takeIf { it.isNotBlank() }
                ?: if (uid == adminUserId) AdminConfig.ADMIN_EMAIL else null
            val lastUpdated = listOfNotNull(
                dir?.updatedAt?.toDate()?.time,
                lb?.updatedAt?.toDate()?.time,
                ban?.updatedAt?.toDate()?.time,
            ).maxOrNull() ?: 0L

            ManagedUserRow(
                userId = uid,
                displayName = displayName,
                email = email,
                leaderboardEntry = lb,
                banRecord = ban,
                lastUpdatedEpochMs = lastUpdated,
                isSelfAdmin = uid == adminUserId || email.equals(AdminConfig.ADMIN_EMAIL, ignoreCase = true),
            )
        }.sortedWith(
            compareByDescending<ManagedUserRow> { it.isBanned }
                .thenByDescending { it.isSelfAdmin }
                .thenByDescending { it.leaderboardEntry?.totalIncome ?: 0.0 }
                .thenBy { it.displayName.lowercase() }
        )
    }

    fun setSearchQuery(query: String) {
        _controls.update { it.copy(searchQuery = query) }
    }

    fun setFilter(filter: AdminFilter) {
        _controls.update { it.copy(filter = filter) }
    }

    fun clearFeedback() {
        _controls.update { it.copy(feedbackMessage = null) }
    }

    fun banUser(user: ManagedUserRow, reason: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _controls.update { it.copy(isBusy = true) }
            adminRepository.banUser(
                targetUserId = user.userId,
                displayName = user.displayName,
                reason = reason,
                removeFromLeaderboard = true,
            ).fold(
                onSuccess = {
                    _controls.update {
                        it.copy(
                            isBusy = false,
                            feedbackMessage = "${user.displayName} engellendi ve sıralamadan kaldırıldı.",
                        )
                    }
                    onDone()
                },
                onFailure = { error ->
                    _controls.update {
                        it.copy(
                            isBusy = false,
                            feedbackMessage = error.localizedMessage ?: "Kullanıcı engellenemedi.",
                        )
                    }
                }
            )
        }
    }

    fun unbanUser(user: ManagedUserRow) {
        viewModelScope.launch {
            _controls.update { it.copy(isBusy = true) }
            adminRepository.unbanUser(user.userId).fold(
                onSuccess = {
                    _controls.update {
                        it.copy(
                            isBusy = false,
                            feedbackMessage = "${user.displayName} kullanıcısının engeli kaldırıldı.",
                        )
                    }
                },
                onFailure = { error ->
                    _controls.update {
                        it.copy(
                            isBusy = false,
                            feedbackMessage = error.localizedMessage ?: "Engel kaldırılamadı.",
                        )
                    }
                }
            )
        }
    }

    fun deleteUser(user: ManagedUserRow, alsoBan: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _controls.update { it.copy(isBusy = true) }
            adminRepository.deleteUserAccountData(
                targetUserId = user.userId,
                alsoBanUser = alsoBan,
                banDisplayName = user.displayName,
            ).fold(
                onSuccess = {
                    val msg = if (alsoBan) {
                        "${user.displayName} verileri silindi ve engellendi."
                    } else {
                        "${user.displayName} tüm kayıtları silindi."
                    }
                    _controls.update { it.copy(isBusy = false, feedbackMessage = msg) }
                    onDone()
                },
                onFailure = { error ->
                    _controls.update {
                        it.copy(
                            isBusy = false,
                            feedbackMessage = error.localizedMessage ?: "Kullanıcı verileri silinemedi.",
                        )
                    }
                }
            )
        }
    }

    private fun isPureCancellation(error: Throwable): Boolean {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreError == null && error is CancellationException
    }

    private companion object {
        const val TAG = "AdminViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
