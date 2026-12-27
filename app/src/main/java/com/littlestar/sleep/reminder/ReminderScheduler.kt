package com.littlestar.sleep.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.littlestar.sleep.data.BedtimeReminderSettings
import com.littlestar.sleep.data.MorningReminderSettings
import com.littlestar.sleep.domain.TimeUtils
import java.time.LocalDate
import java.time.ZonedDateTime

object ReminderScheduler {

    private const val REQUEST_CODE_BEDTIME = 3001
    private const val REQUEST_CODE_MORNING = 3002

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun syncBedtimeSchedule(
        context: Context,
        settings: BedtimeReminderSettings,
        recommendedBedtimeMinutes: Int?,
        forceNextDay: Boolean = false
    ): String? {
        if (!settings.enabled) {
            cancelBedtime(context)
            return null
        }
        val (hour, minute) = settings.resolveEffectiveClock(recommendedBedtimeMinutes)
        return scheduleDaily(
            context = context,
            hour = hour,
            minute = minute,
            receiverClass = BedtimeReminderReceiver::class.java,
            requestCode = REQUEST_CODE_BEDTIME,
            forceNextDay = forceNextDay
        )
    }

    fun syncMorningSchedule(
        context: Context,
        settings: MorningReminderSettings,
        forceNextDay: Boolean = false
    ): String? {
        if (!settings.enabled) {
            cancelMorning(context)
            return null
        }
        return scheduleDaily(
            context = context,
            hour = settings.hour,
            minute = settings.minute,
            receiverClass = MorningReminderReceiver::class.java,
            requestCode = REQUEST_CODE_MORNING,
            forceNextDay = forceNextDay
        )
    }

    fun cancelBedtime(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context, BedtimeReminderReceiver::class.java, REQUEST_CODE_BEDTIME))
    }

    fun cancelMorning(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context, MorningReminderReceiver::class.java, REQUEST_CODE_MORNING))
    }

    private fun scheduleDaily(
        context: Context,
        hour: Int,
        minute: Int,
        receiverClass: Class<*>,
        requestCode: Int,
        forceNextDay: Boolean
    ): String {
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
        val pendingIntent = buildPendingIntent(context, receiverClass, requestCode)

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

    private fun buildPendingIntent(context: Context, cls: Class<*>, reqCode: Int): PendingIntent {
        val intent = Intent(context, cls)
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
