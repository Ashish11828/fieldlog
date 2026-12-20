package com.fieldlog.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VisitDao {

    @Query(
        """
        SELECT * FROM visits
        WHERE visitedAtMillis >= :startMillis AND visitedAtMillis < :endMillis
        ORDER BY visitedAtMillis DESC
        """
    )
    fun observeVisitsBetween(startMillis: Long, endMillis: Long): Flow<List<VisitEntity>>

    @Query("SELECT * FROM visits ORDER BY visitedAtMillis DESC")
    fun observeAllVisits(): Flow<List<VisitEntity>>

    @Query(
        """
        SELECT * FROM visits
        WHERE syncStatus IN ('PENDING', 'FAILED')
        ORDER BY visitedAtMillis ASC
        """
    )
    suspend fun getUnsyncedVisits(): List<VisitEntity>

    @Query(
        """
        SELECT * FROM visits
        WHERE syncStatus = 'PENDING'
        ORDER BY visitedAtMillis ASC
        """
    )
    suspend fun getPendingVisits(): List<VisitEntity>

    @Query("SELECT * FROM visits WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): VisitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(visit: VisitEntity)

    @Update
    suspend fun update(visit: VisitEntity)

    @Query(
        """
        UPDATE visits
        SET syncStatus = 'PENDING',
            lastError = COALESCE(lastError, 'Interrupted before sync completed')
        WHERE syncStatus = 'SYNCING'
        """
    )
    suspend fun resetStuckSyncingToPending(): Int

    @Query("DELETE FROM visits WHERE id = :id")
    suspend fun deleteById(id: String)
}
