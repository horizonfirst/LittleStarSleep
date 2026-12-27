package com.littlestar.sleep.domain

/**
 * 依据美国睡眠医学学会 (AASM) 儿童睡眠指南匹配的月龄/岁数睡眠基准与清醒窗口推算 [B, C]
 */
data class AgeSleepBenchmark(
    val ageGroupLabel: String,
    val minTotalMinutes: Int,
    val maxTotalMinutes: Int,
    val recommendedNapText: String,
    val minWakeWindowMinutes: Int, // 末次小睡醒来至晚上上床的最短建议清醒间隔
    val maxWakeWindowMinutes: Int  // 末次小睡醒来至晚上上床的最长建议清醒间隔
) {
    fun evaluateTotalSleep(avgTotal24hMinutes: Int): SleepSufficiency {
        return when {
            avgTotal24hMinutes < minTotalMinutes - 20 -> SleepSufficiency.INSUFFICIENT
            avgTotal24hMinutes > maxTotalMinutes + 30 -> SleepSufficiency.ABUNDANT
            else -> SleepSufficiency.OPTIMAL
        }
    }
}

enum class SleepSufficiency(val label: String) {
    INSUFFICIENT("偏少"),
    OPTIMAL("适中充足"),
    ABUNDANT("偏长")
}

data class WakeWindowSuggestion(
    val lastNapEndText: String,
    val suggestedBedStartText: String,
    val suggestedBedEndText: String,
    val windowDescription: String
)

object SleepBenchmark {

    fun forAgeMonths(ageMonths: Int?): AgeSleepBenchmark {
        val months = ageMonths ?: 36 // 未填写生日时默认按 3 岁学龄前参考
        return when {
            months < 4 -> AgeSleepBenchmark(
                ageGroupLabel = "0~3个月新生儿",
                minTotalMinutes = 14 * 60,
                maxTotalMinutes = 17 * 60,
                recommendedNapText = "3~5次小睡，按需睡眠",
                minWakeWindowMinutes = 90,
                maxWakeWindowMinutes = 120
            )
            months < 12 -> AgeSleepBenchmark(
                ageGroupLabel = "4~11个月婴儿",
                minTotalMinutes = 12 * 60,
                maxTotalMinutes = 16 * 60,
                recommendedNapText = "2~3次小睡（共2.5~4小时）",
                minWakeWindowMinutes = 180,
                maxWakeWindowMinutes = 240
            )
            months < 24 -> AgeSleepBenchmark(
                ageGroupLabel = "1~2岁幼儿",
                minTotalMinutes = 11 * 60,
                maxTotalMinutes = 14 * 60,
                recommendedNapText = "1~2次午睡（共1.5~2.5小时）",
                minWakeWindowMinutes = 270,
                maxWakeWindowMinutes = 330
            )
            months < 60 -> AgeSleepBenchmark(
                ageGroupLabel = "3~5岁学龄前",
                minTotalMinutes = 10 * 60,
                maxTotalMinutes = 13 * 60,
                recommendedNapText = "1次午睡（约1~2小时，建议15:00前结束）",
                minWakeWindowMinutes = 300,
                maxWakeWindowMinutes = 375
            )
            months < 144 -> AgeSleepBenchmark(
                ageGroupLabel = "6~12岁学龄儿童",
                minTotalMinutes = 9 * 60,
                maxTotalMinutes = 12 * 60,
                recommendedNapText = "可不午睡或短休20~30分钟",
                minWakeWindowMinutes = 360,
                maxWakeWindowMinutes = 420
            )
            else -> AgeSleepBenchmark(
                ageGroupLabel = "13岁及以上青少年",
                minTotalMinutes = 8 * 60,
                maxTotalMinutes = 10 * 60,
                recommendedNapText = "午休不超过30分钟",
                minWakeWindowMinutes = 360,
                maxWakeWindowMinutes = 450
            )
        }
    }

    /**
     * [B] 根据末次小睡结束时间与月龄，推算当晚最佳上床清醒窗口
     */
    fun computeWakeWindowSuggestion(
        lastNapEndDayMinutes: Int?,
        ageMonths: Int?
    ): WakeWindowSuggestion? {
        if (lastNapEndDayMinutes == null) return null
        val bench = forAgeMonths(ageMonths)
        val startBedDay = lastNapEndDayMinutes + bench.minWakeWindowMinutes
        val endBedDay = lastNapEndDayMinutes + bench.maxWakeWindowMinutes
        val startText = TimeUtils.formatDayMinutes(TimeUtils.roundToNearest5Minutes(startBedDay))
        val endText = TimeUtils.formatDayMinutes(TimeUtils.roundToNearest5Minutes(endBedDay))
        val napEndText = TimeUtils.formatDayMinutes(lastNapEndDayMinutes)
        val minH = bench.minWakeWindowMinutes / 60.0
        val maxH = bench.maxWakeWindowMinutes / 60.0
        val windowStr = String.format("%.1f~%.1f小时", minH, maxH)
        return WakeWindowSuggestion(
            lastNapEndText = napEndText,
            suggestedBedStartText = startText,
            suggestedBedEndText = endText,
            windowDescription = "末次小睡 $napEndText 醒来，按${bench.ageGroupLabel}建议清醒窗口（$windowStr），今晚建议 $startText ~ $endText 之间上床最易入睡。"
        )
    }
}
