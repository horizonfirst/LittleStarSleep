package com.littlestar.sleep.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.widget.SleepWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 手机重启、修改系统时间或应用升级后，自动恢复睡前定时提醒并刷新桌面小组件
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val records = SleepDatabase.getInstance(appContext).sleepDao().getAllRecordsOnce()
                val analysis = SleepAnalyzer.analyze(records)
                val settings = ReminderPreferences.load(appContext)

                if (settings.enabled) {
                    BedtimeReminderScheduler.syncSchedule(
                        context = appContext,
                        settings = settings,
                        recommendedBedtimeMinutes = analysis.recommendedBedtimeMinutes
                    )
                }

                SleepWidgetProvider.refreshWidgetsNow(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
