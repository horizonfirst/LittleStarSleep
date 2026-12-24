package com.littlestar.sleep

import com.littlestar.sleep.data.SampleDataGenerator
import com.littlestar.sleep.domain.ConfidenceLevel
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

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
    fun sample21DaysProducesHighConfidenceRecommendation() {
        val today = LocalDate.of(2026, 12, 24)
        val records = SampleDataGenerator.generateLast21Days(today)
        val result = SleepAnalyzer.analyze(records, today)

        assertEquals(ConfidenceLevel.HIGH, result.confidence)
        assertNotNull(result.recommendedBedtimeMinutes)
        assertNotNull(result.recommendedSleepTimeMinutes)
        assertNotNull(result.lateThresholdMinutes)
        assertTrue(result.recommendedBedtimeMinutes!! < result.recommendedSleepTimeMinutes!!)
        assertTrue(result.lateThresholdMinutes!! > result.recommendedSleepTimeMinutes!!)
    }
}
