package com.littlestar.sleep.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.littlestar.sleep.MainActivity
import com.littlestar.sleep.R
import com.littlestar.sleep.domain.TimeUtils

object NotificationHelper {

    const val CHANNEL_ID_BEDTIME = "bedtime_reminder_channel"
    private const val NOTIFICATION_ID_BEDTIME = 2001
    private const val NOTIFICATION_ID_TEST = 2002

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID_BEDTIME,
            "睡前定时提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "每日定时提醒家长安排小朋友洗漱、读绘本并准备上床睡觉"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showBedtimeReminder(
        context: Context,
        recommendedBedtimeMinutes: Int?,
        leadMinutes: Int,
        isTest: Boolean = false
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isTest) "小星眠 · 睡前提醒测试" else "该准备陪小朋友上床啦"
        val body = when {
            recommendedBedtimeMinutes != null && leadMinutes > 0 ->
                "推算最佳上床时间为 ${TimeUtils.formatOffsetMinutes(recommendedBedtimeMinutes)}（还有 ${leadMinutes} 分钟），可以开始收玩具、洗漱、讲绘本了。"
            recommendedBedtimeMinutes != null ->
                "已到推算最佳上床时间 ${TimeUtils.formatOffsetMinutes(recommendedBedtimeMinutes)}，点此打开小星眠一键记录上床时间。"
            else ->
                "到点准备睡觉啦！关闭屏幕、开始睡前仪式，点此进入小星眠记录今晚睡眠。"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_BEDTIME)
            .setSmallIcon(R.drawable.ic_notification_moon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(
                if (isTest) NOTIFICATION_ID_TEST else NOTIFICATION_ID_BEDTIME,
                notification
            )
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
