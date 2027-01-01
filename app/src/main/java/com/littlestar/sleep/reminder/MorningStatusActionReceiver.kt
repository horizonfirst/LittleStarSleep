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
                val baby = dao.getBabyById(babyId) ?: return@launch
                fun warn(text: String) {
                    Handler(Looper.getMainLooper()).post { Toast.makeText(appContext, text, Toast.LENGTH_SHORT).show() }
                }
                if (com.littlestar.sleep.domain.FamilySync(appContext, this).readOnly(baby))
                    return@launch warn("家庭共享 · 仅可查看")
                val existing = dao.getRecord(babyId, dateStr)
                val nowMorning = TimeUtils.currentMorningOffsetMinutes()
                val updated = if (existing != null) {
                    val end = existing.wakeUpTimeMinutes ?: nowMorning
                    val lastWake = existing.nightWakings.lastOrNull()
                    if (existing.stage in listOf("bed", "soothe", "nap") ||
                        (existing.stage == "awake" && (lastWake == null || lastWake.timeOffsetMinutes > end)))
                        return@launch warn("请在小星眠中核对本次计时")
                    val finished = if (existing.stage == "awake")
                        com.littlestar.sleep.domain.CareLogic.endWaking(existing, end, "") else existing
                    finished.copy(
                        stage = if (existing.stage == "draft") "draft" else "record",
                        wakeUpStatusCode = status.code,
                        wakeUpTimeMinutes = existing.wakeUpTimeMinutes ?: nowMorning,
                        updatedAt = System.currentTimeMillis()
                    )
                } else {
                    SleepRecord(
                        babyId = babyId,
                        stage = "draft",
                        date = dateStr,
                        bedtimeMinutes = TimeUtils.nightClockToOffsetMinutes(21, 0),
                        sleepTimeMinutes = TimeUtils.nightClockToOffsetMinutes(21, 15),
                        wakeUpTimeMinutes = nowMorning,
                        wakeUpStatusCode = status.code
                    )
                }
                if (!dao.replaceIfUnchanged(babyId, dateStr, existing, updated))
                    return@launch warn("记录刚刚更新，请核对后重试")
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
