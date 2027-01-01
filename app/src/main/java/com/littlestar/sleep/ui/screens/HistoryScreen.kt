package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.littlestar.sleep.R
import com.littlestar.sleep.ui.components.Sticker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.components.GlassCard
import com.littlestar.sleep.ui.components.GlassSelectTile
import com.littlestar.sleep.ui.components.StatusBadge
import com.littlestar.sleep.ui.theme.ChartNapBar
import com.littlestar.sleep.ui.theme.LocalGlassColors
import com.littlestar.sleep.ui.theme.StatusHeavy
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusPending
import com.littlestar.sleep.ui.theme.StatusRefreshed
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HistoryScreen(
    babyName: String,
    readOnly: Boolean,
    records: List<SleepRecord>,
    onEditRecord: (LocalDate) -> Unit,
    onQuickUpdateStatus: (SleepRecord, WakeUpStatus) -> Unit,
    onDeleteRecord: (SleepRecord) -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onClearAllData: () -> Unit
) {
    val glass = LocalGlassColors.current
    var viewMode by remember { mutableIntStateOf(0) } // 0 = 月历视图, 1 = 档案列表
    var displayMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedCalDate by remember { mutableStateOf(LocalDate.now()) }
    var showClearDialog by remember { mutableStateOf(false) }
    var removing by remember(babyName, readOnly) { mutableStateOf<SleepRecord?>(null) }

    val recordByDate = remember(records) { records.associateBy { it.date } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Text(
                    text = "「$babyName」睡眠档案（共 ${records.size} 天）",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassSelectTile(
                        title = "月历视图",
                        selected = viewMode == 0,
                        onClick = { viewMode = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    GlassSelectTile(
                        title = "档案列表",
                        selected = viewMode == 1,
                        onClick = { viewMode = 1 },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onExportCsv,
                        enabled = records.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Sticker(R.drawable.q_download, 20.dp)
                        Spacer(Modifier.width(4.dp))
                        Text("导出 CSV", fontSize = 12.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onImportCsv,
                        enabled = !readOnly,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Sticker(R.drawable.q_upload, 20.dp)
                        Spacer(Modifier.width(4.dp))
                        Text("导入 CSV", fontSize = 12.sp, maxLines = 1)
                    }
                }
                if (!readOnly && records.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("清空当前宝宝全部数据", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            }
        }

        if (viewMode == 0) {
            item {
                MonthCalendarCard(
                    month = displayMonth,
                    selectedDate = selectedCalDate,
                    recordByDate = recordByDate,
                    onPrevMonth = { displayMonth = displayMonth.minusMonths(1) },
                    onNextMonth = {
                        val next = displayMonth.plusMonths(1)
                        if (!next.isAfter(YearMonth.now())) displayMonth = next
                    },
                    onSelectDate = { selectedCalDate = it }
                )
            }
            item {
                val selKey = TimeUtils.formatDate(selectedCalDate)
                val selRecord = recordByDate[selKey]
                if (selRecord != null) {
                    HistoryRecordCard(
                            readOnly = readOnly,
                        record = selRecord,
                        onEdit = { onEditRecord(selectedCalDate) },
                        onQuickUpdateStatus = { status -> onQuickUpdateStatus(selRecord, status) },
                        onDelete = { removing = selRecord }
                    )
                } else {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(TimeUtils.formatChineseDate(selectedCalDate), fontWeight = FontWeight.Bold, color = glass.textPrimary)
                                Text("当天暂无睡眠记录", fontSize = 12.sp, color = glass.textSecondary)
                            }
                            if (!readOnly && !selectedCalDate.isAfter(LocalDate.now())) {
                                FilledTonalButton(
                                    onClick = { onEditRecord(selectedCalDate) },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("去补录", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        } else {
            if (records.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "「$babyName」目前还没有睡眠记录。\n前往「每日记录」保存第一条数据，或点击上方「导入 CSV」恢复旧版备份。",
                            fontSize = 14.sp,
                            color = glass.textSecondary,
                            lineHeight = 21.sp
                        )
                    }
                }
            } else {
                items(records, key = { "${it.babyId}_${it.date}" }) { record ->
                    HistoryRecordCard(
                            readOnly = readOnly,
                        record = record,
                        onEdit = { onEditRecord(TimeUtils.parseDate(record.date)) },
                        onQuickUpdateStatus = { status -> onQuickUpdateStatus(record, status) },
                        onDelete = { removing = record }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    removing?.let { selected ->
        Confirm("删除这条记录？", "${selected.date} 的夜睡、小睡和夜醒记录都会删除。若已开启家庭共享，删除也会同步到其他设备。", { removing = null }) {
            onDeleteRecord(selected)
            removing = null
        }
    }
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("确认清空「$babyName」的所有记录？") },
            text = { Text("此操作会删除该宝宝所有睡眠记录。若已开启家庭共享，其他设备也会同步删除。请先导出备份。") },
            confirmButton = {
                TextButton(onClick = {
                    onClearAllData()
                    showClearDialog = false
                }) { Text("确认清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun MonthCalendarCard(
    month: YearMonth,
    selectedDate: LocalDate,
    recordByDate: Map<String, SleepRecord>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val glass = LocalGlassColors.current
    val today = remember { LocalDate.now() }
    val firstDay = month.atDay(1)
    val leadingBlanks = firstDay.dayOfWeek.value - 1 // 周一 = 0
    val daysInMonth = month.lengthOfMonth()
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
    val weeks = totalCells / 7

    GlassCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevMonth) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上个月", tint = glass.textPrimary)
            }
            Text(
                text = "${month.year}年${month.monthValue}月",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            IconButton(onClick = onNextMonth, enabled = month.isBefore(YearMonth.now())) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下个月", tint = glass.textPrimary)
            }
        }

        // 星期头（周一 ~ 周日）
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                Text(
                    text = w,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = glass.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (week in 0 until weeks) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (col in 0 until 7) {
                        val cellIndex = week * 7 + col
                        val dayNum = cellIndex - leadingBlanks + 1
                        if (dayNum !in 1..daysInMonth) {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val date = month.atDay(dayNum)
                            val key = TimeUtils.formatDate(date)
                            val rec = recordByDate[key]
                            val isSelected = date == selectedDate
                            val isToday = date == today
                            val isFuture = date.isAfter(today)

                            val dotColor = when (rec?.wakeUpStatus) {
                                WakeUpStatus.REFRESHED -> StatusRefreshed
                                WakeUpStatus.MILD_RELUCTANCE -> StatusMild
                                WakeUpStatus.HEAVY_RELUCTANCE -> StatusHeavy
                                WakeUpStatus.PENDING -> StatusPending
                                null -> null
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                            isToday -> glass.chipSurface
                                            else -> Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable(enabled = !isFuture) { onSelectDate(date) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = dayNum.toString(),
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected || isToday) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = when {
                                            isFuture -> glass.textSecondary.copy(alpha = 0.35f)
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            else -> glass.textPrimary
                                        }
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        if (dotColor != null) {
                                            Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
                                        }
                                        if (rec != null && rec.totalDaytimeNapMinutes > 0) {
                                            Box(Modifier.size(5.dp).clip(CircleShape).background(ChartNapBar))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CalendarLegendDot(StatusRefreshed, "自然醒")
            Spacer(Modifier.width(8.dp))
            CalendarLegendDot(StatusMild, "轻赖床")
            Spacer(Modifier.width(8.dp))
            CalendarLegendDot(StatusHeavy, "重赖床")
            Spacer(Modifier.width(8.dp))
            CalendarLegendDot(ChartNapBar, "含午睡")
        }
    }
}

@Composable
private fun CalendarLegendDot(color: Color, label: String) {
    val glass = LocalGlassColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(3.dp))
        Text(label, fontSize = 10.sp, color = glass.textSecondary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryRecordCard(
    record: SleepRecord,
    readOnly: Boolean,
    onEdit: () -> Unit,
    onQuickUpdateStatus: (WakeUpStatus) -> Unit,
    onDelete: () -> Unit
) {
    val glass = LocalGlassColors.current
    val parsedDate = remember(record.date) { TimeUtils.parseDate(record.date) }

    GlassCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = TimeUtils.formatChineseDate(parsedDate),
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                StatusBadge(status = record.wakeUpStatus)
                if (record.excludeFromAnalysis) {
                    Surface(shape = RoundedCornerShape(10.dp), color = glass.mildBg) {
                        Text(
                            text = "特殊日",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = StatusMild,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (!readOnly) Row {
                IconButton(onClick = onEdit) {
                    Sticker(R.drawable.q_edit, 24.dp, "编辑")
                }
                IconButton(onClick = onDelete) {
                    Sticker(R.drawable.q_remove, 24.dp, "删除")
                }
            }
        }

        Timeline(record)
        if (record.stage == "nap") Hint("正在小睡 · ${TimeUtils.formatDayMinutes(record.bedtimeMinutes)} 开始")
        else if (record.stage == "draft") Hint("本晚尚未记录入睡时间")
        else {
            val pending = record.stage == "bed" || record.stage == "soothe"
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("上床" to record.bedtimeMinutes, "熄灯" to record.lightsOutMinutes,
                    "入睡" to record.sleepTimeMinutes.takeUnless { pending }).forEach { (label, time) ->
                    Column {
                        Text(label, fontSize = 12.sp, color = glass.textSecondary)
                        Text(clock(time), fontSize = 15.sp, color = glass.textPrimary)
                    }
                }
            }
            Hint(when (record.stage) {
                "bed" -> "睡前时光 · 尚未开始哄睡"
                "soothe" -> "正在哄睡"
                else -> "熄灯后入睡耗时  ${duration(record.sleepLatencyMinutes)}"
            })
        }
        if (record.naps.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "白天小睡：${record.napsSerialized}（共 ${TimeUtils.formatDuration(record.totalDaytimeNapMinutes)}）",
                fontSize = 12.sp,
                color = glass.textSecondary
            )
        }

        if (record.wakeUpTimeMinutes != null) {
            Spacer(Modifier.height(2.dp))
            val nightStr = record.totalNightSleepMinutes?.let { TimeUtils.formatDuration(it) } ?: ""
            val total24Str = record.total24hSleepMinutes?.let { " · 24h共${TimeUtils.formatDuration(it)}" } ?: ""
            Text(
                text = "次日起床 ${TimeUtils.formatOffsetMinutes(record.wakeUpTimeMinutes)}（夜睡 $nightStr$total24Str）",
                fontSize = 12.sp,
                color = glass.textSecondary
            )
        }

        if (record.nightWakings.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "夜醒 ${record.nightWakings.size} 次：${record.nightWakings.joinToString("，") { "${it.formatClock()}(${it.reason} · ${it.durationMinutes}分)" }}",
                fontSize = 12.sp,
                color = glass.textSecondary
            )
        }

        if (record.bedtimeTagSet.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                record.bedtimeTagSet.forEach { tag ->
                    Surface(shape = RoundedCornerShape(10.dp), color = glass.chipSurface) {
                        Text(
                            text = tag,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        if (record.note.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("备注：${record.note}", fontSize = 12.sp, color = glass.textSecondary)
        }

        if (!readOnly && record.stage == "record" && record.wakeUpStatus == WakeUpStatus.PENDING) {
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onQuickUpdateStatus(WakeUpStatus.REFRESHED) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                ) { Text("精神好", fontSize = 12.sp, maxLines = 1) }
                OutlinedButton(
                    onClick = { onQuickUpdateStatus(WakeUpStatus.MILD_RELUCTANCE) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                ) { Text("轻度赖床", fontSize = 12.sp, maxLines = 1) }
                OutlinedButton(
                    onClick = { onQuickUpdateStatus(WakeUpStatus.HEAVY_RELUCTANCE) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                ) { Text("明显赖床", fontSize = 12.sp, maxLines = 1) }
            }
        }
    }
}
