package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.littlestar.sleep.ui.components.StatusBadge
import com.littlestar.sleep.ui.theme.TextSecondary
import java.time.LocalDate

@Composable
fun HistoryScreen(
    records: List<SleepRecord>,
    onEditRecord: (LocalDate) -> Unit,
    onQuickUpdateStatus: (SleepRecord, WakeUpStatus) -> Unit,
    onDeleteRecord: (SleepRecord) -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onClearAllData: () -> Unit
) {
    var showClearDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "历史记录（共 ${records.size} 天）",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onExportCsv,
                            enabled = records.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("导出 CSV", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = onImportCsv,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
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
                            Text("清空全部数据", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        if (records.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Text(
                        text = "暂无历史记录，前往「每日记录」保存第一条数据，或点击上方「导入 CSV」恢复已有备份。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        } else {
            items(records, key = { it.date }) { record ->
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
            title = { Text("确认清空所有记录？") },
            text = { Text("此操作会删除本地所有睡眠记录且无法恢复，建议清空前先导出 CSV 备份。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllData()
                        showClearDialog = false
                    }
                ) {
                    Text("确认清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun HistoryRecordCard(
    record: SleepRecord,
    onEdit: () -> Unit,
    onQuickUpdateStatus: (WakeUpStatus) -> Unit,
    onDelete: () -> Unit
) {
    val parsedDate = remember(record.date) { TimeUtils.parseDate(record.date) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = TimeUtils.formatChineseDate(parsedDate),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    StatusBadge(status = record.wakeUpStatus)
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "编辑", tint = TextSecondary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "删除", tint = TextSecondary)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "上床 ${TimeUtils.formatOffsetMinutes(record.bedtimeMinutes)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "入睡 ${TimeUtils.formatOffsetMinutes(record.sleepTimeMinutes)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "耗时 ${record.sleepLatencyMinutes}分",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            if (record.wakeUpTimeMinutes != null) {
                val totalStr = record.totalSleepMinutes?.let { TimeUtils.formatDuration(it) } ?: ""
                Text(
                    text = "次日起床 ${TimeUtils.formatOffsetMinutes(record.wakeUpTimeMinutes)}（夜间睡眠 $totalStr）",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }

            if (record.note.isNotBlank()) {
                Text(
                    text = "备注：${record.note}",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }

            if (record.wakeUpStatus == WakeUpStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onQuickUpdateStatus(WakeUpStatus.REFRESHED) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("精神好", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { onQuickUpdateStatus(WakeUpStatus.MILD_RELUCTANCE) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("轻度赖床", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { onQuickUpdateStatus(WakeUpStatus.HEAVY_RELUCTANCE) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("明显赖床", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
