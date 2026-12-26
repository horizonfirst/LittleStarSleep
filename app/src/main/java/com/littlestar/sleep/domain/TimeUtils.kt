package com.littlestar.sleep.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeUtils {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val shortDateFormatter = DateTimeFormatter.ofPattern("M/d")
    private val cnDateFormatter = DateTimeFormatter.ofPattern("M月d日")

    fun formatDate(date: LocalDate): String = date.format(dateFormatter)

    fun parseDate(dateStr: String): LocalDate = LocalDate.parse(dateStr, dateFormatter)

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatChineseDate(date: LocalDate): String {
        val weekday = when (date.dayOfWeek.value) {
            1 -> "周一"
            2 -> "周二"
            3 -> "周三"
            4 -> "周四"
            5 -> "周五"
            6 -> "周六"
            else -> "周日"
        }
        return "${date.format(cnDateFormatter)} $weekday"
    }

    /**
     * 夜间打卡归属日期：凌晨 00:00~04:59 记入前一天晚上的睡眠记录
     */
    fun currentSleepTargetDate(
        nowDate: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now()
    ): LocalDate {
        return if (nowTime.hour < 5) nowDate.minusDays(1) else nowDate
    }

    /**
     * 将夜间时间（如 19:00 ~ 次日 05:59）转换为距离当天中午 12:00 的分钟数
     */
    fun nightClockToOffsetMinutes(hour: Int, minute: Int): Int {
        return if (hour >= 12) {
            (hour - 12) * 60 + minute
        } else {
            (hour + 12) * 60 + minute
        }
    }

    /**
     * 将次日早上起床时间（如 05:00 ~ 13:59）转换为距离前一天中午 12:00 的分钟数
     */
    fun morningClockToOffsetMinutes(hour: Int, minute: Int): Int {
        return (hour + 12) * 60 + minute
    }

    fun parseClockToNightOffset(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return nightClockToOffsetMinutes(h, m)
    }

    fun parseClockToMorningOffset(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return morningClockToOffsetMinutes(h, m)
    }

    /**
     * 将距离中午 12:00 的分钟偏移量还原为 24 小时制 (hour, minute)
     */
    fun offsetMinutesToClock(offsetMinutes: Int): Pair<Int, Int> {
        val normalized = ((offsetMinutes + 12 * 60) % (24 * 60) + (24 * 60)) % (24 * 60)
        return (normalized / 60) to (normalized % 60)
    }

    /**
     * 格式化为 HH:mm
     */
    fun formatOffsetMinutes(offsetMinutes: Int): String {
        val (h, m) = offsetMinutesToClock(offsetMinutes)
        return String.format(Locale.getDefault(), "%02d:%02d", h, m)
    }

    fun formatClock(hour: Int, minute: Int): String {
        return String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    }

    fun currentNightOffsetMinutes(): Int {
        val now = LocalTime.now()
        return nightClockToOffsetMinutes(now.hour, now.minute)
    }

    fun currentMorningOffsetMinutes(): Int {
        val now = LocalTime.now()
        return morningClockToOffsetMinutes(now.hour, now.minute)
    }

    fun formatDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours == 0 -> "${mins}分钟"
            mins == 0 -> "${hours}小时"
            else -> "${hours}小时${mins}分"
        }
    }

    fun roundToNearest5Minutes(offsetMinutes: Int): Int {
        return ((offsetMinutes + 2) / 5) * 5
    }
}
