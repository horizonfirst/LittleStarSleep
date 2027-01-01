package com.littlestar.sleep.domain

import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

enum class ConfidenceLevel(val label: String, val detail: String) {
    INSUFFICIENT("数据积累中", "至少需要 3 天包含「起床状态」的常规记录才能开始推算"),
    LOW("初步推算", "样本较少（3~6天），建议继续记录以提升准确度"),
    MEDIUM("趋势显现", "已积累 7~13 天数据，规律较为清晰"),
    HIGH("精准推算", "已积累 14 天以上数据，推算结果稳定可靠")
}

data class WeekdayWeekendStats(
    val weekdayCount: Int,
    val weekendCount: Int,
    val weekdayAvgBedMinutes: Int?,
    val weekendAvgBedMinutes: Int?,
    val weekdayAvgSleepMinutes: Int?,
    val weekendAvgSleepMinutes: Int?,
    val weekdayRefreshedRate: Int?,
    val weekendRefreshedRate: Int?,
    val socialJetlagMinutes: Int?
)

data class DaytimeNapAnalysis(
    val daysWithNaps: Int,
    val avgNapMinutesOnNapDays: Int?,
    val avgNapMinutesAllDays: Int?,
    val avgLatencyWithLongNap: Int?,
    val avgLatencyWithShortNap: Int?,
    val lateNapEndWarning: String?
)

data class OptimalSleepAnalysis(
    val totalRecords: Int,
    val excludedSpecialDays: Int,
    val evaluatedRecords: Int,
    val confidence: ConfidenceLevel,
    val recommendedBedtimeMinutes: Int?,
    val recommendedSleepTimeMinutes: Int?,
    val avgBedtimeMinutes: Int?,
    val avgSleepTimeMinutes: Int?,
    val avgLatencyMinutes: Int?,
    val avgNightSleepMinutes: Int?,
    val avgTotal24hSleepMinutes: Int?,
    val avgNightWakings: Double?,
    val refreshedRatePercent: Int?,
    val lateThresholdMinutes: Int?,
    val weekdayWeekend: WeekdayWeekendStats,
    val napAnalysis: DaytimeNapAnalysis,
    val topNegativeTags: List<Pair<String, Int>>,
    val insights: List<String>
)

object SleepAnalyzer {

    private const val MIN_REQUIRED_EVALUATED = 3

