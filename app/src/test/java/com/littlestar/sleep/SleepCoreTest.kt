package com.littlestar.sleep

import com.littlestar.sleep.data.AiProtocolType
import com.littlestar.sleep.data.AiReportRecord
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.BedtimeReminderSettings
import com.littlestar.sleep.data.MorningReminderSettings
import com.littlestar.sleep.data.NapEntry
import com.littlestar.sleep.data.NightWakingEntry
import com.littlestar.sleep.data.SleepExtrasCodec
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.ThemeMode
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.AiSleepClient
import com.littlestar.sleep.domain.ConfidenceLevel
import com.littlestar.sleep.domain.FullBackupCodec
import com.littlestar.sleep.domain.FullBackupPayload
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.SleepBenchmark
import com.littlestar.sleep.domain.SleepSufficiency
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.components.BirthDateHelper
import com.littlestar.sleep.ui.components.BirthDateValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

        val date = LocalDate.of(2026, 12, 29)
        assertEquals(LocalDate.of(2026, 12, 28), TimeUtils.currentSleepTargetDate(date, LocalTime.of(1, 20)))
        assertEquals(LocalDate.of(2026, 12, 29), TimeUtils.currentSleepTargetDate(date, LocalTime.of(20, 30)))
    }

    @Test
    fun aiEndpointUrlNormalizationHandlesBothProtocolsSafely() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            AiSleepClient.buildChatEndpointUrl("https://api.deepseek.com/", AiProtocolType.OPENAI_COMPAT, "deepseek-chat")
        )
        assertEquals(
            "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
            AiSleepClient.buildChatEndpointUrl("https://dashscope.aliyuncs.com/compatible-mode/v1", AiProtocolType.OPENAI_COMPAT, "qwen-plus")
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
            AiSleepClient.buildChatEndpointUrl("https://generativelanguage.googleapis.com/", AiProtocolType.GEMINI_NATIVE, "gemini-2.5-flash")
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models",
            AiSleepClient.buildModelsEndpointUrl("https://generativelanguage.googleapis.com/v1beta/openai", AiProtocolType.GEMINI_NATIVE)
        )
    }

    @Test
    fun specialDaysAreExcludedFromOptimalCalculation() {
        val today = LocalDate.of(2026, 12, 29)
        val recs = listOf(
            SleepRecord(1L, "2026-12-24", TimeUtils.nightClockToOffsetMinutes(20, 40), TimeUtils.nightClockToOffsetMinutes(21, 0), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
            SleepRecord(1L, "2026-12-25", TimeUtils.nightClockToOffsetMinutes(20, 45), TimeUtils.nightClockToOffsetMinutes(21, 5), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
            SleepRecord(1L, "2026-12-26", TimeUtils.nightClockToOffsetMinutes(20, 40), TimeUtils.nightClockToOffsetMinutes(21, 0), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
            // 发烧晚睡特殊日：不应拉偏最佳作息
            SleepRecord(1L, "2026-12-27", TimeUtils.nightClockToOffsetMinutes(23, 30), TimeUtils.nightClockToOffsetMinutes(0, 15), wakeUpStatusCode = WakeUpStatus.HEAVY_RELUCTANCE.code, excludeFromAnalysis = true)
        )
        val res = SleepAnalyzer.analyze(recs, babyAgeMonths = 36, today = today)
        assertEquals(1, res.excludedSpecialDays)
        assertEquals(3, res.evaluatedRecords)
        assertEquals(ConfidenceLevel.LOW, res.confidence)
        assertEquals(100, res.refreshedRatePercent)
    }

    @Test
    fun birthDateLockedDashHelperValidatesAndMapsOffsetsSafely() {
        val today = LocalDate.of(2026, 12, 29)
        assertEquals("20230601", BirthDateHelper.extractDigits("2023-06-01"))
        val valid = BirthDateHelper.validate("20230601", today)
        assertTrue(valid is BirthDateValidation.Valid)
        assertEquals("2023-06-01", (valid as BirthDateValidation.Valid).formattedDate)

        for (len in 0..8) {
            for (origOffset in 0..len) {
                assertTrue(BirthDateHelper.mapOriginalToTransformed(origOffset) in 0..10)
            }
            for (transOffset in 0..10) {
                assertTrue(BirthDateHelper.mapTransformedToOriginal(transOffset, len) in 0..len)
            }
        }
    }

    @Test
    fun napsAndWakingsCodecAndBenchmarkWork() {
        val naps = listOf(NapEntry(13 * 60, 14 * 60 + 30))
        assertEquals("13:00-14:30", SleepExtrasCodec.encodeNaps(naps))
        assertEquals(90, SleepExtrasCodec.decodeNaps("13:00-14:30").first().durationMinutes)

        val wakings = listOf(NightWakingEntry(TimeUtils.nightClockToOffsetMinutes(2, 15), "喝奶/找安抚"))
        assertEquals("02:15", SleepExtrasCodec.decodeNightWakings(SleepExtrasCodec.encodeNightWakings(wakings)).first().formatClock())

        val bench = SleepBenchmark.forAgeMonths(36)
        assertEquals(SleepSufficiency.OPTIMAL, bench.evaluateTotalSleep(11 * 60))
        assertNotNull(SleepBenchmark.computeWakeWindowSuggestion(14 * 60 + 30, 36))
    }

    @Test
    fun fullBackupCodecExcludesApiKeyFlagAndPreservesSpecialFlag() {
        val payload = FullBackupPayload(
            babies = listOf(BabyProfile(id = 1L, name = "旺仔", gender = "男宝", birthDate = "2023-06-01")),
            records = listOf(SleepRecord(1L, "2026-12-28", 525, 545, wakeUpStatusCode = 1, excludeFromAnalysis = true)),
            aiReports = listOf(AiReportRecord(babyId = 1L, rangeDays = 7, modelName = "deepseek-chat", content = "### 良好")),
            ritualSteps = listOf("洗漱", "绘本"),
            themeMode = ThemeMode.NIGHT,
            ultraDarkNight = true,
            bedtimeReminder = BedtimeReminderSettings(enabled = true),
            morningReminder = MorningReminderSettings(enabled = true, hour = 7, minute = 50)
        )
        val json = FullBackupCodec.encode(payload)
        assertTrue(json.contains("\"apiKeyExcludedForSecurity\": true"))
        assertFalse(json.contains("sk-"))
        val decoded = FullBackupCodec.decode(json)
        assertEquals(1, decoded.babies.size)
        assertEquals("旺仔", decoded.babies.first().name)
        assertTrue(decoded.records.first().excludeFromAnalysis)
        assertTrue(decoded.ultraDarkNight)
        assertEquals(ThemeMode.NIGHT, decoded.themeMode)
    }
}
