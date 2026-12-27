package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.components.GlassCard
import com.littlestar.sleep.ui.components.StatusBadge
import com.littlestar.sleep.ui.theme.LocalGlassColors
import java.time.LocalDate

@Composable
fun HistoryScreen(
    babyName: String,
    records: List<SleepRecord>,
    onEditRecord: (LocalDate) -> Unit,
    onQuickUpdateStatus: (SleepRecord, WakeUpStatus) -> Unit,
    onDeleteRecord: (SleepRecord) -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onClearAllData: () -> Unit
) {
    val glass = LocalGlassColors.current
    var showClearDialog by remember { mutableStateOf(false) }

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
                    FilledTonalButton(
                        onClick = onExportCsv,
                        enabled = records.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("导出 CSV", fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = onImportCsv,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("导入 CSV", fontSize = 13.sp)
                    }
                }
                if (records.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("清空当前宝宝全部数据", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            }
        }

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
                    record = record,
                    onEdit = { onEditRecord(TimeUtils.parseDate(record.date)) },
                    onQuickUpdateStatus = { status -> onQuickUpdateStatus(record, status) },
                    onDelete = { onDeleteRecord(record) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("确认清空「$babyName」的所有记录？") },
            text = { Text("此操作会删除该宝宝本地所有睡眠记录且无法恢复，建议清空前先导出 CSV 备份。") },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryRecordCard(
    record: SleepRecord,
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = TimeUtils.formatChineseDate(parsedDate),
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                StatusBadge(status = record.wakeUpStatus)
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "编辑", tint = glass.textSecondary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "删除", tint = glass.textSecondary)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("上床 ${TimeUtils.formatOffsetMinutes(record.bedtimeMinutes)}", fontSize = 14.sp, color = glass.textPrimary)
            Text("入睡 ${TimeUtils.formatOffsetMinutes(record.sleepTimeMinutes)}", fontSize = 14.sp, color = glass.textPrimary)
            Text("耗时 ${record.sleepLatencyMinutes}分", fontSize = 13.sp, color = glass.textSecondary)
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
                text = "夜醒 ${record.nightWakings.size} 次：${record.nightWakings.joinToString("，") { "${it.formatClock()}(${it.reason})" }}",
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

        if (record.wakeUpStatus == WakeUpStatus.PENDING) {
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onQuickUpdateStatus(WakeUpStatus.REFRESHED) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                , contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) { Text("精神好", fontSize = 12.sp, maxLines = 1) }
                OutlinedButton(
                    onClick = { onQuickUpdateStatus(WakeUpStatus.MILD_RELUCTANCE) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                , contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) { Text("轻度赖床", fontSize = 12.sp, maxLines = 1) }
                OutlinedButton(
                    onClick = { onQuickUpdateStatus(WakeUpStatus.HEAVY_RELUCTANCE) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                , contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) { Text("明显赖床", fontSize = 12.sp, maxLines = 1) }
            }
        }
    }
}
