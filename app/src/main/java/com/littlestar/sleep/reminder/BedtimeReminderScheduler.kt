package com.littlestar.sleep.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.littlestar.sleep.domain.TimeUtils
import java.time.LocalDate
import java.time.ZonedDateTime

object BedtimeReminderScheduler {

    private const val REQUEST_CODE_BEDTIME = 3001

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    /**
     * 按当前设置与最新推算结果，注册或取消系统级闹钟提醒
     * 返回下一次触发的描述文案（若关闭则返回 null）
     */
    fun syncSchedule(
        context: Context,
        settings: ReminderSettings,
        recommendedBedtimeMinutes: Int?,
        forceNextDay: Boolean = false
    ): String? {
        if (!settings.enabled) {
            cancel(context)
            return null
        }

        val (hour, minute) = settings.resolveEffectiveClock(recommendedBedtimeMinutes)
        val now = ZonedDateTime.now()
        var trigger = now
            .withHour(hour)
            .withMinute(minute)
            .withSecond(0)
            .withNano(0)

        if (forceNextDay || !trigger.isAfter(now.plusSeconds(15))) {
            trigger = trigger.plusDays(1)
        }

        val triggerMillis = trigger.toInstant().toEpochMilli()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context)

        try {
            if (canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        }

        val dayLabel = if (trigger.toLocalDate() == LocalDate.now()) "今天" else "明天"
        return "$dayLabel ${TimeUtils.formatClock(hour, minute)}"
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, BedtimeReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BEDTIME,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
