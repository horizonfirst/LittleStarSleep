package com.littlestar.sleep

import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.ConfidenceLevel
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.reminder.ReminderSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class SleepAnalyzerTest {

    @Test
    fun crossMidnightConversionIsContinuous() {
        val bed = TimeUtils.nightClockToOffsetMinutes(23, 45)
        val sleep = TimeUtils.nightClockToOffsetMinutes(0, 15)
        assertEquals(30, sleep - bed)
        assertEquals("23:45", TimeUtils.formatOffsetMinutes(bed))
        assertEquals("00:15", TimeUtils.formatOffsetMinutes(sleep))
    }

    @Test
    fun afterMidnightTargetDateMapsToPreviousNight() {
        val date = LocalDate.of(2026, 12, 26)
        assertEquals(
            LocalDate.of(2026, 12, 25),
            TimeUtils.currentSleepTargetDate(date, LocalTime.of(0, 30))
        )
        assertEquals(
            LocalDate.of(2026, 12, 26),
            TimeUtils.currentSleepTargetDate(date, LocalTime.of(21, 0))
        )
    }

    @Test
    fun reminderFollowsRecommendedBedtimeWithLeadMinutes() {
        val settings = ReminderSettings(
            enabled = true,
            customHour = 20,
            customMinute = 30,
            followRecommended = true,
            leadMinutes = 15
        )
        val recBed = TimeUtils.nightClockToOffsetMinutes(20, 45)
        val (h, m) = settings.resolveEffectiveClock(recBed)
        assertEquals(20, h)
        assertEquals(30, m)
    }

    @Test
    fun analyzerComputesRecommendationAndThreshold() {
        val today = LocalDate.of(2026, 12, 25)
        val testRecords = listOf(
            SleepRecord("2026-12-18", TimeUtils.nightClockToOffsetMinutes(20, 40), TimeUtils.nightClockToOffsetMinutes(21, 0), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
            SleepRecord("2026-12-19", TimeUtils.nightClockToOffsetMinutes(20, 45), TimeUtils.nightClockToOffsetMinutes(21, 5), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
            SleepRecord("2026-12-20", TimeUtils.nightClockToOffsetMinutes(20, 50), TimeUtils.nightClockToOffsetMinutes(21, 10), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
            SleepRecord("2026-12-21", TimeUtils.nightClockToOffsetMinutes(21, 20), TimeUtils.nightClockToOffsetMinutes(21, 50), wakeUpStatusCode = WakeUpStatus.HEAVY_RELUCTANCE.code),
            SleepRecord("2026-12-22", TimeUtils.nightClockToOffsetMinutes(21, 15), TimeUtils.nightClockToOffsetMinutes(21, 45), wakeUpStatusCode = WakeUpStatus.MILD_RELUCTANCE.code),
            SleepRecord("2026-12-23", TimeUtils.nightClockToOffsetMinutes(20, 45), TimeUtils.nightClockToOffsetMinutes(21, 5), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
            SleepRecord("2026-12-24", TimeUtils.nightClockToOffsetMinutes(20, 40), TimeUtils.nightClockToOffsetMinutes(21, 0), wakeUpStatusCode = WakeUpStatus.REFRESHED.code)
        )

        val result = SleepAnalyzer.analyze(testRecords, today)
        assertEquals(ConfidenceLevel.MEDIUM, result.confidence)
        assertNotNull(result.recommendedBedtimeMinutes)
        assertNotNull(result.recommendedSleepTimeMinutes)
        assertNotNull(result.lateThresholdMinutes)
        assertTrue(result.recommendedBedtimeMinutes!! < result.recommendedSleepTimeMinutes!!)
        assertTrue(result.lateThresholdMinutes!! > result.recommendedSleepTimeMinutes!!)
    }
}
