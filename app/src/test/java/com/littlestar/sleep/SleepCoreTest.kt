package com.littlestar.sleep

import com.littlestar.sleep.data.AiModelProfile
import com.littlestar.sleep.data.AiProfileCodec
import com.littlestar.sleep.data.AiProtocolType
import com.littlestar.sleep.data.AiProviderPreset
import com.littlestar.sleep.data.AiReportRecord
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.BedtimeReminderSettings
import com.littlestar.sleep.data.MorningReminderSettings
import com.littlestar.sleep.data.NapEntry
import com.littlestar.sleep.data.NightWakingEntry
import com.littlestar.sleep.data.SleepDatabase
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
    fun avatarKeysAcceptOnlyLocalPhotoIdsAndKeepLegacyBadges() {
        val photo = "photo_" + "a0".repeat(16)
        assertTrue(com.littlestar.sleep.data.AvatarPhotos.isPhoto(photo))
        for (invalid in listOf("", "../$photo", "photo_/data/private", photo + ".jpg", "file:///tmp/avatar")) {
            assertFalse(com.littlestar.sleep.data.AvatarPhotos.isPhoto(invalid))
        }
        com.littlestar.sleep.data.BabyAvatar.entries.forEach { badge ->
            assertFalse(com.littlestar.sleep.data.AvatarPhotos.isPhoto(badge.key))
            assertEquals(badge, BabyProfile(name = "宝宝", avatarKey = badge.key).avatar)
        }
    }

    @Test
    fun aiPresetsContainOnlyFourCleanTemplatesAndGracefullyMapLegacyIds() {
        assertEquals(4, AiProviderPreset.entries.size)
        assertEquals(
            listOf("deepseek", "openai", "gemini", "custom"),
            AiProviderPreset.entries.map { it.id }
        )
        assertEquals(AiProviderPreset.CUSTOM, AiProviderPreset.fromId("qwen"))
        assertEquals(AiProviderPreset.CUSTOM, AiProviderPreset.fromId("siliconflow"))
    }

    @Test
    fun aiProfileCodecRoundTripsMultipleIndependentProfilesAndMasksKeys() {
        val p1 = AiModelProfile(
            id = "prof-1",
            name = "DeepSeek 官方 R1",
            presetId = AiProviderPreset.DEEPSEEK.id,
            protocolId = AiProtocolType.OPENAI_COMPAT.id,
            baseUrl = "https://api.deepseek.com",
            apiKey = "sk-1234567890abcdefv3r1",
            modelName = "deepseek-reasoner",
            customPrompt = "简洁3条建议",
            lastTestSuccess = true,
            lastLatencyMs = 128L,
            lastTestMessage = "连通正常 · 128ms"
        )
        val p2 = AiModelProfile(
            id = "prof-2",
            name = "自定义中转 API",
            presetId = AiProviderPreset.CUSTOM.id,
            protocolId = AiProtocolType.GEMINI_NATIVE.id,
            baseUrl = "https://relay.example.com",
            apiKey = "AIzaSyExampleKey9988",
            modelName = "gemini-2.5-flash"
        )

        val encoded = AiProfileCodec.encodeList(listOf(p1, p2))
        val decoded = AiProfileCodec.decodeList(encoded)
        assertEquals(2, decoded.size)
        assertEquals("DeepSeek 官方 R1", decoded[0].name)
        assertEquals("sk-1234567890abcdefv3r1", decoded[0].apiKey)
        assertEquals(true, decoded[0].lastTestSuccess)
        assertEquals(128L, decoded[0].lastLatencyMs)
        assertEquals("AIzaSyExampleKey9988", decoded[1].apiKey)
        assertEquals(AiProtocolType.GEMINI_NATIVE, decoded[1].protocol)

        val masked = p1.maskedApiKey()
        assertTrue(masked.startsWith("sk-12"))
        assertTrue(masked.endsWith("v3r1"))
        assertFalse(masked.contains("67890"))
        assertEquals("api.deepseek.com", p1.displayHost())
        assertEquals("relay.example.com", p2.displayHost())
    }

    @Test
    fun databaseVersionAndMigrationGuardrailAreIntact() {
        assertEquals(5, SleepDatabase.CURRENT_DB_VERSION)
        assertEquals(4, SleepDatabase.MIGRATION_4_5.startVersion)
        assertEquals(5, SleepDatabase.MIGRATION_4_5.endVersion)
        assertEquals(3, SleepDatabase.MIGRATION_3_4.startVersion)
        assertEquals(4, SleepDatabase.MIGRATION_3_4.endVersion)
        assertEquals(2, SleepDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, SleepDatabase.MIGRATION_2_3.endVersion)
    }

    @Test
    fun crossMidnightAndAfterMidnightTargetDateWorkCorrectly() {
        val bed = TimeUtils.nightClockToOffsetMinutes(23, 45)
        val sleep = TimeUtils.nightClockToOffsetMinutes(0, 15)
        assertEquals(30, sleep - bed)
        assertEquals("23:45", TimeUtils.formatOffsetMinutes(bed))
        assertEquals("00:15", TimeUtils.formatOffsetMinutes(sleep))

        val date = LocalDate.of(2026, 12, 30)
        assertEquals(LocalDate.of(2026, 12, 29), TimeUtils.currentSleepTargetDate(date, LocalTime.of(1, 20)))
        assertEquals(LocalDate.of(2026, 12, 30), TimeUtils.currentSleepTargetDate(date, LocalTime.of(20, 30)))
    }

    @Test
    fun aiEndpointUrlNormalizationHandlesBothProtocolsSafely() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            AiSleepClient.buildChatEndpointUrl("https://api.deepseek.com/", AiProtocolType.OPENAI_COMPAT, "deepseek-chat")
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
        val today = LocalDate.of(2026, 12, 30)
        val recs = listOf(
            SleepRecord(1L, "2026-12-24", TimeUtils.nightClockToOffsetMinutes(20, 40), TimeUtils.nightClockToOffsetMinutes(21, 0), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
            SleepRecord(1L, "2026-12-25", TimeUtils.nightClockToOffsetMinutes(20, 45), TimeUtils.nightClockToOffsetMinutes(21, 5), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
            SleepRecord(1L, "2026-12-26", TimeUtils.nightClockToOffsetMinutes(20, 40), TimeUtils.nightClockToOffsetMinutes(21, 0), wakeUpStatusCode = WakeUpStatus.REFRESHED.code),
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
        val today = LocalDate.of(2026, 12, 30)
        assertEquals("20230810", BirthDateHelper.extractDigits("2023-08-10"))
        val valid = BirthDateHelper.validate("20230810", today)
        assertTrue(valid is BirthDateValidation.Valid)
        assertEquals("2023-08-10", (valid as BirthDateValidation.Valid).formattedDate)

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
            babies = listOf(BabyProfile(id = 1L, name = "旺仔", gender = "男宝", birthDate = "2023-08-10")),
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
