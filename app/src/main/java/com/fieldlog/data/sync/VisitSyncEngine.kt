package com.fieldlog.data.sync

import com.fieldlog.data.model.SyncStatus
import com.fieldlog.data.model.Visit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RetryPolicy(
    val maxAttemptsPerPass: Int = 3,
    val initialBackoffMillis: Long = 600L,
    val backoffMultiplier: Double = 2.0,
) {
    fun delayForAttempt(failedAttemptIndex: Int): Long {
        if (failedAttemptIndex <= 0) return 0L
        var current = initialBackoffMillis.toDouble()
        repeat(failedAttemptIndex - 1) {
            current *= backoffMultiplier
        }
        return current.toLong()
    }
}

data class SyncPassReport(
    val attempted: Int,
    val synced: Int,
    val failed: Int,
)

/**
 * Coordinates durable offline-first syncing with single-flight locking, FIFO ordering,
 * exponential backoff retries, and crash recovery of interrupted syncs.
 */
class VisitSyncEngine(
    private val store: VisitStore,
    private val endpoint: VisitSyncEndpoint,
    private val retryPolicy: RetryPolicy = RetryPolicy(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val delayFn: suspend (Long) -> Unit = { millis -> delay(millis) },
) {
    private val syncMutex = Mutex()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    /**
     * Resets any visits left in SYNCING state (e.g. if the app process died mid-upload)
     * back to PENDING so they are safely picked up on the next sync pass.
     */
    suspend fun recoverStrandedSyncs(): Int {
        return store.resetStuckSyncingToPending()
    }

    /**
     * Processes queued visits in FIFO order.
     * When [retryFailed] is true (e.g. reconnect or manual Sync Now), both PENDING and FAILED
     * visits are attempted. When false (e.g. logging a new visit), only PENDING visits run.
     */
    suspend fun syncPendingVisits(retryFailed: Boolean = true): SyncPassReport = syncMutex.withLock {
        _isSyncing.value = true
        try {
            val queue = if (retryFailed) {
                store.getUnsyncedVisits()
            } else {
                store.getPendingVisits()
            }
            var syncedCount = 0
            var failedCount = 0

            for (visit in queue) {
                val succeeded = syncSingleVisitLocked(visit)
                if (succeeded) {
                    syncedCount++
                } else {
                    failedCount++
                }
            }

            SyncPassReport(
                attempted = queue.size,
                synced = syncedCount,
                failed = failedCount,
            )
        } finally {
            _isSyncing.value = false
        }
    }

    /**
     * Retries syncing a single visit by ID. No-ops cleanly if already synced or deleted.
     */
    suspend fun retryVisit(visitId: String): Boolean = syncMutex.withLock {
        _isSyncing.value = true
        try {
            val visit = store.getById(visitId) ?: return false
            if (visit.syncStatus == SyncStatus.SYNCED) return true
            syncSingleVisitLocked(visit)
        } finally {
            _isSyncing.value = false
        }
    }

    private suspend fun syncSingleVisitLocked(initialVisit: Visit): Boolean {
        var current = initialVisit.copy(
            syncStatus = SyncStatus.SYNCING,
            lastError = null,
        )
        store.update(current)

        val maxAttempts = retryPolicy.maxAttemptsPerPass.coerceAtLeast(1)

        for (attemptInPass in 1..maxAttempts) {
            if (attemptInPass > 1) {
                val backoffMs = retryPolicy.delayForAttempt(attemptInPass - 1)
                if (backoffMs > 0L) {
                    delayFn(backoffMs)
                }
            }

            val attemptTime = clock()
            current = current.copy(
                syncAttempts = current.syncAttempts + 1,
                lastSyncAttemptAtMillis = attemptTime,
            )

            when (val result = endpoint.uploadVisit(current)) {
                is SyncUploadResult.Success -> {
                    val synced = current.copy(
                        syncStatus = SyncStatus.SYNCED,
                        syncedAtMillis = clock(),
                        lastError = null,
                    )
                    store.update(synced)
                    return true
                }

                is SyncUploadResult.OfflineFailure -> {
                    val failed = current.copy(
                        syncStatus = SyncStatus.FAILED,
                        lastError = result.reason,
                    )
                    store.update(failed)
                    return false
                }

                is SyncUploadResult.TransientFailure -> {
                    val isLastAttempt = attemptInPass == maxAttempts
                    if (isLastAttempt) {
                        val failed = current.copy(
                            syncStatus = SyncStatus.FAILED,
                            lastError = "${result.reason} (tried $maxAttempts times)",
                        )
                        store.update(failed)
                        return false
                    } else {
                        current = current.copy(
                            syncStatus = SyncStatus.SYNCING,
                            lastError = result.reason,
                        )
                        store.update(current)
                    }
                }
            }
        }
        return false
    }
}
