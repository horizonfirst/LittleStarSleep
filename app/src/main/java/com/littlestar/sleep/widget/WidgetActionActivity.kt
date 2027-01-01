package com.littlestar.sleep.widget

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.littlestar.sleep.data.AppPreferences
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.domain.CareLogic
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
        if (actionType == ACTION_BEDTIME || actionType == ACTION_LIGHTS_OUT || actionType == ACTION_SLEEP) {
            val appContext = applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                val dao = SleepDatabase.getInstance(appContext).sleepDao()
                val activeId = AppPreferences.getActiveBabyId(appContext)
                val baby = dao.getBabyById(activeId) ?: dao.getAllBabiesOnce().firstOrNull()
                val babyId = baby?.id ?: 1L
                val babyName = baby?.name ?: "宝宝"

                val now = java.time.LocalDateTime.now()
                val dateKey = TimeUtils.currentSleepTargetDate(now.toLocalDate(), now.toLocalTime()).toString()
                val nowOffset = CareLogic.offset(dateKey, now)
                val nowText = TimeUtils.formatOffsetMinutes(nowOffset)
                val existing = dao.getRecord(babyId, dateKey)

                val msg = if (baby != null && com.littlestar.sleep.domain.FamilySync(appContext, this).readOnly(baby)) {
                    "家庭共享 · 仅可查看"
                } else {
                    val (stage, label) = when (actionType) {
                        ACTION_BEDTIME -> "bed" to "已上床，熄灯后再开始哄睡"
                        ACTION_LIGHTS_OUT -> "soothe" to "已熄灯，开始哄睡"
                        else -> "sleep" to "已入睡"
                    }
                    try {
                        val updated = CareLogic.checkInNight(existing ?: CareLogic.draft(babyId, dateKey),
                            stage, nowOffset).copy(updatedAt = System.currentTimeMillis())
                        if (!dao.replaceIfUnchanged(babyId, dateKey, existing, updated)) "记录已更改，请重新核对"
                        else "$babyName · $nowText $label" + (updated.sleepLatencyMinutes?.let { "（哄睡${it}分钟）" } ?: "")
                    } catch (e: IllegalArgumentException) {
                        e.message ?: "请在小星眠中核对时间"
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
        const val ACTION_LIGHTS_OUT = "quick_lights_out"
        const val ACTION_SLEEP = "quick_sleep"
    }
}
