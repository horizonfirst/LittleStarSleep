package com.littlestar.sleep.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.littlestar.sleep.data.AppPreferences
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * [E] 早晨到点提醒家长在通知栏一键补填昨晚起床状态
 */
class MorningReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = AppPreferences.getMorningReminder(appContext)
                if (!settings.enabled) return@launch

                val dao = SleepDatabase.getInstance(appContext).sleepDao()
                val activeId = AppPreferences.getActiveBabyId(appContext)
                val baby = dao.getBabyById(activeId) ?: dao.getAllBabiesOnce().firstOrNull()
                val babyId = baby?.id ?: activeId
                val babyName = baby?.name ?: "宝宝"

                val yesterday = TimeUtils.formatDate(LocalDate.now().minusDays(1))
                val yesterdayRec = dao.getRecord(babyId, yesterday)

                // 如果昨晚尚未填写起床状态（或尚未记录），发送带3按钮的通知
                if (yesterdayRec == null || yesterdayRec.wakeUpStatus == WakeUpStatus.PENDING) {
                    NotificationHelper.showMorningCheckInNotification(
                        context = appContext,
                        babyId = babyId,
                        babyName = babyName,
                        targetDate = yesterday,
                        isTest = false
                    )
                }

                ReminderScheduler.syncMorningSchedule(
                    context = appContext,
                    settings = settings,
                    forceNextDay = true
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
