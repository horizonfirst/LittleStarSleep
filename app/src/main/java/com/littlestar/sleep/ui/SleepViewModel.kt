package com.littlestar.sleep.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.littlestar.sleep.data.AiModelConfig
import com.littlestar.sleep.data.AiProviderPreset
import com.littlestar.sleep.data.AiReportRecord
import com.littlestar.sleep.data.AppPreferences
import com.littlestar.sleep.data.BabyAvatar
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.BedtimeReminderSettings
import com.littlestar.sleep.data.MorningReminderSettings
import com.littlestar.sleep.data.NapEntry
import com.littlestar.sleep.data.NightWakingEntry
import com.littlestar.sleep.data.SleepExtrasCodec
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.SleepRepository
import com.littlestar.sleep.data.ThemeMode
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.AiSleepClient
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.ReportExportResult
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.SleepReportShareGenerator
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.domain.WhiteNoisePlayer
import com.littlestar.sleep.domain.WhiteNoiseType
import com.littlestar.sleep.reminder.NotificationHelper
import com.littlestar.sleep.reminder.ReminderScheduler
import com.littlestar.sleep.widget.SleepWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class ChartRange(val days: Int, val label: String) {
    WEEK(7, "近一周"),
    MONTH(30, "近一月")
}

data class RecordEditorState(
    val selectedDate: LocalDate = TimeUtils.currentSleepTargetDate(),
    val bedtimeMinutes: Int = TimeUtils.nightClockToOffsetMinutes(20, 45),
    val sleepTimeMinutes: Int = TimeUtils.nightClockToOffsetMinutes(21, 5),
    val wakeUpTimeMinutes: Int? = null,
    val wakeUpStatus: WakeUpStatus = WakeUpStatus.PENDING,
    val naps: List<NapEntry> = emptyList(),
    val nightWakings: List<NightWakingEntry> = emptyList(),
    val selectedTags: Set<String> = emptySet(),
    val completedRituals: Set<String> = emptySet(),
    val note: String = "",
    val isExistingRecord: Boolean = false
)

