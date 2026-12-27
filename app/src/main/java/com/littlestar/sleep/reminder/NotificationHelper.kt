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
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.TimeUtils

object NotificationHelper {

    const val CHANNEL_ID_BEDTIME = "bedtime_reminder_channel"
    const val CHANNEL_ID_MORNING = "morning_checkin_channel"

    const val NOTIFICATION_ID_BEDTIME = 2001
    const val NOTIFICATION_ID_TEST = 2002
    const val NOTIFICATION_ID_MORNING = 2003

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val bedtimeChannel = NotificationChannel(
            CHANNEL_ID_BEDTIME,
            "睡前定时提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "每日晚间定时提醒家长安排洗漱、读绘本并准备上床睡觉"
            enableVibration(true)
        }

        val morningChannel = NotificationChannel(
            CHANNEL_ID_MORNING,
            "早晨起床状态快捷打卡",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "早上在通知栏直接一键记录宝宝起床状态（精神好/轻度赖床/明显赖床）"
            enableVibration(true)
        }

        manager.createNotificationChannel(bedtimeChannel)
        manager.createNotificationChannel(morningChannel)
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
        babyName: String,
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

        val title = if (isTest) "小星眠 · 睡前提醒测试" else "该准备陪「$babyName」上床啦"
        val body = when {
            recommendedBedtimeMinutes != null && leadMinutes > 0 ->
                "推算最佳上床时间为 ${TimeUtils.formatOffsetMinutes(recommendedBedtimeMinutes)}（还有 ${leadMinutes} 分钟），可以开始收玩具、洗漱、讲绘本了。"
            recommendedBedtimeMinutes != null ->
                "已到推算最佳上床时间 ${TimeUtils.formatOffsetMinutes(recommendedBedtimeMinutes)}，点此打开小星眠一键记录。"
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

    /**
     * [E] 发送带 3 个一键打卡按钮的早晨起床状态通知（无需打开 App 即可补填昨晚起床状态）
     */
    fun showMorningCheckInNotification(
        context: Context,
        babyId: Long,
        babyName: String,
        targetDate: String,
        isTest: Boolean = false
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionPending(statusCode: Int, reqCode: Int): PendingIntent {
            val intent = Intent(context, MorningStatusActionReceiver::class.java).apply {
                action = MorningStatusActionReceiver.ACTION_SET_MORNING_STATUS
                putExtra(MorningStatusActionReceiver.EXTRA_BABY_ID, babyId)
                putExtra(MorningStatusActionReceiver.EXTRA_DATE, targetDate)
                putExtra(MorningStatusActionReceiver.EXTRA_STATUS_CODE, statusCode)
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val title = if (isTest) "小星眠 · 早晨快捷打卡测试" else "早安！「$babyName」今早起床状态如何？"
        val body = "直接在下方点选一个状态即可完成昨晚（$targetDate）的睡眠评估，无需打开 App。"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_MORNING)
            .setSmallIcon(R.drawable.ic_notification_sun)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "精神好", actionPending(WakeUpStatus.REFRESHED.code, 5101))
            .addAction(0, "轻度赖床", actionPending(WakeUpStatus.MILD_RELUCTANCE.code, 5102))
            .addAction(0, "明显赖床", actionPending(WakeUpStatus.HEAVY_RELUCTANCE.code, 5103))
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_MORNING, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelMorningNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_MORNING)
    }
}
