package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.RecordEditorState
import com.littlestar.sleep.ui.components.SleepTimePickerDialog
import com.littlestar.sleep.ui.theme.ChartBedtimeLine
import com.littlestar.sleep.ui.theme.ChartSleepLine
import com.littlestar.sleep.ui.theme.DeepTwilight
import com.littlestar.sleep.ui.theme.NightIndigo
import com.littlestar.sleep.ui.theme.StatusHeavy
import com.littlestar.sleep.ui.theme.StatusHeavyBg
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusMildBg
import com.littlestar.sleep.ui.theme.StatusPending
import com.littlestar.sleep.ui.theme.StatusPendingBg
import com.littlestar.sleep.ui.theme.StatusRefreshed
import com.littlestar.sleep.ui.theme.StatusRefreshedBg
import com.littlestar.sleep.ui.theme.TextSecondary
import java.time.LocalDate

private enum class ActiveTimeDialog {
    NONE, BEDTIME, SLEEP_TIME, WAKE_TIME
}

@Composable
fun RecordScreen(
    editorState: RecordEditorState,
    analysis: OptimalSleepAnalysis,
    pendingRecentRecord: SleepRecord?,
    nextReminderLabel: String?,
    onSelectDate: (LocalDate) -> Unit,
    onUpdateBedtime: (Int) -> Unit,
    onUpdateSleepTime: (Int) -> Unit,
    onUpdateWakeUpTime: (Int?) -> Unit,
    onUpdateWakeUpStatus: (WakeUpStatus) -> Unit,
    onUpdateNote: (String) -> Unit,
    onSave: () -> Unit,
    onQuickUpdateMorningStatus: (SleepRecord, WakeUpStatus) -> Unit,
    onOpenReminderSettings: () -> Unit
) {
    var activeDialog by remember { mutableStateOf(ActiveTimeDialog.NONE) }
    val today = remember { LocalDate.now() }
    val latency = (editorState.sleepTimeMinutes - editorState.bedtimeMinutes).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 顶部推荐睡眠横幅与提醒快捷入口
        RecommendationBanner(
            analysis = analysis,
            nextReminderLabel = nextReminderLabel,
            onOpenReminderSettings = onOpenReminderSettings
        )

        // 若昨晚已记睡眠但今早尚未补填起床状态，展示一键补填快捷条
        if (pendingRecentRecord != null) {
            PendingMorningPromptCard(
                record = pendingRecentRecord,
                onSelectStatus = { status ->
                    onQuickUpdateMorningStatus(pendingRecentRecord, status)
                }
            )
        }

        // 日期切换条
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { onSelectDate(editorState.selectedDate.minusDays(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "前一天")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = TimeUtils.formatChineseDate(editorState.selectedDate),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = when {
                            editorState.selectedDate == today -> "今晚记录"
                            editorState.selectedDate == today.minusDays(1) -> "昨晚记录（可补充今早状态）"
                            else -> "历史日期"
                        } + if (editorState.isExistingRecord) " · 已存档" else " · 新记录",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = { onSelectDate(editorState.selectedDate.plusDays(1)) },
                    enabled = editorState.selectedDate.isBefore(today)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "后一天")
                }
            }
        }

        // 上床时间 & 入睡时间记录卡片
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
                Text(
                    text = "晚间睡眠时间",
                    style = MaterialTheme.typography.titleMedium
                )

                TimeActionRow(
                    icon = Icons.Default.Hotel,
                    iconTint = ChartBedtimeLine,
                    label = "上床准备睡觉",
                    timeText = TimeUtils.formatOffsetMinutes(editorState.bedtimeMinutes),
                    quickButtonText = "现在上床",
                    onPickTime = { activeDialog = ActiveTimeDialog.BEDTIME },
                    onQuickNow = { onUpdateBedtime(TimeUtils.currentNightOffsetMinutes()) }
                )

                TimeActionRow(
                    icon = Icons.Default.Bedtime,
                    iconTint = ChartSleepLine,
                    label = "实际睡着时间",
                    timeText = TimeUtils.formatOffsetMinutes(editorState.sleepTimeMinutes),
                    quickButtonText = "刚睡着",
                    onPickTime = { activeDialog = ActiveTimeDialog.SLEEP_TIME },
                    onQuickNow = { onUpdateSleepTime(TimeUtils.currentNightOffsetMinutes()) }
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "预计入睡耗时",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DeepTwilight
                        )
                        Text(
                            text = TimeUtils.formatDuration(latency),
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepTwilight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 次日早上起床状态卡片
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "次日早上起床状态",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "用于推算最佳时间",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                TimeActionRow(
                    icon = Icons.Default.WbSunny,
                    iconTint = Color(0xFFFFA000),
                    label = "起床时间（可选）",
                    timeText = editorState.wakeUpTimeMinutes?.let {
                        TimeUtils.formatOffsetMinutes(it)
                    } ?: "未填写",
                    quickButtonText = "刚起床",
                    onPickTime = { activeDialog = ActiveTimeDialog.WAKE_TIME },
                    onQuickNow = { onUpdateWakeUpTime(TimeUtils.currentMorningOffsetMinutes()) }
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WakeUpStatusOption(
                        status = WakeUpStatus.REFRESHED,
                        selected = editorState.wakeUpStatus == WakeUpStatus.REFRESHED,
                        accentColor = StatusRefreshed,
                        bgColor = StatusRefreshedBg,
                        onClick = { onUpdateWakeUpStatus(WakeUpStatus.REFRESHED) }
                    )
                    WakeUpStatusOption(
                        status = WakeUpStatus.MILD_RELUCTANCE,
                        selected = editorState.wakeUpStatus == WakeUpStatus.MILD_RELUCTANCE,
                        accentColor = StatusMild,
                        bgColor = StatusMildBg,
                        onClick = { onUpdateWakeUpStatus(WakeUpStatus.MILD_RELUCTANCE) }
                    )
                    WakeUpStatusOption(
                        status = WakeUpStatus.HEAVY_RELUCTANCE,
                        selected = editorState.wakeUpStatus == WakeUpStatus.HEAVY_RELUCTANCE,
                        accentColor = StatusHeavy,
                        bgColor = StatusHeavyBg,
                        onClick = { onUpdateWakeUpStatus(WakeUpStatus.HEAVY_RELUCTANCE) }
                    )
                    WakeUpStatusOption(
                        status = WakeUpStatus.PENDING,
                        selected = editorState.wakeUpStatus == WakeUpStatus.PENDING,
                        accentColor = StatusPending,
                        bgColor = StatusPendingBg,
                        onClick = { onUpdateWakeUpStatus(WakeUpStatus.PENDING) }
                    )
                }
            }
        }

        // 备注输入
        OutlinedTextField(
            value = editorState.note,
            onValueChange = onUpdateNote,
            label = { Text("睡前/起床备注（可选）") },
            placeholder = { Text("如：白天没午睡、睡前讲了绘本、感冒流涕等") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            maxLines = 3
        )

        // 保存按钮
        Button(
            onClick = onSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.Check, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (editorState.isExistingRecord) "更新当日记录" else "保存当日记录",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(12.dp))
    }

    when (activeDialog) {
        ActiveTimeDialog.BEDTIME -> {
            val (h, m) = TimeUtils.offsetMinutesToClock(editorState.bedtimeMinutes)
            SleepTimePickerDialog(
                title = "选择上床时间",
                initialHour = h,
                initialMinute = m,
                onDismiss = { activeDialog = ActiveTimeDialog.NONE },
                onConfirm = { hour, minute ->
                    onUpdateBedtime(TimeUtils.nightClockToOffsetMinutes(hour, minute))
                    activeDialog = ActiveTimeDialog.NONE
                }
            )
        }
        ActiveTimeDialog.SLEEP_TIME -> {
            val (h, m) = TimeUtils.offsetMinutesToClock(editorState.sleepTimeMinutes)
            SleepTimePickerDialog(
                title = "选择实际入睡时间",
                initialHour = h,
                initialMinute = m,
                onDismiss = { activeDialog = ActiveTimeDialog.NONE },
                onConfirm = { hour, minute ->
                    onUpdateSleepTime(TimeUtils.nightClockToOffsetMinutes(hour, minute))
                    activeDialog = ActiveTimeDialog.NONE
                }
            )
        }
        ActiveTimeDialog.WAKE_TIME -> {
            val defaultWake = editorState.wakeUpTimeMinutes
                ?: TimeUtils.morningClockToOffsetMinutes(7, 15)
            val (h, m) = TimeUtils.offsetMinutesToClock(defaultWake)
            SleepTimePickerDialog(
                title = "选择次日起床时间",
                initialHour = h,
                initialMinute = m,
                onDismiss = { activeDialog = ActiveTimeDialog.NONE },
                onConfirm = { hour, minute ->
                    onUpdateWakeUpTime(TimeUtils.morningClockToOffsetMinutes(hour, minute))
                    activeDialog = ActiveTimeDialog.NONE
                }
            )
        }
        ActiveTimeDialog.NONE -> Unit
    }
}

