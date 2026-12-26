package com.littlestar.sleep.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {

    @Query("SELECT * FROM sleep_records ORDER BY date DESC")
    fun observeAllRecords(): Flow<List<SleepRecord>>

    @Query("SELECT * FROM sleep_records ORDER BY date DESC")
    suspend fun getAllRecordsOnce(): List<SleepRecord>

    @Query("SELECT * FROM sleep_records WHERE date = :date LIMIT 1")
    suspend fun getRecordByDate(date: String): SleepRecord?

    @Query("SELECT * FROM sleep_records WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    fun observeRecordsBetween(startDate: String, endDate: String): Flow<List<SleepRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: SleepRecord)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<SleepRecord>)

    @Delete
    suspend fun delete(record: SleepRecord)

    @Query("DELETE FROM sleep_records")
    suspend fun deleteAll()
}
