package com.littlestar.sleep.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.screens.HistoryScreen
import com.littlestar.sleep.ui.screens.RecordScreen
import com.littlestar.sleep.ui.screens.ReminderSettingsScreen
import com.littlestar.sleep.ui.screens.TrendAnalysisScreen
import java.time.LocalDate

private data class NavTab(
    val title: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepApp(viewModel: SleepViewModel) {
    val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()
    val analysis by viewModel.analysis.collectAsStateWithLifecycle()
    val pendingRecentRecord by viewModel.pendingRecentRecord.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val chartRange by viewModel.chartRange.collectAsStateWithLifecycle()
    val reminderSettings by viewModel.reminderSettings.collectAsStateWithLifecycle()
    val nextReminderLabel by viewModel.nextReminderLabel.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var currentTab by remember { mutableIntStateOf(0) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.postMessage("已获取通知权限，睡前定时提醒可正常推送")
        } else {
            viewModel.postMessage("通知权限被拒绝，请在系统设置中为「小星眠」开启通知")
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                    stream.write(viewModel.buildCsvContent().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "CSV 备份导出成功", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "导出失败：${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                }
                if (text != null) {
                    viewModel.importCsvContent(text)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "读取 CSV 失败：${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val tabs = remember {
        listOf(
            NavTab("每日记录", Icons.Default.EditCalendar),
            NavTab("曲线分析", Icons.Default.ShowChart),
            NavTab("历史档案", Icons.Default.History),
            NavTab("提醒小组件", Icons.Default.Notifications)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (currentTab) {
                            0 -> "小星眠 · 宝宝睡眠记录"
                            1 -> "睡眠曲线与最佳时间推算"
                            2 -> "历史睡眠档案"
                            else -> "睡前提醒与桌面小组件"
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = currentTab == index,
                        onClick = { currentTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) }
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                0 -> RecordScreen(
                    editorState = editorState,
                    analysis = analysis,
                    pendingRecentRecord = pendingRecentRecord,
                    nextReminderLabel = if (reminderSettings.enabled) nextReminderLabel else null,
                    onSelectDate = viewModel::selectDate,
                    onUpdateBedtime = viewModel::updateBedtime,
                    onUpdateSleepTime = viewModel::updateSleepTime,
                    onUpdateWakeUpTime = viewModel::updateWakeUpTime,
                    onUpdateWakeUpStatus = viewModel::updateWakeUpStatus,
                    onUpdateNote = viewModel::updateNote,
                    onSave = viewModel::saveCurrentRecord,
                    onQuickUpdateMorningStatus = viewModel::quickUpdateMorningStatus,
                    onOpenReminderSettings = { currentTab = 3 }
                )
                1 -> TrendAnalysisScreen(
                    records = allRecords,
                    chartRange = chartRange,
                    analysis = analysis,
                    onRangeChange = viewModel::setChartRange
                )
                2 -> HistoryScreen(
                    records = allRecords,
                    onEditRecord = { date ->
                        viewModel.selectDate(date)
                        currentTab = 0
                    },
                    onQuickUpdateStatus = viewModel::quickUpdateMorningStatus,
                    onDeleteRecord = viewModel::deleteRecord,
                    onExportCsv = {
                        val fileName = "宝宝睡眠记录_${TimeUtils.formatDate(LocalDate.now())}.csv"
                        csvExportLauncher.launch(fileName)
                    },
                    onImportCsv = {
                        csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                    },
                    onClearAllData = viewModel::clearAllData
                )
                3 -> ReminderSettingsScreen(
                    settings = reminderSettings,
                    analysis = analysis,
                    nextReminderLabel = nextReminderLabel,
                    onToggleEnabled = { enabled ->
                        viewModel.updateReminderSettings { it.copy(enabled = enabled) }
                    },
                    onToggleFollowRecommended = { follow ->
                        viewModel.updateReminderSettings { it.copy(followRecommended = follow) }
                    },
                    onSelectLeadMinutes = { mins ->
                        viewModel.updateReminderSettings { it.copy(leadMinutes = mins) }
                    },
                    onUpdateCustomTime = { h, m ->
                        viewModel.updateReminderSettings { it.copy(customHour = h, customMinute = m) }
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.postMessage("当前系统版本无需单独弹窗授权，请确认系统通知开关已打开")
                        }
                    },
                    onSendTestNotification = viewModel::sendTestNotification,
                    onMessage = viewModel::postMessage
                )
            }
        }
    }
}
