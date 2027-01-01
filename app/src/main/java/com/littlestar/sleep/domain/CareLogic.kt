package com.littlestar.sleep.domain

import com.littlestar.sleep.data.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

object CareLogic {
    fun offset(date: String, now: LocalDateTime): Int =
        ChronoUnit.MINUTES.between(LocalDate.parse(date).atTime(12, 0), now).toInt()

    fun endWaking(row: SleepRecord, end: Int, reason: String): SleepRecord {
        require(row.stage == "awake" && row.nightWakings.isNotEmpty())
        val last = row.nightWakings.last()
        require(end >= last.timeOffsetMinutes)
        val changes = row.nightWakings.dropLast(1) + last.copy(
            reason = reason.ifBlank { last.reason }, durationMinutes = end - last.timeOffsetMinutes)
        return row.copy(stage = "again", nightWakingsSerialized = SleepExtrasCodec.encodeNightWakings(changes))
    }

    fun window(records: List<SleepRecord>, end: LocalDate, days: Int): List<SleepRecord> {
        val first = end.minusDays(days - 1L).toString()
        return records.filter { it.date in first..end.toString() && it.stage == "record" && it.totalNightSleepMinutes != null }
            .sortedBy { it.date }
    }

    fun draft(babyId: Long, date: String) = SleepRecord(
        babyId, date, TimeUtils.nightClockToOffsetMinutes(20, 45),
        TimeUtils.nightClockToOffsetMinutes(21, 5), stage = "draft"
    )

    fun liveRecord(records: List<SleepRecord>, babyId: Long): SleepRecord? =
        records.firstOrNull { it.babyId == babyId && it.stage in liveStages }

    private val liveStages = setOf("nap", "bed", "soothe", "sleep", "again", "awake")

    fun checkInNight(row: SleepRecord, next: String, minute: Int): SleepRecord {
        require(minute in 0..1439 && row.wakeUpTimeMinutes == null) { "请核对记录日期和时间" }
        return when (next) {
            "bed" -> {
                require(row.stage == "draft") { "已有记录，请在日历中调整上床时间" }
                row.copy(stage = "bed", bedtimeMinutes = minute, lightsOutMinutes = null, sleepTimeMinutes = minute)
            }
            "soothe" -> {
                require(row.stage == "bed") { "请先记录上床时间" }
                require(minute >= row.bedtimeMinutes) { "熄灯时间不能早于上床时间" }
                row.copy(stage = "soothe", lightsOutMinutes = minute, sleepTimeMinutes = minute)
            }
            "sleep" -> {
                val lights = requireNotNull(row.lightsOutMinutes) { "请先记录熄灯时间" }
                require(row.stage == "soothe" && minute >= lights) { "请核对熄灯和入睡时间" }
                row.copy(stage = "sleep", sleepTimeMinutes = minute)
            }
            else -> throw IllegalArgumentException("无法识别的睡眠状态")
        }
    }

    fun undoNight(row: SleepRecord): SleepRecord = when (row.stage) {
        "sleep" -> row.copy(stage = if (row.lightsOutMinutes == null) "bed" else "soothe",
            sleepTimeMinutes = row.lightsOutMinutes ?: row.bedtimeMinutes)
        "soothe" -> row.copy(stage = "bed", lightsOutMinutes = null, sleepTimeMinutes = row.bedtimeMinutes)
        "bed" -> row.copy(stage = "draft", bedtimeMinutes = 525, sleepTimeMinutes = 545, lightsOutMinutes = null)
        else -> row
    }

    fun startNap(row: SleepRecord, records: List<SleepRecord>, now: LocalDateTime): SleepRecord {
        require(row.date == now.toLocalDate().toString()) { "请在今天开始计时，其他日期请补记小睡" }
        require(liveRecord(records, row.babyId) == null) { "请先结束当前计时" }
        require(row.stage == "draft" && row.wakeUpTimeMinutes == null) { "已有夜间记录，请用补记小睡添加" }
        val minute = now.hour * 60 + now.minute
        require(minute < 1439) { "即将跨日，请按日期补记小睡" }
        require(row.naps.none { minute in it.startMinutes until it.endMinutes }) { "与已有小睡重叠，请核对时间" }
        // 小睡沿用今日页的存储方式，起点为从零点算起的分钟数。
        return row.copy(stage = "nap", bedtimeMinutes = minute, sleepTimeMinutes = minute)
    }

    fun finishNap(row: SleepRecord, now: LocalDateTime): SleepRecord {
        require(row.date == now.toLocalDate().toString()) { "小睡已跨日，请撤销后按日期补记" }
        val end = now.hour * 60 + now.minute
        require(end != row.bedtimeMinutes) { "小睡不足 1 分钟，请稍后再试或撤销计时" }
        return addNap(cancelNap(row), row.bedtimeMinutes, end)
    }

    fun cancelNap(row: SleepRecord): SleepRecord {
        require(row.stage == "nap") { "当前没有进行中的小睡" }
        val defaults = draft(row.babyId, row.date)
        return row.copy(stage = "draft", bedtimeMinutes = defaults.bedtimeMinutes, sleepTimeMinutes = defaults.sleepTimeMinutes)
    }

    fun addNap(row: SleepRecord, start: Int, end: Int): SleepRecord {
        require(row.stage != "nap") { "请先结束小睡计时" }
        require(start in 0..1438 && end in (start + 1)..1439) { "醒来时间应晚于小睡开始时间" }
        require(row.naps.none { start < it.endMinutes && end > it.startMinutes }) { "与已有小睡重叠，请核对时间" }
        val naps = (row.naps + NapEntry(start, end)).sortedBy { it.startMinutes }
        return row.copy(napsSerialized = SleepExtrasCodec.encodeNaps(naps))
    }
}

internal fun List<SleepRecord>.meanMinutes(field: (SleepRecord) -> Int?): Int? =
    mapNotNull(field).takeIf { it.isNotEmpty() }?.average()?.let { kotlin.math.round(it).toInt() }
