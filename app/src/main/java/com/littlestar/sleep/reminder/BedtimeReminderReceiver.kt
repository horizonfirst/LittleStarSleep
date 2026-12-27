package com.littlestar.sleep.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.littlestar.sleep.data.AppPreferences
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.domain.SleepAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BedtimeReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = AppPreferences.getBedtimeReminder(appContext)
                if (!settings.enabled) return@launch

                val dao = SleepDatabase.getInstance(appContext).sleepDao()
                val activeId = AppPreferences.getActiveBabyId(appContext)
                val baby = dao.getBabyById(activeId) ?: dao.getAllBabiesOnce().firstOrNull()
                val babyId = baby?.id ?: activeId
                val babyName = baby?.name ?: "宝宝"

                val records = dao.getRecordsForBabyOnce(babyId)
                val analysis = SleepAnalyzer.analyze(records, baby?.ageInMonths())

                NotificationHelper.showBedtimeReminder(
                    context = appContext,
                    babyName = babyName,
                    recommendedBedtimeMinutes = analysis.recommendedBedtimeMinutes,
                    leadMinutes = if (settings.followRecommended) settings.leadMinutes else 0,
                    isTest = false
                )

                ReminderScheduler.syncBedtimeSchedule(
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
