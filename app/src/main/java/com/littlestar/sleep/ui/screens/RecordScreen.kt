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
import com.littlestar.sleep.R
import com.littlestar.sleep.ui.components.Sticker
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.littlestar.sleep.data.NapEntry
import com.littlestar.sleep.data.SleepExtrasCodec
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.SleepBenchmark
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.domain.WhiteNoiseState
import com.littlestar.sleep.domain.WhiteNoiseType
import com.littlestar.sleep.ui.RecordEditorState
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
import kotlinx.coroutines.delay
import java.time.LocalDate

private enum class RecordWheelDialog {
    NONE, BEDTIME, LIGHTS_OUT, SLEEP_TIME, WAKE_TIME, NAP_START, NAP_END, WAKING_TIME
}

@Composable
fun RecordScreen(
    activeBaby: BabyProfile?,
    editorState: RecordEditorState,
    lastAutoSaveLabel: String?,
    lastKnownNap: NapEntry?,
    analysis: OptimalSleepAnalysis,
    pendingRecentRecord: SleepRecord?,
    nextBedtimeReminderLabel: String?,
    ritualSteps: List<String>,
    whiteNoiseState: WhiteNoiseState,
    onSelectDate: (LocalDate) -> Unit,
    onNightCheckIn: (String) -> Unit,
    onUndoNight: () -> Unit,
    onUpdateLightsOut: (Int?) -> Unit,
    onQuickWakeNow: () -> Unit,
    onUpdateBedtime: (Int) -> Unit,
    onUpdateSleepTime: (Int) -> Unit,
    onUpdateWakeUpTime: (Int?) -> Unit,
    onUpdateWakeUpStatus: (WakeUpStatus) -> Unit,
    onToggleExcludeSpecial: (Boolean) -> Unit,
    onToggleOngoingNap: () -> Unit,
    onCancelOngoingNap: () -> Unit,
    onAddNap: (Int, Int) -> Unit,
    onRemoveNap: (Int) -> Unit,
    onAddNightWaking: (Int, String, Int) -> Unit,
    onRemoveNightWaking: (Int) -> Unit,
    onToggleTag: (String) -> Unit,
    onToggleRitual: (String) -> Unit,
    onToggleWhiteNoise: () -> Unit,
    onSelectWhiteNoiseType: (WhiteNoiseType) -> Unit,
    onSelectWhiteNoiseDuration: (Int) -> Unit,
    onUpdateNote: (String) -> Unit,
    onSave: () -> Unit,
    onQuickUpdateMorningStatus: (SleepRecord, WakeUpStatus) -> Unit,
    onOpenReminders: () -> Unit
) {
    val glass = LocalGlassColors.current
    val today = LocalDate.now()
    val lights = editorState.lightsOutMinutes
    val stage = editorState.stage
    val isTonight = editorState.selectedDate == TimeUtils.currentSleepTargetDate()
    val pendingSleep = stage == "bed" || stage == "soothe" || stage == "draft"
    val latency = lights?.takeUnless { pendingSleep }?.let { editorState.sleepTimeMinutes - it }

    var activeDialog by remember { mutableStateOf(RecordWheelDialog.NONE) }
    var tempNapStart by remember { mutableIntStateOf(12 * 60 + 30) }
    var tempNapEnd by remember { mutableIntStateOf(14 * 60 + 30) }
    var showAddNapSheet by remember { mutableStateOf(false) }

    var showNightWakingsExpanded by remember { mutableStateOf(false) }
    var showAddWakingDialog by remember { mutableStateOf(false) }
    var tempWakingOffset by remember { mutableIntStateOf(TimeUtils.nightClockToOffsetMinutes(2, 0)) }
    var tempWakingReason by remember { mutableStateOf(SleepExtrasCodec.DEFAULT_WAKING_REASONS.first()) }
    var wakingMinutes by remember { mutableStateOf("") }

    var showRitualExpanded by remember { mutableStateOf(false) }

    val lastNapEnd = editorState.naps.maxOfOrNull { it.endMinutes }
    val wakeWindowHint = remember(lastNapEnd, activeBaby) {
        SleepBenchmark.computeWakeWindowSuggestion(lastNapEnd, activeBaby?.ageInMonths())
    }

    val napping = editorState.stage == "nap"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (stage == "soothe" && lights != null && isTonight) {
            SoothingLiveBanner(
                startMillis = editorState.selectedDate.atTime(12, 0).plusMinutes(lights.toLong())
                    .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
                whiteNoisePlaying = whiteNoiseState.isPlaying,
                onMarkAsleep = { onNightCheckIn("sleep") },
                onToggleWhiteNoise = onToggleWhiteNoise
            )
        }

        // 2. 顶部推荐作息横幅
        RecommendationHeroBanner(
            analysis = analysis,
            nextReminderLabel = nextBedtimeReminderLabel,
            isUltraDark = glass.isUltraDark,
            onOpenReminders = onOpenReminders
        )

        // 3. 昨晚待补填起床状态卡片
        if (pendingRecentRecord != null) {
            PendingMorningPromptCard(
                record = pendingRecentRecord,
                onSelectStatus = { onQuickUpdateMorningStatus(pendingRecentRecord, it) }
            )
        }

        // 4. 午睡后清醒窗口智能提醒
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

        // 5. 日期切换条 + 自动保存状态徽章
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
                            lastAutoSaveLabel != null -> lastAutoSaveLabel
                            editorState.selectedDate == today -> "今晚记录 · 修改即自动保存"
                            editorState.selectedDate == today.minusDays(1) -> "昨晚记录 · 可补填今早状态"
                            else -> "历史日期" + if (editorState.isExistingRecord) " · 已存档" else " · 新记录"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (lastAutoSaveLabel != null) StatusRefreshed else glass.textSecondary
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

        // 6. 晚间睡眠时间（点击一键即自动保存）
        if (!napping) GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("晚间睡眠时间（拨码微调）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Surface(shape = RoundedCornerShape(10.dp), color = glass.refreshedBg) {
                    Text(
                        text = "自动保存",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = StatusRefreshed,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            CartoonTimeRow(
                icon = CartoonIconKind.BEDTIME,
                label = "上床时间",
                timeText = if (stage == "draft") "未记录" else clock(editorState.bedtimeMinutes),
                quickText = "现在上床",
                onPick = { activeDialog = RecordWheelDialog.BEDTIME },
                showQuick = isTonight && stage == "draft",
                onQuickNow = { onNightCheckIn("bed") }
            )
            Spacer(Modifier.height(8.dp))
            CartoonTimeRow(
                icon = CartoonIconKind.AI_SPARKLE,
                label = "熄灯 · 开始哄睡",
                timeText = clock(lights),
                quickText = "现在熄灯",
                onPick = { activeDialog = RecordWheelDialog.LIGHTS_OUT },
                showQuick = isTonight && stage == "bed",
                onQuickNow = { onNightCheckIn("soothe") }
            )
            Spacer(Modifier.height(8.dp))
            CartoonTimeRow(
                icon = CartoonIconKind.SLEEP_MOON,
                label = "实际睡着时间",
                timeText = if (pendingSleep) "未记录" else clock(editorState.sleepTimeMinutes),
                quickText = "刚睡着",
                onPick = { activeDialog = RecordWheelDialog.SLEEP_TIME },
                showQuick = isTonight && stage == "soothe",
                onQuickNow = { onNightCheckIn("sleep") }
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
                    Text("熄灯后入睡耗时", fontSize = 13.sp, color = glass.textSecondary)
                    Text(
                        text = if (stage == "soothe") "计时中" else duration(latency),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            when {
                stage == "bed" -> TextButton(onClick = onUndoNight) { Text("撤销上床") }
                stage == "soothe" -> TextButton(onClick = onUndoNight) { Text("撤销熄灯") }
                lights != null -> TextButton(onClick = { onUpdateLightsOut(null) }) { Text("清除熄灯时间") }
                else -> Hint("读完绘本再记录熄灯时间，睡前阅读不计入哄睡。")
            }
        }

        // 7. 白天小睡 / 午睡（一键开始/睡醒 + 1 秒快捷复用 + 自定义拨码）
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
                            text = when {
                                napping ->
                                    "正在小睡中（${TimeUtils.formatDayMinutes(editorState.bedtimeMinutes)} 开始）"
                                editorState.naps.isEmpty() -> "可复用上次或手动补记"
                                else -> "共 ${editorState.naps.size} 次 · 累计 ${TimeUtils.formatDuration(napSum)}"
                            },
                            fontSize = 12.sp,
                            color = if (napping) MaterialTheme.colorScheme.primary else glass.textSecondary
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (editorState.selectedDate == today && (napping || editorState.stage == "draft")) FilledTonalButton(
                    onClick = onToggleOngoingNap,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (napping) "刚睡醒" else "开始小睡",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // 1 秒快捷填充行（2 等宽按钮，零滑动）
            if (napping) {
                TextButton(onClick = onCancelOngoingNap) {
                    Text(if (editorState.selectedDate == today) "撤销小睡计时" else "已跨日，撤销计时后补记")
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickPresetNap = lastKnownNap ?: NapEntry(12 * 60 + 30, 14 * 60 + 30)
                    val presetLabel = if (lastKnownNap != null) {
                        "复用上次 ${quickPresetNap.formatRange()}"
                    } else {
                        "常规午睡 12:30-14:30"
                    }
                    OutlinedButton(
                        onClick = { onAddNap(quickPresetNap.startMinutes, quickPresetNap.endMinutes) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        Text(presetLabel, fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showAddNapSheet = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("拨码自选时段", fontSize = 11.sp, maxLines = 1)
                    }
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
                                IconButton(onClick = { onRemoveNap(idx) }, modifier = Modifier.size(26.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "删除", tint = glass.textSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. 睡前影响因子快捷标签（4×2 对称网格）
        GlassCard {
            Text("睡前影响因子（多选，助力 AI 归因）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(Modifier.height(10.dp))
            val tagRows = remember { SleepExtrasCodec.DEFAULT_BEDTIME_TAGS.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tagRows.forEach { rowTags ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        // 9. 次日早上起床状态
        if (!napping && !pendingSleep) GlassCard {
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
                showQuick = editorState.selectedDate == today.minusDays(1),
                onQuickNow = onQuickWakeNow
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

        // 10. 特殊日开关（生病/出游等排除最佳作息推算，防算法拉偏）
        GlassCard(contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("标记为「特殊日」（不参与推算）", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("发烧生病、出游或节假日聚餐可开启，保留记录但不拉偏算法", fontSize = 12.sp, color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = editorState.excludeFromAnalysis,
                    onCheckedChange = onToggleExcludeSpecial
                )
            }
        }

        // 11. 可折叠：夜醒记录
        if (!napping && !pendingSleep) GlassCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showNightWakingsExpanded = !showNightWakingsExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Sticker(R.drawable.q_moon, 25.dp)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("夜醒记录（${editorState.nightWakings.size} 次）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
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
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${w.formatClock()} · ${w.reason} · ${w.durationMinutes}分", fontSize = 13.sp, color = glass.textPrimary)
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

        // 12. 可折叠：睡前仪式 + 锁屏不断音白噪音
        GlassCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showRitualExpanded = !showRitualExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Sticker(R.drawable.q_book, 25.dp)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val doneCount = editorState.completedRituals.count { it in ritualSteps }
                    Text(
                        text = "睡前仪式 & 锁屏白噪音（$doneCount/${ritualSteps.size}）",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = if (whiteNoiseState.isPlaying) {
                            val m = whiteNoiseState.remainingSeconds / 60
                            val s = whiteNoiseState.remainingSeconds % 60
                            "前台播放中：${whiteNoiseState.type.label}（剩余 ${String.format("%02d:%02d", m, s)}）"
                        } else "支持锁屏后台持续播放，通知栏直接暂停或加时",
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
                Text("离线安抚白噪音（锁屏不断音 · 定时渐弱）", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                Spacer(Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Text(whiteNoiseState.type.desc, fontSize = 11.sp, color = glass.textSecondary)

                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Sticker(if (whiteNoiseState.isPlaying) R.drawable.q_stop else R.drawable.q_headphones, 23.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (whiteNoiseState.isPlaying) "停止播放白噪音" else "锁屏后台播放白噪音",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 13. 备注（自动防抖保存）
        GlassCard(contentPadding = 12.dp) {
            OutlinedTextField(
                value = editorState.note,
                onValueChange = onUpdateNote,
                label = { Text("睡前/起床备注（输入自动保存）") },
                placeholder = { Text("如：今天去了游乐场、换了新枕头、睡前喝奶等") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                maxLines = 3
            )
        }

        // 14. 显式手动确认按钮（安心兜底）
        Button(
            onClick = onSave,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Default.Check, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (editorState.isExistingRecord) "确认保存当日记录" else "保存当日睡眠记录",
                fontSize = 15.sp,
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
        RecordWheelDialog.LIGHTS_OUT -> {
            val (h, m) = TimeUtils.offsetMinutesToClock(lights ?: editorState.bedtimeMinutes)
            WheelTimePickerDialog("熄灯时间 · 开始哄睡", h, m, { activeDialog = RecordWheelDialog.NONE }) { hour, min ->
                onUpdateLightsOut(TimeUtils.nightClockToOffsetMinutes(hour, min))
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
            title = { Text("拨码添加白天小睡") },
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
                    OutlinedTextField(wakingMinutes, { wakingMinutes = it.filter(Char::isDigit).take(3) },
                        label = { Text("清醒分钟数（可留空）") }, singleLine = true)
                    Text("可能原因：", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    val reasonRows = remember { SleepExtrasCodec.DEFAULT_WAKING_REASONS.chunked(2) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        reasonRows.forEach { rowReasons ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    onAddNightWaking(tempWakingOffset, tempWakingReason, wakingMinutes.toIntOrNull() ?: 0)
                    wakingMinutes = ""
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
private fun SoothingLiveBanner(
    startMillis: Long,
    whiteNoisePlaying: Boolean,
    onMarkAsleep: () -> Unit,
    onToggleWhiteNoise: () -> Unit
) {
    var elapsedSec by remember(startMillis) {
        mutableLongStateOf(((System.currentTimeMillis() - startMillis) / 1000L).coerceAtLeast(0L))
    }
    LaunchedEffect(startMillis) {
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - startMillis) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    val mins = elapsedSec / 60
    val secs = elapsedSec % 60
    val glass = LocalGlassColors.current

    GlassCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                CartoonIcon(CartoonIconKind.SLEEP_MOON, size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "熄灯后已哄睡  ${mins}分${String.format("%02d", secs)}秒",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("宝宝睡着后点下方「刚睡着」自动记录耗时", fontSize = 11.sp, color = glass.textSecondary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onMarkAsleep,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Text("刚睡着（结束计时）", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            FilledTonalButton(
                onClick = onToggleWhiteNoise,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Text(
                    text = if (whiteNoisePlaying) "停止白噪音" else "播放白噪音",
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun RecommendationHeroBanner(
    analysis: OptimalSleepAnalysis,
    nextReminderLabel: String?,
    isUltraDark: Boolean,
    onOpenReminders: () -> Unit
) {
    val gradientColors = if (isUltraDark) {
        listOf(Color(0xFF1A1E3D), Color(0xFF231D47))
    } else {
        listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFFEC4899))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(brush = Brush.linearGradient(colors = gradientColors))
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (analysis.recommendedBedtimeMinutes != null && analysis.recommendedSleepTimeMinutes != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("智能推算最佳作息", color = Color(0xFFD5DCFF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.16f)) {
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
                        Text("建议上床", color = Color(0xFFD5DCFF), fontSize = 12.sp)
                        Text(
                            text = TimeUtils.formatOffsetMinutes(analysis.recommendedBedtimeMinutes),
                            color = if (isUltraDark) Color(0xFFD9B86C) else Color(0xFFFFE082),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("最佳入睡", color = Color(0xFFD5DCFF), fontSize = 12.sp)
                        Text(
                            text = TimeUtils.formatOffsetMinutes(analysis.recommendedSleepTimeMinutes),
                            color = if (isUltraDark) Color(0xFFC5CBE0) else Color.White,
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
                        "上床后可以先读绘本。点「现在熄灯」开始哄睡计时，宝宝睡着后点「刚睡着」。"
                    } else {
                        "已记录 ${analysis.totalRecords} 天（常规有效起床状态 ${analysis.evaluatedRecords} 天），再补充 $rem 天即可推算最佳作息。"
                    },
                    color = Color(0xFFE0E5FF),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }

            Surface(
                onClick = onOpenReminders,
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Sticker(R.drawable.q_bell, 19.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (nextReminderLabel != null) "睡前提醒已开启 · 下次 $nextReminderLabel"
                            else "设置睡前 / 早晨定时提醒通知",
                            color = Color.White,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                    Text("设置 ›", color = Color(0xFFFFE082), fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
    showQuick: Boolean = true,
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
        if (showQuick) FilledTonalButton(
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
