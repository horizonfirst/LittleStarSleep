package com.littlestar.sleep.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.reminder.BedtimeReminderScheduler
import com.littlestar.sleep.reminder.NotificationHelper
import com.littlestar.sleep.reminder.ReminderSettings
import com.littlestar.sleep.ui.components.SleepTimePickerDialog
import com.littlestar.sleep.ui.theme.ChartRecommendLine
import com.littlestar.sleep.ui.theme.DeepTwilight
import com.littlestar.sleep.ui.theme.NightIndigo
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusMildBg
import com.littlestar.sleep.ui.theme.StatusRefreshed
import com.littlestar.sleep.ui.theme.StatusRefreshedBg
import com.littlestar.sleep.ui.theme.TextSecondary
import com.littlestar.sleep.widget.SleepWidgetProvider

@Composable
fun ReminderSettingsScreen(
    settings: ReminderSettings,
    analysis: OptimalSleepAnalysis,
    nextReminderLabel: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleFollowRecommended: (Boolean) -> Unit,
    onSelectLeadMinutes: (Int) -> Unit,
    onUpdateCustomTime: (Int, Int) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showTimePicker by remember { mutableStateOf(false) }

    var hasNotifPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var hasExactAlarm by remember { mutableStateOf(BedtimeReminderScheduler.canScheduleExactAlarms(context)) }

    // 每次从系统设置页返回时刷新权限状态
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPerm = NotificationHelper.hasNotificationPermission(context)
                hasExactAlarm = BedtimeReminderScheduler.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val (effectiveHour, effectiveMinute) = settings.resolveEffectiveClock(analysis.recommendedBedtimeMinutes)
    val usingRecommended = settings.isUsingRecommended(analysis.recommendedBedtimeMinutes)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 系统级睡前定时提醒设置卡片
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = NightIndigo,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "每日睡前定时提醒",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "系统级闹钟唤醒，到点通知准备洗漱上床",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { checked ->
                            if (checked && !hasNotifPerm) {
                                onRequestNotificationPermission()
                            }
                            onToggleEnabled(checked)
                        }
                    )
                }

                // 通知权限提醒条
                if (!hasNotifPerm) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusMildBg,
                        border = BorderStroke(1.dp, StatusMild.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "尚未开启通知权限",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = Color(0xFF8D3B00)
                                )
                                Text(
                                    text = "允许通知后才能在桌面和锁屏弹出睡前提醒",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onRequestNotificationPermission,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("去开启", fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Android 12+ 精准闹钟权限提示
                if (settings.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasExactAlarm) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "建议允许「闹钟和提醒」精准定时",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "未开启时系统可能延迟几分钟推送通知",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        onMessage("请在手机「设置 → 应用管理 → 小星眠」中开启闹钟权限")
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("去设置", fontSize = 12.sp)
                            }
                        }
                    }
                }

                HorizontalDivider()

                // 自动跟随推荐上床时间开关
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "自动跟随推算最佳上床时间",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (analysis.recommendedBedtimeMinutes != null) {
                                "当前推算上床时间：${TimeUtils.formatOffsetMinutes(analysis.recommendedBedtimeMinutes)}"
                            } else {
                                "满 3 天含起床状态记录后自动接管，当前先按自定义时间提醒"
                            },
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = settings.followRecommended,
                        onCheckedChange = onToggleFollowRecommended
                    )
                }

                // 若开启跟随推荐，可选提前多少分钟提醒
                if (settings.followRecommended) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "比推荐上床时间提前提醒",
                            fontSize = 13.sp,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0 to "准点", 10 to "提前10分", 15 to "提前15分", 30 to "提前30分").forEach { (mins, label) ->
                                FilterChip(
                                    selected = settings.leadMinutes == mins,
                                    onClick = { onSelectLeadMinutes(mins) },
                                    label = { Text(label, fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                }

                // 自定义兜底提醒时间行
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Alarm,
                                contentDescription = null,
                                tint = DeepTwilight,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (settings.followRecommended) "兜底自定义提醒时间" else "固定提醒时间",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "点击修改小时与分钟",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = TimeUtils.formatClock(settings.customHour, settings.customMinute),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = DeepTwilight
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // 当前生效状态总览
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (settings.enabled) StatusRefreshedBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (settings.enabled) {
                                "下次提醒：${nextReminderLabel ?: TimeUtils.formatClock(effectiveHour, effectiveMinute)}"
                            } else {
                                "当前提醒已关闭"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (settings.enabled) StatusRefreshed else TextSecondary
                        )
                        Text(
                            text = if (usingRecommended) {
                                "已联动智能推算（最佳上床 ${TimeUtils.formatOffsetMinutes(analysis.recommendedBedtimeMinutes!!)}，提前 ${settings.leadMinutes} 分钟）"
                            } else {
                                "当前使用自定义提醒时间 ${TimeUtils.formatClock(settings.customHour, settings.customMinute)}"
                            },
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }

                FilledTonalButton(
                    onClick = {
                        if (!hasNotifPerm) {
                            onRequestNotificationPermission()
                        } else {
                            onSendTestNotification()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("立即发送一条测试通知")
                }
            }
        }

        // 2. 桌面小组件设置卡片
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Widgets,
                        contentDescription = null,
                        tint = ChartRecommendLine,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "桌面快捷打卡小组件",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "不用打开 App，在手机桌面一键记录睡眠",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "• 实时展示推算最佳上床时间与今晚睡眠状态\n" +
                            "• 桌面直接点击「现在上床」「刚睡着」一键写入本地记录\n" +
                            "• 点击小组件卡片空白处快速进入小星眠主页",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Button(
                    onClick = {
                        val appWidgetManager = AppWidgetManager.getInstance(context)
                        val provider = ComponentName(context, SleepWidgetProvider::class.java)
                        if (appWidgetManager.isRequestPinAppWidgetSupported) {
                            val requested = appWidgetManager.requestPinAppWidget(provider, null, null)
                            if (requested) {
                                onMessage("已请求添加小组件，请在系统弹窗中确认添加到桌面")
                            } else {
                                onMessage("当前桌面不支持一键添加，请长按手机桌面空白处 → 添加小组件 → 找到「小星眠」")
                            }
                        } else {
                            onMessage("请长按手机桌面空白处 → 选择「小组件 / 服务卡片」→ 找到「小星眠」拖到桌面")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Widgets, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("一键添加到手机桌面", fontWeight = FontWeight.SemiBold)
                }

                Text(
                    text = "手动添加方式：长按手机桌面空白处 → 点击底部「小组件 / 窗口小工具」→ 找到「小星眠 · 睡眠快捷打卡」拖到桌面即可。",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    lineHeight = 18.sp
                )
            }
        }

        // 3. 后台准时提醒建议
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "确保提醒准时送达的小贴士",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "部分手机（如华为鸿蒙、小米澎湃等）在夜间省电模式下会限制后台闹钟。如发现提醒延迟，建议在手机「设置 → 应用管理 → 小星眠」中：\n" +
                        "1. 允许发送通知（包含锁屏与横幅通知）\n" +
                        "2. 耗电管理 / 应用启动管理设为「不受限制 / 允许自启动与后台活动」",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showTimePicker) {
        SleepTimePickerDialog(
            title = "选择睡前提醒时间",
            initialHour = settings.customHour,
            initialMinute = settings.customMinute,
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                onUpdateCustomTime(hour, minute)
                showTimePicker = false
            }
        )
    }
}
