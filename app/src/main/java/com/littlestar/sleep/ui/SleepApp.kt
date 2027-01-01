package com.littlestar.sleep.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.activity.compose.BackHandler
import com.littlestar.sleep.ui.screens.TodayScreen
import kotlinx.coroutines.delay
import com.littlestar.sleep.domain.SleepReportShareGenerator
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.components.BabyAvatarBadge
import com.littlestar.sleep.ui.components.CartoonGlassBackground
import com.littlestar.sleep.ui.components.CartoonIcon
import com.littlestar.sleep.ui.components.CartoonIconKind
import com.littlestar.sleep.ui.screens.AiAnalysisScreen
import com.littlestar.sleep.ui.screens.HistoryScreen
import com.littlestar.sleep.ui.screens.ProfileScreen
import com.littlestar.sleep.ui.screens.ProfileSubPage
import com.littlestar.sleep.ui.screens.RecordScreen
import com.littlestar.sleep.ui.screens.TrendAnalysisScreen
import com.littlestar.sleep.ui.theme.LocalGlassColors
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class NavTabSpec(
    val title: String,
    val icon: CartoonIconKind
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepApp(viewModel: SleepViewModel) {
    val allBabies by viewModel.allBabies.collectAsStateWithLifecycle()
    val activeBaby by viewModel.activeBaby.collectAsStateWithLifecycle()
    val rawRecords by viewModel.allRecords.collectAsStateWithLifecycle()
    val rawReports by viewModel.aiReports.collectAsStateWithLifecycle()
    val allRecords = rawRecords.filter { it.babyId == activeBaby?.id }
    val aiReports = rawReports.filter { it.babyId == activeBaby?.id }
    val analysis by viewModel.analysis.collectAsStateWithLifecycle()
    val pendingRecentRecord by viewModel.pendingRecentRecord.collectAsStateWithLifecycle()
    val lastKnownNap by viewModel.lastKnownNap.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val lastAutoSaveLabel by viewModel.lastAutoSaveLabel.collectAsStateWithLifecycle()
    val soothingSession by viewModel.soothingSession.collectAsStateWithLifecycle()
    val ongoingNapSession by viewModel.ongoingNapSession.collectAsStateWithLifecycle()
    val chartRange by viewModel.chartRange.collectAsStateWithLifecycle()
    val chartPageOffset by viewModel.chartPageOffset.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val ultraDarkNight by viewModel.ultraDarkNight.collectAsStateWithLifecycle()
    val ritualSteps by viewModel.ritualSteps.collectAsStateWithLifecycle()
    val bedtimeReminder by viewModel.bedtimeReminder.collectAsStateWithLifecycle()
    val morningReminder by viewModel.morningReminder.collectAsStateWithLifecycle()
    val nextBedtimeLabel by viewModel.nextBedtimeReminderLabel.collectAsStateWithLifecycle()
    val nextMorningLabel by viewModel.nextMorningReminderLabel.collectAsStateWithLifecycle()

    val aiProfiles by viewModel.aiProfiles.collectAsStateWithLifecycle()
    val activeAiProfile by viewModel.activeAiProfile.collectAsStateWithLifecycle()
    val testingProfileIds by viewModel.testingProfileIds.collectAsStateWithLifecycle()
    val aiBatchTesting by viewModel.aiBatchTesting.collectAsStateWithLifecycle()
    val aiReportLoading by viewModel.aiReportLoading.collectAsStateWithLifecycle()
    val aiDraftTestState by viewModel.aiDraftTestState.collectAsStateWithLifecycle()
    val availableAiModels by viewModel.availableAiModels.collectAsStateWithLifecycle()
    val aiModelsLoading by viewModel.aiModelsLoading.collectAsStateWithLifecycle()

    val whiteNoiseState by viewModel.whiteNoiseState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glass = LocalGlassColors.current

    var currentTab by remember { mutableIntStateOf(0) }
    var profileSubPage by remember { mutableStateOf(ProfileSubPage.MAIN) }
    val family = viewModel.family
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val revision by family.revision.collectAsStateWithLifecycle()
    val readOnly = remember(activeBaby, revision) { activeBaby?.let { family.readOnly(it) } == true }
    var editing by remember(activeBaby?.id) { mutableStateOf(false) }
    val pending by viewModel.pendingImport.collectAsStateWithLifecycle()
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            family.foreground()
            try { kotlinx.coroutines.awaitCancellation() } finally { family.background() }
        }
    }
    LaunchedEffect(lifecycle, activeBaby?.id) {
        val child = activeBaby ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                if (family.isGuest(child)) family.sync(child)
                delay(30000)
            }
        }
    }
    if (pending != null) {
        val plan = pending!!
        var overwrite by remember(plan) { mutableStateOf(false) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { viewModel.pendingImport.value = null },
            title = { Text(plan.title) },
            text = {
                Column {
                    Text(plan.summary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(overwrite, { overwrite = it })
                        Text("覆盖相同日期的睡眠记录")
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton({ viewModel.confirmImport(overwrite) }) { Text("确认导入") } },
            dismissButton = { androidx.compose.material3.TextButton({ viewModel.pendingImport.value = null }) { Text("取消") } }
        )
    }
    BackHandler(editing || currentTab != 0) {
        when {
            editing -> { viewModel.flushNote(); editing = false }
            currentTab == 4 && profileSubPage != ProfileSubPage.MAIN -> profileSubPage = ProfileSubPage.MAIN
            else -> currentTab = 0
        }
    }
    fun editDate(date: LocalDate) {
        if (readOnly) { viewModel.postMessage("家庭成员仅可查看"); return }
        viewModel.selectDate(date)
        editing = true
        currentTab = 0
    }
    fun readImport(uri: android.net.Uri, csv: Boolean) {
        scope.launch {
            try {
                val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }
                if (text != null) viewModel.previewImport(text, csv)
            } catch (_: Exception) { viewModel.postMessage("读取失败，请检查所选文件") }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.postMessage("已获取通知权限，睡前/早晨提醒与锁屏白噪音均可正常显示")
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
                Toast.makeText(context, "CSV 表格导出成功", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "导出失败：${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) readImport(uri, true)
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val jsonStr = viewModel.buildFullBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(jsonStr.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, "完整 JSON 备份导出成功（不含 API Key）", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "导出失败：${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) readImport(uri, false)
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val tabs = remember {
        listOf(
            NavTabSpec("今日", CartoonIconKind.NAV_RECORD),
            NavTabSpec("趋势", CartoonIconKind.NAV_CHART),
            NavTabSpec("睡眠顾问", CartoonIconKind.NAV_AI),
            NavTabSpec("日历", CartoonIconKind.NAV_HISTORY),
            NavTabSpec("我的", CartoonIconKind.NAV_PROFILE)
        )
    }

    CartoonGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (activeBaby != null) {
                                BabyAvatarBadge(avatarKey = activeBaby!!.avatarKey, size = 34.dp)
                                Spacer(Modifier.width(10.dp))
                            }
                            Column {
                                Text(
                                    text = when (currentTab) {
                                        0 -> if (editing) "编辑睡眠记录" else "今日 · ${activeBaby?.name ?: "宝宝"}"
                                        1 -> "睡眠曲线与基准分析"
                                        2 -> "AI 智能睡眠顾问"
                                        3 -> "历史睡眠档案"
                                        else -> profileSubPage.topBarTitle
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = glass.textPrimary
                                )
                                if (currentTab == 0 && activeBaby != null) {
                                    val saveSuffix = lastAutoSaveLabel?.let { " · $it" } ?: ""
                                    Text(
                                        text = "${activeBaby!!.gender} · ${activeBaby!!.formatAgeLabel()}$saveSuffix",
                                        fontSize = 11.sp,
                                        color = glass.textSecondary
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        if (allBabies.size > 1 && currentTab != 4) {
                            Surface(
                                onClick = {
                                viewModel.flushNote()
                                editing = false
                                profileSubPage = ProfileSubPage.BABIES
                                    currentTab = 4
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = glass.chipSurface,
                                modifier = Modifier.padding(end = 12.dp)
                            ) {
                                Text(
                                    text = "切换宝宝",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            },
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(glass.navBarFill)
                            .border(1.dp, glass.glassBorder, RoundedCornerShape(26.dp))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val selected = currentTab == index
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                    if (editing) viewModel.flushNote()
                                    editing = false
                                    if (index == 4) profileSubPage = ProfileSubPage.MAIN
                                        currentTab = index
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CartoonIcon(kind = tab.icon, size = 24.dp, selected = selected)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tab.title,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else glass.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (currentTab) {
                    0 -> if (!editing) {
                        activeBaby?.let { child ->
                            androidx.compose.runtime.key(child.id, readOnly) {
                                TodayScreen(viewModel, child, allRecords, readOnly, analysis, ::editDate,
                                    { currentTab = 1 }, { currentTab = 3 })
                            }
                        }
                    } else RecordScreen(
                        activeBaby = activeBaby,
                        editorState = editorState,
                        lastAutoSaveLabel = lastAutoSaveLabel,
                        soothingSession = soothingSession,
                        ongoingNapSession = ongoingNapSession,
                        lastKnownNap = lastKnownNap,
                        analysis = analysis,
                        pendingRecentRecord = pendingRecentRecord,
                        nextBedtimeReminderLabel = if (bedtimeReminder.enabled) nextBedtimeLabel else null,
                        ritualSteps = ritualSteps,
                        whiteNoiseState = whiteNoiseState,
                        onSelectDate = viewModel::selectDate,
                        onQuickBedtimeNow = viewModel::quickCheckInBedtimeNow,
                        onQuickSleepNow = viewModel::quickCheckInSleepNow,
                        onDismissSoothing = viewModel::dismissSoothingSession,
                        onQuickWakeNow = viewModel::quickCheckInWakeUpNow,
                        onUpdateBedtime = viewModel::updateBedtime,
                        onUpdateSleepTime = viewModel::updateSleepTime,
                        onUpdateWakeUpTime = viewModel::updateWakeUpTime,
                        onUpdateWakeUpStatus = viewModel::updateWakeUpStatus,
                        onToggleExcludeSpecial = viewModel::toggleExcludeFromAnalysis,
                        onToggleOngoingNap = viewModel::toggleOngoingNapNow,
                        onAddNap = viewModel::addNap,
                        onRemoveNap = viewModel::removeNap,
                        onAddNightWaking = viewModel::addNightWaking,
                        onRemoveNightWaking = viewModel::removeNightWaking,
                        onToggleTag = viewModel::toggleBedtimeTag,
                        onToggleRitual = viewModel::toggleRitualStep,
                        onToggleWhiteNoise = viewModel::toggleWhiteNoise,
                        onSelectWhiteNoiseType = viewModel::selectWhiteNoiseType,
                        onSelectWhiteNoiseDuration = viewModel::selectWhiteNoiseDuration,
                        onUpdateNote = viewModel::updateNote,
                        onSave = { viewModel.saveCurrentRecord(); editing = false },
                        onQuickUpdateMorningStatus = viewModel::quickUpdateMorningStatus,
                        onOpenReminders = {
                            profileSubPage = ProfileSubPage.REMINDERS
                            currentTab = 4
                        }
                    )
                    1 -> TrendAnalysisScreen(
                        activeBaby = activeBaby,
                        records = allRecords,
                        chartRange = chartRange,
                        chartPageOffset = chartPageOffset,
                        analysis = analysis,
                        onRangeChange = viewModel::setChartRange,
                        onShiftPage = viewModel::shiftChartPage,
                        onShareWeeklyReport = {
                            viewModel.exportWeeklyReportImage { res ->
                                res.shareUri?.let { uri ->
                                    SleepReportShareGenerator.launchShareSheet(
                                        context,
                                        uri,
                                        "宝宝"
                                    )
                                }
                            }
                        }
                    )
                    2 -> AiAnalysisScreen(
                        activeBaby = activeBaby,
                        aiProfiles = aiProfiles,
                        activeProfile = activeAiProfile,
                        records = allRecords,
                        reports = aiReports,
                        isLoading = aiReportLoading,
                        onSwitchProfile = viewModel::switchAiProfile,
                        onGenerateReport = viewModel::generateAiReport,
                        onDeleteReport = viewModel::deleteAiReport,
                        onGoToAiConfig = {
                            profileSubPage = ProfileSubPage.AI_CONFIG
                            currentTab = 4
                        },
                        onMessage = viewModel::postMessage
                    )
                    3 -> HistoryScreen(
                        babyName = activeBaby?.name ?: "宝宝",
                        readOnly = readOnly,
                        records = allRecords,
                        onEditRecord = ::editDate,
                        onQuickUpdateStatus = viewModel::quickUpdateMorningStatus,
                        onDeleteRecord = viewModel::deleteRecord,
                        onExportCsv = {
                            val name = activeBaby?.name ?: "宝宝"
                            csvExportLauncher.launch("小星眠_${name}_${TimeUtils.formatDate(LocalDate.now())}.csv")
                        },
                        onImportCsv = {
                            csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                        },
                        onClearAllData = viewModel::clearAllRecordsForCurrentBaby
                    )
                    4 -> ProfileScreen(
                        family = family,
                        subPage = profileSubPage,
                        onNavigateSubPage = { profileSubPage = it },
                        babies = allBabies,
                        activeBaby = activeBaby,
                        themeMode = themeMode,
                        ultraDarkNight = ultraDarkNight,
                        aiProfiles = aiProfiles,
                        activeAiProfile = activeAiProfile,
                        testingProfileIds = testingProfileIds,
                        aiBatchTesting = aiBatchTesting,
                        aiDraftTestState = aiDraftTestState,
                        availableAiModels = availableAiModels,
                        aiModelsLoading = aiModelsLoading,
                        bedtimeReminder = bedtimeReminder,
                        morningReminder = morningReminder,
                        nextBedtimeLabel = nextBedtimeLabel,
                        nextMorningLabel = nextMorningLabel,
                        ritualSteps = ritualSteps,
                        onSwitchBaby = viewModel::switchBaby,
                        onAddBaby = viewModel::addBaby,
                        onUpdateBaby = viewModel::updateBaby,
                        onDeleteBaby = viewModel::deleteBaby,
                        onChangeThemeMode = viewModel::setThemeMode,
                        onToggleUltraDark = viewModel::setUltraDarkNight,
                        onSwitchAiProfile = viewModel::switchAiProfile,
                        onSaveAiProfile = viewModel::saveAiProfile,
                        onDeleteAiProfile = viewModel::deleteAiProfile,
                        onResetAiEditorState = viewModel::resetAiEditorState,
                        onFetchAiModels = viewModel::fetchAvailableAiModels,
                        onTestDraftAiProfile = viewModel::testDraftAiProfile,
                        onTestSingleAiProfile = viewModel::testSingleSavedProfile,
                        onTestAllAiProfiles = viewModel::testAllSavedProfiles,
                        onUpdateBedtimeReminder = viewModel::updateBedtimeReminder,
                        onUpdateMorningReminder = viewModel::updateMorningReminder,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.postMessage("请确认系统通知开关已打开")
                            }
                        },
                        onTestBedtimeNotif = viewModel::sendTestBedtimeNotification,
                        onTestMorningNotif = viewModel::sendTestMorningNotification,
                        onUpdateRitualSteps = viewModel::updateRitualSteps,
                        onExportFullJson = {
                            jsonExportLauncher.launch("小星眠完整备份_${TimeUtils.formatDate(LocalDate.now())}.json")
                        },
                        onImportFullJson = {
                            jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onExportCsv = {
                            val name = activeBaby?.name ?: "宝宝"
                            csvExportLauncher.launch("小星眠_${name}_${TimeUtils.formatDate(LocalDate.now())}.csv")
                        },
                        onImportCsv = {
                            csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                        },
                        onMessage = viewModel::postMessage
                    )
                }
            }
        }
    }
}
