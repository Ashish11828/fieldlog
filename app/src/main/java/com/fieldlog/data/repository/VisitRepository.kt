package com.fieldlog.data.repository

import android.content.Context
import com.fieldlog.data.local.VisitPhotoStorage
import com.fieldlog.data.model.DayBoundsCalculator
import com.fieldlog.data.model.SignalMode
import com.fieldlog.data.model.SyncStatus
import com.fieldlog.data.model.Visit
import com.fieldlog.data.model.VisitOutcome
import com.fieldlog.data.sync.ConnectivityMonitor
import com.fieldlog.data.sync.VisitStore
import com.fieldlog.data.sync.VisitSyncEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VisitRepository(
    private val store: VisitStore,
    private val syncEngine: VisitSyncEngine,
    private val connectivityMonitor: ConnectivityMonitor,
    private val photoStorage: VisitPhotoStorage,
    private val signalModeState: MutableStateFlow<SignalMode>,
    private val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val clock: () -> Long = { System.currentTimeMillis() },
    context: Context? = null,
) {
    private val prefs = context?.getSharedPreferences("fieldlog_prefs", Context.MODE_PRIVATE)

    init {
        // Restore persisted signal mode synchronously before initializing derived online state
        // so restarts in OFFLINE mode never spuriously trigger a sync pass.
        prefs?.getString(KEY_SIGNAL_MODE, null)?.let { saved ->
            runCatching { SignalMode.valueOf(saved) }.getOrNull()?.let { mode ->
                signalModeState.value = mode
            }
        }
    }

    val signalMode: StateFlow<SignalMode> = signalModeState.asStateFlow()
    val isDeviceOnline: StateFlow<Boolean> = connectivityMonitor.isDeviceOnline
    val isSyncing: StateFlow<Boolean> = syncEngine.isSyncing

    val isEffectivelyOnline: StateFlow<Boolean> = combine(
        signalMode,
        isDeviceOnline,
    ) { mode, deviceOnline ->
        deviceOnline && mode != SignalMode.OFFLINE
    }.stateIn(
        scope = appScope,
        started = SharingStarted.Eagerly,
        initialValue = isOnlineNow(),
    )

    init {
        // Recover any interrupted syncs from a previous process kill, then sync if online
        appScope.launch {
            syncEngine.recoverStrandedSyncs()
            if (isOnlineNow()) {
                syncEngine.syncPendingVisits()
            }
        }

        // Automatically flush queued/failed visits whenever real device connectivity returns
        appScope.launch {
            var previouslyDeviceOnline = isDeviceOnline.value
            isDeviceOnline.collect { nowDeviceOnline ->
                if (nowDeviceOnline && !previouslyDeviceOnline && signalModeState.value != SignalMode.OFFLINE) {
                    syncEngine.syncPendingVisits()
                }
                previouslyDeviceOnline = nowDeviceOnline
            }
        }
    }

    fun isOnlineNow(): Boolean =
        isDeviceOnline.value && signalModeState.value != SignalMode.OFFLINE

    fun observeTodaysVisits(): Flow<List<Visit>> {
        val bounds = DayBoundsCalculator.forTimestamp(clock())
        return store.observeVisitsBetween(bounds.startMillis, bounds.endMillis)
    }

    /**
     * Writes the visit to local Room storage first so nothing is ever lost,
     * then asynchronously triggers sync if signal is available.
     */
    suspend fun logVisit(
        shopName: String,
        outcome: VisitOutcome,
        note: String,
        photoPath: String?,
    ): Visit {
        val visit = Visit(
            shopName = shopName.trim(),
            outcome = outcome,
            note = note.trim(),
            photoPath = photoPath,
            visitedAtMillis = clock(),
            syncStatus = SyncStatus.PENDING,
        )
        store.insert(visit)

        if (isOnlineNow()) {
            appScope.launch {
                syncEngine.syncPendingVisits(retryFailed = false)
            }
        }
        return visit
    }

    fun setSignalMode(mode: SignalMode) {
        val previousMode = signalModeState.value
        signalModeState.value = mode
        prefs?.edit()?.putString(KEY_SIGNAL_MODE, mode.name)?.apply()

        val shouldFlush = isDeviceOnline.value &&
            mode != SignalMode.OFFLINE &&
            (previousMode == SignalMode.OFFLINE || mode == SignalMode.ONLINE)

        if (shouldFlush) {
            appScope.launch {
                syncEngine.syncPendingVisits()
            }
        }
    }

    fun triggerSyncNow() {
        appScope.launch {
            syncEngine.syncPendingVisits()
        }
    }

    fun retryVisit(visitId: String) {
        appScope.launch {
            syncEngine.retryVisit(visitId)
        }
    }

    suspend fun deleteVisit(visit: Visit) {
        store.deleteById(visit.id)
        photoStorage.deletePhotoFile(visit.photoPath)
    }

    companion object {
        private const val KEY_SIGNAL_MODE = "signal_mode"
    }
}
