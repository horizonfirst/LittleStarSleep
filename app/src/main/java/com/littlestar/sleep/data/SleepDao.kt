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

    // ===== 宝宝档案 =====
    @Query("SELECT * FROM baby_profiles ORDER BY id ASC")
    fun observeAllBabies(): Flow<List<BabyProfile>>

    @Query("SELECT * FROM baby_profiles ORDER BY id ASC")
    suspend fun getAllBabiesOnce(): List<BabyProfile>

    @Query("SELECT * FROM baby_profiles WHERE id = :babyId LIMIT 1")
    suspend fun getBabyById(babyId: Long): BabyProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBaby(baby: BabyProfile): Long

    @Update
    suspend fun updateBaby(baby: BabyProfile)

    @Delete
    suspend fun deleteBaby(baby: BabyProfile)

    // ===== 睡眠记录 =====
    @Query("SELECT * FROM sleep_records WHERE babyId = :babyId ORDER BY date DESC")
    fun observeRecordsForBaby(babyId: Long): Flow<List<SleepRecord>>

    @Query("SELECT * FROM sleep_records WHERE babyId = :babyId ORDER BY date DESC")
    suspend fun getRecordsForBabyOnce(babyId: Long): List<SleepRecord>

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

    // ===== AI 分析报告 =====
    @Query("SELECT * FROM ai_reports WHERE babyId = :babyId ORDER BY createdAt DESC LIMIT 20")
    fun observeAiReportsForBaby(babyId: Long): Flow<List<AiReportRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiReport(report: AiReportRecord): Long

    @Delete
    suspend fun deleteAiReport(report: AiReportRecord)

    @Query("DELETE FROM ai_reports WHERE babyId = :babyId")
    suspend fun deleteAiReportsForBaby(babyId: Long)
}
