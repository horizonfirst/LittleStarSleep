package com.littlestar.sleep.data

import android.content.Context
import com.littlestar.sleep.domain.TimeUtils
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.UUID

enum class ThemeMode(val code: Int, val label: String) {
    SYSTEM(0, "跟随系统"),
    DAY(1, "白天模式"),
    NIGHT(2, "夜晚模式");

    companion object {
        fun fromCode(code: Int): ThemeMode = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class AiProtocolType(val id: String, val label: String, val desc: String) {
    OPENAI_COMPAT("openai_compat", "OpenAI 兼容", "适用于 DeepSeek / OpenAI / 自定义中转"),
    GEMINI_NATIVE("gemini_native", "Gemini 原生", "适用于 Google AI Studio 官方原生端点");

    companion object {
        fun fromId(id: String): AiProtocolType =
            entries.firstOrNull { it.id == id } ?: OPENAI_COMPAT
    }
}

/**
 * 快捷新建模板（精简 4 套：DeepSeek 官方 / OpenAI / Google Gemini / 自定义中转）
 * 仅用于新建配置时预填默认值，绝不覆盖用户已保存的任意模型档案。
 */
enum class AiProviderPreset(
    val id: String,
    val label: String,
    val shortBadge: String,
    val protocol: AiProtocolType,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val hint: String
) {
    DEEPSEEK(
        id = "deepseek",
        label = "DeepSeek 官方",
        shortBadge = "直连满血",
        protocol = AiProtocolType.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.deepseek.com",
        defaultModel = "deepseek-chat",
        hint = "国内手机可直连，支持 deepseek-chat / deepseek-reasoner"
    ),
    OPENAI(
        id = "openai",
        label = "OpenAI",
        shortBadge = "GPT系列",
        protocol = AiProtocolType.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        hint = "OpenAI 官方接口（填 sk-...，无代理环境可能超时）"
    ),
    GEMINI(
        id = "gemini",
        label = "Google Gemini",
        shortBadge = "大上下文",
        protocol = AiProtocolType.GEMINI_NATIVE,
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        defaultModel = "gemini-2.5-flash",
        hint = "Google 原生协议，支持一键拉取当前 Key 可用模型列表"
    ),
    CUSTOM(
        id = "custom",
        label = "自定义中转",
        shortBadge = "中转代理",
        protocol = AiProtocolType.OPENAI_COMPAT,
        defaultBaseUrl = "https://your-api.example.com/v1",
        defaultModel = "gpt-4o-mini",
        hint = "支持 New API / One API 等任意兼容中转站，按上方协议自由切换"
    );

    companion object {
        fun fromId(id: String): AiProviderPreset = when (id) {
            "deepseek" -> DEEPSEEK
            "openai" -> OPENAI
            "gemini" -> GEMINI
            else -> CUSTOM
        }
    }
}

/**
 * 独立 AI 模型配置档案（CC-Switch 风格多配置管理，每个档案拥有完全独立的地址、密钥、模型名与测试状态）
 */
data class AiModelProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val presetId: String = AiProviderPreset.DEEPSEEK.id,
    val protocolId: String = AiProviderPreset.DEEPSEEK.protocol.id,
    val baseUrl: String = AiProviderPreset.DEEPSEEK.defaultBaseUrl,
    val apiKey: String = "",
    val modelName: String = AiProviderPreset.DEEPSEEK.defaultModel,
    val customPrompt: String = "",
    val lastTestSuccess: Boolean? = null, // null = 待测试, true = 连通正常, false = 失败
    val lastLatencyMs: Long? = null,
    val lastTestMessage: String = ""
) {
    val protocol: AiProtocolType
        get() = AiProtocolType.fromId(protocolId)

    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && modelName.isNotBlank()

    fun maskedApiKey(): String = AiProfileCodec.maskApiKey(apiKey)

    fun displayHost(): String = AiProfileCodec.extractHost(baseUrl)

    companion object {
        fun fromPreset(preset: AiProviderPreset): AiModelProfile = AiModelProfile(
            id = UUID.randomUUID().toString(),
            name = preset.label,
            presetId = preset.id,
            protocolId = preset.protocol.id,
            baseUrl = preset.defaultBaseUrl,
            apiKey = "",
            modelName = preset.defaultModel,
            customPrompt = ""
        )
    }
}

object AiProfileCodec {

