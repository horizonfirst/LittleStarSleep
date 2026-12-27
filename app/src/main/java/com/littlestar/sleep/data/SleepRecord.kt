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
    val date: String, // yyyy-MM-dd，入睡当晚日期
    val bedtimeMinutes: Int, // 上床时间（距当天中午12:00的分钟偏移）
    val sleepTimeMinutes: Int, // 实际入睡时间（距当天中午12:00的分钟偏移）
    val wakeUpTimeMinutes: Int? = null, // 次日起床时间（可选，距当天中午12:00的分钟偏移）
    val wakeUpStatusCode: Int = WakeUpStatus.PENDING.code,
    val napsSerialized: String = "", // 白天小睡记录："13:00-14:30;16:00-16:30"
    val nightWakingsSerialized: String = "", // 夜醒记录："02:15|喝奶/找安抚"
    val bedtimeTags: String = "", // 睡前影响因子标签："看屏幕/动画|户外大运动"
    val completedRituals: String = "", // 睡前仪式完成项："收好玩具|洗漱刷牙"
    val note: String = "",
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

    /** 夜间入睡耗时（分钟） */
    val sleepLatencyMinutes: Int
        get() = (sleepTimeMinutes - bedtimeMinutes).coerceAtLeast(0)

    /** 白天总小睡时长（分钟） */
    val totalDaytimeNapMinutes: Int
        get() = naps.sumOf { it.durationMinutes }

    /** 末次小睡结束时间（距当天 00:00 的分钟数） */
    val lastNapEndDayMinutes: Int?
        get() = naps.maxOfOrNull { it.endMinutes }

    /** 夜间睡眠时长（分钟） */
    val totalNightSleepMinutes: Int?
        get() = wakeUpTimeMinutes?.let { (it - sleepTimeMinutes).coerceAtLeast(0) }

    /** 24小时总睡眠时长（夜间睡眠 + 白天小睡） */
    val total24hSleepMinutes: Int?
        get() = totalNightSleepMinutes?.let { it + totalDaytimeNapMinutes }

    /** 末次小睡醒来至晚上上床的清醒间隔（分钟） */
    val wakeWindowBeforeBedMinutes: Int?
        get() {
            val napEndDay = lastNapEndDayMinutes ?: return null
            // 将晚上上床时间（距12:00偏移）转为距当天 00:00 的分钟数
            val bedDayMinutes = bedtimeMinutes + 12 * 60
            return (bedDayMinutes - napEndDay).takeIf { it > 0 }
        }
}
