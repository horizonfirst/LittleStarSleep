package com.littlestar.sleep.data

import kotlinx.coroutines.flow.Flow

class SleepRepository(private val dao: SleepDao) {

    val allBabies: Flow<List<BabyProfile>> = dao.observeAllBabies()

    suspend fun ensureDefaultBaby(): BabyProfile {
        val existing = dao.getAllBabiesOnce()
        if (existing.isNotEmpty()) return existing.first()
        val id = dao.insertBaby(
            BabyProfile(
                name = "小宝贝",
                gender = "宝宝",
                birthDate = "",
                avatarKey = BabyAvatar.BEAR.key
            )
        )
        return dao.getBabyById(id) ?: BabyProfile(id = id, name = "小宝贝")
    }

    suspend fun getAllBabiesOnce(): List<BabyProfile> = dao.getAllBabiesOnce()

    suspend fun getBabyById(id: Long): BabyProfile? = dao.getBabyById(id)

    suspend fun addBaby(baby: BabyProfile): Long = dao.insertBaby(baby)

    suspend fun insertBabies(babies: List<BabyProfile>) = dao.insertBabies(babies)

    suspend fun updateBaby(baby: BabyProfile) = dao.updateBaby(baby)

    suspend fun deleteBabyAndData(baby: BabyProfile) {
        dao.deleteRecordsForBaby(baby.id)
        dao.deleteAiReportsForBaby(baby.id)
        dao.deleteBaby(baby)
    }

    fun observeRecords(babyId: Long): Flow<List<SleepRecord>> = dao.observeRecordsForBaby(babyId)

    suspend fun getRecordsOnce(babyId: Long): List<SleepRecord> = dao.getRecordsForBabyOnce(babyId)

    suspend fun getAllRecordsGlobalOnce(): List<SleepRecord> = dao.getAllRecordsGlobalOnce()

    suspend fun getRecord(babyId: Long, date: String): SleepRecord? = dao.getRecord(babyId, date)

    suspend fun saveRecord(record: SleepRecord) = dao.upsertRecord(record)

    suspend fun saveRecords(records: List<SleepRecord>) = dao.upsertRecords(records)

    suspend fun deleteRecord(record: SleepRecord) = dao.deleteRecord(record)

    suspend fun clearRecordsForBaby(babyId: Long) = dao.deleteRecordsForBaby(babyId)

    fun observeAiReports(babyId: Long): Flow<List<AiReportRecord>> = dao.observeAiReportsForBaby(babyId)

    suspend fun getAllAiReportsGlobalOnce(): List<AiReportRecord> = dao.getAllAiReportsGlobalOnce()

    suspend fun saveAiReport(report: AiReportRecord): Long = dao.insertAiReport(report)

    suspend fun saveAiReports(reports: List<AiReportRecord>) = dao.insertAiReports(reports)

    suspend fun deleteAiReport(report: AiReportRecord) = dao.deleteAiReport(report)
}