    fun encodeList(profiles: List<AiModelProfile>): String {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("presetId", p.presetId)
                    put("protocolId", p.protocolId)
                    put("baseUrl", p.baseUrl)
                    put("apiKey", p.apiKey)
                    put("modelName", p.modelName)
                    put("customPrompt", p.customPrompt)
                    if (p.lastTestSuccess != null) put("lastTestSuccess", p.lastTestSuccess)
                    if (p.lastLatencyMs != null) put("lastLatencyMs", p.lastLatencyMs)
                    put("lastTestMessage", p.lastTestMessage)
                }
            )
        }
        return arr.toString()
    }

    fun decodeList(rawJson: String?): List<AiModelProfile> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val presetId = o.optString("presetId", AiProviderPreset.CUSTOM.id)
                    val preset = AiProviderPreset.fromId(presetId)
                    val protocolId = o.optString("protocolId", preset.protocol.id)
                    val lastSuccess = if (o.has("lastTestSuccess") && !o.isNull("lastTestSuccess")) {
                        o.optBoolean("lastTestSuccess")
                    } else null
                    val lastLatency = if (o.has("lastLatencyMs") && !o.isNull("lastLatencyMs")) {
                        o.optLong("lastLatencyMs")
                    } else null

                    add(
                        AiModelProfile(
                            id = id,
                            name = o.optString("name", preset.label).ifBlank { preset.label },
                            presetId = preset.id,
                            protocolId = protocolId,
                            baseUrl = o.optString("baseUrl", preset.defaultBaseUrl),
                            apiKey = o.optString("apiKey", ""),
                            modelName = o.optString("modelName", preset.defaultModel),
                            customPrompt = o.optString("customPrompt", ""),
                            lastTestSuccess = lastSuccess,
                            lastLatencyMs = lastLatency,
                            lastTestMessage = o.optString("lastTestMessage", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun maskApiKey(key: String): String {
        val clean = key.trim()
        if (clean.isEmpty()) return "未填写密钥"
        if (clean.length <= 8) return "${clean.take(2)}••••${clean.takeLast(2)}"
        val prefix = if (clean.startsWith("sk-")) clean.take(5) else clean.take(4)
        val suffix = clean.takeLast(4)
        return "$prefix••••••••$suffix"
    }

    fun extractHost(baseUrl: String): String {
        val trimmed = baseUrl.trim()
        if (trimmed.isEmpty()) return "未填地址"
        return try {
            val uri = URI(trimmed)
            uri.host?.takeIf { it.isNotBlank() } ?: trimmed.removePrefix("https://").removePrefix("http://").substringBefore("/")
        } catch (_: Exception) {
            trimmed.removePrefix("https://").removePrefix("http://").substringBefore("/")
        }
    }
}

data class BedtimeReminderSettings(
    val enabled: Boolean = false,
    val customHour: Int = 20,
    val customMinute: Int = 30,
    val followRecommended: Boolean = true,
    val leadMinutes: Int = 15
) {
    fun resolveEffectiveClock(recommendedBedtimeMinutes: Int?): Pair<Int, Int> {
        return if (followRecommended && recommendedBedtimeMinutes != null) {
            TimeUtils.offsetMinutesToClock(recommendedBedtimeMinutes - leadMinutes)
        } else {
            customHour to customMinute
        }
    }

    fun isUsingRecommended(recommendedBedtimeMinutes: Int?): Boolean {
        return followRecommended && recommendedBedtimeMinutes != null
    }
}

data class MorningReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = 8,
    val minute: Int = 0
)

/** 正在哄睡计时会话 */
data class SoothingSession(
    val babyId: Long,
    val date: String,
    val startMillis: Long
)

/** 正在午睡/小睡计时会话 */
data class OngoingNapSession(
    val babyId: Long,
    val date: String,
    val startDayMinutes: Int,
    val startMillis: Long
)

object AppPreferences {
    private const val PREF_NAME = "little_star_sleep_v2_prefs"

    private const val KEY_ACTIVE_BABY_ID = "active_baby_id"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ULTRA_DARK = "ultra_dark_night"
    private const val KEY_RITUAL_STEPS = "ritual_steps"

    private const val KEY_BED_REM_ENABLED = "bed_rem_enabled"
    private const val KEY_BED_REM_HOUR = "bed_rem_hour"
    private const val KEY_BED_REM_MIN = "bed_rem_min"
    private const val KEY_BED_REM_FOLLOW = "bed_rem_follow"
    private const val KEY_BED_REM_LEAD = "bed_rem_lead"

    private const val KEY_MORN_REM_ENABLED = "morn_rem_enabled"
    private const val KEY_MORN_REM_HOUR = "morn_rem_hour"
    private const val KEY_MORN_REM_MIN = "morn_rem_min"

    // Legacy v2.2 single-slot AI keys (for lossless upgrade migration)
    private const val KEY_LEGACY_AI_PRESET = "ai_preset"
    private const val KEY_LEGACY_AI_PROTOCOL = "ai_protocol"
    private const val KEY_LEGACY_AI_BASE_URL = "ai_base_url"
    private const val KEY_LEGACY_AI_API_KEY = "ai_api_key"
    private const val KEY_LEGACY_AI_MODEL = "ai_model"
    private const val KEY_LEGACY_AI_PROMPT = "ai_custom_prompt"

    // v2.3 Multi-profile AI keys
    private const val KEY_AI_PROFILES_JSON = "ai_profiles_v23_json"
    private const val KEY_ACTIVE_AI_PROFILE_ID = "ai_active_profile_v23_id"

    private const val KEY_SOOTHING_BABY_ID = "soothing_baby_id"
    private const val KEY_SOOTHING_DATE = "soothing_date"
    private const val KEY_SOOTHING_START_MS = "soothing_start_ms"

    private const val KEY_NAP_BABY_ID = "ongoing_nap_baby_id"
    private const val KEY_NAP_DATE = "ongoing_nap_date"
    private const val KEY_NAP_START_MIN = "ongoing_nap_start_min"
    private const val KEY_NAP_START_MS = "ongoing_nap_start_ms"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getActiveBabyId(context: Context): Long = prefs(context).getLong(KEY_ACTIVE_BABY_ID, 1L)

    fun setActiveBabyId(context: Context, id: Long) {
        prefs(context).edit().putLong(KEY_ACTIVE_BABY_ID, id).apply()
    }

    fun getThemeMode(context: Context): ThemeMode =
        ThemeMode.fromCode(prefs(context).getInt(KEY_THEME_MODE, ThemeMode.SYSTEM.code))

    fun setThemeMode(context: Context, mode: ThemeMode) {
        prefs(context).edit().putInt(KEY_THEME_MODE, mode.code).apply()
    }

    fun getUltraDarkNight(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ULTRA_DARK, false)

    fun setUltraDarkNight(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ULTRA_DARK, enabled).apply()
    }

    fun getRitualSteps(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_RITUAL_STEPS, null)
        if (raw.isNullOrBlank()) return SleepExtrasCodec.DEFAULT_RITUAL_STEPS
        val parsed = raw.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        return if (parsed.isEmpty()) SleepExtrasCodec.DEFAULT_RITUAL_STEPS else parsed
    }

    fun setRitualSteps(context: Context, steps: List<String>) {
        val cleaned = steps.map { it.trim().replace("|", "") }.filter { it.isNotEmpty() }
        prefs(context).edit().putString(KEY_RITUAL_STEPS, cleaned.joinToString("|")).apply()
    }

    fun getBedtimeReminder(context: Context): BedtimeReminderSettings {
        val p = prefs(context)
        return BedtimeReminderSettings(
            enabled = p.getBoolean(KEY_BED_REM_ENABLED, false),
            customHour = p.getInt(KEY_BED_REM_HOUR, 20),
            customMinute = p.getInt(KEY_BED_REM_MIN, 30),
            followRecommended = p.getBoolean(KEY_BED_REM_FOLLOW, true),
            leadMinutes = p.getInt(KEY_BED_REM_LEAD, 15)
        )
    }

    fun setBedtimeReminder(context: Context, s: BedtimeReminderSettings) {
        prefs(context).edit()
            .putBoolean(KEY_BED_REM_ENABLED, s.enabled)
            .putInt(KEY_BED_REM_HOUR, s.customHour)
            .putInt(KEY_BED_REM_MIN, s.customMinute)
            .putBoolean(KEY_BED_REM_FOLLOW, s.followRecommended)
            .putInt(KEY_BED_REM_LEAD, s.leadMinutes)
            .apply()
    }

    fun getMorningReminder(context: Context): MorningReminderSettings {
        val p = prefs(context)
        return MorningReminderSettings(
            enabled = p.getBoolean(KEY_MORN_REM_ENABLED, false),
            hour = p.getInt(KEY_MORN_REM_HOUR, 8),
            minute = p.getInt(KEY_MORN_REM_MIN, 0)
        )
    }

    fun setMorningReminder(context: Context, s: MorningReminderSettings) {
        prefs(context).edit()
            .putBoolean(KEY_MORN_REM_ENABLED, s.enabled)
            .putInt(KEY_MORN_REM_HOUR, s.hour)
            .putInt(KEY_MORN_REM_MIN, s.minute)
            .apply()
    }

    /**
     * 读取多 AI 模型配置档案列表（自动无损迁移 v2.2 旧单槽位配置）
     */
    fun getAiProfiles(context: Context): List<AiModelProfile> {
        val p = prefs(context)
        val raw = p.getString(KEY_AI_PROFILES_JSON, null)
        if (raw != null) {
            return AiProfileCodec.decodeList(raw)
        }

        // 首次升级自 v2.2：若旧版保存过 API Key 或自定义地址，自动迁移为第一条档案
        val legacyKey = p.getString(KEY_LEGACY_AI_API_KEY, "")?.trim().orEmpty()
        val legacyUrl = p.getString(KEY_LEGACY_AI_BASE_URL, "")?.trim().orEmpty()
        val legacyModel = p.getString(KEY_LEGACY_AI_MODEL, "")?.trim().orEmpty()
        if (legacyKey.isNotEmpty() || legacyUrl.isNotEmpty()) {
            val legacyPresetId = p.getString(KEY_LEGACY_AI_PRESET, AiProviderPreset.DEEPSEEK.id)
                ?: AiProviderPreset.DEEPSEEK.id
            val preset = AiProviderPreset.fromId(legacyPresetId)
            val legacyProto = p.getString(KEY_LEGACY_AI_PROTOCOL, preset.protocol.id)
                ?: preset.protocol.id
            val legacyPrompt = p.getString(KEY_LEGACY_AI_PROMPT, "")?.trim().orEmpty()
            val migrated = AiModelProfile(
                name = preset.label,
                presetId = preset.id,
                protocolId = legacyProto,
                baseUrl = legacyUrl.ifBlank { preset.defaultBaseUrl },
                apiKey = legacyKey,
                modelName = legacyModel.ifBlank { preset.defaultModel },
                customPrompt = legacyPrompt
            )
            val list = listOf(migrated)
            setAiProfiles(context, list)
            setActiveAiProfileId(context, migrated.id)
            return list
        }

        return emptyList()
    }

    fun setAiProfiles(context: Context, profiles: List<AiModelProfile>) {
        prefs(context).edit()
            .putString(KEY_AI_PROFILES_JSON, AiProfileCodec.encodeList(profiles))
            .apply()
    }

    fun getActiveAiProfileId(context: Context): String? {
        return prefs(context).getString(KEY_ACTIVE_AI_PROFILE_ID, null)
    }

    fun setActiveAiProfileId(context: Context, profileId: String?) {
        val editor = prefs(context).edit()
        if (profileId.isNullOrBlank()) {
            editor.remove(KEY_ACTIVE_AI_PROFILE_ID)
        } else {
            editor.putString(KEY_ACTIVE_AI_PROFILE_ID, profileId)
        }
        editor.apply()
    }

    fun getSoothingSession(context: Context): SoothingSession? {
        val p = prefs(context)
        val startMs = p.getLong(KEY_SOOTHING_START_MS, 0L)
        if (startMs <= 0L) return null
        if (System.currentTimeMillis() - startMs > 6 * 3600 * 1000L) {
            clearSoothingSession(context)
            return null
        }
        val date = p.getString(KEY_SOOTHING_DATE, null) ?: return null
        val babyId = p.getLong(KEY_SOOTHING_BABY_ID, 1L)
        return SoothingSession(babyId = babyId, date = date, startMillis = startMs)
    }

    fun setSoothingSession(context: Context, session: SoothingSession) {
        prefs(context).edit()
            .putLong(KEY_SOOTHING_BABY_ID, session.babyId)
            .putString(KEY_SOOTHING_DATE, session.date)
            .putLong(KEY_SOOTHING_START_MS, session.startMillis)
            .apply()
    }

    fun clearSoothingSession(context: Context) {
        prefs(context).edit()
            .remove(KEY_SOOTHING_BABY_ID)
            .remove(KEY_SOOTHING_DATE)
            .remove(KEY_SOOTHING_START_MS)
            .apply()
    }

    fun getOngoingNapSession(context: Context): OngoingNapSession? {
        val p = prefs(context)
        val startMs = p.getLong(KEY_NAP_START_MS, 0L)
        if (startMs <= 0L) return null
        if (System.currentTimeMillis() - startMs > 6 * 3600 * 1000L) {
            clearOngoingNapSession(context)
            return null
        }
        val date = p.getString(KEY_NAP_DATE, null) ?: return null
        return OngoingNapSession(
            babyId = p.getLong(KEY_NAP_BABY_ID, 1L),
            date = date,
            startDayMinutes = p.getInt(KEY_NAP_START_MIN, 13 * 60),
            startMillis = startMs
        )
    }

    fun setOngoingNapSession(context: Context, session: OngoingNapSession) {
        prefs(context).edit()
            .putLong(KEY_NAP_BABY_ID, session.babyId)
            .putString(KEY_NAP_DATE, session.date)
            .putInt(KEY_NAP_START_MIN, session.startDayMinutes)
            .putLong(KEY_NAP_START_MS, session.startMillis)
            .apply()
    }

    fun clearOngoingNapSession(context: Context) {
        prefs(context).edit()
            .remove(KEY_NAP_BABY_ID)
            .remove(KEY_NAP_DATE)
            .remove(KEY_NAP_START_MIN)
            .remove(KEY_NAP_START_MS)
            .apply()
    }
}
