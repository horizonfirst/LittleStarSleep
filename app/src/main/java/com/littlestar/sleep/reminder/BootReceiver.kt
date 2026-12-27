package com.littlestar.sleep.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.littlestar.sleep.data.AppPreferences
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.widget.SleepWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
                val dao = SleepDatabase.getInstance(appContext).sleepDao()
                val activeId = AppPreferences.getActiveBabyId(appContext)
                val baby = dao.getBabyById(activeId) ?: dao.getAllBabiesOnce().firstOrNull()
                val records = if (baby != null) dao.getRecordsForBabyOnce(baby.id) else emptyList()
                val analysis = SleepAnalyzer.analyze(records, baby?.ageInMonths())

                val bedSettings = AppPreferences.getBedtimeReminder(appContext)
                if (bedSettings.enabled) {
                    ReminderScheduler.syncBedtimeSchedule(
                        context = appContext,
                        settings = bedSettings,
                        recommendedBedtimeMinutes = analysis.recommendedBedtimeMinutes
                    )
                }

                val morningSettings = AppPreferences.getMorningReminder(appContext)
                if (morningSettings.enabled) {
                    ReminderScheduler.syncMorningSchedule(
                        context = appContext,
                        settings = morningSettings
                    )
                }

                SleepWidgetProvider.refreshAllWidgetsNow(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
