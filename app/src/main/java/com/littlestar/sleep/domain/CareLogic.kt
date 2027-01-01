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

    fun addNap(row: SleepRecord, start: Int, end: Int): SleepRecord {
        require(start in 0..1438 && end in (start + 1)..1439) { "醒来时间应晚于小睡开始时间" }
        require(row.naps.none { start < it.endMinutes && end > it.startMinutes }) { "与已有小睡重叠，请核对时间" }
        val naps = (row.naps + NapEntry(start, end)).sortedBy { it.startMinutes }
        return row.copy(napsSerialized = SleepExtrasCodec.encodeNaps(naps),
            stage = if (row.stage == "nap") "draft" else row.stage)
    }
}

internal fun List<SleepRecord>.meanMinutes(field: (SleepRecord) -> Int?): Int? =
    mapNotNull(field).takeIf { it.isNotEmpty() }?.average()?.let { kotlin.math.round(it).toInt() }
