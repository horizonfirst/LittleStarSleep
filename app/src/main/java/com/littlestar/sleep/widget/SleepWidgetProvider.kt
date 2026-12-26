package com.littlestar.sleep.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import android.widget.Toast
import com.littlestar.sleep.MainActivity
import com.littlestar.sleep.R
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 桌面快捷打卡小组件
 *
 * 功能：
 * - 展示当前推算的最佳上床时间
 * - 展示今晚的上床与入睡实时状态
 * - 无需打开 App，在桌面直接点击「现在上床」或「刚睡着」一键写入本地数据库
 */
class SleepWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refreshWidgetsNow(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action != ACTION_QUICK_BEDTIME && action != ACTION_QUICK_SLEEP) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = SleepDatabase.getInstance(appContext).sleepDao()
                val targetDate = TimeUtils.currentSleepTargetDate()
                val dateKey = TimeUtils.formatDate(targetDate)
                val nowOffset = TimeUtils.currentNightOffsetMinutes()
                val nowText = TimeUtils.formatOffsetMinutes(nowOffset)
                val existing = dao.getRecordByDate(dateKey)

                val toastMsg = if (action == ACTION_QUICK_BEDTIME) {
                    val updated = if (existing != null) {
                        existing.copy(
                            bedtimeMinutes = nowOffset,
                            sleepTimeMinutes = existing.sleepTimeMinutes.coerceAtLeast(nowOffset),
                            updatedAt = System.currentTimeMillis()
                        )
                    } else {
                        SleepRecord(
                            date = dateKey,
                            bedtimeMinutes = nowOffset,
                            sleepTimeMinutes = nowOffset,
                            wakeUpTimeMinutes = null,
                            wakeUpStatusCode = WakeUpStatus.PENDING.code
                        )
                    }
                    dao.upsert(updated)
                    "小星眠：已记录上床时间 $nowText"
                } else {
                    val updated = if (existing != null) {
                        existing.copy(
                            sleepTimeMinutes = nowOffset.coerceAtLeast(existing.bedtimeMinutes),
                            updatedAt = System.currentTimeMillis()
                        )
                    } else {
                        SleepRecord(
                            date = dateKey,
                            bedtimeMinutes = nowOffset,
                            sleepTimeMinutes = nowOffset,
                            wakeUpTimeMinutes = null,
                            wakeUpStatusCode = WakeUpStatus.PENDING.code
                        )
                    }
                    dao.upsert(updated)
                    val latency = updated.sleepLatencyMinutes
                    if (latency > 0) {
                        "小星眠：已记录入睡 $nowText（耗时${latency}分钟）"
                    } else {
                        "小星眠：已记录入睡时间 $nowText"
                    }
                }

                refreshWidgetsNow(appContext)

                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(appContext, toastMsg, Toast.LENGTH_SHORT).show()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_QUICK_BEDTIME = "com.littlestar.sleep.widget.ACTION_QUICK_BEDTIME"
        const val ACTION_QUICK_SLEEP = "com.littlestar.sleep.widget.ACTION_QUICK_SLEEP"

        fun updateAllWidgetsAsync(context: Context) {
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                refreshWidgetsNow(appContext)
            }
        }

        suspend fun refreshWidgetsNow(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, SleepWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val dao = SleepDatabase.getInstance(context).sleepDao()
            val allRecords = dao.getAllRecordsOnce()
            val analysis = SleepAnalyzer.analyze(allRecords)

            val targetDate = TimeUtils.currentSleepTargetDate()
            val targetKey = TimeUtils.formatDate(targetDate)
            val todayRecord = allRecords.firstOrNull { it.date == targetKey }

            val recText = if (analysis.recommendedBedtimeMinutes != null) {
                "建议 ${TimeUtils.formatOffsetMinutes(analysis.recommendedBedtimeMinutes)} 上床"
            } else {
                val need = (3 - analysis.evaluatedRecords).coerceAtLeast(0)
                "再记${need}天起床状态出推算"
            }

            val statusText = when {
                todayRecord == null -> "今晚尚未记录，点下方按钮一键打卡"
                todayRecord.sleepTimeMinutes == todayRecord.bedtimeMinutes ->
                    "今晚 ${TimeUtils.formatOffsetMinutes(todayRecord.bedtimeMinutes)} 已上床 · 等睡着后点「刚睡着」"
                else ->
                    "今晚 ${TimeUtils.formatOffsetMinutes(todayRecord.bedtimeMinutes)} 上床 · " +
                        "${TimeUtils.formatOffsetMinutes(todayRecord.sleepTimeMinutes)} 入睡（耗时${todayRecord.sleepLatencyMinutes}分）"
            }

            val views = RemoteViews(context.packageName, R.layout.widget_sleep_tracker).apply {
                setTextViewText(R.id.widget_recommend_text, recText)
                setTextViewText(R.id.widget_today_status, statusText)

                // 点击小组件主体打开主页面
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPending = PendingIntent.getActivity(
                    context,
                    4000,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, openPending)

                // 快捷按钮：现在上床
                val bedIntent = Intent(context, SleepWidgetProvider::class.java).apply {
                    action = ACTION_QUICK_BEDTIME
                }
                val bedPending = PendingIntent.getBroadcast(
                    context,
                    4001,
                    bedIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_btn_bed, bedPending)

                // 快捷按钮：刚睡着
                val sleepIntent = Intent(context, SleepWidgetProvider::class.java).apply {
                    action = ACTION_QUICK_SLEEP
                }
                val sleepPending = PendingIntent.getBroadcast(
                    context,
                    4002,
                    sleepIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_btn_sleep, sleepPending)
            }

            manager.updateAppWidget(ids, views)
        }
    }
}
