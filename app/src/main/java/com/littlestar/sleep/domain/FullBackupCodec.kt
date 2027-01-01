package com.littlestar.sleep.domain

import com.littlestar.sleep.data.AiReportRecord
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.BedtimeReminderSettings
import com.littlestar.sleep.data.MorningReminderSettings
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.ThemeMode
import org.json.JSONArray
import org.json.JSONObject

data class FullBackupPayload(
    val babies: List<BabyProfile>,
    val records: List<SleepRecord>,
    val aiReports: List<AiReportRecord>,
    val ritualSteps: List<String>,
    val themeMode: ThemeMode,
    val ultraDarkNight: Boolean,
    val bedtimeReminder: BedtimeReminderSettings,
    val morningReminder: MorningReminderSettings,
    val plans: Map<Long, String> = emptyMap()
)

/**
 * 完整 JSON 备份编解码器（应对换机与升级 APK）：
 * - 涵盖全部多宝宝档案、睡眠记录、AI 历史报告、睡前仪式、主题与提醒偏好
 * - 出于安全考量，默认绝不导出用户的 AI API Key
 */
object FullBackupCodec {

    private const val BACKUP_FORMAT_VERSION = 3

    fun encodeRecord(r: SleepRecord) = JSONObject().apply {
        put("babyId", r.babyId)
        put("date", r.date)
        put("bedtimeMinutes", r.bedtimeMinutes)
        r.lightsOutMinutes?.let { put("lightsOutMinutes", it) }
        put("sleepTimeMinutes", r.sleepTimeMinutes)
        if (r.wakeUpTimeMinutes != null) put("wakeUpTimeMinutes", r.wakeUpTimeMinutes)
        put("wakeUpStatusCode", r.wakeUpStatusCode)
        put("napsSerialized", r.napsSerialized)
        put("nightWakingsSerialized", r.nightWakingsSerialized)
        put("bedtimeTags", r.bedtimeTags)
        put("completedRituals", r.completedRituals)
        put("note", r.note)
        put("excludeFromAnalysis", r.excludeFromAnalysis)
        put("updatedAt", r.updatedAt)
        put("stage", r.stage)
    }

    fun decodeRecord(r: JSONObject): SleepRecord {
        val date = java.time.LocalDate.parse(r.getString("date")).toString()
        val wakeVal = if (r.isNull("wakeUpTimeMinutes")) null else r.getInt("wakeUpTimeMinutes")
        val lights = if (r.isNull("lightsOutMinutes")) null else r.getInt("lightsOutMinutes")
        val stage = r.optString("stage", "record").let { if (it == "soothe" && lights == null) "bed" else it }
        require(lights == null || lights in r.getInt("bedtimeMinutes")..r.getInt("sleepTimeMinutes"))
        require(stage in listOf("record", "draft", "nap", "bed", "soothe", "sleep", "awake", "again"))
        require(r.getInt("bedtimeMinutes") in 0..1439 && r.getInt("sleepTimeMinutes") in 0..1439)
        require(wakeVal == null || wakeVal in 0..2159)
        return SleepRecord(
            babyId = r.optLong("babyId", 1L),
            date = date,
            bedtimeMinutes = r.optInt("bedtimeMinutes"),
            sleepTimeMinutes = r.optInt("sleepTimeMinutes"),
            wakeUpTimeMinutes = wakeVal,
            wakeUpStatusCode = r.optInt("wakeUpStatusCode", 0),
            napsSerialized = r.optString("napsSerialized", ""),
            nightWakingsSerialized = r.optString("nightWakingsSerialized", ""),
            bedtimeTags = r.optString("bedtimeTags", ""),
            completedRituals = r.optString("completedRituals", ""),
            note = r.optString("note", ""),
            excludeFromAnalysis = r.optBoolean("excludeFromAnalysis", false),
            updatedAt = r.optLong("updatedAt", System.currentTimeMillis()),
            lightsOutMinutes = lights,
            stage = stage
        )
    }

