package com.fieldlog.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.fieldlog.data.model.SyncStatus
import com.fieldlog.data.model.Visit
import com.fieldlog.data.model.VisitOutcome

@Entity(tableName = "visits")
data class VisitEntity(
    @PrimaryKey val id: String,
    val shopName: String,
    val outcome: VisitOutcome,
    val note: String,
    val photoPath: String?,
    val visitedAtMillis: Long,
    val syncStatus: SyncStatus,
    val syncAttempts: Int,
    val lastSyncAttemptAtMillis: Long?,
    val syncedAtMillis: Long?,
    val lastError: String?,
)

fun VisitEntity.toDomain(): Visit = Visit(
    id = id,
    shopName = shopName,
    outcome = outcome,
    note = note,
    photoPath = photoPath,
    visitedAtMillis = visitedAtMillis,
    syncStatus = syncStatus,
    syncAttempts = syncAttempts,
    lastSyncAttemptAtMillis = lastSyncAttemptAtMillis,
    syncedAtMillis = syncedAtMillis,
    lastError = lastError,
)

fun Visit.toEntity(): VisitEntity = VisitEntity(
    id = id,
    shopName = shopName,
    outcome = outcome,
    note = note,
    photoPath = photoPath,
    visitedAtMillis = visitedAtMillis,
    syncStatus = syncStatus,
    syncAttempts = syncAttempts,
    lastSyncAttemptAtMillis = lastSyncAttemptAtMillis,
    syncedAtMillis = syncedAtMillis,
    lastError = lastError,
)

class VisitTypeConverters {
    @TypeConverter
    fun fromOutcome(value: VisitOutcome): String = value.name

    @TypeConverter
    fun toOutcome(value: String): VisitOutcome =
        runCatching { VisitOutcome.valueOf(value) }.getOrDefault(VisitOutcome.FOLLOW_UP)

    @TypeConverter
    fun fromSyncStatus(value: SyncStatus): String = value.name

    @TypeConverter
    fun toSyncStatus(value: String): SyncStatus =
        runCatching { SyncStatus.valueOf(value) }.getOrDefault(SyncStatus.PENDING)
}
