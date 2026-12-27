package com.littlestar.sleep

import com.littlestar.sleep.data.BedtimeReminderSettings
import com.littlestar.sleep.data.NapEntry
import com.littlestar.sleep.data.NightWakingEntry
import com.littlestar.sleep.data.SleepExtrasCodec
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.ConfidenceLevel
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.SleepBenchmark
import com.littlestar.sleep.domain.SleepSufficiency
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.components.BirthDateHelper
import com.littlestar.sleep.ui.components.BirthDateValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class SleepCoreTest {

    @Test
    fun crossMidnightAndAfterMidnightTargetDateWorkCorrectly() {
        val bed = TimeUtils.nightClockToOffsetMinutes(23, 45)
        val sleep = TimeUtils.nightClockToOffsetMinutes(0, 15)
        assertEquals(30, sleep - bed)
        assertEquals("23:45", TimeUtils.formatOffsetMinutes(bed))
        assertEquals("00:15", TimeUtils.formatOffsetMinutes(sleep))

        val date = LocalDate.of(2026, 12, 27)
        assertEquals(LocalDate.of(2026, 12, 26), TimeUtils.currentSleepTargetDate(date, LocalTime.of(1, 20)))
        assertEquals(LocalDate.of(2026, 12, 27), TimeUtils.currentSleepTargetDate(date, LocalTime.of(20, 30)))
    }

    @Test
    fun napsAndNightWakingsCodecRoundTripsCleanly() {
        val naps = listOf(NapEntry(13 * 60, 14 * 60 + 30), NapEntry(16 * 60, 16 * 60 + 40))
        val encodedNaps = SleepExtrasCodec.encodeNaps(naps)
        assertEquals("13:00-14:30;16:00-16:40", encodedNaps)
        val decodedNaps = SleepExtrasCodec.decodeNaps(encodedNaps)
        assertEquals(2, decodedNaps.size)
        assertEquals(90, decodedNaps[0].durationMinutes)
        assertEquals(40, decodedNaps[1].durationMinutes)

        val wakings = listOf(NightWakingEntry(TimeUtils.nightClockToOffsetMinutes(2, 15), "喝奶/找安抚"))
        val encodedW = SleepExtrasCodec.encodeNightWakings(wakings)
        val decodedW = SleepExtrasCodec.decodeNightWakings(encodedW)
        assertEquals(1, decodedW.size)
        assertEquals("02:15", decodedW[0].formatClock())
        assertEquals("喝奶/找安抚", decodedW[0].reason)
    }

    @Test
    fun aasmBenchmarkAndWakeWindowCalculation() {
        val bench3y = SleepBenchmark.forAgeMonths(36)
        assertEquals(SleepSufficiency.OPTIMAL, bench3y.evaluateTotalSleep(11 * 60))
        assertEquals(SleepSufficiency.INSUFFICIENT, bench3y.evaluateTotalSleep(8 * 60 + 30))

        val hint = SleepBenchmark.computeWakeWindowSuggestion(14 * 60 + 30, 36)
        assertNotNull(hint)
        assertEquals("19:30", hint!!.suggestedBedStartText)
        assertEquals("20:45", hint.suggestedBedEndText)
    }

    @Test
    fun reminderSettingsRespectLeadMinutes() {
        val settings = BedtimeReminderSettings(
            enabled = true,
            customHour = 20,
            customMinute = 30,
            followRecommended = true,
            leadMinutes = 15
        )
        val (h, m) = settings.resolveEffectiveClock(TimeUtils.nightClockToOffsetMinutes(20, 45))
        assertEquals(20, h)
        assertEquals(30, m)
    }

    @Test
    fun analyzerComputesNapsWeekendJetlagAndRecommendations() {
        val today = LocalDate.of(2026, 12, 27)
        val recs = listOf(
            // 周一~周四规律作息 + 适度午睡
            SleepRecord(1L, "2026-12-21", TimeUtils.nightClockToOffsetMinutes(20, 40), TimeUtils.nightClockToOffsetMinutes(21, 0), TimeUtils.morningClockToOffsetMinutes(7, 10), WakeUpStatus.REFRESHED.code, napsSerialized = "13:00-14:15", bedtimeTags = "睡前绘本"),
            SleepRecord(1L, "2026-12-22", TimeUtils.nightClockToOffsetMinutes(20, 45), TimeUtils.nightClockToOffsetMinutes(21, 5), TimeUtils.morningClockToOffsetMinutes(7, 15), WakeUpStatus.REFRESHED.code, napsSerialized = "13:10-14:20", bedtimeTags = "睡前绘本"),
            SleepRecord(1L, "2026-12-23", TimeUtils.nightClockToOffsetMinutes(20, 40), TimeUtils.nightClockToOffsetMinutes(21, 0), TimeUtils.morningClockToOffsetMinutes(7, 10), WakeUpStatus.REFRESHED.code, napsSerialized = "13:00-14:10"),
            SleepRecord(1L, "2026-12-24", TimeUtils.nightClockToOffsetMinutes(20, 50), TimeUtils.nightClockToOffsetMinutes(21, 10), TimeUtils.morningClockToOffsetMinutes(7, 15), WakeUpStatus.REFRESHED.code, napsSerialized = "13:00-14:20"),
            // 周五、周六晚睡 + 长午睡 + 看屏幕
            SleepRecord(1L, "2026-12-25", TimeUtils.nightClockToOffsetMinutes(21, 20), TimeUtils.nightClockToOffsetMinutes(21, 55), TimeUtils.morningClockToOffsetMinutes(7, 40), WakeUpStatus.HEAVY_RELUCTANCE.code, napsSerialized = "13:30-15:40", bedtimeTags = "看屏幕/动画"),
            SleepRecord(1L, "2026-12-26", TimeUtils.nightClockToOffsetMinutes(21, 25), TimeUtils.nightClockToOffsetMinutes(22, 0), TimeUtils.morningClockToOffsetMinutes(7, 50), WakeUpStatus.HEAVY_RELUCTANCE.code, napsSerialized = "13:30-15:35", bedtimeTags = "看屏幕/动画")
        )

        val result = SleepAnalyzer.analyze(recs, babyAgeMonths = 36, today = today)
        assertEquals(ConfidenceLevel.LOW, result.confidence)
        assertNotNull(result.recommendedBedtimeMinutes)
        assertNotNull(result.lateThresholdMinutes)
        assertEquals(6, result.napAnalysis.daysWithNaps)
        assertNotNull(result.weekdayWeekend.socialJetlagMinutes)
        assertTrue(result.weekdayWeekend.socialJetlagMinutes!! >= 40)
        assertTrue(result.topNegativeTags.any { it.first == "看屏幕/动画" })
    }

    @Test
    fun birthDateLockedDashHelperValidatesAndMapsOffsetsSafely() {
        val today = LocalDate.of(2026, 12, 27)
        assertEquals("20230601", BirthDateHelper.extractDigits("2023-06-01"))
        val valid = BirthDateHelper.validate("20230601", today)
        assertTrue(valid is BirthDateValidation.Valid)
        assertEquals("2023-06-01", (valid as BirthDateValidation.Valid).formattedDate)

        assertTrue(BirthDateHelper.validate("202306", today) is BirthDateValidation.Incomplete)
        assertTrue(BirthDateHelper.validate("20230230", today) is BirthDateValidation.Invalid)
        assertTrue(BirthDateHelper.validate("20270101", today) is BirthDateValidation.Invalid)

        // Verify OffsetMapping stays strictly within bounds for every original length 0..8
        for (len in 0..8) {
            for (origOffset in 0..len) {
                val t = BirthDateHelper.mapOriginalToTransformed(origOffset)
                assertTrue(t in 0..10)
            }
            for (transOffset in 0..10) {
                val o = BirthDateHelper.mapTransformedToOriginal(transOffset, len)
                assertTrue(o in 0..len)
            }
        }
    }
}
