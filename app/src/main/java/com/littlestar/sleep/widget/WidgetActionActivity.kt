package com.littlestar.sleep.widget

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.littlestar.sleep.data.AppPreferences
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 华为鸿蒙 / 深度省电安卓系统专用透明无感打卡中转 Activity：
 * 桌面小组件按钮通过 PendingIntent.getActivity 唤起此透明页面，
 * 前台级执行写入 Room 数据库、刷新全部小组件并弹出 Toast 后毫秒级关闭，彻底解决鸿蒙拦截后台静默广播导致点击无响应的问题。
 */
class WidgetActionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val actionType = intent?.getStringExtra(EXTRA_ACTION_TYPE)
        if (actionType == ACTION_BEDTIME || actionType == ACTION_SLEEP) {
            val appContext = applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                val dao = SleepDatabase.getInstance(appContext).sleepDao()
                val activeId = AppPreferences.getActiveBabyId(appContext)
                val baby = dao.getBabyById(activeId) ?: dao.getAllBabiesOnce().firstOrNull()
                val babyId = baby?.id ?: 1L
                val babyName = baby?.name ?: "宝宝"

                val targetDate = TimeUtils.currentSleepTargetDate()
                val dateKey = TimeUtils.formatDate(targetDate)
                val nowOffset = TimeUtils.currentNightOffsetMinutes()
                val nowText = TimeUtils.formatOffsetMinutes(nowOffset)
                val existing = dao.getRecord(babyId, dateKey)

                val msg = if (baby != null && com.littlestar.sleep.domain.FamilySync(appContext, this).readOnly(baby)) {
                    "家庭共享 · 仅可查看"
                } else if (existing?.wakeUpTimeMinutes != null || existing?.stage in listOf("nap", "awake", "sleep", "again")) {
                    "已有睡眠记录，请在小星眠中查看"
                } else if (actionType == ACTION_BEDTIME) {
                    val updated = if (existing != null) {
                        existing.copy(
                            bedtimeMinutes = nowOffset,
                            stage = "soothe", sleepTimeMinutes = nowOffset,
                            updatedAt = System.currentTimeMillis()
                        )
                    } else {
                        SleepRecord(
                            babyId = babyId,
                            date = dateKey,
                            bedtimeMinutes = nowOffset,
                            sleepTimeMinutes = nowOffset,
                            stage = "soothe",
                            wakeUpTimeMinutes = null,
                            wakeUpStatusCode = WakeUpStatus.PENDING.code
                        )
                    }
                    if (!dao.replaceIfUnchanged(babyId, dateKey, existing, updated)) "记录已更改，请重新核对"
                    else
                    "小星眠（$babyName）：已记录上床时间 $nowText"
                } else {
                    val updated = if (existing != null) {
                        existing.copy(
                            stage = "sleep",
                            bedtimeMinutes = if (existing.stage == "draft") nowOffset else existing.bedtimeMinutes,
                            sleepTimeMinutes = if (existing.stage == "draft") nowOffset else nowOffset.coerceAtLeast(existing.bedtimeMinutes),
                            updatedAt = System.currentTimeMillis()
                        )
                    } else {
                        SleepRecord(
                            babyId = babyId,
                            date = dateKey,
                            bedtimeMinutes = nowOffset,
                            sleepTimeMinutes = nowOffset,
                            stage = "sleep",
                            wakeUpTimeMinutes = null,
                            wakeUpStatusCode = WakeUpStatus.PENDING.code
                        )
                    }
                    val saved = dao.replaceIfUnchanged(babyId, dateKey, existing, updated)
                    val latency = updated.sleepLatencyMinutes
                    if (!saved) "记录已更改，请重新核对"
                    else if (latency > 0) {
                        "小星眠（$babyName）：已记录入睡 $nowText（耗时${latency}分钟）"
                    } else {
                        "小星眠（$babyName）：已记录入睡时间 $nowText"
                    }
                }

                SleepWidgetProvider.refreshAllWidgetsNow(appContext)

                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_ACTION_TYPE = "extra_widget_action_type"
        const val ACTION_BEDTIME = "quick_bedtime"
        const val ACTION_SLEEP = "quick_sleep"
    }
}
