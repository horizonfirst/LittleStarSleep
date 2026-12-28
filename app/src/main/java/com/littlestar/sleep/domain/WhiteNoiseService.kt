package com.littlestar.sleep.domain

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.littlestar.sleep.MainActivity
import com.littlestar.sleep.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WhiteNoiseState(
    val isPlaying: Boolean = false,
    val type: WhiteNoiseType = WhiteNoiseType.PINK,
    val durationMinutes: Int = 15,
    val remainingSeconds: Int = 0
)

/**
 * 全局白噪音状态管理器（UI 与锁屏通知栏双向同步）
 */
object WhiteNoiseManager {
    private val _state = MutableStateFlow(WhiteNoiseState())
    val state: StateFlow<WhiteNoiseState> = _state.asStateFlow()

    internal fun updateState(transform: (WhiteNoiseState) -> WhiteNoiseState) {
        _state.value = transform(_state.value)
    }

    fun selectType(context: Context, type: WhiteNoiseType) {
        val current = _state.value
        _state.value = current.copy(type = type)
        if (current.isPlaying) {
            start(context, type, current.durationMinutes)
        }
    }

    fun selectDuration(context: Context, minutes: Int) {
        val current = _state.value
        _state.value = current.copy(durationMinutes = minutes)
        if (current.isPlaying) {
            start(context, current.type, minutes)
        }
    }

    fun start(context: Context, type: WhiteNoiseType, durationMinutes: Int) {
        _state.value = WhiteNoiseState(
            isPlaying = true,
            type = type,
            durationMinutes = durationMinutes,
            remainingSeconds = durationMinutes * 60
        )
        val intent = Intent(context, WhiteNoiseService::class.java).apply {
            action = WhiteNoiseService.ACTION_START
            putExtra(WhiteNoiseService.EXTRA_TYPE, type.name)
            putExtra(WhiteNoiseService.EXTRA_DURATION_MIN, durationMinutes)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
        _state.value = _state.value.copy(isPlaying = false, remainingSeconds = 0)
        val intent = Intent(context, WhiteNoiseService::class.java).apply {
            action = WhiteNoiseService.ACTION_STOP
        }
        context.startService(intent)
    }
}

/**
 * 锁屏不断音的离线白噪音前台媒体服务：
 * - 锁屏、切后台后由系统前台服务保活，绝不中途断音惊醒宝宝
 * - 通知栏实时显示剩余时间，并提供「+15分钟」与「停止」快捷按钮
 */
class WhiteNoiseService : Service() {

    private val player = WhiteNoisePlayer()
    private var currentType: WhiteNoiseType = WhiteNoiseType.PINK
    private var lastNotifiedMinute: Int = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        when (intent?.action) {
            ACTION_STOP -> {
                player.stop()
                WhiteNoiseManager.updateState { it.copy(isPlaying = false, remainingSeconds = 0) }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_EXTEND_15 -> {
                val cur = WhiteNoiseManager.state.value
                val newMinutes = ((cur.remainingSeconds / 60) + 15).coerceAtMost(90)
                startPlayback(cur.type, newMinutes)
                return START_STICKY
            }
            else -> {
                val typeName = intent?.getStringExtra(EXTRA_TYPE)
                val type = WhiteNoiseType.entries.firstOrNull { it.name == typeName } ?: WhiteNoiseType.PINK
                val mins = intent?.getIntExtra(EXTRA_DURATION_MIN, 15)?.coerceIn(5, 90) ?: 15
                startPlayback(type, mins)
                return START_STICKY
            }
        }
    }

    private fun startPlayback(type: WhiteNoiseType, minutes: Int) {
        currentType = type
        lastNotifiedMinute = minutes
        WhiteNoiseManager.updateState {
            WhiteNoiseState(
                isPlaying = true,
                type = type,
                durationMinutes = minutes,
                remainingSeconds = minutes * 60
            )
        }

        val notif = buildNotification(type, minutes * 60)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }

        player.start(
            type = type,
            durationMinutes = minutes,
            onTickRemainingSeconds = { sec ->
                WhiteNoiseManager.updateState { it.copy(isPlaying = true, remainingSeconds = sec) }
                val remMin = (sec + 59) / 60
                if (remMin != lastNotifiedMinute) {
                    lastNotifiedMinute = remMin
                    val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    mgr.notify(NOTIFICATION_ID, buildNotification(currentType, sec))
                }
            },
            onFinished = {
                WhiteNoiseManager.updateState { it.copy(isPlaying = false, remainingSeconds = 0) }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        )
    }

    override fun onDestroy() {
        player.stop()
        WhiteNoiseManager.updateState { it.copy(isPlaying = false, remainingSeconds = 0) }
        super.onDestroy()
    }

    private fun ensureChannel() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "白噪音安抚播放",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "锁屏持续播放宝宝安抚白噪音，支持通知栏直接停止或加时"
            setSound(null, null)
            enableVibration(false)
        }
        mgr.createNotificationChannel(channel)
    }

    private fun buildNotification(type: WhiteNoiseType, remainingSeconds: Int): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            6000,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPending = PendingIntent.getService(
            this,
            6001,
            Intent(this, WhiteNoiseService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val extendPending = PendingIntent.getService(
            this,
            6002,
            Intent(this, WhiteNoiseService::class.java).apply { action = ACTION_EXTEND_15 },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remMin = ((remainingSeconds + 59) / 60).coerceAtLeast(1)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_moon)
            .setContentTitle("小星眠 · 正在播放${type.label}")
            .setContentText("约剩余 $remMin 分钟后渐弱停止（锁屏不断音）")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openPending)
            .addAction(0, "+15分钟", extendPending)
            .addAction(0, "停止播放", stopPending)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "white_noise_playback_channel"
        private const val NOTIFICATION_ID = 2050
        const val ACTION_START = "com.littlestar.sleep.noise.START"
        const val ACTION_STOP = "com.littlestar.sleep.noise.STOP"
        const val ACTION_EXTEND_15 = "com.littlestar.sleep.noise.EXTEND_15"
        const val EXTRA_TYPE = "extra_noise_type"
        const val EXTRA_DURATION_MIN = "extra_noise_duration"
    }
}
