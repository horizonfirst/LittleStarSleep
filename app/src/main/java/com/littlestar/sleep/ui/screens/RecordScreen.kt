package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.SleepExtrasCodec
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.SleepBenchmark
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.domain.WhiteNoiseType
import com.littlestar.sleep.ui.RecordEditorState
import com.littlestar.sleep.ui.WhiteNoiseUiState
import com.littlestar.sleep.ui.components.CartoonIcon
import com.littlestar.sleep.ui.components.CartoonIconKind
import com.littlestar.sleep.ui.components.GlassCard
import com.littlestar.sleep.ui.components.GlassSelectTile
import com.littlestar.sleep.ui.components.WheelTimePickerDialog
import com.littlestar.sleep.ui.theme.LocalGlassColors
import com.littlestar.sleep.ui.theme.StatusHeavy
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusPending
import com.littlestar.sleep.ui.theme.StatusRefreshed
import java.time.LocalDate

private enum class RecordWheelDialog {
    NONE, BEDTIME, SLEEP_TIME, WAKE_TIME, NAP_START, NAP_END, WAKING_TIME
}

@Composable
fun RecordScreen(
    activeBaby: BabyProfile?,
    editorState: RecordEditorState,
    analysis: OptimalSleepAnalysis,
    pendingRecentRecord: SleepRecord?,
    nextBedtimeReminderLabel: String?,
    ritualSteps: List<String>,
    whiteNoiseState: WhiteNoiseUiState,
    onSelectDate: (LocalDate) -> Unit,
    onUpdateBedtime: (Int) -> Unit,
    onUpdateSleepTime: (Int) -> Unit,
    onUpdateWakeUpTime: (Int?) -> Unit,
    onUpdateWakeUpStatus: (WakeUpStatus) -> Unit,
    onAddNap: (Int, Int) -> Unit,
    onRemoveNap: (Int) -> Unit,
    onAddNightWaking: (Int, String) -> Unit,
    onRemoveNightWaking: (Int) -> Unit,
    onToggleTag: (String) -> Unit,
    onToggleRitual: (String) -> Unit,
    onToggleWhiteNoise: () -> Unit,
    onSelectWhiteNoiseType: (WhiteNoiseType) -> Unit,
    onSelectWhiteNoiseDuration: (Int) -> Unit,
    onUpdateNote: (String) -> Unit,
    onSave: () -> Unit,
    onQuickUpdateMorningStatus: (SleepRecord, WakeUpStatus) -> Unit,
    onGoToProfile: () -> Unit
) {
    val glass = LocalGlassColors.current
    val today = remember { LocalDate.now() }
    val latency = (editorState.sleepTimeMinutes - editorState.bedtimeMinutes).coerceAtLeast(0)

    var activeDialog by remember { mutableStateOf(RecordWheelDialog.NONE) }
    var tempNapStart by remember { mutableIntStateOf(13 * 60) }
    var tempNapEnd by remember { mutableIntStateOf(14 * 60 + 30) }
    var showAddNapSheet by remember { mutableStateOf(false) }

    var showNightWakingsExpanded by remember { mutableStateOf(false) }
    var showAddWakingDialog by remember { mutableStateOf(false) }
    var tempWakingOffset by remember { mutableIntStateOf(TimeUtils.nightClockToOffsetMinutes(2, 0)) }
    var tempWakingReason by remember { mutableStateOf(SleepExtrasCodec.DEFAULT_WAKING_REASONS.first()) }

    var showRitualExpanded by remember { mutableStateOf(false) }

    val lastNapEnd = editorState.naps.maxOfOrNull { it.endMinutes }
    val wakeWindowHint = remember(lastNapEnd, activeBaby) {
        SleepBenchmark.computeWakeWindowSuggestion(lastNapEnd, activeBaby?.ageInMonths())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        RecommendationHeroBanner(
            analysis = analysis,
            nextReminderLabel = nextBedtimeReminderLabel,
            onGoToProfile = onGoToProfile
        )

        if (pendingRecentRecord != null) {
            PendingMorningPromptCard(
                record = pendingRecentRecord,
                onSelectStatus = { onQuickUpdateMorningStatus(pendingRecentRecord, it) }
            )
        }

        if (wakeWindowHint != null) {
            GlassCard(contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CartoonIcon(CartoonIconKind.NAP_CLOUD, size = 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "清醒窗口推荐：今晚 ${wakeWindowHint.suggestedBedStartText} ~ ${wakeWindowHint.suggestedBedEndText} 上床",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = wakeWindowHint.windowDescription,
                            fontSize = 12.sp,
                            color = glass.textSecondary,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        GlassCard(contentPadding = 10.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { onSelectDate(editorState.selectedDate.minusDays(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "前一天", tint = glass.textPrimary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = TimeUtils.formatChineseDate(editorState.selectedDate),
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = when {
                            editorState.selectedDate == today -> "今晚记录"
                            editorState.selectedDate == today.minusDays(1) -> "昨晚记录（可补填今早状态）"
                            else -> "历史日期"
                        } + if (editorState.isExistingRecord) " · 已存档" else " · 新记录",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                }
                IconButton(
                    onClick = { onSelectDate(editorState.selectedDate.plusDays(1)) },
                    enabled = editorState.selectedDate.isBefore(today)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "后一天", tint = glass.textPrimary)
                }
            }
        }

        // 晚间上床与入睡时间
        GlassCard {
            Text(
                text = "晚间睡眠时间（点击拨码微调）",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Spacer(Modifier.height(10.dp))

            CartoonTimeRow(
                icon = CartoonIconKind.BEDTIME,
                label = "上床准备睡觉",
                timeText = TimeUtils.formatOffsetMinutes(editorState.bedtimeMinutes),
                quickText = "现在上床",
                onPick = { activeDialog = RecordWheelDialog.BEDTIME },
                onQuickNow = { onUpdateBedtime(TimeUtils.currentNightOffsetMinutes()) }
            )
            Spacer(Modifier.height(8.dp))
            CartoonTimeRow(
                icon = CartoonIconKind.SLEEP_MOON,
                label = "实际睡着时间",
                timeText = TimeUtils.formatOffsetMinutes(editorState.sleepTimeMinutes),
                quickText = "刚睡着",
                onPick = { activeDialog = RecordWheelDialog.SLEEP_TIME },
                onQuickNow = { onUpdateSleepTime(TimeUtils.currentNightOffsetMinutes()) }
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = glass.chipSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("预计入睡耗时", fontSize = 13.sp, color = glass.textSecondary)
                    Text(
                        text = TimeUtils.formatDuration(latency),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 白天小睡 / 午睡记录
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    CartoonIcon(CartoonIconKind.NAP_CLOUD, size = 24.dp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("白天小睡 / 午睡", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        val napSum = editorState.naps.sumOf { it.durationMinutes }
                        Text(
                            text = if (editorState.naps.isEmpty()) "最多记录 3 次小睡，自动算清醒窗口"
                            else "共 ${editorState.naps.size} 次 · 累计 ${TimeUtils.formatDuration(napSum)}",
                            fontSize = 12.sp,
                            color = glass.textSecondary
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { showAddNapSheet = true },
                    enabled = editorState.naps.size < 3,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("添加", fontSize = 12.sp, maxLines = 1)
                }
            }

            if (editorState.naps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    editorState.naps.forEachIndexed { idx, nap ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = glass.chipSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "第${idx + 1}次：${nap.formatRange()}（${TimeUtils.formatDuration(nap.durationMinutes)}）",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = glass.textPrimary
                                )
                                IconButton(
                                    onClick = { onRemoveNap(idx) },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "删除", tint = glass.textSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 睡前影响因子快捷标签（规整 4×2 等宽网格，对齐齐整，无参差换行）
        GlassCard {
            Text("睡前影响因子（多选，助力 AI 归因）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(Modifier.height(10.dp))
            val tagRows = remember { SleepExtrasCodec.DEFAULT_BEDTIME_TAGS.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tagRows.forEach { rowTags ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowTags.forEach { tag ->
                            GlassSelectTile(
                                title = tag,
                                selected = tag in editorState.selectedTags,
                                onClick = { onToggleTag(tag) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowTags.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // 次日早上起床状态
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("次日早上起床状态", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Text("用于推算最佳时间", fontSize = 12.sp, color = glass.textSecondary)
            }
            Spacer(Modifier.height(10.dp))

            CartoonTimeRow(
                icon = CartoonIconKind.WAKE_SUN,
                label = "起床时间（可选）",
                timeText = editorState.wakeUpTimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: "未填写",
                quickText = "刚起床",
                onPick = { activeDialog = RecordWheelDialog.WAKE_TIME },
                onQuickNow = { onUpdateWakeUpTime(TimeUtils.currentMorningOffsetMinutes()) }
            )
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WakeUpStatusOption(WakeUpStatus.REFRESHED, editorState.wakeUpStatus == WakeUpStatus.REFRESHED, StatusRefreshed, glass.refreshedBg) {
                    onUpdateWakeUpStatus(WakeUpStatus.REFRESHED)
                }
                WakeUpStatusOption(WakeUpStatus.MILD_RELUCTANCE, editorState.wakeUpStatus == WakeUpStatus.MILD_RELUCTANCE, StatusMild, glass.mildBg) {
                    onUpdateWakeUpStatus(WakeUpStatus.MILD_RELUCTANCE)
                }
                WakeUpStatusOption(WakeUpStatus.HEAVY_RELUCTANCE, editorState.wakeUpStatus == WakeUpStatus.HEAVY_RELUCTANCE, StatusHeavy, glass.heavyBg) {
                    onUpdateWakeUpStatus(WakeUpStatus.HEAVY_RELUCTANCE)
                }
                WakeUpStatusOption(WakeUpStatus.PENDING, editorState.wakeUpStatus == WakeUpStatus.PENDING, StatusPending, glass.pendingBg) {
                    onUpdateWakeUpStatus(WakeUpStatus.PENDING)
                }
            }
        }

        // 可折叠：夜醒记录
        GlassCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showNightWakingsExpanded = !showNightWakingsExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "夜醒记录（${editorState.nightWakings.size} 次）",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text("可选展开，追踪夜间睡眠连续性", fontSize = 12.sp, color = glass.textSecondary)
                }
                Icon(
                    imageVector = if (showNightWakingsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = glass.textSecondary
                )
            }

            if (showNightWakingsExpanded) {
                Spacer(Modifier.height(10.dp))
                editorState.nightWakings.forEachIndexed { idx, w ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = glass.chipSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${w.formatClock()} · ${w.reason}", fontSize = 13.sp, color = glass.textPrimary)
                            IconButton(onClick = { onRemoveNightWaking(idx) }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "删除", tint = glass.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showAddWakingDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("添加一次夜醒记录", fontSize = 13.sp)
                }
            }
        }

        // 可折叠：睡前仪式打卡 + 离线白噪音（规整等宽网格）
        GlassCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showRitualExpanded = !showRitualExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val doneCount = editorState.completedRituals.count { it in ritualSteps }
                    Text(
                        text = "睡前仪式 & 离线白噪音（已完成 $doneCount/${ritualSteps.size}）",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = if (whiteNoiseState.isPlaying) {
                            val m = whiteNoiseState.remainingSeconds / 60
                            val s = whiteNoiseState.remainingSeconds % 60
                            "正在播放 ${whiteNoiseState.type.label}（剩余 ${String.format("%02d:%02d", m, s)}）"
                        } else "建立稳定睡前流程与轻柔安抚声",
                        fontSize = 12.sp,
                        color = if (whiteNoiseState.isPlaying) MaterialTheme.colorScheme.primary else glass.textSecondary
                    )
                }
                Icon(
                    imageVector = if (showRitualExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = glass.textSecondary
                )
            }

            if (showRitualExpanded) {
                Spacer(Modifier.height(10.dp))
                ritualSteps.forEach { step ->
                    val checked = step in editorState.completedRituals
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleRitual(step) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { onToggleRitual(step) })
                        Text(text = step, fontSize = 14.sp, color = glass.textPrimary)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "离线安抚白噪音（实时合成，定时渐弱停止）",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = glass.textPrimary
                )
                Spacer(Modifier.height(8.dp))

                // 3 等宽声景选项
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val noiseTitles = mapOf(
                        WhiteNoiseType.PINK to "粉红噪音",
                        WhiteNoiseType.RAIN to "窗外细雨",
                        WhiteNoiseType.OCEAN to "轻柔海浪"
                    )
                    WhiteNoiseType.entries.forEach { t ->
                        GlassSelectTile(
                            title = noiseTitles[t] ?: t.label,
                            selected = whiteNoiseState.type == t,
                            onClick = { onSelectWhiteNoiseType(t) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = whiteNoiseState.type.desc,
                    fontSize = 11.sp,
                    color = glass.textSecondary
                )

                Spacer(Modifier.height(8.dp))
                // 3 等宽定时时长选项
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 30, 45).forEach { mins ->
                        GlassSelectTile(
                            title = "定时 ${mins} 分钟",
                            selected = whiteNoiseState.durationMinutes == mins,
                            onClick = { onSelectWhiteNoiseDuration(mins) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onToggleWhiteNoise,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = if (whiteNoiseState.isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (whiteNoiseState.isPlaying) "停止播放白噪音" else "开始播放白噪音",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 备注
        GlassCard(contentPadding = 12.dp) {
            OutlinedTextField(
                value = editorState.note,
                onValueChange = onUpdateNote,
                label = { Text("睡前/起床备注（可选）") },
                placeholder = { Text("如：今天去了游乐场、换了新枕头、睡前喝奶等") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                maxLines = 3
            )
        }

        // 保存按钮
        Button(
            onClick = onSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(Icons.Default.Check, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (editorState.isExistingRecord) "更新当日睡眠记录" else "保存当日睡眠记录",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(16.dp))
    }

    when (activeDialog) {
        RecordWheelDialog.BEDTIME -> {
            val (h, m) = TimeUtils.offsetMinutesToClock(editorState.bedtimeMinutes)
            WheelTimePickerDialog("拨码选择 · 上床时间", h, m, { activeDialog = RecordWheelDialog.NONE }) { hour, min ->
                onUpdateBedtime(TimeUtils.nightClockToOffsetMinutes(hour, min))
                activeDialog = RecordWheelDialog.NONE
            }
        }
        RecordWheelDialog.SLEEP_TIME -> {
            val (h, m) = TimeUtils.offsetMinutesToClock(editorState.sleepTimeMinutes)
            WheelTimePickerDialog("拨码选择 · 实际入睡时间", h, m, { activeDialog = RecordWheelDialog.NONE }) { hour, min ->
                onUpdateSleepTime(TimeUtils.nightClockToOffsetMinutes(hour, min))
                activeDialog = RecordWheelDialog.NONE
            }
        }
        RecordWheelDialog.WAKE_TIME -> {
            val (h, m) = TimeUtils.offsetMinutesToClock(
                editorState.wakeUpTimeMinutes ?: TimeUtils.morningClockToOffsetMinutes(7, 15)
            )
            WheelTimePickerDialog("拨码选择 · 次日起床时间", h, m, { activeDialog = RecordWheelDialog.NONE }) { hour, min ->
                onUpdateWakeUpTime(TimeUtils.morningClockToOffsetMinutes(hour, min))
                activeDialog = RecordWheelDialog.NONE
            }
        }
        RecordWheelDialog.NAP_START -> {
            val (h, m) = TimeUtils.dayMinutesToClock(tempNapStart)
            WheelTimePickerDialog("拨码选择 · 小睡开始时间", h, m, { activeDialog = RecordWheelDialog.NONE }) { hour, min ->
                tempNapStart = TimeUtils.dayClockToMinutes(hour, min)
                if (tempNapEnd < tempNapStart) tempNapEnd = (tempNapStart + 60).coerceAtMost(23 * 60 + 55)
                activeDialog = RecordWheelDialog.NONE
            }
        }
        RecordWheelDialog.NAP_END -> {
            val (h, m) = TimeUtils.dayMinutesToClock(tempNapEnd)
            WheelTimePickerDialog("拨码选择 · 小睡醒来时间", h, m, { activeDialog = RecordWheelDialog.NONE }) { hour, min ->
                tempNapEnd = TimeUtils.dayClockToMinutes(hour, min).coerceAtLeast(tempNapStart)
                activeDialog = RecordWheelDialog.NONE
            }
        }
        RecordWheelDialog.WAKING_TIME -> {
            val (h, m) = TimeUtils.offsetMinutesToClock(tempWakingOffset)
            WheelTimePickerDialog("拨码选择 · 夜醒时刻", h, m, { activeDialog = RecordWheelDialog.NONE }) { hour, min ->
                tempWakingOffset = TimeUtils.nightClockToOffsetMinutes(hour, min)
                activeDialog = RecordWheelDialog.NONE
            }
        }
        RecordWheelDialog.NONE -> Unit
    }

    if (showAddNapSheet) {
        AlertDialog(
            onDismissRequest = { showAddNapSheet = false },
            title = { Text("添加白天小睡 / 午睡") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { activeDialog = RecordWheelDialog.NAP_START },
                        shape = RoundedCornerShape(12.dp),
                        color = glass.chipSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("小睡开始时间（拨码）", fontSize = 13.sp)
                            Text(TimeUtils.formatDayMinutes(tempNapStart), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Surface(
                        onClick = { activeDialog = RecordWheelDialog.NAP_END },
                        shape = RoundedCornerShape(12.dp),
                        color = glass.chipSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("小睡醒来时间（拨码）", fontSize = 13.sp)
                            Text(TimeUtils.formatDayMinutes(tempNapEnd), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(
                        text = "本次小睡时长：${TimeUtils.formatDuration((tempNapEnd - tempNapStart).coerceAtLeast(0))}",
                        fontSize = 13.sp,
                        color = glass.textSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddNap(tempNapStart, tempNapEnd)
                    showAddNapSheet = false
                }) { Text("添加") }
            },
            dismissButton = {
                TextButton(onClick = { showAddNapSheet = false }) { Text("取消") }
            }
        )
    }

    if (showAddWakingDialog) {
        AlertDialog(
            onDismissRequest = { showAddWakingDialog = false },
            title = { Text("添加一次夜醒") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { activeDialog = RecordWheelDialog.WAKING_TIME },
                        shape = RoundedCornerShape(12.dp),
                        color = glass.chipSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("夜醒时刻（点此拨码）", fontSize = 13.sp)
                            Text(
                                TimeUtils.formatOffsetMinutes(tempWakingOffset),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text("可能原因：", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    val reasonRows = remember { SleepExtrasCodec.DEFAULT_WAKING_REASONS.chunked(2) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        reasonRows.forEach { rowReasons ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowReasons.forEach { reason ->
                                    GlassSelectTile(
                                        title = reason,
                                        selected = tempWakingReason == reason,
                                        onClick = { tempWakingReason = reason },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowReasons.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddNightWaking(tempWakingOffset, tempWakingReason)
                    showAddWakingDialog = false
                }) { Text("添加") }
            },
            dismissButton = {
                TextButton(onClick = { showAddWakingDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun RecommendationHeroBanner(
    analysis: OptimalSleepAnalysis,
    nextReminderLabel: String?,
    onGoToProfile: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFFEC4899))
                )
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
                    Text("智能推算最佳作息", color = Color(0xFFE0E7FF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.2f)) {
                        Text(
                            text = "${analysis.confidence.label} · ${analysis.evaluatedRecords}天有效",
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("建议上床", color = Color(0xFFE0E7FF), fontSize = 12.sp)
                        Text(
                            text = TimeUtils.formatOffsetMinutes(analysis.recommendedBedtimeMinutes),
                            color = Color(0xFFFFE082),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("最佳入睡", color = Color(0xFFE0E7FF), fontSize = 12.sp)
                        Text(
                            text = TimeUtils.formatOffsetMinutes(analysis.recommendedSleepTimeMinutes),
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            } else {
                Text("开启宝宝科学睡眠追踪", color = Color.White, style = MaterialTheme.typography.titleMedium)
                val rem = (3 - analysis.evaluatedRecords).coerceAtLeast(0)
                Text(
                    text = if (analysis.totalRecords == 0) {
                        "记录今晚的上床、入睡与白天小睡，次日补填起床状态；满 3 天即可自动推算最佳作息。"
                    } else {
                        "已记录 ${analysis.totalRecords} 天（${analysis.evaluatedRecords} 天含起床状态），再补充 $rem 天起床状态即可推算最佳作息。"
                    },
                    color = Color(0xFFF3F4FF),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }

            Surface(
                onClick = onGoToProfile,
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.18f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (nextReminderLabel != null) "睡前提醒已开启 · 下次 $nextReminderLabel"
                            else "睡前/早晨提醒 & 桌面小组件设置",
                            color = Color.White,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                    Text("管理 ›", color = Color(0xFFFFE082), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PendingMorningPromptCard(
    record: SleepRecord,
    onSelectStatus: (WakeUpStatus) -> Unit
) {
    val glass = LocalGlassColors.current
    val parsed = remember(record.date) { TimeUtils.parseDate(record.date) }
    GlassCard(contentPadding = 14.dp) {
        Text(
            text = "待补填今早起床状态（${TimeUtils.formatChineseDate(parsed)} 晚睡）",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = StatusMild
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "上床 ${TimeUtils.formatOffsetMinutes(record.bedtimeMinutes)} · 入睡 ${TimeUtils.formatOffsetMinutes(record.sleepTimeMinutes)}",
            fontSize = 12.sp,
            color = glass.textSecondary
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onSelectStatus(WakeUpStatus.REFRESHED) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StatusRefreshed),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            ) { Text("精神好", fontSize = 12.sp, color = StatusRefreshed, maxLines = 1) }
            OutlinedButton(
                onClick = { onSelectStatus(WakeUpStatus.MILD_RELUCTANCE) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StatusMild),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            ) { Text("轻度赖床", fontSize = 12.sp, color = StatusMild, maxLines = 1) }
            OutlinedButton(
                onClick = { onSelectStatus(WakeUpStatus.HEAVY_RELUCTANCE) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StatusHeavy),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            ) { Text("明显赖床", fontSize = 12.sp, color = StatusHeavy, maxLines = 1) }
        }
    }
}

@Composable
private fun CartoonTimeRow(
    icon: CartoonIconKind,
    label: String,
    timeText: String,
    quickText: String,
    onPick: () -> Unit,
    onQuickNow: () -> Unit
) {
    val glass = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CartoonIcon(kind = icon, size = 30.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, fontSize = 12.sp, color = glass.textSecondary)
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = glass.textPrimary
                )
            }
        }
        FilledTonalButton(
            onClick = onQuickNow,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(quickText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
    val glass = LocalGlassColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) bgColor else glass.chipSurface.copy(alpha = 0.55f),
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
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (selected) accentColor else glass.textPrimary
                )
                Text(status.description, fontSize = 12.sp, color = glass.textSecondary)
            }
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = "已选", tint = accentColor)
            }
        }
    }
}
