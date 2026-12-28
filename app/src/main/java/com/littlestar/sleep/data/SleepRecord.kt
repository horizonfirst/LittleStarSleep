package com.littlestar.sleep.data

import androidx.room.Entity

/**
 * 单日宝宝睡眠综合记录实体（按 babyId + date 联合主键隔离多宝宝数据）
 */
@Entity(
    tableName = "sleep_records",
    primaryKeys = ["babyId", "date"]
)
data class SleepRecord(
    val babyId: Long = 1L,
    val date: String,
    val bedtimeMinutes: Int,
    val sleepTimeMinutes: Int,
    val wakeUpTimeMinutes: Int? = null,
    val wakeUpStatusCode: Int = WakeUpStatus.PENDING.code,
    val napsSerialized: String = "",
    val nightWakingsSerialized: String = "",
    val bedtimeTags: String = "",
    val completedRituals: String = "",
    val note: String = "",
    val excludeFromAnalysis: Boolean = false, // 特殊日（生病/出游/聚餐），勾选后不拉偏最佳作息推算
    val updatedAt: Long = System.currentTimeMillis()
) {
    val wakeUpStatus: WakeUpStatus
        get() = WakeUpStatus.fromCode(wakeUpStatusCode)

    val naps: List<NapEntry>
        get() = SleepExtrasCodec.decodeNaps(napsSerialized)

    val nightWakings: List<NightWakingEntry>
        get() = SleepExtrasCodec.decodeNightWakings(nightWakingsSerialized)

    val bedtimeTagSet: Set<String>
        get() = SleepExtrasCodec.decodeCsvSet(bedtimeTags)

    val completedRitualSet: Set<String>
        get() = SleepExtrasCodec.decodeCsvSet(completedRituals)

    val sleepLatencyMinutes: Int
        get() = (sleepTimeMinutes - bedtimeMinutes).coerceAtLeast(0)

    val totalDaytimeNapMinutes: Int
        get() = naps.sumOf { it.durationMinutes }

    val lastNapEndDayMinutes: Int?
        get() = naps.maxOfOrNull { it.endMinutes }

    val totalNightSleepMinutes: Int?
        get() = wakeUpTimeMinutes?.let { (it - sleepTimeMinutes).coerceAtLeast(0) }

    val total24hSleepMinutes: Int?
        get() = totalNightSleepMinutes?.let { it + totalDaytimeNapMinutes }

    val wakeWindowBeforeBedMinutes: Int?
        get() {
            val napEndDay = lastNapEndDayMinutes ?: return null
            val bedDayMinutes = bedtimeMinutes + 12 * 60
            return (bedDayMinutes - napEndDay).takeIf { it > 0 }
        }
}
