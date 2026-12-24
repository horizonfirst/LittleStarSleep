package com.littlestar.sleep.data

/**
 * 次日早上起床状态
 */
enum class WakeUpStatus(
    val code: Int,
    val label: String,
    val shortLabel: String,
    val description: String,
    val baseScore: Double
) {
    PENDING(
        code = 0,
        label = "待明早记录",
        shortLabel = "待记录",
        description = "明早起床后再来补充状态",
        baseScore = 0.0
    ),
    REFRESHED(
        code = 1,
        label = "自然醒 / 精神好",
        shortLabel = "精神好",
        description = "无赖床，醒来心情愉悦、精力充沛",
        baseScore = 100.0
    ),
    MILD_RELUCTANCE(
        code = 2,
        label = "轻度赖床",
        shortLabel = "轻度赖床",
        description = "需叫醒1~2次，磨蹭5~10分钟起床",
        baseScore = 55.0
    ),
    HEAVY_RELUCTANCE(
        code = 3,
        label = "明显赖床 / 起床气",
        shortLabel = "明显赖床",
        description = "很难叫醒、哭闹或赖床超过15分钟",
        baseScore = 15.0
    );

    companion object {
        fun fromCode(code: Int): WakeUpStatus =
            entries.firstOrNull { it.code == code } ?: PENDING
    }
}