@Composable
private fun PendingMorningPromptCard(
    record: SleepRecord,
    onSelectStatus: (WakeUpStatus) -> Unit
) {
    val parsed = remember(record.date) { TimeUtils.parseDate(record.date) }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = StatusMildBg),
        border = BorderStroke(1.dp, StatusMild.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "待补填今早起床状态（${TimeUtils.formatChineseDate(parsed)} 晚睡）",
                style = MaterialTheme.typography.titleMedium,
                fontSize = 14.sp,
                color = Color(0xFF8D3B00)
            )
            Text(
                text = "上床 ${TimeUtils.formatOffsetMinutes(record.bedtimeMinutes)} · 入睡 ${TimeUtils.formatOffsetMinutes(record.sleepTimeMinutes)}，今天早上起床状态如何？",
                fontSize = 12.sp,
                color = TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { onSelectStatus(WakeUpStatus.REFRESHED) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusRefreshed)
                ) {
                    Text("精神好", fontSize = 12.sp, color = StatusRefreshed)
                }
                OutlinedButton(
                    onClick = { onSelectStatus(WakeUpStatus.MILD_RELUCTANCE) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusMild)
                ) {
                    Text("轻度赖床", fontSize = 12.sp, color = StatusMild)
                }
                OutlinedButton(
                    onClick = { onSelectStatus(WakeUpStatus.HEAVY_RELUCTANCE) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusHeavy)
                ) {
                    Text("明显赖床", fontSize = 12.sp, color = StatusHeavy)
                }
            }
        }
    }
}

