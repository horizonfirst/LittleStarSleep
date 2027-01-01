package com.littlestar.sleep.data

import com.littlestar.sleep.domain.TimeUtils

/**
 * 白天单次小睡/午睡记录（使用 0~1439 当天标准分钟数）
 */
data class NapEntry(
    val startMinutes: Int, // 距当天 00:00 的分钟数，例如 13:00 -> 780
    val endMinutes: Int    // 距当天 00:00 的分钟数，例如 14:30 -> 870
) {
    val durationMinutes: Int
        get() = (endMinutes - startMinutes).coerceAtLeast(0)

    fun formatRange(): String {
        val sh = (startMinutes / 60).coerceIn(0, 23)
        val sm = (startMinutes % 60).coerceIn(0, 59)
        val eh = (endMinutes / 60).coerceIn(0, 23)
        val em = (endMinutes % 60).coerceIn(0, 59)
        return "${TimeUtils.formatClock(sh, sm)}-${TimeUtils.formatClock(eh, em)}"
    }
}

/**
 * 夜间单次夜醒记录
 */
data class NightWakingEntry(
    val timeOffsetMinutes: Int, // 距入睡当天中午 12:00 的分钟偏移量
    val reason: String,
    val durationMinutes: Int = 0
) {
    fun formatClock(): String = TimeUtils.formatOffsetMinutes(timeOffsetMinutes)
}

object SleepExtrasCodec {

    val DEFAULT_BEDTIME_TAGS = listOf(
        "看屏幕/动画",
        "户外大运动",
        "未午睡",
        "睡前绘本",
        "喝奶/加餐",
        "生病鼻塞",
        "外出/换环境",
        "情绪兴奋"
    )

    val DEFAULT_WAKING_REASONS = listOf(
        "喝奶/找安抚",
        "踢被子/冷热",
        "夜惊/哭闹",
        "做梦/惊醒",
        "起夜上厕所",
        "生病不适"
    )

    val DEFAULT_RITUAL_STEPS = listOf(
        "收好玩具",
        "洗漱刷牙",
        "换好睡衣",
        "亲子绘本",
        "关灯晚安"
    )

    /** 序列化白天小睡为 "13:00-14:30;16:00-16:40" */
    fun encodeNaps(naps: List<NapEntry>): String {
        return naps.joinToString(";") { it.formatRange() }
    }

    fun decodeNaps(raw: String): List<NapEntry> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { token ->
            val parts = token.trim().split("-")
            if (parts.size != 2) return@mapNotNull null
            val start = parseDayClock(parts[0]) ?: return@mapNotNull null
            val end = parseDayClock(parts[1]) ?: return@mapNotNull null
            NapEntry(startMinutes = start, endMinutes = end.coerceAtLeast(start))
        }
    }

    /** 序列化夜醒为 "02:15|喝奶/找安抚;04:30|踢被子/冷热" */
    fun encodeNightWakings(wakings: List<NightWakingEntry>): String {
        return wakings.joinToString(";") { w ->
            val safeReason = w.reason.replace("|", "/").replace(";", "，")
            "${w.formatClock()}|$safeReason" + if (w.durationMinutes > 0) "|${w.durationMinutes}" else ""
        }
    }

    fun decodeNightWakings(raw: String): List<NightWakingEntry> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { token ->
            val parts = token.trim().split("|")
            if (parts.isEmpty()) return@mapNotNull null
            val offset = TimeUtils.parseClockToNightOffset(parts[0]) ?: return@mapNotNull null
            val reason = parts.getOrNull(1)?.ifBlank { "其他" } ?: "其他"
            NightWakingEntry(offset, reason, parts.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 1440) ?: 0)
        }
    }

    fun encodeCsvSet(items: Collection<String>): String {
        return items.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|")
    }

    fun decodeCsvSet(raw: String): Set<String> {
        if (raw.isBlank()) return emptySet()
        return raw.split("|", ",", "，").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    private fun parseDayClock(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}
