package com.littlestar.sleep.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.littlestar.sleep.MainActivity
import com.littlestar.sleep.R
import com.littlestar.sleep.data.AppPreferences
import com.littlestar.sleep.data.SleepDatabase
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 4x2 完整版桌面小组件（使用透明中转 Activity 触发一键打卡，兼容华为鸿蒙与主流安卓桌面）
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
                refreshAllWidgetsNow(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun updateAllWidgetsAsync(context: Context) {
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                refreshAllWidgetsNow(appContext)
            }
        }

        suspend fun refreshAllWidgetsNow(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val largeIds = manager.getAppWidgetIds(ComponentName(context, SleepWidgetProvider::class.java))
            val miniIds = manager.getAppWidgetIds(ComponentName(context, MiniSleepWidgetProvider::class.java))
            if (largeIds.isEmpty() && miniIds.isEmpty()) return

            val dao = SleepDatabase.getInstance(context).sleepDao()
            val activeId = AppPreferences.getActiveBabyId(context)
            val baby = dao.getBabyById(activeId) ?: dao.getAllBabiesOnce().firstOrNull()
            val babyId = baby?.id ?: 1L
            val babyName = baby?.name ?: "小宝贝"

            val allRecords = dao.getRecordsForBabyOnce(babyId)
            val analysis = SleepAnalyzer.analyze(allRecords, baby?.ageInMonths())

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
                todayRecord == null || todayRecord.stage in listOf("draft","nap") -> "今晚尚未打卡，点下方按钮一键记录"
                todayRecord.stage == "bed" -> "已上床 · 读完绘本再点「熄灯哄睡」"
                todayRecord.stage == "soothe" -> "已熄灯 · 睡着后点「刚睡着」"
                else ->
                    "今晚 ${TimeUtils.formatOffsetMinutes(todayRecord.bedtimeMinutes)} 上床 · " +
                        "${TimeUtils.formatOffsetMinutes(todayRecord.sleepTimeMinutes)} 入睡" +
                        (todayRecord.sleepLatencyMinutes?.let { "（哄睡${it}分）" } ?: "")
            }

            val miniSubText = when {
                todayRecord == null || todayRecord.stage in listOf("draft","nap") -> analysis.recommendedBedtimeMinutes?.let {
                    "建议${TimeUtils.formatOffsetMinutes(it)}上床"
                } ?: "今晚未打卡"
                todayRecord.stage == "bed" -> "${TimeUtils.formatOffsetMinutes(todayRecord.bedtimeMinutes)} 已上床"
                todayRecord.stage == "soothe" -> "正在哄睡"
                else ->
                    "${TimeUtils.formatOffsetMinutes(todayRecord.sleepTimeMinutes)} 已入睡"
            }

            val openAppPending = buildOpenAppPending(context)
            val (bedLabel, bedActionPending) = when (todayRecord?.stage) {
                null, "draft" -> "现在上床" to buildQuickActionPending(context, WidgetActionActivity.ACTION_BEDTIME, 4101)
                "bed" -> "熄灯哄睡" to buildQuickActionPending(context, WidgetActionActivity.ACTION_LIGHTS_OUT, 4103)
                "soothe" -> "正在哄睡" to openAppPending
                else -> "今日记录" to openAppPending
            }
            val (sleepLabel, sleepActionPending) = if (todayRecord?.stage == "soothe") {
                "刚睡着" to buildQuickActionPending(context, WidgetActionActivity.ACTION_SLEEP, 4102)
            } else "打开小星眠" to openAppPending

            if (largeIds.isNotEmpty()) {
                val largeViews = RemoteViews(context.packageName, R.layout.widget_sleep_tracker).apply {
                    setTextViewText(R.id.widget_title, "小星眠 · $babyName")
                    setTextViewText(R.id.widget_recommend_text, recText)
                    setTextViewText(R.id.widget_today_status, statusText)
                    setOnClickPendingIntent(R.id.widget_root, openAppPending)
                    setTextViewText(R.id.widget_btn_bed, bedLabel)
                    setOnClickPendingIntent(R.id.widget_btn_bed, bedActionPending)
                    setTextViewText(R.id.widget_btn_sleep, sleepLabel)
                    setOnClickPendingIntent(R.id.widget_btn_sleep, sleepActionPending)
                }
                manager.updateAppWidget(largeIds, largeViews)
            }

            if (miniIds.isNotEmpty()) {
                val miniViews = RemoteViews(context.packageName, R.layout.widget_sleep_mini).apply {
                    setTextViewText(R.id.mini_widget_title, "小星眠 · $babyName")
                    setTextViewText(R.id.mini_widget_sub, miniSubText)
                    setOnClickPendingIntent(R.id.mini_widget_root, openAppPending)
                    setTextViewText(R.id.mini_btn_bed, bedLabel)
                    setOnClickPendingIntent(R.id.mini_btn_bed, bedActionPending)
                    setTextViewText(R.id.mini_btn_sleep, sleepLabel)
                    setOnClickPendingIntent(R.id.mini_btn_sleep, sleepActionPending)
                }
                manager.updateAppWidget(miniIds, miniViews)
            }
        }

        private fun buildOpenAppPending(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                4100,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun buildQuickActionPending(
            context: Context,
            actionType: String,
            reqCode: Int
        ): PendingIntent {
            val intent = Intent(context, WidgetActionActivity::class.java).apply {
                putExtra(WidgetActionActivity.EXTRA_ACTION_TYPE, actionType)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
            }
            return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
