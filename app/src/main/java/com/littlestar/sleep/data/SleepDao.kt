package com.littlestar.sleep.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {
    @androidx.room.Transaction
    suspend fun replaceIfUnchanged(babyId: Long, date: String, expected: SleepRecord?, next: SleepRecord?): Boolean {
        val current = getRecord(babyId, date)
        if (current != expected) return false
        if (next != null) {
            require(next.babyId == babyId && next.date == date)
            upsertRecord(next)
        } else if (current != null) deleteRecord(current)
        return true
    }


    @Query("SELECT * FROM baby_profiles ORDER BY id ASC")
    fun observeAllBabies(): Flow<List<BabyProfile>>

    @Query("SELECT * FROM baby_profiles ORDER BY id ASC")
    suspend fun getAllBabiesOnce(): List<BabyProfile>

    @Query("SELECT * FROM baby_profiles WHERE id = :babyId LIMIT 1")
    suspend fun getBabyById(babyId: Long): BabyProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBaby(baby: BabyProfile): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBabies(babies: List<BabyProfile>)

    @Update
    suspend fun updateBaby(baby: BabyProfile)

    @Delete
    suspend fun deleteBaby(baby: BabyProfile)

    @Query("SELECT * FROM sleep_records WHERE babyId = :babyId ORDER BY date DESC")
    fun observeRecordsForBaby(babyId: Long): Flow<List<SleepRecord>>

    @Query("SELECT * FROM sleep_records WHERE babyId = :babyId ORDER BY date DESC")
    suspend fun getRecordsForBabyOnce(babyId: Long): List<SleepRecord>

    @Query("SELECT * FROM sleep_records ORDER BY babyId ASC, date DESC")
    suspend fun getAllRecordsGlobalOnce(): List<SleepRecord>

    @Query("SELECT * FROM sleep_records WHERE babyId = :babyId AND date = :date LIMIT 1")
    suspend fun getRecord(babyId: Long, date: String): SleepRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: SleepRecord)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(records: List<SleepRecord>)

    @Delete
    suspend fun deleteRecord(record: SleepRecord)

    @Query("DELETE FROM sleep_records WHERE babyId = :babyId")
    suspend fun deleteRecordsForBaby(babyId: Long)

    @Query("SELECT * FROM ai_reports WHERE babyId = :babyId ORDER BY createdAt DESC LIMIT 20")
    fun observeAiReportsForBaby(babyId: Long): Flow<List<AiReportRecord>>

    @Query("SELECT * FROM ai_reports ORDER BY createdAt DESC")
    suspend fun getAllAiReportsGlobalOnce(): List<AiReportRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiReport(report: AiReportRecord): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiReports(reports: List<AiReportRecord>)

    @Delete
    suspend fun deleteAiReport(report: AiReportRecord)

    @Query("DELETE FROM ai_reports WHERE babyId = :babyId")
    suspend fun deleteAiReportsForBaby(babyId: Long)
}