@Composable
private fun RecommendationBanner(
    analysis: OptimalSleepAnalysis,
    nextReminderLabel: String?,
    onOpenReminderSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(DeepTwilight, NightIndigo)
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (analysis.recommendedBedtimeMinutes != null && analysis.recommendedSleepTimeMinutes != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "推算最佳作息",
                        color = Color(0xFFC5CAE9),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${analysis.confidence.label} · ${analysis.evaluatedRecords}天有效",
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("建议上床", color = Color(0xFFC5CAE9), fontSize = 12.sp)
                        Text(
                            text = TimeUtils.formatOffsetMinutes(analysis.recommendedBedtimeMinutes),
                            color = Color(0xFFFFD56B),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("最佳入睡", color = Color(0xFFC5CAE9), fontSize = 12.sp)
                        Text(
                            text = TimeUtils.formatOffsetMinutes(analysis.recommendedSleepTimeMinutes),
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Text(
                    text = "欢迎使用小星眠",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
                val remaining = (3 - analysis.evaluatedRecords).coerceAtLeast(0)
                Text(
                    text = if (analysis.totalRecords == 0) {
                        "记录今晚的上床与入睡时间，并在次日早上补充起床状态；满 3 天即可自动推算最佳作息。"
                    } else {
                        "已记录 ${analysis.totalRecords} 天（${analysis.evaluatedRecords} 天含起床状态），再补充 $remaining 天起床状态即可推算最佳作息。"
                    },
                    color = Color(0xFFE8EAF6),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }

            // 睡前提醒状态快捷条
            Surface(
                onClick = onOpenReminderSettings,
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = Color(0xFFFFD56B),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (nextReminderLabel != null) {
                                "睡前提醒已开启 · 下次 $nextReminderLabel"
                            } else {
                                "睡前定时提醒未开启 · 点击去设置"
                            },
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = "设置 ›",
                        color = Color(0xFFFFD56B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeActionRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    timeText: String,
    quickButtonText: String,
    onPickTime: () -> Unit,
    onQuickNow: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPickTime)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = "点击修改",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        FilledTonalButton(
            onClick = onQuickNow,
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(text = quickButtonText, fontSize = 13.sp)
        }
    }
}

@Composable
private fun WakeUpStatusOption(
    status: WakeUpStatus,
    selected: Boolean,
    accentColor: Color,
    bgColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) bgColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = if (selected) BorderStroke(1.5.dp, accentColor) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = status.label,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = status.description,
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "已选择",
                    tint = accentColor
                )
            }
        }
    }
}
