package com.fieldlog.data.sync

import com.fieldlog.data.local.VisitDao
import com.fieldlog.data.local.toDomain
import com.fieldlog.data.local.toEntity
import com.fieldlog.data.model.Visit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface VisitStore {
    fun observeVisitsBetween(startMillis: Long, endMillis: Long): Flow<List<Visit>>
    fun observeAllVisits(): Flow<List<Visit>>
    suspend fun getUnsyncedVisits(): List<Visit>
    suspend fun getPendingVisits(): List<Visit>
    suspend fun getById(id: String): Visit?
    suspend fun insert(visit: Visit)
    suspend fun update(visit: Visit)
    suspend fun resetStuckSyncingToPending(): Int
    suspend fun deleteById(id: String)
}

class RoomVisitStore(private val dao: VisitDao) : VisitStore {

    override fun observeVisitsBetween(startMillis: Long, endMillis: Long): Flow<List<Visit>> =
        dao.observeVisitsBetween(startMillis, endMillis).map { list -> list.map { it.toDomain() } }

    override fun observeAllVisits(): Flow<List<Visit>> =
        dao.observeAllVisits().map { list -> list.map { it.toDomain() } }

    override suspend fun getUnsyncedVisits(): List<Visit> =
        dao.getUnsyncedVisits().map { it.toDomain() }

    override suspend fun getPendingVisits(): List<Visit> =
        dao.getPendingVisits().map { it.toDomain() }

    override suspend fun getById(id: String): Visit? =
        dao.getById(id)?.toDomain()

    override suspend fun insert(visit: Visit) {
        dao.insert(visit.toEntity())
    }

    override suspend fun update(visit: Visit) {
        dao.update(visit.toEntity())
    }

    override suspend fun resetStuckSyncingToPending(): Int =
        dao.resetStuckSyncingToPending()

    override suspend fun deleteById(id: String) {
        dao.deleteById(id)
    }
}
