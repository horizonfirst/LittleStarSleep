package com.littlestar.sleep.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.domain.SleepAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 到点触发睡前提醒通知，并自动排期明天的闹钟
 */
class BedtimeReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = ReminderPreferences.load(appContext)
                if (!settings.enabled) return@launch

                val records = SleepDatabase.getInstance(appContext).sleepDao().getAllRecordsOnce()
                val analysis = SleepAnalyzer.analyze(records)

                NotificationHelper.showBedtimeReminder(
                    context = appContext,
                    recommendedBedtimeMinutes = analysis.recommendedBedtimeMinutes,
                    leadMinutes = if (settings.followRecommended) settings.leadMinutes else 0,
                    isTest = false
                )

                // 为次日继续安排定时提醒
                BedtimeReminderScheduler.syncSchedule(
                    context = appContext,
                    settings = settings,
                    recommendedBedtimeMinutes = analysis.recommendedBedtimeMinutes,
                    forceNextDay = true
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
