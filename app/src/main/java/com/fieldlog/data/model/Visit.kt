package com.fieldlog.data.model

import java.util.Calendar
import java.util.UUID

enum class VisitOutcome {
    ORDER_PLACED,
    RESTOCK_NEEDED,
    FOLLOW_UP,
    OWNER_ABSENT,
    SHOP_CLOSED
}

enum class SyncStatus {
    PENDING,
    SYNCING,
    SYNCED,
    FAILED
}

enum class SignalMode {
    ONLINE,
    FLAKY,
    OFFLINE
}

data class Visit(
    val id: String = UUID.randomUUID().toString(),
    val shopName: String,
    val outcome: VisitOutcome,
    val note: String = "",
    val photoPath: String? = null,
    val visitedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val syncAttempts: Int = 0,
    val lastSyncAttemptAtMillis: Long? = null,
    val syncedAtMillis: Long? = null,
    val lastError: String? = null,
)

data class DayBounds(
    val startMillis: Long,
    val endMillis: Long,
)

object DayBoundsCalculator {
    fun forTimestamp(nowMillis: Long = System.currentTimeMillis()): DayBounds {
        val start = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val end = Calendar.getInstance().apply {
            timeInMillis = start
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis

        return DayBounds(startMillis = start, endMillis = end)
    }
}