    fun analyze(
        allRecords: List<SleepRecord>,
        babyAgeMonths: Int? = null,
        today: LocalDate = LocalDate.now()
    ): OptimalSleepAnalysis {
        val emptyWW = WeekdayWeekendStats(0, 0, null, null, null, null, null, null, null)
        val emptyNap = DaytimeNapAnalysis(0, null, null, null, null, null)

        val excludedCount = allRecords.count { it.excludeFromAnalysis }
        val records = allRecords.filter { !it.excludeFromAnalysis && it.stage == "record" }

        if (records.isEmpty()) {
            val emptyHint = if (excludedCount > 0) {
                "当前有 $excludedCount 天被标记为「特殊日（不参与推算）」，记录常规作息满 3 天即可推算专属最佳时间。"
            } else {
                "开始记录今晚的上床、入睡与白天小睡时间，明早补充起床状态，积累 3 天后即可推算专属作息！"
            }
            return OptimalSleepAnalysis(
                totalRecords = allRecords.size,
                excludedSpecialDays = excludedCount,
                evaluatedRecords = 0,
                confidence = ConfidenceLevel.INSUFFICIENT,
                recommendedBedtimeMinutes = null,
                recommendedSleepTimeMinutes = null,
                avgBedtimeMinutes = null,
                avgSleepTimeMinutes = null,
                avgLatencyMinutes = null,
                avgNightSleepMinutes = null,
                avgTotal24hSleepMinutes = null,
                avgNightWakings = null,
                refreshedRatePercent = null,
                lateThresholdMinutes = null,
                weekdayWeekend = emptyWW,
                napAnalysis = emptyNap,
                topNegativeTags = emptyList(),
                insights = listOf(emptyHint)
            )
        }

        val avgBed = records.map { it.bedtimeMinutes }.average().roundToInt()
        val avgSleep = records.map { it.sleepTimeMinutes }.average().roundToInt()
        val avgLatency = records.map { it.sleepLatencyMinutes }.average().roundToInt()
        val nightSleeps = records.mapNotNull { it.totalNightSleepMinutes }
        val avgNightSleep = if (nightSleeps.isNotEmpty()) nightSleeps.average().roundToInt() else null
        val total24hSleeps = records.mapNotNull { it.total24hSleepMinutes }
        val avgTotal24h = if (total24hSleeps.isNotEmpty()) total24hSleeps.average().roundToInt() else null
        val avgWakings = records.map { it.nightWakings.size }.average()

        val napDays = records.filter { it.totalDaytimeNapMinutes > 0 }
        val avgNapOnNapDays = if (napDays.isNotEmpty()) napDays.map { it.totalDaytimeNapMinutes }.average().roundToInt() else null
        val avgNapAll = records.map { it.totalDaytimeNapMinutes }.average().roundToInt()
        val longNapDays = records.filter { it.totalDaytimeNapMinutes > 90 }
        val shortOrNoNapDays = records.filter { it.totalDaytimeNapMinutes <= 90 }
        val latLong = if (longNapDays.isNotEmpty()) longNapDays.map { it.sleepLatencyMinutes }.average().roundToInt() else null
        val latShort = if (shortOrNoNapDays.isNotEmpty()) shortOrNoNapDays.map { it.sleepLatencyMinutes }.average().roundToInt() else null
        val lateNapEndDays = napDays.filter { (it.lastNapEndDayMinutes ?: 0) >= 15 * 60 + 30 }
        val lateNapWarning = if (lateNapEndDays.isNotEmpty()) {
            val lateAvgLat = lateNapEndDays.map { it.sleepLatencyMinutes }.average().roundToInt()
            "有 ${lateNapEndDays.size} 天下午 15:30 之后才结束小睡，这些天晚上平均入睡耗时 ${lateAvgLat} 分钟。"
        } else null

        val napAnalysis = DaytimeNapAnalysis(
            daysWithNaps = napDays.size,
            avgNapMinutesOnNapDays = avgNapOnNapDays,
            avgNapMinutesAllDays = avgNapAll,
            avgLatencyWithLongNap = latLong,
            avgLatencyWithShortNap = latShort,
            lateNapEndWarning = lateNapWarning
        )

        val weekdayRecs = records.filter { !TimeUtils.isWeekendNight(it.date) }
        val weekendRecs = records.filter { TimeUtils.isWeekendNight(it.date) }
        val wdBed = weekdayRecs.takeIf { it.isNotEmpty() }?.map { it.bedtimeMinutes }?.average()?.roundToInt()
        val weBed = weekendRecs.takeIf { it.isNotEmpty() }?.map { it.bedtimeMinutes }?.average()?.roundToInt()
        val wdSleep = weekdayRecs.takeIf { it.isNotEmpty() }?.map { it.sleepTimeMinutes }?.average()?.roundToInt()
        val weSleep = weekendRecs.takeIf { it.isNotEmpty() }?.map { it.sleepTimeMinutes }?.average()?.roundToInt()
        val wdEval = weekdayRecs.filter { it.wakeUpStatus != WakeUpStatus.PENDING }
        val weEval = weekendRecs.filter { it.wakeUpStatus != WakeUpStatus.PENDING }
        val wdRefRate = wdEval.takeIf { it.isNotEmpty() }?.let { list ->
            ((list.count { it.wakeUpStatus == WakeUpStatus.REFRESHED }.toDouble() / list.size) * 100).roundToInt()
        }
        val weRefRate = weEval.takeIf { it.isNotEmpty() }?.let { list ->
            ((list.count { it.wakeUpStatus == WakeUpStatus.REFRESHED }.toDouble() / list.size) * 100).roundToInt()
        }
        val socialJetlag = if (wdSleep != null && weSleep != null) weSleep - wdSleep else null

        val wwStats = WeekdayWeekendStats(
            weekdayCount = weekdayRecs.size,
            weekendCount = weekendRecs.size,
            weekdayAvgBedMinutes = wdBed,
            weekendAvgBedMinutes = weBed,
            weekdayAvgSleepMinutes = wdSleep,
            weekendAvgSleepMinutes = weSleep,
            weekdayRefreshedRate = wdRefRate,
            weekendRefreshedRate = weRefRate,
            socialJetlagMinutes = socialJetlag
        )

        val evaluated = records.filter { it.wakeUpStatus != WakeUpStatus.PENDING }
        val evaluatedCount = evaluated.size

        if (evaluatedCount < MIN_REQUIRED_EVALUATED) {
            val remaining = MIN_REQUIRED_EVALUATED - evaluatedCount
            return OptimalSleepAnalysis(
                totalRecords = allRecords.size,
                excludedSpecialDays = excludedCount,
                evaluatedRecords = evaluatedCount,
                confidence = ConfidenceLevel.INSUFFICIENT,
                recommendedBedtimeMinutes = null,
                recommendedSleepTimeMinutes = null,
                avgBedtimeMinutes = avgBed,
                avgSleepTimeMinutes = avgSleep,
                avgLatencyMinutes = avgLatency,
                avgNightSleepMinutes = avgNightSleep,
                avgTotal24hSleepMinutes = avgTotal24h,
                avgNightWakings = avgWakings,
                refreshedRatePercent = null,
                lateThresholdMinutes = null,
                weekdayWeekend = wwStats,
                napAnalysis = napAnalysis,
                topNegativeTags = emptyList(),
                insights = listOf(
                    "目前已记录 ${allRecords.size} 天（常规有效起床状态 $evaluatedCount 天" +
                        (if (excludedCount > 0) "，已排除 $excludedCount 天特殊日" else "") + "）。",
                    "再补充 $remaining 天常规「早上起床状态」，系统就能自动推算最佳上床与入睡时间。"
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

        val tagStats = mutableMapOf<String, Pair<Int, Int>>()
        evaluated.forEach { rec ->
            val isBad = rec.wakeUpStatus != WakeUpStatus.REFRESHED
            rec.bedtimeTagSet.forEach { tag ->
                val prev = tagStats[tag] ?: (0 to 0)
                tagStats[tag] = (prev.first + if (isBad) 1 else 0) to (prev.second + 1)
            }
        }
        val topNegTags = tagStats.entries
            .filter { it.value.second >= 2 }
            .map { it.key to ((it.value.first.toDouble() / it.value.second) * 100).roundToInt() }
            .filter { it.second >= 50 }
            .sortedByDescending { it.second }
            .take(3)

        data class ScoredRecord(val record: SleepRecord, val weight: Double)

        val scored = evaluated.map { rec ->
            val latency = rec.sleepLatencyMinutes
            val latencyAdjust = when {
                latency in 10..25 -> 10.0
                latency > 35 -> -min(20.0, (latency - 35) * 0.6)
                latency < 5 -> -5.0
                else -> 0.0
            }
            val wakingPenalty = min(15.0, rec.nightWakings.size * 4.0)
            val qualityScore = (rec.wakeUpStatus.baseScore + latencyAdjust - wakingPenalty).coerceAtLeast(5.0)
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
            } else null
        } else null

        val insights = buildList {
            if (excludedCount > 0) {
                add("已自动排除 $excludedCount 天「特殊日（生病/出游等）」，保证最佳作息推算不被偶发波动拉偏。")
            }
            if (shiftedEarlierForReluctance) {
                add("近期早上赖床频率偏高，系统已在现有作息基础上建议提前 15~20 分钟入睡，连续尝试 5 天观察变化。")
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
                    "易赖床警戒线：当入睡晚于 ${TimeUtils.formatOffsetMinutes(lateThreshold)} 时，" +
                        "次日赖床概率达 $lateReluctantPct%（${lateReluctantCount}/${lateDays.size}天）。"
                )
            }

            if (socialJetlag != null && abs(socialJetlag) >= 25) {
                val dir = if (socialJetlag > 0) "晚睡" else "早睡"
                add("社会时差提醒：周末平均比工作日${dir} ${abs(socialJetlag)} 分钟，建议将周末入睡偏移控制在 30 分钟以内，减少周一赖床。")
            }

            if (latLong != null && latShort != null && latLong - latShort >= 10) {
                add("午睡影响观察：白天午睡超过 90 分钟的日子，晚上平均入睡耗时 ${latLong} 分钟（比午睡较短的日子多 ${latLong - latShort} 分钟），可适当控制午睡时长。")
            }

            if (lateNapWarning != null) add(lateNapWarning)

            if (topNegTags.isNotEmpty()) {
                val tagDesc = topNegTags.joinToString("、") { "「${it.first}」(${it.second}%)" }
                add("睡前因素洞察：带有 $tagDesc 标签的夜晚次日赖床比例较高，建议重点关注调整。")
            }

            if (avgTotal24h != null) {
                val bench = SleepBenchmark.forAgeMonths(babyAgeMonths)
                val status = bench.evaluateTotalSleep(avgTotal24h)
                add(
                    "24小时睡眠基准（${bench.ageGroupLabel}）：日均总睡眠 ${TimeUtils.formatDuration(avgTotal24h)}，" +
                        "处于科学推荐区间（${bench.minTotalMinutes / 60}~${bench.maxTotalMinutes / 60}小时）的「${status.label}」水平。"
                )
            }
        }

        return OptimalSleepAnalysis(
            totalRecords = allRecords.size,
            excludedSpecialDays = excludedCount,
            evaluatedRecords = evaluatedCount,
            confidence = confidence,
            recommendedBedtimeMinutes = recBed,
            recommendedSleepTimeMinutes = recSleep,
            avgBedtimeMinutes = avgBed,
            avgSleepTimeMinutes = avgSleep,
            avgLatencyMinutes = avgLatency,
            avgNightSleepMinutes = avgNightSleep,
            avgTotal24hSleepMinutes = avgTotal24h,
            avgNightWakings = avgWakings,
            refreshedRatePercent = refreshedRate,
            lateThresholdMinutes = lateThreshold,
            weekdayWeekend = wwStats,
            napAnalysis = napAnalysis,
            topNegativeTags = topNegTags,
            insights = insights
        )
    }
}