    fun encode(payload: FullBackupPayload): String {
        val root = JSONObject().apply {
            put("app", "LittleStarSleep")
            put("backupVersion", BACKUP_FORMAT_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("apiKeyExcludedForSecurity", true)
            put("plans", JSONObject().apply { payload.plans.forEach { (id, plan) -> put(id.toString(), plan) } })
            put("babies", JSONArray().apply {
                payload.babies.forEach { b ->
                    put(
                        JSONObject().apply {
                            put("id", b.id)
                            put("name", b.name)
                            put("gender", b.gender)
                            put("birthDate", b.birthDate)
                            put("avatarKey", b.avatarKey)
                            put("createdAt", b.createdAt)
                        }
                    )
                }
            })

            put("records", JSONArray().apply {
                payload.records.forEach { put(encodeRecord(it)) }
            })

            put("aiReports", JSONArray().apply {
                payload.aiReports.forEach { rep ->
                    put(
                        JSONObject().apply {
                            put("babyId", rep.babyId)
                            put("rangeDays", rep.rangeDays)
                            put("modelName", rep.modelName)
                            put("content", rep.content)
                            put("createdAt", rep.createdAt)
                        }
                    )
                }
            })

            put("ritualSteps", JSONArray().apply {
                payload.ritualSteps.forEach { put(it) }
            })

            put("preferences", JSONObject().apply {
                put("themeMode", payload.themeMode.code)
                put("ultraDarkNight", payload.ultraDarkNight)
                put("bedtimeReminder", JSONObject().apply {
                    put("enabled", payload.bedtimeReminder.enabled)
                    put("customHour", payload.bedtimeReminder.customHour)
                    put("customMinute", payload.bedtimeReminder.customMinute)
                    put("followRecommended", payload.bedtimeReminder.followRecommended)
                    put("leadMinutes", payload.bedtimeReminder.leadMinutes)
                })
                put("morningReminder", JSONObject().apply {
                    put("enabled", payload.morningReminder.enabled)
                    put("hour", payload.morningReminder.hour)
                    put("minute", payload.morningReminder.minute)
                })
            })
        }
        return root.toString(2)
    }

    fun decode(jsonText: String): FullBackupPayload {
        val root = JSONObject(jsonText.removePrefix("\uFEFF"))
        if (root.optString("app") != "LittleStarSleep") {
            throw IllegalArgumentException("不是有效的小星眠完整备份文件")
        }

        val babies = mutableListOf<BabyProfile>()
        val babiesArr = root.optJSONArray("babies")
        if (babiesArr != null) {
            for (i in 0 until babiesArr.length()) {
                val b = babiesArr.optJSONObject(i) ?: continue
                babies.add(
                    BabyProfile(
                        id = b.optLong("id", (i + 1).toLong()),
                        name = b.optString("name", "小宝贝").ifBlank { "小宝贝" },
                        gender = b.optString("gender", "宝宝"),
                        birthDate = b.optString("birthDate", ""),
                        avatarKey = b.optString("avatarKey", "bear"),
                        createdAt = b.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val records = mutableListOf<SleepRecord>()
        val recArr = root.optJSONArray("records")
        if (recArr != null) {
            for (i in 0 until recArr.length()) {
                records.add(decodeRecord(recArr.getJSONObject(i)))
            }
        }

        val reports = mutableListOf<AiReportRecord>()
        val repArr = root.optJSONArray("aiReports")
        if (repArr != null) {
            for (i in 0 until repArr.length()) {
                val rep = repArr.optJSONObject(i) ?: continue
                val content = rep.optString("content")
                if (content.isBlank()) continue
                reports.add(
                    AiReportRecord(
                        babyId = rep.optLong("babyId", 1L),
                        rangeDays = rep.optInt("rangeDays", 7),
                        modelName = rep.optString("modelName", "AI"),
                        content = content,
                        createdAt = rep.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val rituals = mutableListOf<String>()
        val ritArr = root.optJSONArray("ritualSteps")
        if (ritArr != null) {
            for (i in 0 until ritArr.length()) {
                val s = ritArr.optString(i).trim()
                if (s.isNotEmpty()) rituals.add(s)
            }
        }

        val prefsObj = root.optJSONObject("preferences")
        val themeMode = ThemeMode.fromCode(prefsObj?.optInt("themeMode", ThemeMode.SYSTEM.code) ?: ThemeMode.SYSTEM.code)
        val ultraDark = prefsObj?.optBoolean("ultraDarkNight", false) ?: false

        val bedObj = prefsObj?.optJSONObject("bedtimeReminder")
        val bedRem = BedtimeReminderSettings(
            enabled = bedObj?.optBoolean("enabled", false) ?: false,
            customHour = bedObj?.optInt("customHour", 20) ?: 20,
            customMinute = bedObj?.optInt("customMinute", 30) ?: 30,
            followRecommended = bedObj?.optBoolean("followRecommended", true) ?: true,
            leadMinutes = bedObj?.optInt("leadMinutes", 15) ?: 15
        )

        val mornObj = prefsObj?.optJSONObject("morningReminder")
        val mornRem = MorningReminderSettings(
            enabled = mornObj?.optBoolean("enabled", false) ?: false,
            hour = mornObj?.optInt("hour", 8) ?: 8,
            minute = mornObj?.optInt("minute", 0) ?: 0
        )

        return FullBackupPayload(
            babies = babies,
            records = records,
            aiReports = reports,
            ritualSteps = rituals,
            themeMode = themeMode,
            ultraDarkNight = ultraDark,
            bedtimeReminder = bedRem,
            morningReminder = mornRem,
            plans = babies.mapNotNull { baby ->
                root.optJSONObject("plans")?.optString(baby.id.toString())?.takeIf { it.isNotBlank() }?.let { baby.id to it }
            }.toMap()
        )
    }
}
