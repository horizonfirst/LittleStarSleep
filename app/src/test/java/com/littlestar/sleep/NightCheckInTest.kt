package com.littlestar.sleep

import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.CareLogic
import com.littlestar.sleep.domain.FullBackupCodec
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.toEditorState
import com.littlestar.sleep.ui.toRecord
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class NightCheckInTest {
    private val day = LocalDate.of(2026, 12, 31)
    private val draft = CareLogic.draft(2, day.toString()).copy(napsSerialized = "12:30-13:00")
    private val reading = CareLogic.checkInNight(draft, "bed", 480) // 20:00
    private val soothing = CareLogic.checkInNight(reading, "soothe", 510)
    private val asleep = CareLogic.checkInNight(soothing, "sleep", 525)

    @Test fun readingDoesNotStartTheTimer() {
        assertNull(reading.lightsOutMinutes)
        assertNull(reading.sleepLatencyMinutes)
        assertNull(soothing.sleepLatencyMinutes)
        assertEquals(reading, CareLogic.liveRecord(listOf(reading), 2))
        assertEquals(480, asleep.bedtimeMinutes)
        assertEquals(510, asleep.lightsOutMinutes)
        assertEquals(15, asleep.sleepLatencyMinutes)
        assertEquals(30, asleep.totalDaytimeNapMinutes)
        assertEquals(615, asleep.copy(wakeUpTimeMinutes = 1140).totalNightSleepMinutes)
        assertEquals(0, CareLogic.checkInNight(soothing, "sleep", 510).sleepLatencyMinutes)
    }

    @Test fun undoKeepsPreviousEventsAndRejectsOutOfOrderTaps() {
        assertEquals(soothing, CareLogic.undoNight(asleep))
        assertEquals(reading, CareLogic.undoNight(soothing))
        assertEquals(draft, CareLogic.undoNight(reading))
        assertThrows(IllegalArgumentException::class.java) { CareLogic.checkInNight(reading, "sleep", 510) }
        assertThrows(IllegalArgumentException::class.java) { CareLogic.checkInNight(reading, "soothe", 460) }
        assertThrows(IllegalArgumentException::class.java) { CareLogic.checkInNight(soothing, "sleep", 490) }
        assertThrows(IllegalArgumentException::class.java) { CareLogic.checkInNight(soothing, "soothe", 515) }
    }

    @Test fun midnightAndEditorAndBackupKeepTheSameClock() {
        val bed = CareLogic.checkInNight(draft, "bed", TimeUtils.nightClockToOffsetMinutes(23, 20))
        val lights = CareLogic.checkInNight(bed, "soothe", TimeUtils.nightClockToOffsetMinutes(23, 55))
        val restored = roundTrip(lights).toEditorState().copy(note = "睡前绘本").toRecord(2)
        val end = CareLogic.offset(restored.date, day.plusDays(1).atTime(0, 10))
        val slept = CareLogic.checkInNight(restored, "sleep", end)
        assertEquals(15, slept.sleepLatencyMinutes)
        assertEquals(slept, roundTrip(slept))
        assertEquals(bed, roundTrip(bed))
    }

    @Test fun missingLightsOutNeverCountsAsZeroOrReadingTime() {
        val done = asleep.copy(stage = "record", wakeUpStatusCode = WakeUpStatus.REFRESHED.code)
        val old = roundTrip(done.copy(lightsOutMinutes = null, date = day.minusDays(1).toString()))
        assertNull(old.sleepLatencyMinutes)
        assertNull(SleepAnalyzer.analyze(listOf(old)).avgLatencyMinutes)
        assertEquals("bed", roundTrip(reading.copy(stage = "soothe")).stage)
        val rows = listOf(done, old, done.copy(date = day.minusDays(2).toString()))
        val stats = SleepAnalyzer.analyze(rows, today = day)
        assertEquals(15, stats.avgLatencyMinutes)
        assertEquals(480, stats.recommendedBedtimeMinutes)
        assertEquals(525, stats.recommendedSleepTimeMinutes)
        assertEquals(15, stats.napAnalysis.avgLatencyWithShortNap)
    }

    private fun roundTrip(row: SleepRecord) = FullBackupCodec.decodeRecord(FullBackupCodec.encodeRecord(row))
}
