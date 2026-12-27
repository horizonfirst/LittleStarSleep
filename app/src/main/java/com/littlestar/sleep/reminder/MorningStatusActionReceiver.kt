package com.littlestar.sleep.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.widget.SleepWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * [E] 响应早晨通知栏上的「精神好 / 轻度赖床 / 明显赖床」一键打卡按钮
 */
class MorningStatusActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SET_MORNING_STATUS) return
        val babyId = intent.getLongExtra(EXTRA_BABY_ID, 1L)
        val dateStr = intent.getStringExtra(EXTRA_DATE) ?: return
        val statusCode = intent.getIntExtra(EXTRA_STATUS_CODE, WakeUpStatus.REFRESHED.code)
        val status = WakeUpStatus.fromCode(statusCode)

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = SleepDatabase.getInstance(appContext).sleepDao()
                val existing = dao.getRecord(babyId, dateStr)
                val nowMorning = TimeUtils.currentMorningOffsetMinutes()
                val updated = if (existing != null) {
                    existing.copy(
                        wakeUpStatusCode = status.code,
                        wakeUpTimeMinutes = existing.wakeUpTimeMinutes ?: nowMorning,
                        updatedAt = System.currentTimeMillis()
                    )
                } else {
                    SleepRecord(
                        babyId = babyId,
                        date = dateStr,
                        bedtimeMinutes = TimeUtils.nightClockToOffsetMinutes(21, 0),
                        sleepTimeMinutes = TimeUtils.nightClockToOffsetMinutes(21, 15),
                        wakeUpTimeMinutes = nowMorning,
                        wakeUpStatusCode = status.code
                    )
                }
                dao.upsertRecord(updated)
                NotificationHelper.cancelMorningNotification(appContext)
                SleepWidgetProvider.refreshAllWidgetsNow(appContext)

                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        appContext,
                        "小星眠：已记录 $dateStr 起床状态「${status.shortLabel}」",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SET_MORNING_STATUS = "com.littlestar.sleep.reminder.ACTION_SET_MORNING_STATUS"
        const val EXTRA_BABY_ID = "extra_baby_id"
        const val EXTRA_DATE = "extra_date"
        const val EXTRA_STATUS_CODE = "extra_status_code"
    }
}
