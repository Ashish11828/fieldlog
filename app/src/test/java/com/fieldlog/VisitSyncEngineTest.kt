package com.fieldlog

import com.fieldlog.data.model.SyncStatus
import com.fieldlog.data.model.Visit
import com.fieldlog.data.model.VisitOutcome
import com.fieldlog.data.sync.RetryPolicy
import com.fieldlog.data.sync.SyncUploadResult
import com.fieldlog.data.sync.VisitStore
import com.fieldlog.data.sync.VisitSyncEndpoint
import com.fieldlog.data.sync.VisitSyncEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VisitSyncEngineTest {

    private class InMemoryVisitStore : VisitStore {
        private val visits = MutableStateFlow<List<Visit>>(emptyList())

        override fun observeVisitsBetween(startMillis: Long, endMillis: Long): Flow<List<Visit>> =
            visits.map { list ->
                list.filter { it.visitedAtMillis in startMillis until endMillis }
                    .sortedByDescending { it.visitedAtMillis }
            }

        override fun observeAllVisits(): Flow<List<Visit>> =
            visits.map { it.sortedByDescending { v -> v.visitedAtMillis } }

        override suspend fun getUnsyncedVisits(): List<Visit> =
            visits.value
                .filter { it.syncStatus == SyncStatus.PENDING || it.syncStatus == SyncStatus.FAILED }
                .sortedBy { it.visitedAtMillis }

        override suspend fun getPendingVisits(): List<Visit> =
            visits.value
                .filter { it.syncStatus == SyncStatus.PENDING }
                .sortedBy { it.visitedAtMillis }

        override suspend fun getById(id: String): Visit? =
            visits.value.firstOrNull { it.id == id }

        override suspend fun insert(visit: Visit) {
            visits.value = visits.value.filterNot { it.id == visit.id } + visit
        }

        override suspend fun update(visit: Visit) {
            visits.value = visits.value.map { if (it.id == visit.id) visit else it }
        }

        override suspend fun resetStuckSyncingToPending(): Int {
            var count = 0
            visits.value = visits.value.map { visit ->
                if (visit.syncStatus == SyncStatus.SYNCING) {
                    count++
                    visit.copy(syncStatus = SyncStatus.PENDING)
                } else {
                    visit
                }
            }
            return count
        }

        override suspend fun deleteById(id: String) {
            visits.value = visits.value.filterNot { it.id == id }
        }
    }

    @Test
    fun `syncPendingVisits marks visit synced when endpoint succeeds`() = runTest {
        val store = InMemoryVisitStore()
        val visit = Visit(
            id = "v-1",
            shopName = "Corner Mart",
            outcome = VisitOutcome.ORDER_PLACED,
            visitedAtMillis = 1_000L,
        )
        store.insert(visit)

        val endpoint = object : VisitSyncEndpoint {
            override suspend fun uploadVisit(visit: Visit): SyncUploadResult =
                SyncUploadResult.Success("srv_1")
        }

        val engine = VisitSyncEngine(
            store = store,
            endpoint = endpoint,
            clock = { 5_000L },
            delayFn = {},
        )

        val report = engine.syncPendingVisits()
        val saved = store.getById("v-1")

        assertEquals(1, report.attempted)
        assertEquals(1, report.synced)
        assertEquals(0, report.failed)
        assertNotNull(saved)
        assertEquals(SyncStatus.SYNCED, saved?.syncStatus)
        assertEquals(1, saved?.syncAttempts)
        assertEquals(5_000L, saved?.syncedAtMillis)
        assertNull(saved?.lastError)
    }

    @Test
    fun `syncPendingVisits retries with exponential backoff and succeeds on third attempt`() = runTest {
        val store = InMemoryVisitStore()
        store.insert(
            Visit(
                id = "v-flaky",
                shopName = "Asha Provisions",
                outcome = VisitOutcome.RESTOCK_NEEDED,
                visitedAtMillis = 1_000L,
            )
        )

        var callCount = 0
        val endpoint = object : VisitSyncEndpoint {
            override suspend fun uploadVisit(visit: Visit): SyncUploadResult {
                callCount++
                return if (callCount < 3) {
                    SyncUploadResult.TransientFailure("Timeout #$callCount")
                } else {
                    SyncUploadResult.Success("srv_ok")
                }
            }
        }

        val recordedDelays = mutableListOf<Long>()
        val engine = VisitSyncEngine(
            store = store,
            endpoint = endpoint,
            retryPolicy = RetryPolicy(
                maxAttemptsPerPass = 3,
                initialBackoffMillis = 500L,
                backoffMultiplier = 2.0,
            ),
            clock = { 9_000L },
            delayFn = { millis -> recordedDelays.add(millis) },
        )

        val report = engine.syncPendingVisits()
        val saved = store.getById("v-flaky")

        assertEquals(1, report.synced)
        assertEquals(3, callCount)
        assertEquals(listOf(500L, 1_000L), recordedDelays)
        assertEquals(SyncStatus.SYNCED, saved?.syncStatus)
        assertEquals(3, saved?.syncAttempts)
        assertNull(saved?.lastError)
    }

    @Test
    fun `syncPendingVisits marks visit failed after exhausting retries and retries cleanly later`() = runTest {
        val store = InMemoryVisitStore()
        store.insert(
            Visit(
                id = "v-fail",
                shopName = "Kiosk 42",
                outcome = VisitOutcome.OWNER_ABSENT,
                visitedAtMillis = 2_000L,
            )
        )

        var shouldFail = true
        val endpoint = object : VisitSyncEndpoint {
            override suspend fun uploadVisit(visit: Visit): SyncUploadResult {
                return if (shouldFail) {
                    SyncUploadResult.TransientFailure("Connection reset")
                } else {
                    SyncUploadResult.Success("srv_recovered")
                }
            }
        }

        val engine = VisitSyncEngine(
            store = store,
            endpoint = endpoint,
            retryPolicy = RetryPolicy(maxAttemptsPerPass = 3, initialBackoffMillis = 100L),
            clock = { 12_000L },
            delayFn = {},
        )

        val firstPass = engine.syncPendingVisits()
        val afterFailure = store.getById("v-fail")

        assertEquals(0, firstPass.synced)
        assertEquals(1, firstPass.failed)
        assertEquals(SyncStatus.FAILED, afterFailure?.syncStatus)
        assertEquals(3, afterFailure?.syncAttempts)
        assertTrue(afterFailure?.lastError?.contains("Connection reset") == true)

        // Signal returns -> retry recovers visit
        shouldFail = false
        val retried = engine.retryVisit("v-fail")
        val afterRecovery = store.getById("v-fail")

        assertTrue(retried)
        assertEquals(SyncStatus.SYNCED, afterRecovery?.syncStatus)
        assertEquals(4, afterRecovery?.syncAttempts)
        assertNull(afterRecovery?.lastError)
    }

    @Test
    fun `offline failure does not sleep for backoff and queues cleanly for later sync`() = runTest {
        val store = InMemoryVisitStore()
        store.insert(
            Visit(
                id = "v-offline",
                shopName = "Hillside Bakery",
                outcome = VisitOutcome.FOLLOW_UP,
                visitedAtMillis = 3_000L,
            )
        )

        var online = false
        val endpoint = object : VisitSyncEndpoint {
            override suspend fun uploadVisit(visit: Visit): SyncUploadResult {
                return if (!online) {
                    SyncUploadResult.OfflineFailure("No signal")
                } else {
                    SyncUploadResult.Success("srv_online")
                }
            }
        }

        val recordedDelays = mutableListOf<Long>()
        val engine = VisitSyncEngine(
            store = store,
            endpoint = endpoint,
            retryPolicy = RetryPolicy(maxAttemptsPerPass = 3, initialBackoffMillis = 500L),
            delayFn = { recordedDelays.add(it) },
        )

        val offlineReport = engine.syncPendingVisits()
        assertEquals(1, offlineReport.failed)
        assertTrue("Offline failures should short-circuit without backoff", recordedDelays.isEmpty())
        assertEquals(1, store.getById("v-offline")?.syncAttempts)
        assertEquals(SyncStatus.FAILED, store.getById("v-offline")?.syncStatus)

        online = true
        val onlineReport = engine.syncPendingVisits()
        assertEquals(1, onlineReport.synced)
        assertEquals(SyncStatus.SYNCED, store.getById("v-offline")?.syncStatus)
    }

    @Test
    fun `recoverStrandedSyncs resets interrupted syncing visits back to pending`() = runTest {
        val store = InMemoryVisitStore()
        store.insert(
            Visit(
                id = "v-crashed",
                shopName = "Harbor Grocer",
                outcome = VisitOutcome.ORDER_PLACED,
                syncStatus = SyncStatus.SYNCING,
                visitedAtMillis = 4_000L,
            )
        )

        val endpoint = object : VisitSyncEndpoint {
            override suspend fun uploadVisit(visit: Visit): SyncUploadResult =
                SyncUploadResult.Success("srv_after_crash")
        }

        val engine = VisitSyncEngine(store = store, endpoint = endpoint, delayFn = {})

        val recoveredCount = engine.recoverStrandedSyncs()
        assertEquals(1, recoveredCount)
        assertEquals(SyncStatus.PENDING, store.getById("v-crashed")?.syncStatus)

        val report = engine.syncPendingVisits()
        assertEquals(1, report.synced)
        assertEquals(SyncStatus.SYNCED, store.getById("v-crashed")?.syncStatus)
    }

    @Test
    fun `syncPendingVisits processes visits FIFO and skips already synced entries`() = runTest {
        val store = InMemoryVisitStore()
        store.insert(
            Visit(
                id = "v-already-synced",
                shopName = "Done Shop",
                outcome = VisitOutcome.ORDER_PLACED,
                visitedAtMillis = 500L,
                syncStatus = SyncStatus.SYNCED,
            )
        )
        store.insert(
            Visit(
                id = "v-second",
                shopName = "Second Shop",
                outcome = VisitOutcome.FOLLOW_UP,
                visitedAtMillis = 2_000L,
            )
        )
        store.insert(
            Visit(
                id = "v-first",
                shopName = "First Shop",
                outcome = VisitOutcome.RESTOCK_NEEDED,
                visitedAtMillis = 1_000L,
            )
        )

        val uploadedOrder = mutableListOf<String>()
        val endpoint = object : VisitSyncEndpoint {
            override suspend fun uploadVisit(visit: Visit): SyncUploadResult {
                uploadedOrder.add(visit.id)
                return SyncUploadResult.Success("srv_${visit.id}")
            }
        }

        val engine = VisitSyncEngine(store = store, endpoint = endpoint, delayFn = {})
        val report = engine.syncPendingVisits()

        assertEquals(2, report.attempted)
        assertEquals(2, report.synced)
        assertEquals(listOf("v-first", "v-second"), uploadedOrder)
    }
}