data class WhiteNoiseUiState(
    val isPlaying: Boolean = false,
    val type: WhiteNoiseType = WhiteNoiseType.PINK,
    val durationMinutes: Int = 15,
    val remainingSeconds: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class SleepViewModel(
    private val appContext: Context,
    private val repository: SleepRepository
) : ViewModel() {

    private val _themeMode = MutableStateFlow(AppPreferences.getThemeMode(appContext))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _activeBabyId = MutableStateFlow(AppPreferences.getActiveBabyId(appContext))
    val activeBabyId: StateFlow<Long> = _activeBabyId.asStateFlow()

    val allBabies: StateFlow<List<BabyProfile>> = repository.allBabies
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeBaby: StateFlow<BabyProfile?> = combine(allBabies, activeBabyId) { babies, id ->
        babies.firstOrNull { it.id == id } ?: babies.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allRecords: StateFlow<List<SleepRecord>> = activeBaby
        .flatMapLatest { baby ->
            repository.observeRecords(baby?.id ?: _activeBabyId.value)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiReports: StateFlow<List<AiReportRecord>> = activeBaby
        .flatMapLatest { baby ->
            repository.observeAiReports(baby?.id ?: _activeBabyId.value)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val analysis: StateFlow<OptimalSleepAnalysis> = combine(allRecords, activeBaby) { recs, baby ->
        SleepAnalyzer.analyze(recs, baby?.ageInMonths())
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SleepAnalyzer.analyze(emptyList())
    )

    val pendingRecentRecord: StateFlow<SleepRecord?> = allRecords
        .map { list ->
            val yesterday = TimeUtils.formatDate(LocalDate.now().minusDays(1))
            val twoDaysAgo = TimeUtils.formatDate(LocalDate.now().minusDays(2))
            list.firstOrNull {
                (it.date == yesterday || it.date == twoDaysAgo) &&
                    it.wakeUpStatus == WakeUpStatus.PENDING
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _editorState = MutableStateFlow(RecordEditorState())
    val editorState: StateFlow<RecordEditorState> = _editorState.asStateFlow()

    private val _chartRange = MutableStateFlow(ChartRange.WEEK)
    val chartRange: StateFlow<ChartRange> = _chartRange.asStateFlow()

    private val _ritualSteps = MutableStateFlow(AppPreferences.getRitualSteps(appContext))
    val ritualSteps: StateFlow<List<String>> = _ritualSteps.asStateFlow()

    private val _bedtimeReminder = MutableStateFlow(AppPreferences.getBedtimeReminder(appContext))
    val bedtimeReminder: StateFlow<BedtimeReminderSettings> = _bedtimeReminder.asStateFlow()

    private val _morningReminder = MutableStateFlow(AppPreferences.getMorningReminder(appContext))
    val morningReminder: StateFlow<MorningReminderSettings> = _morningReminder.asStateFlow()

    private val _nextBedtimeReminderLabel = MutableStateFlow<String?>(null)
    val nextBedtimeReminderLabel: StateFlow<String?> = _nextBedtimeReminderLabel.asStateFlow()

    private val _nextMorningReminderLabel = MutableStateFlow<String?>(null)
    val nextMorningReminderLabel: StateFlow<String?> = _nextMorningReminderLabel.asStateFlow()

    private val _aiConfig = MutableStateFlow(AppPreferences.getAiConfig(appContext))
    val aiConfig: StateFlow<AiModelConfig> = _aiConfig.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val _aiTestStatus = MutableStateFlow<String?>(null)
    val aiTestStatus: StateFlow<String?> = _aiTestStatus.asStateFlow()

    private val whiteNoisePlayer = WhiteNoisePlayer()
    private val _whiteNoiseState = MutableStateFlow(WhiteNoiseUiState())
    val whiteNoiseState: StateFlow<WhiteNoiseUiState> = _whiteNoiseState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val defaultBaby = repository.ensureDefaultBaby()
            val savedId = AppPreferences.getActiveBabyId(appContext)
            val validBaby = repository.getBabyById(savedId) ?: defaultBaby
            _activeBabyId.value = validBaby.id
            AppPreferences.setActiveBabyId(appContext, validBaby.id)
            selectDate(TimeUtils.currentSleepTargetDate())
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
        }

        // 每次分析更新时同步晚间提醒
        viewModelScope.launch {
            analysis.collect { latest ->
                val settings = _bedtimeReminder.value
                if (settings.enabled) {
                    _nextBedtimeReminderLabel.value = ReminderScheduler.syncBedtimeSchedule(
                        context = appContext,
                        settings = settings,
                        recommendedBedtimeMinutes = latest.recommendedBedtimeMinutes
                    )
                }
            }
        }

        // 初始化早晨提醒标签
        if (_morningReminder.value.enabled) {
            _nextMorningReminderLabel.value = ReminderScheduler.syncMorningSchedule(
                context = appContext,
                settings = _morningReminder.value
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        whiteNoisePlayer.stop()
    }

    // ==================== 宝宝管理与切换 ====================

    fun switchBaby(babyId: Long) {
        _activeBabyId.value = babyId
        AppPreferences.setActiveBabyId(appContext, babyId)
        selectDate(_editorState.value.selectedDate)
        SleepWidgetProvider.updateAllWidgetsAsync(appContext)
        viewModelScope.launch {
            val baby = repository.getBabyById(babyId)
            _snackbarMessage.value = "已切换至「${baby?.name ?: "宝宝"}」的睡眠档案"
        }
    }

    fun addBaby(name: String, gender: String, birthDate: String, avatar: BabyAvatar) {
        if (name.isBlank()) {
            _snackbarMessage.value = "请输入宝宝昵称"
            return
        }
        viewModelScope.launch {
            val newId = repository.addBaby(
                BabyProfile(
                    name = name.trim(),
                    gender = gender,
                    birthDate = birthDate.trim(),
                    avatarKey = avatar.key
                )
            )
            _activeBabyId.value = newId
            AppPreferences.setActiveBabyId(appContext, newId)
            selectDate(TimeUtils.currentSleepTargetDate())
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已添加并切换至「${name.trim()}」"
        }
    }

    fun updateBaby(baby: BabyProfile) {
        viewModelScope.launch {
            repository.updateBaby(baby)
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已更新「${baby.name}」的档案信息"
        }
    }

    fun deleteBaby(baby: BabyProfile) {
        viewModelScope.launch {
            val list = repository.getAllBabiesOnce()
            if (list.size <= 1) {
                _snackbarMessage.value = "至少需要保留一个宝宝档案"
                return@launch
            }
            repository.deleteBabyAndData(baby)
            val remaining = repository.getAllBabiesOnce()
            val next = remaining.firstOrNull() ?: repository.ensureDefaultBaby()
            _activeBabyId.value = next.id
            AppPreferences.setActiveBabyId(appContext, next.id)
            selectDate(TimeUtils.currentSleepTargetDate())
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已删除「${baby.name}」及其关联记录"
        }
    }

    // ==================== 主题与睡前仪式配置 ====================

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        AppPreferences.setThemeMode(appContext, mode)
    }

    fun updateRitualSteps(steps: List<String>) {
        val cleaned = steps.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return
        _ritualSteps.value = cleaned
        AppPreferences.setRitualSteps(appContext, cleaned)
        _snackbarMessage.value = "睡前仪式清单已更新"
    }

    // ==================== 每日记录编辑 ====================

    fun selectDate(date: LocalDate) {
        viewModelScope.launch {
            val babyId = activeBaby.value?.id ?: _activeBabyId.value
            val dateStr = TimeUtils.formatDate(date)
            val existing = repository.getRecord(babyId, dateStr)
            if (existing != null) {
                _editorState.value = RecordEditorState(
                    selectedDate = date,
                    bedtimeMinutes = existing.bedtimeMinutes,
                    sleepTimeMinutes = existing.sleepTimeMinutes,
                    wakeUpTimeMinutes = existing.wakeUpTimeMinutes,
                    wakeUpStatus = existing.wakeUpStatus,
                    naps = existing.naps,
                    nightWakings = existing.nightWakings,
                    selectedTags = existing.bedtimeTagSet,
                    completedRituals = existing.completedRitualSet,
                    note = existing.note,
                    isExistingRecord = true
                )
            } else {
                val recBed = analysis.value.recommendedBedtimeMinutes
                    ?: TimeUtils.nightClockToOffsetMinutes(20, 45)
                val recSleep = analysis.value.recommendedSleepTimeMinutes
                    ?: TimeUtils.nightClockToOffsetMinutes(21, 5)
                _editorState.value = RecordEditorState(
                    selectedDate = date,
                    bedtimeMinutes = recBed,
                    sleepTimeMinutes = recSleep,
                    wakeUpTimeMinutes = null,
                    wakeUpStatus = WakeUpStatus.PENDING,
                    naps = emptyList(),
                    nightWakings = emptyList(),
                    selectedTags = emptySet(),
                    completedRituals = emptySet(),
                    note = "",
                    isExistingRecord = false
                )
            }
        }
    }

    fun updateBedtime(offsetMinutes: Int) {
        val current = _editorState.value
        _editorState.value = current.copy(
            bedtimeMinutes = offsetMinutes,
            sleepTimeMinutes = current.sleepTimeMinutes.coerceAtLeast(offsetMinutes)
        )
    }

    fun updateSleepTime(offsetMinutes: Int) {
        val current = _editorState.value
        _editorState.value = current.copy(
            sleepTimeMinutes = offsetMinutes.coerceAtLeast(current.bedtimeMinutes)
        )
    }

    fun updateWakeUpTime(offsetMinutes: Int?) {
        _editorState.value = _editorState.value.copy(wakeUpTimeMinutes = offsetMinutes)
    }

    fun updateWakeUpStatus(status: WakeUpStatus) {
        _editorState.value = _editorState.value.copy(wakeUpStatus = status)
    }

    fun addNap(startDayMinutes: Int, endDayMinutes: Int) {
        val current = _editorState.value
        if (current.naps.size >= 3) {
            _snackbarMessage.value = "单日最多添加 3 次白天小睡"
            return
        }
        val entry = NapEntry(startDayMinutes, endDayMinutes.coerceAtLeast(startDayMinutes))
        _editorState.value = current.copy(
            naps = (current.naps + entry).sortedBy { it.startMinutes }
        )
    }

    fun removeNap(index: Int) {
        val current = _editorState.value
        if (index in current.naps.indices) {
            _editorState.value = current.copy(naps = current.naps.filterIndexed { i, _ -> i != index })
        }
    }

    fun addNightWaking(offsetMinutes: Int, reason: String) {
        val current = _editorState.value
        val entry = NightWakingEntry(offsetMinutes, reason.ifBlank { "其他" })
        _editorState.value = current.copy(
            nightWakings = (current.nightWakings + entry).sortedBy { it.timeOffsetMinutes }
        )
    }

    fun removeNightWaking(index: Int) {
        val current = _editorState.value
        if (index in current.nightWakings.indices) {
            _editorState.value = current.copy(
                nightWakings = current.nightWakings.filterIndexed { i, _ -> i != index }
            )
        }
    }

    fun toggleBedtimeTag(tag: String) {
        val current = _editorState.value
        val next = if (tag in current.selectedTags) current.selectedTags - tag else current.selectedTags + tag
        _editorState.value = current.copy(selectedTags = next)
    }

    fun toggleRitualStep(step: String) {
        val current = _editorState.value
        val next = if (step in current.completedRituals) current.completedRituals - step else current.completedRituals + step
        _editorState.value = current.copy(completedRituals = next)
    }

    fun updateNote(note: String) {
        _editorState.value = _editorState.value.copy(note = note)
    }

    fun saveCurrentRecord() {
        val state = _editorState.value
        viewModelScope.launch {
            val babyId = activeBaby.value?.id ?: _activeBabyId.value
            val record = SleepRecord(
                babyId = babyId,
                date = TimeUtils.formatDate(state.selectedDate),
                bedtimeMinutes = state.bedtimeMinutes,
                sleepTimeMinutes = state.sleepTimeMinutes.coerceAtLeast(state.bedtimeMinutes),
                wakeUpTimeMinutes = state.wakeUpTimeMinutes,
                wakeUpStatusCode = state.wakeUpStatus.code,
                napsSerialized = SleepExtrasCodec.encodeNaps(state.naps),
                nightWakingsSerialized = SleepExtrasCodec.encodeNightWakings(state.nightWakings),
                bedtimeTags = SleepExtrasCodec.encodeCsvSet(state.selectedTags),
                completedRituals = SleepExtrasCodec.encodeCsvSet(state.completedRituals),
                note = state.note.trim(),
                updatedAt = System.currentTimeMillis()
            )
            repository.saveRecord(record)
            _editorState.value = state.copy(isExistingRecord = true)
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已保存 ${TimeUtils.formatShortDate(state.selectedDate)} 的睡眠记录"
        }
    }

    fun quickUpdateMorningStatus(record: SleepRecord, status: WakeUpStatus) {
        viewModelScope.launch {
            repository.saveRecord(
                record.copy(
                    wakeUpStatusCode = status.code,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (TimeUtils.formatDate(_editorState.value.selectedDate) == record.date) {
                _editorState.value = _editorState.value.copy(wakeUpStatus = status)
            }
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已更新 ${record.date} 起床状态：${status.shortLabel}"
        }
    }

    fun deleteRecord(record: SleepRecord) {
        viewModelScope.launch {
            repository.deleteRecord(record)
            if (TimeUtils.formatDate(_editorState.value.selectedDate) == record.date) {
                selectDate(_editorState.value.selectedDate)
            }
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已删除 ${record.date} 的记录"
        }
    }

    fun clearAllRecordsForCurrentBaby() {
        viewModelScope.launch {
            val babyId = activeBaby.value?.id ?: _activeBabyId.value
            repository.clearRecordsForBaby(babyId)
            selectDate(TimeUtils.currentSleepTargetDate())
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已清空当前宝宝的全部记录"
        }
    }

    fun setChartRange(range: ChartRange) {
        _chartRange.value = range
    }

    // ==================== 白噪音控制 [G] ====================

    fun selectWhiteNoiseType(type: WhiteNoiseType) {
        val current = _whiteNoiseState.value
        _whiteNoiseState.value = current.copy(type = type)
        if (current.isPlaying) {
            startWhiteNoise(type, current.durationMinutes)
        }
    }

    fun selectWhiteNoiseDuration(minutes: Int) {
        val current = _whiteNoiseState.value
        _whiteNoiseState.value = current.copy(durationMinutes = minutes)
        if (current.isPlaying) {
            startWhiteNoise(current.type, minutes)
        }
    }

    fun toggleWhiteNoise() {
        val current = _whiteNoiseState.value
        if (current.isPlaying) {
            whiteNoisePlayer.stop()
            _whiteNoiseState.value = current.copy(isPlaying = false, remainingSeconds = 0)
        } else {
            startWhiteNoise(current.type, current.durationMinutes)
        }
    }

    private fun startWhiteNoise(type: WhiteNoiseType, minutes: Int) {
        _whiteNoiseState.value = WhiteNoiseUiState(
            isPlaying = true,
            type = type,
            durationMinutes = minutes,
            remainingSeconds = minutes * 60
        )
        whiteNoisePlayer.start(
            type = type,
            durationMinutes = minutes,
            onTickRemainingSeconds = { sec ->
                _whiteNoiseState.value = _whiteNoiseState.value.copy(remainingSeconds = sec)
            },
            onFinished = {
                _whiteNoiseState.value = _whiteNoiseState.value.copy(isPlaying = false, remainingSeconds = 0)
            }
        )
    }

    // ==================== AI 模型配置与分析 ====================

    fun applyAiPreset(preset: AiProviderPreset) {
        val updated = _aiConfig.value.copy(
            presetId = preset.id,
            baseUrl = preset.defaultBaseUrl,
            modelName = preset.defaultModel
        )
        _aiConfig.value = updated
        AppPreferences.setAiConfig(appContext, updated)
    }

    fun saveAiConfig(config: AiModelConfig) {
        _aiConfig.value = config
        AppPreferences.setAiConfig(appContext, config)
        _snackbarMessage.value = "AI 模型配置已保存在本地"
    }

    fun testAiConnection(config: AiModelConfig) {
        saveAiConfig(config)
        viewModelScope.launch {
            _aiLoading.value = true
            _aiTestStatus.value = "正在测试模型连通性..."
            val res = AiSleepClient.testConnection(config)
            _aiLoading.value = false
            _aiTestStatus.value = if (res.success) {
                "连接成功！模型回复：${res.content}"
            } else {
                res.content
            }
        }
    }

    fun generateAiReport(rangeDays: Int) {
        val baby = activeBaby.value
        if (baby == null) {
            _snackbarMessage.value = "宝宝档案加载中，请稍后再试"
            return
        }
        val config = _aiConfig.value
        val recs = allRecords.value
        val currentAnalysis = analysis.value

        viewModelScope.launch {
            _aiLoading.value = true
            val res = AiSleepClient.generateSleepReport(
                config = config,
                baby = baby,
                records = recs,
                analysis = currentAnalysis,
                rangeDays = rangeDays
            )
            _aiLoading.value = false
            if (res.success) {
                repository.saveAiReport(
                    AiReportRecord(
                        babyId = baby.id,
                        rangeDays = rangeDays,
                        modelName = config.modelName,
                        content = res.content
                    )
                )
                _snackbarMessage.value = "AI 睡眠分析报告已生成并保存"
            } else {
                _snackbarMessage.value = res.content
            }
        }
    }

    fun deleteAiReport(report: AiReportRecord) {
        viewModelScope.launch {
            repository.deleteAiReport(report)
            _snackbarMessage.value = "已删除该份 AI 报告"
        }
    }

    // ==================== 睡前提醒与早晨打卡通知 ====================

    fun updateBedtimeReminder(transform: (BedtimeReminderSettings) -> BedtimeReminderSettings) {
        val updated = transform(_bedtimeReminder.value)
        _bedtimeReminder.value = updated
        AppPreferences.setBedtimeReminder(appContext, updated)
        val next = ReminderScheduler.syncBedtimeSchedule(
            context = appContext,
            settings = updated,
            recommendedBedtimeMinutes = analysis.value.recommendedBedtimeMinutes
        )
        _nextBedtimeReminderLabel.value = next
        _snackbarMessage.value = if (updated.enabled && next != null) {
            "睡前提醒已开启，下次提醒：$next"
        } else {
            "睡前定时提醒已关闭"
        }
    }

    fun updateMorningReminder(transform: (MorningReminderSettings) -> MorningReminderSettings) {
        val updated = transform(_morningReminder.value)
        _morningReminder.value = updated
        AppPreferences.setMorningReminder(appContext, updated)
        val next = ReminderScheduler.syncMorningSchedule(appContext, updated)
        _nextMorningReminderLabel.value = next
        _snackbarMessage.value = if (updated.enabled && next != null) {
            "早晨快捷打卡通知已开启，下次提醒：$next"
        } else {
            "早晨快捷打卡通知已关闭"
        }
    }

    fun sendTestBedtimeNotification() {
        val settings = _bedtimeReminder.value
        val babyName = activeBaby.value?.name ?: "宝宝"
        val sent = NotificationHelper.showBedtimeReminder(
            context = appContext,
            babyName = babyName,
            recommendedBedtimeMinutes = analysis.value.recommendedBedtimeMinutes,
            leadMinutes = if (settings.followRecommended) settings.leadMinutes else 0,
            isTest = true
        )
        _snackbarMessage.value = if (sent) "已发送睡前测试通知" else "请先开启系统通知权限"
    }

    fun sendTestMorningNotification() {
        val baby = activeBaby.value
        val yesterday = TimeUtils.formatDate(LocalDate.now().minusDays(1))
        val sent = NotificationHelper.showMorningCheckInNotification(
            context = appContext,
            babyId = baby?.id ?: _activeBabyId.value,
            babyName = baby?.name ?: "宝宝",
            targetDate = yesterday,
            isTest = true
        )
        _snackbarMessage.value = if (sent) "已发送早晨一键打卡测试通知，下拉通知栏可点选状态" else "请先开启系统通知权限"
    }

    // ==================== 周报长图分享 [H] ====================

    fun exportWeeklyReportImage(onReady: (ReportExportResult) -> Unit) {
        val baby = activeBaby.value ?: return
        val recs = allRecords.value
        val curAnalysis = analysis.value
        val latestAi = aiReports.value.firstOrNull()?.content?.take(220)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                SleepReportShareGenerator.generateAndSave(
                    context = appContext,
                    baby = baby,
                    records = recs,
                    analysis = curAnalysis,
                    aiSummarySnippet = latestAi
                )
            }
            if (result.savedToGallery) {
                _snackbarMessage.value = "周报长图已保存到相册（Pictures/LittleStarSleep）"
            }
            onReady(result)
        }
    }

    // ==================== CSV 备份与兼容恢复 ====================

    fun buildCsvContent(): String {
        val header = "日期,上床时间,入睡时间,入睡耗时(分钟),起床时间,总睡眠(分钟),起床状态,备注,白天小睡,夜醒记录,睡前标签"
        val rows = allRecords.value.sortedBy { it.date }.map { r ->
            val bed = TimeUtils.formatOffsetMinutes(r.bedtimeMinutes)
            val sleep = TimeUtils.formatOffsetMinutes(r.sleepTimeMinutes)
            val wake = r.wakeUpTimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: ""
            val total = r.total24hSleepMinutes?.toString() ?: r.totalNightSleepMinutes?.toString() ?: ""
            val safeNote = r.note.replace(",", "，").replace("\r", " ").replace("\n", " ")
            "${r.date},$bed,$sleep,${r.sleepLatencyMinutes},$wake,$total,${r.wakeUpStatus.label},$safeNote,${r.napsSerialized},${r.nightWakingsSerialized},${r.bedtimeTags}"
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun importCsvContent(rawText: String) {
        viewModelScope.launch {
            val babyId = activeBaby.value?.id ?: _activeBabyId.value
            val cleaned = rawText.removePrefix("\uFEFF")
            val lines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size <= 1) {
                _snackbarMessage.value = "CSV 文件中没有可导入的记录"
                return@launch
            }
            val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
            val importedList = mutableListOf<SleepRecord>()
            for (i in 1 until lines.size) {
                val cols = lines[i].split(",")
                if (cols.size < 3) continue
                val dateStr = cols[0].trim()
                if (!dateRegex.matches(dateStr)) continue
                val bed = TimeUtils.parseClockToNightOffset(cols[1]) ?: continue
                val sleepRaw = TimeUtils.parseClockToNightOffset(cols[2]) ?: bed
                val sleep = sleepRaw.coerceAtLeast(bed)
                val wake = cols.getOrNull(4)?.takeIf { it.isNotBlank() }
                    ?.let { TimeUtils.parseClockToMorningOffset(it) }
                val statusStr = cols.getOrNull(6)?.trim() ?: ""
                val statusCode = when {
                    statusStr.contains("自然醒") || statusStr.contains("精神好") -> WakeUpStatus.REFRESHED.code
                    statusStr.contains("轻度") -> WakeUpStatus.MILD_RELUCTANCE.code
                    statusStr.contains("明显") || statusStr.contains("起床气") -> WakeUpStatus.HEAVY_RELUCTANCE.code
                    else -> WakeUpStatus.PENDING.code
                }
                importedList.add(
                    SleepRecord(
                        babyId = babyId,
                        date = dateStr,
                        bedtimeMinutes = bed,
                        sleepTimeMinutes = sleep,
                        wakeUpTimeMinutes = wake,
                        wakeUpStatusCode = statusCode,
                        note = cols.getOrNull(7)?.trim() ?: "",
                        napsSerialized = cols.getOrNull(8)?.trim() ?: "",
                        nightWakingsSerialized = cols.getOrNull(9)?.trim() ?: "",
                        bedtimeTags = cols.getOrNull(10)?.trim() ?: ""
                    )
                )
            }
            if (importedList.isEmpty()) {
                _snackbarMessage.value = "未识别到有效的睡眠记录行，请检查 CSV 格式"
            } else {
                repository.saveRecords(importedList)
                selectDate(_editorState.value.selectedDate)
                SleepWidgetProvider.updateAllWidgetsAsync(appContext)
                _snackbarMessage.value = "成功导入 ${importedList.size} 天睡眠记录"
            }
        }
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    class Factory(
        private val appContext: Context,
        private val repository: SleepRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SleepViewModel(appContext, repository) as T
        }
    }
}
