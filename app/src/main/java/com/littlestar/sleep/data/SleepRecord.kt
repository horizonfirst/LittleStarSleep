package com.littlestar.sleep.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 单日睡眠记录实体
 *
 * 时间坐标统一使用「距离当天中午 12:00 的分钟偏移量」，彻底避免跨零点（如 23:45 上床、00:15 入睡）导致的计算与绘图断崖问题：
 * - 当天 20:30 -> (20 - 12) * 60 + 30 = 510
 * - 当天 21:00 -> 540
 * - 次日 00:15 -> (0 + 12) * 60 + 15 = 735
 * - 次日 07:30 -> (7 + 12) * 60 + 30 = 1170
 */
@Entity(tableName = "sleep_records")
data class SleepRecord(
    @PrimaryKey
    val date: String, // 格式: yyyy-MM-dd，代表入睡当晚的日期
    val bedtimeMinutes: Int, // 上床时间（距当天12:00的分钟数）
    val sleepTimeMinutes: Int, // 实际入睡时间（距当天12:00的分钟数）
    val wakeUpTimeMinutes: Int? = null, // 次日起床时间（可选，距当天12:00的分钟数）
    val wakeUpStatusCode: Int = WakeUpStatus.PENDING.code,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val wakeUpStatus: WakeUpStatus
        get() = WakeUpStatus.fromCode(wakeUpStatusCode)

    /** 入睡耗时（分钟） */
    val sleepLatencyMinutes: Int
        get() = (sleepTimeMinutes - bedtimeMinutes).coerceAtLeast(0)

    /** 夜间总睡眠时长（分钟），若未填写起床时间则为 null */
    val totalSleepMinutes: Int?
        get() = wakeUpTimeMinutes?.let { (it - sleepTimeMinutes).coerceAtLeast(0) }
}
