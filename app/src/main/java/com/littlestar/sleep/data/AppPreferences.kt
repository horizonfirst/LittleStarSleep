package com.littlestar.sleep.data

import android.content.Context
import com.littlestar.sleep.domain.TimeUtils

enum class ThemeMode(val code: Int, val label: String) {
    SYSTEM(0, "跟随系统"),
    DAY(1, "白天模式"),
    NIGHT(2, "夜晚模式");

    companion object {
        fun fromCode(code: Int): ThemeMode = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class AiProtocolType(val id: String, val label: String, val desc: String) {
    OPENAI_COMPAT("openai_compat", "OpenAI 兼容", "适用于 DeepSeek / 千问 / 硅基 / OpenAI / 中转"),
    GEMINI_NATIVE("gemini_native", "Gemini 原生", "适用于 Google AI Studio 官方原生端点");

    companion object {
        fun fromId(id: String): AiProtocolType =
            entries.firstOrNull { it.id == id } ?: OPENAI_COMPAT
    }
}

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
        label = "DeepSeek",
        shortBadge = "国内直连推荐",
        protocol = AiProtocolType.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.deepseek.com",
        defaultModel = "deepseek-chat",
        hint = "国内手机可直连，性价比高（支持 deepseek-chat / deepseek-reasoner）"
    ),
    QWEN(
        id = "qwen",
        label = "通义千问",
        shortBadge = "国内直连稳定",
        protocol = AiProtocolType.OPENAI_COMPAT,
        defaultBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
        defaultModel = "qwen-plus",
        hint = "阿里云百炼 OpenAI 兼容端点，国内直连"
    ),
    SILICONFLOW(
        id = "siliconflow",
        label = "硅基流动",
        shortBadge = "国内多模型",
        protocol = AiProtocolType.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.siliconflow.cn/v1",
        defaultModel = "Qwen/Qwen2.5-72B-Instruct",
        hint = "国内直连聚合平台，支持一键拉取免费/付费模型列表"
    ),
    GEMINI(
        id = "gemini",
        label = "Gemini 原生",
        shortBadge = "需科学网络",
        protocol = AiProtocolType.GEMINI_NATIVE,
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        defaultModel = "gemini-2.5-flash",
        hint = "Google 原生协议（无代理环境可能超时，可一键拉取当前 Key 可用模型）"
    ),
    OPENAI(
        id = "openai",
        label = "OpenAI 官方",
        shortBadge = "需科学网络",
        protocol = AiProtocolType.OPENAI_COMPAT,
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        hint = "OpenAI 官方接口（填 sk-...，无代理环境可能超时）"
    ),
    CUSTOM(
        id = "custom",
        label = "自定义中转",
        shortBadge = "New API 等",
        protocol = AiProtocolType.OPENAI_COMPAT,
        defaultBaseUrl = "https://your-api.example.com/v1",
        defaultModel = "gpt-4o-mini",
        hint = "支持任意 OpenAI 兼容或 Gemini 原生中转站，按上方协议自由切换"
    );

    companion object {
        fun fromId(id: String): AiProviderPreset = entries.firstOrNull { it.id == id } ?: DEEPSEEK
    }
}

data class AiModelConfig(
    val presetId: String = AiProviderPreset.DEEPSEEK.id,
    val protocolId: String = AiProviderPreset.DEEPSEEK.protocol.id,
    val baseUrl: String = AiProviderPreset.DEEPSEEK.defaultBaseUrl,
    val apiKey: String = "",
    val modelName: String = AiProviderPreset.DEEPSEEK.defaultModel,
    val customPrompt: String = ""
) {
    val protocol: AiProtocolType
        get() = AiProtocolType.fromId(protocolId)

    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && modelName.isNotBlank()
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

    private const val KEY_AI_PRESET = "ai_preset"
    private const val KEY_AI_PROTOCOL = "ai_protocol"
    private const val KEY_AI_BASE_URL = "ai_base_url"
    private const val KEY_AI_API_KEY = "ai_api_key"
    private const val KEY_AI_MODEL = "ai_model"
    private const val KEY_AI_PROMPT = "ai_custom_prompt"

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

    fun getAiConfig(context: Context): AiModelConfig {
        val p = prefs(context)
        val presetId = p.getString(KEY_AI_PRESET, AiProviderPreset.DEEPSEEK.id) ?: AiProviderPreset.DEEPSEEK.id
        val preset = AiProviderPreset.fromId(presetId)
        val protocolId = p.getString(KEY_AI_PROTOCOL, preset.protocol.id) ?: preset.protocol.id
        return AiModelConfig(
            presetId = presetId,
            protocolId = protocolId,
            baseUrl = p.getString(KEY_AI_BASE_URL, preset.defaultBaseUrl) ?: preset.defaultBaseUrl,
            apiKey = p.getString(KEY_AI_API_KEY, "") ?: "",
            modelName = p.getString(KEY_AI_MODEL, preset.defaultModel) ?: preset.defaultModel,
            customPrompt = p.getString(KEY_AI_PROMPT, "") ?: ""
        )
    }

    fun setAiConfig(context: Context, cfg: AiModelConfig) {
        prefs(context).edit()
            .putString(KEY_AI_PRESET, cfg.presetId)
            .putString(KEY_AI_PROTOCOL, cfg.protocolId)
            .putString(KEY_AI_BASE_URL, cfg.baseUrl.trim())
            .putString(KEY_AI_API_KEY, cfg.apiKey.trim())
            .putString(KEY_AI_MODEL, cfg.modelName.trim())
            .putString(KEY_AI_PROMPT, cfg.customPrompt.trim())
            .apply()
    }

    fun getSoothingSession(context: Context): SoothingSession? {
        val p = prefs(context)
        val startMs = p.getLong(KEY_SOOTHING_START_MS, 0L)
        if (startMs <= 0L) return null
        // 超过 6 小时自动视为过期失效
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
        // 超过 6 小时自动过期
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
