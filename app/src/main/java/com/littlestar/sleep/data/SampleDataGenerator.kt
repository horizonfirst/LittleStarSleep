package com.littlestar.sleep.data

import com.littlestar.sleep.domain.TimeUtils
import java.time.LocalDate

/**
 * 生成 21 天贴近真实家庭作息的演示数据，帮助用户首次安装即可直观体验周/月曲线与智能推算功能
 */
object SampleDataGenerator {

    fun generateLast21Days(today: LocalDate = LocalDate.now()): List<SleepRecord> {
        val pattern = listOf(
            SampleItem(20, 40, 21, 0, 7, 15, WakeUpStatus.REFRESHED, "睡前讲了两个绘本，状态很好"),
            SampleItem(20, 45, 21, 5, 7, 20, WakeUpStatus.REFRESHED, "自己醒来唱儿歌"),
            SampleItem(21, 15, 21, 40, 7, 25, WakeUpStatus.MILD_RELUCTANCE, "晚上玩积木兴奋，睡晚了"),
            SampleItem(20, 50, 21, 10, 7, 15, WakeUpStatus.REFRESHED, "规律作息"),
            SampleItem(21, 30, 22, 0, 7, 30, WakeUpStatus.HEAVY_RELUCTANCE, "周末外婆家回来晚了，早上赖床20分钟"),
            SampleItem(21, 20, 21, 50, 7, 40, WakeUpStatus.HEAVY_RELUCTANCE, "周末睡得偏晚，有起床气"),
            SampleItem(20, 35, 20, 58, 7, 10, WakeUpStatus.REFRESHED, "周日提前洗漱上床"),
            SampleItem(20, 45, 21, 2, 7, 15, WakeUpStatus.REFRESHED, "入睡很顺利"),
            SampleItem(20, 55, 21, 20, 7, 20, WakeUpStatus.MILD_RELUCTANCE, "叫了两遍才起"),
            SampleItem(20, 30, 21, 5, 7, 15, WakeUpStatus.REFRESHED, "稍早上床，翻了会儿才睡"),
            SampleItem(21, 5, 21, 30, 7, 25, WakeUpStatus.MILD_RELUCTANCE, "喝奶磨蹭了"),
            SampleItem(21, 25, 21, 55, 7, 30, WakeUpStatus.HEAVY_RELUCTANCE, "睡前看动画片太晚，早上死活不起"),
            SampleItem(20, 50, 21, 12, 7, 20, WakeUpStatus.REFRESHED, "白天户外活动多，睡得香"),
            SampleItem(20, 40, 21, 0, 7, 10, WakeUpStatus.REFRESHED, "准时上床"),
            SampleItem(20, 45, 21, 8, 7, 18, WakeUpStatus.REFRESHED, "精神饱满去幼儿园"),
            SampleItem(21, 10, 21, 35, 7, 25, WakeUpStatus.MILD_RELUCTANCE, "稍微赖床8分钟"),
            SampleItem(20, 50, 21, 10, 7, 15, WakeUpStatus.REFRESHED, "主动自己穿衣服"),
            SampleItem(20, 35, 20, 55, 7, 12, WakeUpStatus.REFRESHED, "状态极佳"),
            SampleItem(21, 20, 21, 48, 7, 35, WakeUpStatus.HEAVY_RELUCTANCE, "聚餐回家晚，次日明显赖床"),
            SampleItem(20, 45, 21, 5, 7, 15, WakeUpStatus.REFRESHED, "恢复正常作息"),
            SampleItem(20, 40, 21, 0, 7, 18, WakeUpStatus.REFRESHED, "昨晚入睡很快")
        )

        return pattern.mapIndexed { index, item ->
            val date = today.minusDays((pattern.size - index).toLong())
            val bed = TimeUtils.nightClockToOffsetMinutes(item.bh, item.bm)
            val sleep = TimeUtils.nightClockToOffsetMinutes(item.sh, item.sm)
            val wake = TimeUtils.morningClockToOffsetMinutes(item.wh, item.wm)
            SleepRecord(
                date = TimeUtils.formatDate(date),
                bedtimeMinutes = bed,
                sleepTimeMinutes = sleep,
                wakeUpTimeMinutes = wake,
                wakeUpStatusCode = item.status.code,
                note = item.note
            )
        }
    }

    private data class SampleItem(
        val bh: Int,
        val bm: Int,
        val sh: Int,
        val sm: Int,
        val wh: Int,
        val wm: Int,
        val status: WakeUpStatus,
        val note: String
    )
}
