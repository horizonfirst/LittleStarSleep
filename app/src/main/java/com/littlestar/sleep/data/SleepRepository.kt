package com.littlestar.sleep.data

import kotlinx.coroutines.flow.Flow

class SleepRepository(private val dao: SleepDao) {

    val allRecords: Flow<List<SleepRecord>> = dao.observeAllRecords()

    suspend fun getAllOnce(): List<SleepRecord> = dao.getAllRecordsOnce()

    suspend fun getByDate(date: String): SleepRecord? = dao.getRecordByDate(date)

    suspend fun saveRecord(record: SleepRecord) = dao.upsert(record)

    suspend fun saveAll(records: List<SleepRecord>) = dao.upsertAll(records)

    suspend fun deleteRecord(record: SleepRecord) = dao.delete(record)

    suspend fun clearAll() = dao.deleteAll()
}
