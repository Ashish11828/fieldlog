package com.fieldlog.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fieldlog.R
import com.fieldlog.data.local.VisitPhotoStorage
import com.fieldlog.data.model.SignalMode
import com.fieldlog.data.model.SyncStatus
import com.fieldlog.data.model.Visit
import com.fieldlog.data.model.VisitOutcome
import com.fieldlog.data.repository.VisitRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FieldLogScreen {
    TODAY_VISITS,
    LOG_VISIT,
}

enum class VisitFilter {
    ALL,
    QUEUED,
    SYNCED,
    FAILED,
}

data class FieldLogUiState(
    val currentScreen: FieldLogScreen = FieldLogScreen.TODAY_VISITS,
    val allTodaysVisits: List<Visit> = emptyList(),
    val filteredVisits: List<Visit> = emptyList(),
    val selectedFilter: VisitFilter = VisitFilter.ALL,
    val signalMode: SignalMode = SignalMode.ONLINE,
    val isDeviceOnline: Boolean = true,
    val isEffectivelyOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val selectedVisitIdForDetail: String? = null,
    val snackbarMessageResId: Int? = null,
) {
    val totalCount: Int get() = allTodaysVisits.size
    val syncedCount: Int get() = allTodaysVisits.count { it.syncStatus == SyncStatus.SYNCED }
    val queuedCount: Int
        get() = allTodaysVisits.count {
            it.syncStatus == SyncStatus.PENDING || it.syncStatus == SyncStatus.SYNCING
        }
    val failedCount: Int get() = allTodaysVisits.count { it.syncStatus == SyncStatus.FAILED }
    val unsyncedCount: Int get() = queuedCount + failedCount
    val selectedVisitForDetail: Visit?
        get() = selectedVisitIdForDetail?.let { id -> allTodaysVisits.firstOrNull { it.id == id } }
}

private data class LocalScreenState(
    val currentScreen: FieldLogScreen = FieldLogScreen.TODAY_VISITS,
    val selectedFilter: VisitFilter = VisitFilter.ALL,
    val selectedVisitIdForDetail: String? = null,
    val snackbarMessageResId: Int? = null,
)

class FieldLogViewModel(
    private val repository: VisitRepository,
    val photoStorage: VisitPhotoStorage,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalScreenState())

    val uiState: StateFlow<FieldLogUiState> = combine(
        repository.observeTodaysVisits(),
        repository.signalMode,
        repository.isDeviceOnline,
        repository.isSyncing,
        localState,
    ) { visits, signalMode, deviceOnline, syncing, screen ->
        val filtered = when (screen.selectedFilter) {
            VisitFilter.ALL -> visits
            VisitFilter.QUEUED -> visits.filter {
                it.syncStatus == SyncStatus.PENDING || it.syncStatus == SyncStatus.SYNCING
            }
            VisitFilter.SYNCED -> visits.filter { it.syncStatus == SyncStatus.SYNCED }
            VisitFilter.FAILED -> visits.filter { it.syncStatus == SyncStatus.FAILED }
        }
        val effectivelyOnline = deviceOnline && signalMode != SignalMode.OFFLINE
        FieldLogUiState(
            currentScreen = screen.currentScreen,
            allTodaysVisits = visits,
            filteredVisits = filtered,
            selectedFilter = screen.selectedFilter,
            signalMode = signalMode,
            isDeviceOnline = deviceOnline,
            isEffectivelyOnline = effectivelyOnline,
            isSyncing = syncing,
            selectedVisitIdForDetail = screen.selectedVisitIdForDetail,
            snackbarMessageResId = screen.snackbarMessageResId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FieldLogUiState(),
    )

    fun openLogVisit() {
        localState.value = localState.value.copy(
            currentScreen = FieldLogScreen.LOG_VISIT,
            selectedVisitIdForDetail = null,
        )
    }

    fun closeLogVisit() {
        localState.value = localState.value.copy(
            currentScreen = FieldLogScreen.TODAY_VISITS,
        )
    }

    fun selectFilter(filter: VisitFilter) {
        localState.value = localState.value.copy(selectedFilter = filter)
    }

    fun openVisitDetail(visitId: String) {
        localState.value = localState.value.copy(selectedVisitIdForDetail = visitId)
    }

    fun closeVisitDetail() {
        localState.value = localState.value.copy(selectedVisitIdForDetail = null)
    }

    fun setSignalMode(mode: SignalMode) {
        repository.setSignalMode(mode)
    }

    fun triggerSyncNow() {
        repository.triggerSyncNow()
    }

    fun retryVisit(visitId: String) {
        repository.retryVisit(visitId)
    }

    fun logVisit(
        shopName: String,
        outcome: VisitOutcome,
        note: String,
        photoPath: String?,
    ) {
        viewModelScope.launch {
            repository.logVisit(
                shopName = shopName,
                outcome = outcome,
                note = note,
                photoPath = photoPath,
            )
            val snackbarRes = if (repository.isOnlineNow()) {
                R.string.snackbar_saved_syncing
            } else {
                R.string.snackbar_saved_offline
            }
            localState.value = localState.value.copy(
                currentScreen = FieldLogScreen.TODAY_VISITS,
                selectedFilter = VisitFilter.ALL,
                snackbarMessageResId = snackbarRes,
            )
        }
    }

    fun deleteVisit(visit: Visit) {
        viewModelScope.launch {
            repository.deleteVisit(visit)
            localState.value = localState.value.copy(
                selectedVisitIdForDetail = null,
                snackbarMessageResId = R.string.snackbar_visit_deleted,
            )
        }
    }

    fun clearSnackbar() {
        localState.value = localState.value.copy(snackbarMessageResId = null)
    }

    companion object {
        fun factory(
            repository: VisitRepository,
            photoStorage: VisitPhotoStorage,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return FieldLogViewModel(repository, photoStorage) as T
            }
        }
    }
}
