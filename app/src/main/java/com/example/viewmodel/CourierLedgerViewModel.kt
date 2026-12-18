package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CourierLedgerRepository
import com.example.data.LeaderboardRepository
import com.example.model.CourierDailyStat
import com.example.model.LeaderboardEntry
import com.example.model.LeaderboardSortMetric
import com.example.model.LedgerEntry
import com.example.util.CourierAnalytics
import com.example.util.LedgerTypeFilter
import com.example.util.PeriodFilter
import com.example.util.ReportGranularity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class CourierTab(val labelTr: String) {
    LEDGER("Tablo"),
    EXPENSE_KM("Masraf & Km"),
    REPORTS("Raporlar"),
    RANKING("Sıralama"),
}

data class LedgerScreenControls(
    val selectedTab: CourierTab = CourierTab.LEDGER,
    val periodFilter: PeriodFilter = PeriodFilter.THIS_WEEK,
    val typeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
    val searchQuery: String = "",
    val reportGranularity: ReportGranularity = ReportGranularity.DAILY,
    val reportWeekOffset: Int = 0,
    val leaderboardMetric: LeaderboardSortMetric = LeaderboardSortMetric.TOTAL_INCOME,
    val selectedProfileUserId: String? = null,
    val isSaving: Boolean = false,
    val snackbarMessage: String? = null,
)

