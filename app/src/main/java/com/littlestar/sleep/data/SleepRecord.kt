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
    val updatedAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "'record'") val stage: String = "record",
    val lightsOutMinutes: Int? = null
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

    // 旧记录没有熄灯时间，不能用上床时间推算哄睡耗时。
    val sleepLatencyMinutes: Int?
        get() = lightsOutMinutes?.takeIf {
            stage in listOf("record", "sleep", "again", "awake") && it in bedtimeMinutes..sleepTimeMinutes
        }?.let { sleepTimeMinutes - it }

    val totalDaytimeNapMinutes: Int
        get() = naps.sumOf { it.durationMinutes }

    val lastNapEndDayMinutes: Int?
        get() = naps.maxOfOrNull { it.endMinutes }

    val awakeMinutes: Int
        get() {
            val end = wakeUpTimeMinutes ?: Int.MAX_VALUE
            var cursor = sleepTimeMinutes
            var sum = 0
            nightWakings.sortedBy { it.timeOffsetMinutes }.forEach { w ->
                val start = maxOf(cursor, w.timeOffsetMinutes)
                val finish = minOf(end, w.timeOffsetMinutes + w.durationMinutes)
                if (finish > start) {
                    sum += finish - start
                    cursor = finish
                }
            }
            return sum
        }

    val totalNightSleepMinutes: Int?
        get() = wakeUpTimeMinutes?.takeIf { it > sleepTimeMinutes }
            ?.let { (it - sleepTimeMinutes - awakeMinutes).coerceAtLeast(0) }

    val total24hSleepMinutes: Int?
        get() = totalNightSleepMinutes?.let { it + totalDaytimeNapMinutes }

    val wakeWindowBeforeBedMinutes: Int?
        get() {
            val napEndDay = lastNapEndDayMinutes ?: return null
            val bedDayMinutes = bedtimeMinutes + 12 * 60
            return (bedDayMinutes - napEndDay).takeIf { it > 0 }
        }
}
