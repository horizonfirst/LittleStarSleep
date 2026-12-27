package com.littlestar.sleep.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 2x2 迷你版桌面一键打卡小组件（同样通过透明中转 Activity 实现鸿蒙稳定响应）
 */
class MiniSleepWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SleepWidgetProvider.refreshAllWidgetsNow(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
