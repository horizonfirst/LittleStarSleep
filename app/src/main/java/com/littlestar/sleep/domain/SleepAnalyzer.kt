package com.littlestar.sleep.domain

import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.min
import kotlin.math.roundToInt

enum class ConfidenceLevel(val label: String, val detail: String) {
    INSUFFICIENT("数据积累中", "至少需要 3 天包含「起床状态」的记录才能开始推算"),
    LOW("初步推算", "样本较少（3~6天），建议继续记录以提升准确度"),
    MEDIUM("趋势显现", "已积累 7~13 天数据，规律较为清晰"),
    HIGH("精准推算", "已积累 14 天以上数据，推算结果稳定可靠")
}

data class OptimalSleepAnalysis(
    val totalRecords: Int,
    val evaluatedRecords: Int,
    val confidence: ConfidenceLevel,
    val recommendedBedtimeMinutes: Int?,
    val recommendedSleepTimeMinutes: Int?,
    val avgBedtimeMinutes: Int?,
    val avgSleepTimeMinutes: Int?,
    val avgLatencyMinutes: Int?,
    val avgTotalSleepMinutes: Int?,
    val refreshedRatePercent: Int?,
    val lateThresholdMinutes: Int?,
    val insights: List<String>
)

/**
 * 宝宝最佳上床与入睡时间推算引擎
 *
 * 算法思路：
 * 1. 对每一天已填写「次日起床状态」的记录进行综合质量评分：
 *    - 起床状态占主导：自然醒(100分) > 轻度赖床(55分) > 明显赖床(15分)
 *    - 入睡耗时调节：10~25分钟为理想入睡窗口（+10分）；超过35分钟说明上床过早或睡前过于兴奋（扣分）；
 *      小于5分钟秒睡说明可能已过度疲惫（轻度扣分）。
 *    - 近期加权：近14天记录权重提升 1.25 倍，随孩子月龄/作息成长自动适应。
 * 2. 筛选「自然醒」样本（若不足则取高分样本并结合赖床纠偏），通过加权平均推算出最佳入睡时间与最佳上床时间。
 * 3. 对比「自然醒日」与「赖床日」的入睡时间分布，识别出「易赖床警戒线」并生成可执行建议。
 */
object SleepAnalyzer {

    private const val MIN_REQUIRED_EVALUATED = 3