class CourierLedgerViewModel(
    private val repository: CourierLedgerRepository,
    private val leaderboardRepository: LeaderboardRepository,
    private val currentUserId: String,
    private val defaultDisplayName: String,
) : ViewModel() {

    val entriesState: StateFlow<UiState<List<LedgerEntry>>> = repository.observeEntries(currentUserId)
        .map<List<LedgerEntry>, UiState<List<LedgerEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing ledger entries", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Kayıtlar yüklenirken bir hata oluştu."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = leaderboardRepository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing leaderboard", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Sıralama yüklenirken bir hata oluştu."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private val _controls = MutableStateFlow(LedgerScreenControls())
    val controls: StateFlow<LedgerScreenControls> = _controls.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedProfileDailyStats: StateFlow<UiState<List<CourierDailyStat>>> = _controls
        .map { it.selectedProfileUserId }
        .distinctUntilChanged()
        .flatMapLatest { targetUid ->
            if (targetUid.isNullOrBlank()) {
                flowOf(UiState.Loading)
            } else {
                leaderboardRepository.observeCourierDailyStats(targetUid)
                    .map<List<CourierDailyStat>, UiState<List<CourierDailyStat>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing courier daily stats for $targetUid", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Günlük kazanç geçmişi yüklenemedi."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private var hasSyncedSessionDailyStats = false
    private var lastSyncedEntriesSignature: Int? = null
    @Volatile
    private var isAccountDeletionInProgress = false

    init {
        viewModelScope.launch {
            combine(entriesState, leaderboardState) { entriesUi, lbUi ->
                entriesUi to lbUi
            }.collect { (entriesUi, lbUi) ->
                if (isAccountDeletionInProgress) return@collect
                val entries = (entriesUi as? UiState.Success)?.data ?: return@collect
                val leaderboard = (lbUi as? UiState.Success)?.data ?: return@collect
                val signature = entries.hashCode()
                val snapshot = CourierAnalytics.computeLeaderboardSnapshot(entries)
                val myExisting = leaderboard.firstOrNull { it.userId == currentUserId }

                if (
                    hasSyncedSessionDailyStats &&
                    lastSyncedEntriesSignature == signature &&
                    myExisting != null &&
                    snapshot.matches(myExisting)
                ) {
                    return@collect
                }

                hasSyncedSessionDailyStats = true
                lastSyncedEntriesSignature = signature
                val dailyStats = CourierAnalytics.computeDailyStats(entries)
                val activeName = myExisting?.displayName?.takeIf { it.isNotBlank() }
                    ?: defaultDisplayName

                leaderboardRepository.syncMyStats(
                    displayName = activeName,
                    snapshot = snapshot,
                    dailyStats = dailyStats,
                ).onFailure { err ->
                    hasSyncedSessionDailyStats = false
                    Log.w(TAG, "Failed to sync leaderboard stats & daily stats", err)
                }
            }
        }
    }

    fun selectTab(tab: CourierTab) {
        _controls.update { it.copy(selectedTab = tab, selectedProfileUserId = null) }
    }

    fun openCourierProfile(userId: String) {
        _controls.update { it.copy(selectedProfileUserId = userId) }
    }

    fun closeCourierProfile() {
        _controls.update { it.copy(selectedProfileUserId = null) }
    }

    fun setPeriodFilter(period: PeriodFilter) {
        _controls.update { it.copy(periodFilter = period) }
    }

    fun setTypeFilter(filter: LedgerTypeFilter) {
        _controls.update { it.copy(typeFilter = filter) }
    }

    fun setSearchQuery(query: String) {
        _controls.update { it.copy(searchQuery = query) }
    }

    fun setReportGranularity(granularity: ReportGranularity) {
        _controls.update { it.copy(reportGranularity = granularity) }
    }

    fun shiftReportWeek(delta: Int) {
        _controls.update { state ->
            val next = (state.reportWeekOffset + delta).coerceAtMost(0)
            state.copy(reportWeekOffset = next)
        }
    }

    fun setLeaderboardMetric(metric: LeaderboardSortMetric) {
        _controls.update { it.copy(leaderboardMetric = metric) }
    }

    fun clearSnackbar() {
        _controls.update { it.copy(snackbarMessage = null) }
    }

    fun saveEntry(entry: LedgerEntry, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _controls.update { it.copy(isSaving = true) }
            val result = if (entry.id.isBlank()) {
                repository.addEntry(entry)
            } else {
                repository.updateEntry(entry)
            }
            result.fold(
                onSuccess = {
                    val msg = if (entry.id.isBlank()) "Kayıt eklendi." else "Kayıt güncellendi."
                    _controls.update { it.copy(isSaving = false, snackbarMessage = msg) }
                    onSaved()
                },
                onFailure = { error ->
                    _controls.update {
                        it.copy(
                            isSaving = false,
                            snackbarMessage = error.localizedMessage ?: "Kayıt kaydedilemedi."
                        )
                    }
                }
            )
        }
    }

    fun deleteEntry(entryId: String) {
        viewModelScope.launch {
            _controls.update { it.copy(isSaving = true) }
            repository.deleteEntry(entryId).fold(
                onSuccess = {
                    _controls.update { it.copy(isSaving = false, snackbarMessage = "Kayıt silindi.") }
                },
                onFailure = { error ->
                    _controls.update {
                        it.copy(
                            isSaving = false,
                            snackbarMessage = error.localizedMessage ?: "Kayıt silinemedi."
                        )
                    }
                }
            )
        }
    }

    fun updateLeaderboardName(newName: String, onUpdated: () -> Unit = {}) {
        viewModelScope.launch {
            _controls.update { it.copy(isSaving = true) }
            val currentEntries = (entriesState.value as? UiState.Success)?.data.orEmpty()
            val snapshot = CourierAnalytics.computeLeaderboardSnapshot(currentEntries)
            leaderboardRepository.updateDisplayName(
                newDisplayName = newName,
                fallbackSnapshot = snapshot,
            ).fold(
                onSuccess = {
                    _controls.update {
                        it.copy(
                            isSaving = false,
                            snackbarMessage = "Sıralama adın güncellendi."
                        )
                    }
                    onUpdated()
                },
                onFailure = { error ->
                    _controls.update {
                        it.copy(
                            isSaving = false,
                            snackbarMessage = error.localizedMessage ?: "Ad güncellenemedi."
                        )
                    }
                }
            )
        }
    }

    fun setAccountDeletionInProgress(inProgress: Boolean) {
        isAccountDeletionInProgress = inProgress
    }

    suspend fun deleteOwnAccountData(): Result<Unit> {
        isAccountDeletionInProgress = true
        val result = repository.deleteAllUserData(currentUserId)
        if (result.isFailure) {
            isAccountDeletionInProgress = false
        }
        return result
    }

    private companion object {
        const val TAG = "CourierLedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
