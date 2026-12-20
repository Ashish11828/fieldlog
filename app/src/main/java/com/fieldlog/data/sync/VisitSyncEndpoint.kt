package com.fieldlog.data.sync

import com.fieldlog.data.model.SignalMode
import com.fieldlog.data.model.Visit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

sealed interface SyncUploadResult {
    data class Success(val serverReceiptId: String) : SyncUploadResult
    data class TransientFailure(val reason: String) : SyncUploadResult
    data class OfflineFailure(val reason: String) : SyncUploadResult
}

interface VisitSyncEndpoint {
    suspend fun uploadVisit(visit: Visit): SyncUploadResult
}

/**
 * Local stub endpoint that simulates a real field backend with idempotent receipt tracking
 * and configurable network quality (Online, Flaky 50%, Offline), while also honoring actual
 * Android device connectivity.
 */
class SimulatedVisitSyncEndpoint(
    private val signalModeFlow: StateFlow<SignalMode>,
    private val deviceOnlineFlow: StateFlow<Boolean>,
    private val latencyMillis: Long = 450L,
    private val flakyFailureRate: Double = 0.50,
    private val random: Random = Random.Default,
) : VisitSyncEndpoint {

    private val receivedLedger = ConcurrentHashMap<String, String>()

    override suspend fun uploadVisit(visit: Visit): SyncUploadResult {
        if (!deviceOnlineFlow.value) {
            return SyncUploadResult.OfflineFailure("Device has no network connection")
        }

        return when (signalModeFlow.value) {
            SignalMode.OFFLINE -> {
                SyncUploadResult.OfflineFailure("No field signal (Offline mode)")
            }
            SignalMode.FLAKY -> {
                delay(latencyMillis)
                if (random.nextDouble() < flakyFailureRate) {
                    SyncUploadResult.TransientFailure("Weak signal — upload timed out")
                } else {
                    acceptVisit(visit)
                }
            }
            SignalMode.ONLINE -> {
                delay(latencyMillis)
                acceptVisit(visit)
            }
        }
    }

    private fun acceptVisit(visit: Visit): SyncUploadResult.Success {
        val receipt = receivedLedger.computeIfAbsent(visit.id) { id ->
            "srv_${id.take(8)}"
        }
        return SyncUploadResult.Success(serverReceiptId = receipt)
    }

    fun syncedReceiptIds(): Set<String> = receivedLedger.keys.toSet()
}