    fun analyze(records: List<SleepRecord>, today: LocalDate = LocalDate.now()): OptimalSleepAnalysis {
        if (records.isEmpty()) {
            return OptimalSleepAnalysis(
                totalRecords = 0,
                evaluatedRecords = 0,
                confidence = ConfidenceLevel.INSUFFICIENT,
                recommendedBedtimeMinutes = null,
                recommendedSleepTimeMinutes = null,
                avgBedtimeMinutes = null,
                avgSleepTimeMinutes = null,
                avgLatencyMinutes = null,
                avgTotalSleepMinutes = null,
                refreshedRatePercent = null,
                lateThresholdMinutes = null,
                insights = listOf("开始记录今晚的上床与入睡时间，明早补充起床状态，积累 3 天后即可推算专属作息！")
            )
        }

        val avgBed = records.map { it.bedtimeMinutes }.average().roundToInt()
        val avgSleep = records.map { it.sleepTimeMinutes }.average().roundToInt()
        val avgLatency = records.map { it.sleepLatencyMinutes }.average().roundToInt()
        val totalSleeps = records.mapNotNull { it.totalSleepMinutes }
        val avgTotalSleep = if (totalSleeps.isNotEmpty()) totalSleeps.average().roundToInt() else null

        val evaluated = records.filter { it.wakeUpStatus != WakeUpStatus.PENDING }
        val evaluatedCount = evaluated.size

        if (evaluatedCount < MIN_REQUIRED_EVALUATED) {
            val remaining = MIN_REQUIRED_EVALUATED - evaluatedCount
            return OptimalSleepAnalysis(
                totalRecords = records.size,
                evaluatedRecords = evaluatedCount,
                confidence = ConfidenceLevel.INSUFFICIENT,
                recommendedBedtimeMinutes = null,
                recommendedSleepTimeMinutes = null,
                avgBedtimeMinutes = avgBed,
                avgSleepTimeMinutes = avgSleep,
                avgLatencyMinutes = avgLatency,
                avgTotalSleepMinutes = avgTotalSleep,
                refreshedRatePercent = null,
                lateThresholdMinutes = null,
                insights = listOf(
                    "目前已记录 ${records.size} 天，其中 $evaluatedCount 天已填写次日起床状态。",
                    "再补充 $remaining 天「早上起床状态」，系统就能自动推算最佳上床与入睡时间。"
                )
            )
        }

        val confidence = when {
            evaluatedCount >= 14 -> ConfidenceLevel.HIGH
            evaluatedCount >= 7 -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.LOW
        }

        val refreshedRecords = evaluated.filter { it.wakeUpStatus == WakeUpStatus.REFRESHED }
        val reluctantRecords = evaluated.filter {
            it.wakeUpStatus == WakeUpStatus.MILD_RELUCTANCE ||
                it.wakeUpStatus == WakeUpStatus.HEAVY_RELUCTANCE
        }
        val refreshedRate = ((refreshedRecords.size.toDouble() / evaluatedCount) * 100).roundToInt()

        data class ScoredRecord(val record: SleepRecord, val weight: Double)

        val scored = evaluated.map { rec ->
            val latency = rec.sleepLatencyMinutes
            val latencyAdjust = when {
                latency in 10..25 -> 10.0
                latency > 35 -> -min(20.0, (latency - 35) * 0.6)
                latency < 5 -> -5.0
                else -> 0.0
            }
            val qualityScore = (rec.wakeUpStatus.baseScore + latencyAdjust).coerceAtLeast(5.0)
            val daysAgo = try {
                ChronoUnit.DAYS.between(TimeUtils.parseDate(rec.date), today).coerceAtLeast(0)
            } catch (_: Exception) {
                0L
            }
            val recencyFactor = if (daysAgo <= 14) 1.25 else 1.0
            ScoredRecord(rec, qualityScore * recencyFactor)
        }

        val recommendedSleepRaw: Int
        val recommendedBedRaw: Int
        var shiftedEarlierForReluctance = false

        if (refreshedRecords.size >= 2) {
            val goodScored = scored.filter { it.record.wakeUpStatus == WakeUpStatus.REFRESHED }
            val weightSum = goodScored.sumOf { it.weight }
            recommendedSleepRaw = (goodScored.sumOf { it.record.sleepTimeMinutes * it.weight } / weightSum).roundToInt()

            val idealLatency = (goodScored.sumOf { it.record.sleepLatencyMinutes * it.weight } / weightSum)
                .roundToInt()
                .coerceIn(12, 25)
            recommendedBedRaw = recommendedSleepRaw - idealLatency
        } else {
            val topHalf = scored.sortedByDescending { it.weight }.take((scored.size + 1) / 2)
            val weightSum = topHalf.sumOf { it.weight }
            val baseSleep = (topHalf.sumOf { it.record.sleepTimeMinutes * it.weight } / weightSum).roundToInt()
            val shift = if (refreshedRecords.isEmpty()) 20 else 10
            shiftedEarlierForReluctance = true
            recommendedSleepRaw = baseSleep - shift
            val idealLatency = avgLatency.coerceIn(15, 25)
            recommendedBedRaw = recommendedSleepRaw - idealLatency
        }

        val recBed = TimeUtils.roundToNearest5Minutes(recommendedBedRaw)
        val recSleep = TimeUtils.roundToNearest5Minutes(recommendedSleepRaw)

        val lateThreshold = if (refreshedRecords.isNotEmpty() && reluctantRecords.isNotEmpty()) {
            val goodAvgSleep = refreshedRecords.map { it.sleepTimeMinutes }.average()
            val badAvgSleep = reluctantRecords.map { it.sleepTimeMinutes }.average()
            if (badAvgSleep > goodAvgSleep + 8) {
                TimeUtils.roundToNearest5Minutes(((goodAvgSleep + badAvgSleep) / 2.0).roundToInt())
            } else {
                null
            }
        } else {
            null
        }

        val insights = buildList {
            if (shiftedEarlierForReluctance) {
                add("近期早上赖床频率偏高，系统已在现有作息基础上建议提前 15~20 分钟入睡，建议连续尝试 5 天观察变化。")
            } else {
                add(
                    "在表现最好的「自然醒」记录中，宝宝多在 ${TimeUtils.formatOffsetMinutes(recSleep)} 左右入睡，" +
                        "提前约 ${recSleep - recBed} 分钟（${TimeUtils.formatOffsetMinutes(recBed)}）上床最合适。"
                )
            }

            if (lateThreshold != null) {
                val lateDays = evaluated.filter { it.sleepTimeMinutes >= lateThreshold }
                val lateReluctantCount = lateDays.count { it.wakeUpStatus != WakeUpStatus.REFRESHED }
                val lateReluctantPct = if (lateDays.isNotEmpty()) {
                    ((lateReluctantCount.toDouble() / lateDays.size) * 100).roundToInt()
                } else 0
                add(
                    "警戒线提醒：当入睡时间晚于 ${TimeUtils.formatOffsetMinutes(lateThreshold)} 时，" +
                        "次日出现赖床的概率达到 $lateReluctantPct%（${lateReluctantCount}/${lateDays.size}天）。"
                )
            }

            when {
                avgLatency > 32 -> add(
                    "平均入睡耗时 ${avgLatency} 分钟偏长，可能上床时还不困或睡前过于兴奋，建议睡前 30 分钟减少屏幕/剧烈玩耍，改用绘本或轻音乐过渡。"
                )
                avgLatency < 7 && reluctantRecords.size > refreshedRecords.size -> add(
                    "宝宝平均 ${avgLatency} 分钟即秒睡且次日易赖床，可能存在轻度睡眠不足，建议把上床时间再提前 15 分钟。"
                )
                else -> add(
                    "当前平均入睡耗时 ${avgLatency} 分钟，处于较为健康的睡前过渡节奏。"
                )
            }

            if (avgTotalSleep != null) {
                add("已记录起床时间的日期中，夜间平均睡眠时长为 ${TimeUtils.formatDuration(avgTotalSleep)}。")
            }
        }

        return OptimalSleepAnalysis(
            totalRecords = records.size,
            evaluatedRecords = evaluatedCount,
            confidence = confidence,
            recommendedBedtimeMinutes = recBed,
            recommendedSleepTimeMinutes = recSleep,
            avgBedtimeMinutes = avgBed,
            avgSleepTimeMinutes = avgSleep,
            avgLatencyMinutes = avgLatency,
            avgTotalSleepMinutes = avgTotalSleep,
            refreshedRatePercent = refreshedRate,
            lateThresholdMinutes = lateThreshold,
            insights = insights
        )
    }
}
