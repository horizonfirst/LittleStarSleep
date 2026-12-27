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

enum class AiProviderPreset(
    val id: String,
    val label: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val hint: String
) {
    OPENAI(
        id = "openai",
        label = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        hint = "官方接口，填 sk-... 即可测试"
    ),
    DEEPSEEK(
        id = "deepseek",
        label = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        hint = "国内直连速度快、性价比高"
    ),
    GEMINI(
        id = "gemini",
        label = "Gemini 兼容",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
        defaultModel = "gemini-2.5-flash",
        hint = "Google AI Studio OpenAI 兼容端点"
    ),
    CUSTOM(
        id = "custom",
        label = "自定义中转",
        defaultBaseUrl = "https://your-api.example.com/v1",
        defaultModel = "gpt-4o-mini",
        hint = "支持 New API / One API 等任意兼容中转站"
    );

    companion object {
        fun fromId(id: String): AiProviderPreset = entries.firstOrNull { it.id == id } ?: DEEPSEEK
    }
}

data class AiModelConfig(
    val presetId: String = AiProviderPreset.DEEPSEEK.id,
    val baseUrl: String = AiProviderPreset.DEEPSEEK.defaultBaseUrl,
    val apiKey: String = "",
    val modelName: String = AiProviderPreset.DEEPSEEK.defaultModel,
    val customPrompt: String = ""
) {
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

object AppPreferences {
    private const val PREF_NAME = "little_star_sleep_v2_prefs"

    private const val KEY_ACTIVE_BABY_ID = "active_baby_id"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_RITUAL_STEPS = "ritual_steps"

    // Bedtime Reminder
    private const val KEY_BED_REM_ENABLED = "bed_rem_enabled"
    private const val KEY_BED_REM_HOUR = "bed_rem_hour"
    private const val KEY_BED_REM_MIN = "bed_rem_min"
    private const val KEY_BED_REM_FOLLOW = "bed_rem_follow"
    private const val KEY_BED_REM_LEAD = "bed_rem_lead"

    // Morning Reminder
    private const val KEY_MORN_REM_ENABLED = "morn_rem_enabled"
    private const val KEY_MORN_REM_HOUR = "morn_rem_hour"
    private const val KEY_MORN_REM_MIN = "morn_rem_min"

    // AI Config
    private const val KEY_AI_PRESET = "ai_preset"
    private const val KEY_AI_BASE_URL = "ai_base_url"
    private const val KEY_AI_API_KEY = "ai_api_key"
    private const val KEY_AI_MODEL = "ai_model"
    private const val KEY_AI_PROMPT = "ai_custom_prompt"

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
        return AiModelConfig(
            presetId = presetId,
            baseUrl = p.getString(KEY_AI_BASE_URL, preset.defaultBaseUrl) ?: preset.defaultBaseUrl,
            apiKey = p.getString(KEY_AI_API_KEY, "") ?: "",
            modelName = p.getString(KEY_AI_MODEL, preset.defaultModel) ?: preset.defaultModel,
            customPrompt = p.getString(KEY_AI_PROMPT, "") ?: ""
        )
    }

    fun setAiConfig(context: Context, cfg: AiModelConfig) {
        prefs(context).edit()
            .putString(KEY_AI_PRESET, cfg.presetId)
            .putString(KEY_AI_BASE_URL, cfg.baseUrl.trim())
            .putString(KEY_AI_API_KEY, cfg.apiKey.trim())
            .putString(KEY_AI_MODEL, cfg.modelName.trim())
            .putString(KEY_AI_PROMPT, cfg.customPrompt.trim())
            .apply()
    }
}
