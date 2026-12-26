package com.littlestar.sleep.reminder

import android.content.Context
import com.littlestar.sleep.domain.TimeUtils

data class ReminderSettings(
    val enabled: Boolean = false,
    val customHour: Int = 20,
    val customMinute: Int = 30,
    val followRecommended: Boolean = true,
    val leadMinutes: Int = 15 // 提前多少分钟提醒（0 / 10 / 15 / 30）
) {
    /**
     * 计算最终生效的提醒时刻 (hour, minute)
     */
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

object ReminderPreferences {
    private const val PREF_NAME = "little_star_reminder_prefs"
    private const val KEY_ENABLED = "reminder_enabled"
    private const val KEY_HOUR = "reminder_hour"
    private const val KEY_MINUTE = "reminder_minute"
    private const val KEY_FOLLOW_REC = "reminder_follow_recommended"
    private const val KEY_LEAD_MIN = "reminder_lead_minutes"

    fun load(context: Context): ReminderSettings {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return ReminderSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            customHour = prefs.getInt(KEY_HOUR, 20),
            customMinute = prefs.getInt(KEY_MINUTE, 30),
            followRecommended = prefs.getBoolean(KEY_FOLLOW_REC, true),
            leadMinutes = prefs.getInt(KEY_LEAD_MIN, 15)
        )
    }

    fun save(context: Context, settings: ReminderSettings) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putInt(KEY_HOUR, settings.customHour)
            .putInt(KEY_MINUTE, settings.customMinute)
            .putBoolean(KEY_FOLLOW_REC, settings.followRecommended)
            .putInt(KEY_LEAD_MIN, settings.leadMinutes)
            .apply()
    }
}
