package com.littlestar.sleep.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.littlestar.sleep.data.AiModelProfile
import com.littlestar.sleep.data.AiReportRecord
import com.littlestar.sleep.data.AppPreferences
import com.littlestar.sleep.data.AvatarPhotos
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
import com.littlestar.sleep.domain.CareLogic
import com.littlestar.sleep.domain.SleepPlan
import com.littlestar.sleep.domain.FamilySync
import com.littlestar.sleep.data.SleepDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.littlestar.sleep.domain.FullBackupCodec
import com.littlestar.sleep.domain.FullBackupPayload
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.ReportExportResult
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.SleepReportShareGenerator
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.domain.WhiteNoiseManager
import com.littlestar.sleep.domain.WhiteNoiseState
import com.littlestar.sleep.domain.WhiteNoiseType
import com.littlestar.sleep.reminder.NotificationHelper
import com.littlestar.sleep.reminder.ReminderScheduler
import com.littlestar.sleep.widget.SleepWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import java.time.LocalDateTime
import java.time.LocalTime

enum class ChartRange(val days: Int, val label: String) {
    WEEK(7, "近一周"),
    MONTH(30, "近一月")
}

data class PendingImport(
    val title: String, val summary: String,
    val records: List<SleepRecord>, val backup: FullBackupPayload? = null
)

data class RecordEditorState(
    val stage: String = "record",
    val selectedDate: LocalDate = TimeUtils.currentSleepTargetDate(),
    val lightsOutMinutes: Int? = null,
    val bedtimeMinutes: Int = TimeUtils.nightClockToOffsetMinutes(20, 45),
    val sleepTimeMinutes: Int = TimeUtils.nightClockToOffsetMinutes(21, 5),
    val wakeUpTimeMinutes: Int? = null,
    val wakeUpStatus: WakeUpStatus = WakeUpStatus.PENDING,
    val naps: List<NapEntry> = emptyList(),
    val nightWakings: List<NightWakingEntry> = emptyList(),
    val selectedTags: Set<String> = emptySet(),
    val completedRituals: Set<String> = emptySet(),
    val note: String = "",
    val excludeFromAnalysis: Boolean = false,
    val isExistingRecord: Boolean = false
)

internal fun RecordEditorState.toRecord(babyId: Long) = SleepRecord(
    babyId = babyId,
    date = TimeUtils.formatDate(selectedDate),
    bedtimeMinutes = bedtimeMinutes,
    lightsOutMinutes = lightsOutMinutes,
    sleepTimeMinutes = sleepTimeMinutes.coerceAtLeast(bedtimeMinutes),
    wakeUpTimeMinutes = wakeUpTimeMinutes,
    wakeUpStatusCode = wakeUpStatus.code,
    napsSerialized = SleepExtrasCodec.encodeNaps(naps),
    nightWakingsSerialized = SleepExtrasCodec.encodeNightWakings(nightWakings),
    bedtimeTags = SleepExtrasCodec.encodeCsvSet(selectedTags),
    completedRituals = SleepExtrasCodec.encodeCsvSet(completedRituals),
    note = note.trim(),
    excludeFromAnalysis = excludeFromAnalysis,
    stage = if (wakeUpTimeMinutes != null) "record" else stage
)

internal fun SleepRecord.toEditorState() = RecordEditorState(
    selectedDate = TimeUtils.parseDate(date),
    stage = stage,
    bedtimeMinutes = bedtimeMinutes,
    lightsOutMinutes = lightsOutMinutes,
    sleepTimeMinutes = sleepTimeMinutes,
    wakeUpTimeMinutes = wakeUpTimeMinutes,
    wakeUpStatus = wakeUpStatus,
    naps = naps,
    nightWakings = nightWakings,
    selectedTags = bedtimeTagSet,
    completedRituals = completedRitualSet,
    note = note,
    excludeFromAnalysis = excludeFromAnalysis,
    isExistingRecord = true
)

data class AiDraftTestState(
    val isTesting: Boolean = false,
    val success: Boolean? = null,
    val latencyMs: Long? = null,
    val message: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class SleepViewModel(
    private val appContext: Context,
    private val repository: SleepRepository
) : ViewModel() {

    val family = FamilySync(appContext, viewModelScope)
    val pendingImport = MutableStateFlow<PendingImport?>(null)
    private val database = SleepDatabase.getInstance(appContext)
    private val editorMutex = Mutex()
    private var editorVersion = 0
    private var editorOriginal: SleepRecord? = null
    private var editorBaby = -1L

    private fun locked() = activeBaby.value?.let { family.readOnly(it) } == true
    fun saveCare(old: SleepRecord?, next: SleepRecord, finished: () -> Unit) {
        if (locked() || next.babyId != _activeBabyId.value) return
        viewModelScope.launch {
            val changed = editorMutex.withLock {
                database.sleepDao().replaceIfUnchanged(next.babyId, next.date, old,
                    next.copy(updatedAt = System.currentTimeMillis()))
            }
            if (changed) {
                SleepWidgetProvider.updateAllWidgetsAsync(appContext)
                if (_activeBabyId.value == next.babyId) finished()
            } else postMessage("这条记录刚刚更新，请核对后重试")
        }
    }

    override fun onCleared() {
        family.stop()
        super.onCleared()
    }

    private val _themeMode = MutableStateFlow(AppPreferences.getThemeMode(appContext))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _ultraDarkNight = MutableStateFlow(AppPreferences.getUltraDarkNight(appContext))
    val ultraDarkNight: StateFlow<Boolean> = _ultraDarkNight.asStateFlow()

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
                    it.stage == "record" && it.wakeUpStatus == WakeUpStatus.PENDING
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val lastKnownNap: StateFlow<NapEntry?> = allRecords
        .map { list -> list.firstOrNull { it.naps.isNotEmpty() }?.naps?.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _editorState = MutableStateFlow(RecordEditorState())
    val editorState: StateFlow<RecordEditorState> = _editorState.asStateFlow()

    private val _lastAutoSaveLabel = MutableStateFlow<String?>(null)
    val lastAutoSaveLabel: StateFlow<String?> = _lastAutoSaveLabel.asStateFlow()

    private val _chartRange = MutableStateFlow(ChartRange.WEEK)
    val chartRange: StateFlow<ChartRange> = _chartRange.asStateFlow()

    private val _chartPageOffset = MutableStateFlow(0)
    val chartPageOffset: StateFlow<Int> = _chartPageOffset.asStateFlow()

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

    // ==================== CC-Switch 多 AI 模型档案状态 ====================
    private val _aiProfiles = MutableStateFlow(AppPreferences.getAiProfiles(appContext))
    val aiProfiles: StateFlow<List<AiModelProfile>> = _aiProfiles.asStateFlow()

    private val _activeAiProfileId = MutableStateFlow(
        AppPreferences.getActiveAiProfileId(appContext)
            ?: _aiProfiles.value.firstOrNull()?.id
    )
    val activeAiProfileId: StateFlow<String?> = _activeAiProfileId.asStateFlow()

    val activeAiProfile: StateFlow<AiModelProfile?> = combine(aiProfiles, activeAiProfileId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), _aiProfiles.value.firstOrNull())

    private val _testingProfileIds = MutableStateFlow<Set<String>>(emptySet())
    val testingProfileIds: StateFlow<Set<String>> = _testingProfileIds.asStateFlow()

    private val _aiBatchTesting = MutableStateFlow(false)
    val aiBatchTesting: StateFlow<Boolean> = _aiBatchTesting.asStateFlow()

    private val _aiReportLoading = MutableStateFlow(false)
    val aiReportLoading: StateFlow<Boolean> = _aiReportLoading.asStateFlow()

    private val _aiDraftTestState = MutableStateFlow(AiDraftTestState())
    val aiDraftTestState: StateFlow<AiDraftTestState> = _aiDraftTestState.asStateFlow()

    private val _availableAiModels = MutableStateFlow<List<String>>(emptyList())
    val availableAiModels: StateFlow<List<String>> = _availableAiModels.asStateFlow()

    private val _aiModelsLoading = MutableStateFlow(false)
    val aiModelsLoading: StateFlow<Boolean> = _aiModelsLoading.asStateFlow()

    val whiteNoiseState: StateFlow<WhiteNoiseState> = WhiteNoiseManager.state

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var noteAutoSaveJob: Job? = null

    init {
        viewModelScope.launch {
            val defaultBaby = repository.ensureDefaultBaby()
            migrateLegacyNap()
            val savedId = AppPreferences.getActiveBabyId(appContext)
            val validBaby = repository.getBabyById(savedId) ?: defaultBaby
            _activeBabyId.value = validBaby.id
            AppPreferences.setActiveBabyId(appContext, validBaby.id)
            selectDate(TimeUtils.currentSleepTargetDate())
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
        }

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

        if (_morningReminder.value.enabled) {
            _nextMorningReminderLabel.value = ReminderScheduler.syncMorningSchedule(
                context = appContext,
                settings = _morningReminder.value
            )
        }
    }

    private suspend fun migrateLegacyNap() {
        val session = AppPreferences.getOngoingNapSession(appContext) ?: return
        val now = LocalDateTime.now()
        val baby = repository.getBabyById(session.babyId)
        if (baby != null && !family.readOnly(baby) && session.date == now.toLocalDate().toString() &&
            session.startDayMinutes in 0..(now.hour * 60 + now.minute)) {
            val records = repository.getRecordsOnce(baby.id)
            val old = records.firstOrNull { it.date == session.date }
            val draft = old ?: CareLogic.draft(baby.id, session.date)
            val start = now.toLocalDate().atStartOfDay().plusMinutes(session.startDayMinutes.toLong())
            val active = try {
                CareLogic.startNap(draft, records, start)
            } catch (_: IllegalArgumentException) {
                null
            }
            if (active == null || !database.sleepDao().replaceIfUnchanged(
                    baby.id, session.date, old, active.copy(updatedAt = System.currentTimeMillis()))) {
                postMessage("旧版小睡计时与现有记录冲突，请核对后补记（${TimeUtils.formatDayMinutes(session.startDayMinutes)} 开始）")
            }
        }
        AppPreferences.clearOngoingNapSession(appContext)
    }

    // ==================== 宝宝管理与切换 ====================

    fun switchBaby(babyId: Long) {
        _activeBabyId.value = babyId
        AppPreferences.setActiveBabyId(appContext, babyId)
        _chartPageOffset.value = 0
        selectDate(_editorState.value.selectedDate)
        SleepWidgetProvider.updateAllWidgetsAsync(appContext)
        viewModelScope.launch {
            val baby = repository.getBabyById(babyId)
            _snackbarMessage.value = "已切换至「${baby?.name ?: "宝宝"}」的睡眠档案"
        }
    }

    fun addBaby(name: String, gender: String, birthDate: String, avatarKey: String) {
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
                    avatarKey = avatarKey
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
            val previous = repository.getBabyById(baby.id) ?: return@launch
            repository.updateBaby(baby)
            if (previous.avatarKey != baby.avatarKey) {
                withContext(Dispatchers.IO) { AvatarPhotos.remove(appContext, previous.avatarKey) }
            }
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
            withContext(Dispatchers.IO) { AvatarPhotos.remove(appContext, baby.avatarKey) }
            family.clear(baby)
            SleepPlan.save(appContext, baby, null)
            val remaining = repository.getAllBabiesOnce()
            val next = remaining.firstOrNull() ?: repository.ensureDefaultBaby()
            _activeBabyId.value = next.id
            AppPreferences.setActiveBabyId(appContext, next.id)
            selectDate(TimeUtils.currentSleepTargetDate())
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已删除「${baby.name}」及其关联记录"
        }
    }

    // ==================== 外观主题与睡前仪式 ====================

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        AppPreferences.setThemeMode(appContext, mode)
    }

    fun setUltraDarkNight(enabled: Boolean) {
        _ultraDarkNight.value = enabled
        AppPreferences.setUltraDarkNight(appContext, enabled)
    }

    fun updateRitualSteps(steps: List<String>) {
        val cleaned = steps.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return
        _ritualSteps.value = cleaned
        AppPreferences.setRitualSteps(appContext, cleaned)
        _snackbarMessage.value = "睡前仪式清单已更新"
    }

    // ==================== 每日记录编辑 + 自动保存 ====================

    fun selectDate(date: LocalDate) {
        flushNote()
        val version = ++editorVersion
        val babyId = _activeBabyId.value
        editorBaby = -1L
        viewModelScope.launch {
            val dateStr = TimeUtils.formatDate(date)
            val existing = editorMutex.withLock { repository.getRecord(babyId, dateStr) }
            if (version != editorVersion || babyId != _activeBabyId.value) return@launch
            editorOriginal = existing
            editorBaby = babyId
            _lastAutoSaveLabel.value = null
            if (existing != null) {
                _editorState.value = existing.toEditorState()
            } else {
                val recBed = analysis.value.recommendedBedtimeMinutes
                    ?: TimeUtils.nightClockToOffsetMinutes(20, 45)
                val recSleep = analysis.value.recommendedSleepTimeMinutes
                    ?: TimeUtils.nightClockToOffsetMinutes(21, 5)
                _editorState.value = RecordEditorState(
                    selectedDate = date,
                    stage = if (date == LocalDate.now()) "draft" else "record",
                    bedtimeMinutes = recBed,
                    sleepTimeMinutes = recSleep,
                    wakeUpTimeMinutes = null,
                    wakeUpStatus = WakeUpStatus.PENDING,
                    naps = emptyList(),
                    nightWakings = emptyList(),
                    selectedTags = emptySet(),
                    completedRituals = emptySet(),
                    note = "",
                    excludeFromAnalysis = false,
                    isExistingRecord = false
                )
            }
        }
    }

    fun flushNote() {
        if (noteAutoSaveJob?.isActive == true) {
            noteAutoSaveJob?.cancel()
            persistEditorNow()
        }
    }

    private fun persistEditorNow(toastText: String? = null) {
        val state = _editorState.value
        val babyId = editorBaby
        val version = editorVersion
        if (babyId < 0 || locked()) return
        viewModelScope.launch {
            val record = state.toRecord(babyId)
            editorMutex.withLock {
                if (editorBaby != -1L && editorBaby != babyId) return@launch
                if (!database.sleepDao().replaceIfUnchanged(babyId, record.date, editorOriginal, record)) {
                    postMessage("记录已在其他设备更改，已刷新，请核对后再编辑")
                    if (version == editorVersion) selectDate(state.selectedDate)
                    return@launch
                }
                editorOriginal = record
            }
            if (version != editorVersion) return@launch
            if (_editorState.value == state) _editorState.value = state.copy(isExistingRecord = true)
            val now = LocalTime.now()
            _lastAutoSaveLabel.value = "已自动保存 ${TimeUtils.formatClock(now.hour, now.minute)}"
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            if (toastText != null) _snackbarMessage.value = toastText
        }
    }

    private fun changeEditorTimes(change: (SleepRecord) -> SleepRecord) {
        if (editorBaby < 0 || editorBaby != _activeBabyId.value || locked()) return
        val current = _editorState.value
        val next = try {
            change(current.toRecord(editorBaby))
        } catch (e: IllegalArgumentException) {
            return postMessage(e.message ?: "请核对时间")
        }
        _editorState.value = current.copy(
            stage = next.stage, bedtimeMinutes = next.bedtimeMinutes,
            lightsOutMinutes = next.lightsOutMinutes, sleepTimeMinutes = next.sleepTimeMinutes,
            naps = next.naps
        )
        persistEditorNow()
    }

    fun checkInNightNow(next: String) = changeEditorTimes { row ->
        val now = LocalDateTime.now()
        require(row.date == TimeUtils.currentSleepTargetDate(now.toLocalDate(), now.toLocalTime()).toString()) {
            "历史记录请用时间选择器修改"
        }
        CareLogic.checkInNight(row, next, CareLogic.offset(row.date, now))
    }

    fun undoEditorNight() = changeEditorTimes(CareLogic::undoNight)

    fun quickCheckInWakeUpNow() {
        val nowMorning = TimeUtils.currentMorningOffsetMinutes()
        _editorState.value = _editorState.value.copy(stage = "record", wakeUpTimeMinutes = nowMorning)
        persistEditorNow("已自动保存起床时间 ${TimeUtils.formatOffsetMinutes(nowMorning)}")
    }

    fun updateBedtime(offsetMinutes: Int) = changeEditorTimes { row ->
        require(row.lightsOutMinutes == null || offsetMinutes <= row.lightsOutMinutes) { "上床时间不能晚于熄灯时间" }
        row.copy(
            stage = if (row.stage == "draft") "bed" else row.stage,
            bedtimeMinutes = offsetMinutes,
            sleepTimeMinutes = if (row.stage == "bed" || row.stage == "draft") offsetMinutes
                else row.sleepTimeMinutes.coerceAtLeast(offsetMinutes)
        )
    }

    fun updateLightsOut(offsetMinutes: Int?) = changeEditorTimes { row ->
        require(row.stage != "draft") { "请先记录上床时间" }
        val pending = row.stage == "bed" || row.stage == "soothe"
        require(offsetMinutes == null || offsetMinutes >= row.bedtimeMinutes) { "熄灯时间不能早于上床时间" }
        require(pending || offsetMinutes == null || offsetMinutes <= row.sleepTimeMinutes) { "熄灯时间不能晚于入睡时间" }
        row.copy(
            stage = if (!pending) row.stage else if (offsetMinutes == null) "bed" else "soothe",
            lightsOutMinutes = offsetMinutes,
            sleepTimeMinutes = if (pending) offsetMinutes ?: row.bedtimeMinutes else row.sleepTimeMinutes
        )
    }

    fun updateSleepTime(offsetMinutes: Int) = changeEditorTimes { row ->
        require(offsetMinutes >= (row.lightsOutMinutes ?: row.bedtimeMinutes)) { "入睡时间不能早于上床或熄灯时间" }
        row.copy(
            stage = when (row.stage) {
                "bed", "soothe" -> "sleep"
                "draft" -> "record"
                else -> row.stage
            },
            sleepTimeMinutes = offsetMinutes
        )
    }

    fun updateWakeUpTime(offsetMinutes: Int?) {
        val current = _editorState.value
        _editorState.value = current.copy(
            stage = if (offsetMinutes != null) "record" else current.stage,
            wakeUpTimeMinutes = offsetMinutes
        )
        persistEditorNow()
    }

    fun updateWakeUpStatus(status: WakeUpStatus) {
        _editorState.value = _editorState.value.copy(wakeUpStatus = status)
        persistEditorNow()
    }

    fun toggleExcludeFromAnalysis(excluded: Boolean) {
        _editorState.value = _editorState.value.copy(excludeFromAnalysis = excluded)
        persistEditorNow(if (excluded) "已标记为特殊日，将不拉偏最佳作息推算" else "已恢复参与最佳作息推算")
    }

    fun toggleOngoingNapNow() = changeEditorTimes { row ->
        val now = LocalDateTime.now()
        if (row.stage == "nap") CareLogic.finishNap(row, now)
        else CareLogic.startNap(row, allRecords.value, now)
    }

    fun cancelOngoingNap() = changeEditorTimes(CareLogic::cancelNap)

    fun addNap(startDayMinutes: Int, endDayMinutes: Int) = changeEditorTimes { row ->
        CareLogic.addNap(row, startDayMinutes, endDayMinutes)
    }

    fun removeNap(index: Int) {
        val current = _editorState.value
        if (index in current.naps.indices) {
            _editorState.value = current.copy(naps = current.naps.filterIndexed { i, _ -> i != index })
            persistEditorNow()
        }
    }

    fun addNightWaking(offsetMinutes: Int, reason: String, minutes: Int) {
        val current = _editorState.value
        val entry = NightWakingEntry(offsetMinutes, reason.ifBlank { "其他" }, minutes.coerceIn(0, 1440))
        _editorState.value = current.copy(nightWakings = (current.nightWakings + entry).sortedBy { it.timeOffsetMinutes })
        persistEditorNow()
    }

    fun removeNightWaking(index: Int) {
        val current = _editorState.value
        if (index in current.nightWakings.indices) {
            val stage = if (current.stage in listOf("awake", "again") && index == current.nightWakings.lastIndex) "sleep" else current.stage
            _editorState.value = current.copy(stage = stage, nightWakings = current.nightWakings.filterIndexed { i, _ -> i != index })
            persistEditorNow()
        }
    }

    fun toggleBedtimeTag(tag: String) {
        val current = _editorState.value
        val next = if (tag in current.selectedTags) current.selectedTags - tag else current.selectedTags + tag
        _editorState.value = current.copy(selectedTags = next)
        persistEditorNow()
    }

    fun toggleRitualStep(step: String) {
        val current = _editorState.value
        val next = if (step in current.completedRituals) current.completedRituals - step else current.completedRituals + step
        _editorState.value = current.copy(completedRituals = next)
        persistEditorNow()
    }

    fun updateNote(note: String) {
        _editorState.value = _editorState.value.copy(note = note)
        noteAutoSaveJob?.cancel()
        noteAutoSaveJob = viewModelScope.launch {
            delay(600)
            persistEditorNow()
        }
    }

    fun saveCurrentRecord() {
        noteAutoSaveJob?.cancel()
        persistEditorNow("已保存 ${TimeUtils.formatShortDate(_editorState.value.selectedDate)} 的睡眠记录")
    }

    fun quickUpdateMorningStatus(record: SleepRecord, status: WakeUpStatus) {
        if (locked()) return postMessage("该家庭成员仅可查看")
        viewModelScope.launch {
            val next = record.copy(wakeUpStatusCode = status.code, updatedAt = System.currentTimeMillis())
            if (!database.sleepDao().replaceIfUnchanged(record.babyId, record.date, record, next))
                return@launch postMessage("记录刚刚更新，请核对后重试")
            if (TimeUtils.formatDate(_editorState.value.selectedDate) == record.date) {
                _editorState.value = _editorState.value.copy(wakeUpStatus = status)
            }
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已更新 ${record.date} 起床状态：${status.shortLabel}"
        }
    }

    fun deleteRecord(record: SleepRecord) {
        if (locked()) return postMessage("该家庭成员仅可查看")
        if (activeBaby.value?.id != record.babyId) return
        viewModelScope.launch {
            if (!database.sleepDao().replaceIfUnchanged(record.babyId, record.date, record, null))
                return@launch postMessage("记录刚刚更新，请核对后再删除")
            if (TimeUtils.formatDate(_editorState.value.selectedDate) == record.date) {
                selectDate(_editorState.value.selectedDate)
            }
            SleepWidgetProvider.updateAllWidgetsAsync(appContext)
            _snackbarMessage.value = "已删除 ${record.date} 的记录"
        }
    }

    fun clearAllRecordsForCurrentBaby() {
        if (locked()) return postMessage("该家庭成员仅可查看")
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
        _chartPageOffset.value = 0
    }

    fun shiftChartPage(delta: Int) {
        _chartPageOffset.value = (_chartPageOffset.value + delta).coerceAtLeast(0)
    }

    // ==================== 锁屏不断音前台服务白噪音控制 ====================

    fun selectWhiteNoiseType(type: WhiteNoiseType) {
        WhiteNoiseManager.selectType(appContext, type)
    }

    fun selectWhiteNoiseDuration(minutes: Int) {
        WhiteNoiseManager.selectDuration(appContext, minutes)
    }

    fun toggleWhiteNoise() {
        val current = WhiteNoiseManager.state.value
        if (current.isPlaying) {
            WhiteNoiseManager.stop(appContext)
        } else {
            WhiteNoiseManager.start(appContext, current.type, current.durationMinutes)
            _snackbarMessage.value = "白噪音已在后台媒体服务启动，锁屏后持续播放"
        }
    }

    // ==================== CC-Switch 多 AI 模型档案管理 ====================

    private fun persistAiProfiles(profiles: List<AiModelProfile>, activeId: String?) {
        val resolvedActiveId = when {
            activeId != null && profiles.any { it.id == activeId } -> activeId
            else -> profiles.firstOrNull()?.id
        }
        _aiProfiles.value = profiles
        _activeAiProfileId.value = resolvedActiveId
        AppPreferences.setAiProfiles(appContext, profiles)
        AppPreferences.setActiveAiProfileId(appContext, resolvedActiveId)
    }

    fun switchAiProfile(profileId: String) {
        val target = _aiProfiles.value.firstOrNull { it.id == profileId } ?: return
        persistAiProfiles(_aiProfiles.value, target.id)
        _snackbarMessage.value = "已切换主力模型为「${target.name}」"
    }

    fun saveAiProfile(profile: AiModelProfile, makeActiveIfNew: Boolean = true) {
        val cleaned = profile.copy(
            name = profile.name.trim().ifBlank { profile.modelName.trim().ifBlank { "未命名模型" } },
            baseUrl = profile.baseUrl.trim(),
            apiKey = profile.apiKey.trim(),
            modelName = profile.modelName.trim(),
            customPrompt = profile.customPrompt.trim()
        )
        val currentList = _aiProfiles.value
        val existingIdx = currentList.indexOfFirst { it.id == cleaned.id }
        val updatedList = if (existingIdx >= 0) {
            currentList.toMutableList().apply { set(existingIdx, cleaned) }
        } else {
            currentList + cleaned
        }
        val nextActiveId = when {
            existingIdx < 0 && (currentList.isEmpty() || makeActiveIfNew) -> cleaned.id
            else -> _activeAiProfileId.value ?: cleaned.id
        }
        persistAiProfiles(updatedList, nextActiveId)
        _snackbarMessage.value = if (existingIdx >= 0) {
            "已更新模型配置「${cleaned.name}」"
        } else {
            "已保存新模型配置「${cleaned.name}」"
        }
    }

    fun deleteAiProfile(profileId: String) {
        val target = _aiProfiles.value.firstOrNull { it.id == profileId } ?: return
        val remaining = _aiProfiles.value.filterNot { it.id == profileId }
        val nextActive = if (_activeAiProfileId.value == profileId) remaining.firstOrNull()?.id else _activeAiProfileId.value
        persistAiProfiles(remaining, nextActive)
        _snackbarMessage.value = "已删除模型配置「${target.name}」"
    }

    fun resetAiEditorState(initial: AiModelProfile?) {
        _availableAiModels.value = emptyList()
        _aiModelsLoading.value = false
        _aiDraftTestState.value = if (initial?.lastTestSuccess != null) {
            AiDraftTestState(
                isTesting = false,
                success = initial.lastTestSuccess,
                latencyMs = initial.lastLatencyMs,
                message = initial.lastTestMessage
            )
        } else {
            AiDraftTestState()
        }
    }

    fun fetchAvailableAiModels(draft: AiModelProfile) {
        viewModelScope.launch {
            _aiModelsLoading.value = true
            _aiDraftTestState.value = AiDraftTestState(isTesting = true, message = "正在拉取当前接口可用模型列表...")
            val res = AiSleepClient.fetchAvailableModels(draft)
            _aiModelsLoading.value = false
            if (res.success) {
                _availableAiModels.value = res.models
                _aiDraftTestState.value = AiDraftTestState(
                    isTesting = false,
                    success = true,
                    message = "${res.message}，点击右侧「选择模型」直接勾选。"
                )
            } else {
                _availableAiModels.value = emptyList()
                _aiDraftTestState.value = AiDraftTestState(
                    isTesting = false,
                    success = false,
                    message = res.message
                )
            }
        }
    }

    fun testDraftAiProfile(draft: AiModelProfile) {
        viewModelScope.launch {
            _aiDraftTestState.value = AiDraftTestState(isTesting = true, message = "正在测试模型连通性...")
            val res = AiSleepClient.testConnection(draft)
            val msg = if (res.success) {
                "连接成功！延迟 ${res.latencyMs}ms · 模型回复：${res.content}"
            } else {
                res.content
            }
            _aiDraftTestState.value = AiDraftTestState(
                isTesting = false,
                success = res.success,
                latencyMs = if (res.success) res.latencyMs else null,
                message = msg
            )
            // 如果测试的是已存在的档案且关键字段一致，顺带刷新列表卡片状态
            val existingIdx = _aiProfiles.value.indexOfFirst { it.id == draft.id }
            if (existingIdx >= 0) {
                val existing = _aiProfiles.value[existingIdx]
                if (existing.baseUrl == draft.baseUrl.trim() &&
                    existing.apiKey == draft.apiKey.trim() &&
                    existing.modelName == draft.modelName.trim() &&
                    existing.protocolId == draft.protocolId
                ) {
                    val updated = existing.copy(
                        lastTestSuccess = res.success,
                        lastLatencyMs = if (res.success) res.latencyMs else null,
                        lastTestMessage = msg
                    )
                    val list = _aiProfiles.value.toMutableList().apply { set(existingIdx, updated) }
                    persistAiProfiles(list, _activeAiProfileId.value)
                }
            }
        }
    }

    fun testSingleSavedProfile(profileId: String) {
        val target = _aiProfiles.value.firstOrNull { it.id == profileId } ?: return
        if (profileId in _testingProfileIds.value) return
        viewModelScope.launch {
            _testingProfileIds.value = _testingProfileIds.value + profileId
            val res = AiSleepClient.testConnection(target)
            val msg = if (res.success) {
                "连通正常 · ${res.latencyMs}ms"
            } else {
                res.content
            }
            val list = _aiProfiles.value.map { item ->
                if (item.id == profileId) {
                    item.copy(
                        lastTestSuccess = res.success,
                        lastLatencyMs = if (res.success) res.latencyMs else null,
                        lastTestMessage = msg
                    )
                } else item
            }
            persistAiProfiles(list, _activeAiProfileId.value)
            _testingProfileIds.value = _testingProfileIds.value - profileId
            _snackbarMessage.value = if (res.success) {
                "「${target.name}」连接成功（延迟 ${res.latencyMs}ms）"
            } else {
                "「${target.name}」测试失败：${res.content.lineSequence().firstOrNull().orEmpty()}"
            }
        }
    }

    fun testAllSavedProfiles() {
        val listSnapshot = _aiProfiles.value
        if (listSnapshot.isEmpty()) {
            _snackbarMessage.value = "请先新增至少一个 AI 模型配置"
            return
        }
        if (_aiBatchTesting.value) return
        viewModelScope.launch {
            _aiBatchTesting.value = true
            var okCount = 0
            for (profile in listSnapshot) {
                _testingProfileIds.value = _testingProfileIds.value + profile.id
                val res = AiSleepClient.testConnection(profile)
                if (res.success) okCount++
                val msg = if (res.success) "连通正常 · ${res.latencyMs}ms" else res.content
                val updated = _aiProfiles.value.map { item ->
                    if (item.id == profile.id) {
                        item.copy(
                            lastTestSuccess = res.success,
                            lastLatencyMs = if (res.success) res.latencyMs else null,
                            lastTestMessage = msg
                        )
                    } else item
                }
                persistAiProfiles(updated, _activeAiProfileId.value)
                _testingProfileIds.value = _testingProfileIds.value - profile.id
            }
            _aiBatchTesting.value = false
            _snackbarMessage.value = "全部测试完成：$okCount / ${listSnapshot.size} 个模型连通正常"
        }
    }

    fun generateAiReport(preview: AiSleepClient.Preview) {
        val baby = activeBaby.value ?: return
        val profile = preview.profile
        if (baby.id != preview.babyId || activeAiProfile.value != profile || _aiReportLoading.value) return
        val rangeDays = preview.days
        viewModelScope.launch {
            _aiReportLoading.value = true
            val res = try { AiSleepClient.generateSleepReport(preview) }
                finally { _aiReportLoading.value = false }
            if (res.success) {
                repository.saveAiReport(
                    AiReportRecord(
                        babyId = baby.id,
                        rangeDays = rangeDays,
                        modelName = "${profile.name} (${profile.modelName})",
                        content = "### ${preview.question}\n\n${res.content}"
                    )
                )
                // 顺便刷新该模型连通成功状态
                val updated = _aiProfiles.value.map { item ->
                    if (item.id == profile.id) {
                        item.copy(
                            lastTestSuccess = true,
                            lastLatencyMs = res.latencyMs,
                            lastTestMessage = "报告生成成功"
                        )
                    } else item
                }
                persistAiProfiles(updated, _activeAiProfileId.value)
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

    // ==================== 睡前与早晨提醒 ====================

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

    // ==================== 周报长图分享 ====================

    fun exportWeeklyReportImage(onReady: (ReportExportResult) -> Unit) {
        val baby = activeBaby.value ?: return
        val recs = CareLogic.window(allRecords.value.filter { it.babyId == baby.id }, LocalDate.now().minusDays(1), 7)
        val curAnalysis = SleepAnalyzer.analyze(recs, baby.ageInMonths())
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                SleepReportShareGenerator.generateAndSave(
                    context = appContext,
                    baby = baby.copy(name = "宝宝"),
                    records = recs,
                    analysis = curAnalysis,
                    aiSummarySnippet = null
                )
            }
            if (result.savedToGallery) {
                _snackbarMessage.value = "周报长图已保存到相册（Pictures/LittleStarSleep）"
            }
            onReady(result)
        }
    }

    // ==================== JSON 完整备份与恢复 ====================

    suspend fun buildFullBackupJson(): String = withContext(Dispatchers.IO) {
        val babies = repository.getAllBabiesOnce()
        val payload = FullBackupPayload(
            babies = babies,
            plans = babies.mapNotNull { baby -> SleepPlan.read(appContext, baby)?.let { baby.id to it.encode() } }.toMap(),
            records = repository.getAllRecordsGlobalOnce(),
            aiReports = repository.getAllAiReportsGlobalOnce(),
            ritualSteps = _ritualSteps.value,
            themeMode = _themeMode.value,
            ultraDarkNight = _ultraDarkNight.value,
            bedtimeReminder = _bedtimeReminder.value,
            morningReminder = _morningReminder.value
        )
        FullBackupCodec.encode(payload)
    }

    fun previewImport(raw: String, csv: Boolean) {
        val active = activeBaby.value ?: return
        if (locked()) return postMessage("该家庭成员仅可查看")
        viewModelScope.launch {
            try {
                pendingImport.value = withContext(Dispatchers.IO) {
                    val payload = if (csv) null else FullBackupCodec.decode(raw)
                    val records = payload?.records ?: parseCsv(raw, active.id)
                    require(payload?.babies?.isNotEmpty() == true || records.isNotEmpty())
                    val ids = payload?.babies?.map { it.id } ?: listOf(active.id)
                    require(ids.isNotEmpty() && ids.all { it > 0 } && ids.distinct().size == ids.size)
                    require(records.all { it.babyId in ids } && payload?.aiReports.orEmpty().all { it.babyId in ids })
                    val existing = repository.getAllBabiesOnce().filter { it.id in ids }
                    require(existing.none { family.isGuest(it) || family.members(it).length() > 0 }) { "请先断开共享后导入" }
                    val keys = repository.getAllRecordsGlobalOnce().map { it.babyId to it.date }.toSet()
                    val conflicts = records.count { (it.babyId to it.date) in keys }
                    val names = payload?.babies?.joinToString { it.name } ?: active.name
                    val warning = if (payload != null) "\n同时恢复计划、报告、作息提醒与主题设置。同编号档案将替换，已有档案：${existing.joinToString { it.name }}。" else ""
                    PendingImport(if (csv) "导入睡眠表格" else "导入备份预览",
                        "宝宝：$names\n共 ${records.size} 条记录，其中 $conflicts 条与本机日期重复。$warning", records, payload)
                }
            } catch (e: Exception) {
                postMessage(e.message?.takeIf { it == "请先断开共享后导入" } ?: "未识别到有效的睡眠记录，请检查文件内容")
            }
        }
    }

    fun confirmImport(overwrite: Boolean) {
        val plan = pendingImport.value ?: return
        pendingImport.value = null
        viewModelScope.launch {
            try {
                val payload = plan.backup
                val count = database.withTransaction {
                    val current = repository.getAllBabiesOnce()
                    val targets = plan.records.map { it.babyId }.toSet() + payload?.babies.orEmpty().map { it.id }
                    require(current.filter { it.id in targets }.none { family.isGuest(it) || family.members(it).length() > 0 })
                    if (payload != null) repository.insertBabies(payload.babies)
                    val rows = plan.records.filter { overwrite || repository.getRecord(it.babyId, it.date) == null }
                    repository.saveRecords(rows)
                    if (payload != null && payload.aiReports.isNotEmpty()) {
                        val existing = repository.getAllAiReportsGlobalOnce().map { it.babyId to it.createdAt }.toSet()
                        repository.saveAiReports(payload.aiReports.filterNot { (it.babyId to it.createdAt) in existing })
                    }
                    rows.size
                }
                if (payload == null) {
                    selectDate(_editorState.value.selectedDate)
                    SleepWidgetProvider.updateAllWidgetsAsync(appContext)
                    postMessage("已导入 $count 条记录")
                    return@launch
                }
                payload.babies.forEach { baby ->
                    SleepPlan.decode(payload.plans[baby.id])?.let { SleepPlan.save(appContext, baby, it) }
                }
                if (payload.ritualSteps.isNotEmpty()) {
                    _ritualSteps.value = payload.ritualSteps
                    AppPreferences.setRitualSteps(appContext, payload.ritualSteps)
                }
                setThemeMode(payload.themeMode)
                setUltraDarkNight(payload.ultraDarkNight)
                updateBedtimeReminder { payload.bedtimeReminder }
                updateMorningReminder { payload.morningReminder }

                val activeId = payload.babies.firstOrNull()?.id ?: _activeBabyId.value
                _activeBabyId.value = activeId
                AppPreferences.setActiveBabyId(appContext, activeId)
                selectDate(TimeUtils.currentSleepTargetDate())
                SleepWidgetProvider.updateAllWidgetsAsync(appContext)
                _snackbarMessage.value = "完整备份恢复成功：${payload.babies.size} 个宝宝、$count 条睡眠记录、${payload.aiReports.size} 份 AI 报告"
            } catch (e: Exception) {
                _snackbarMessage.value = "恢复失败：${e.localizedMessage ?: "备份文件格式无效"}"
            }
        }
    }

    // ==================== CSV 备份与兼容恢复 ====================

    fun buildCsvContent(): String {
        val header = "日期,上床时间,入睡时间,熄灯后入睡耗时(分钟),起床时间,总睡眠(分钟),起床状态,备注,白天小睡,夜醒记录,睡前标签,特殊日,状态,仪式,熄灯时间"
        val rows = allRecords.value.sortedBy { it.date }.map { r ->
            val bed = TimeUtils.formatOffsetMinutes(r.bedtimeMinutes)
            val sleep = if (r.stage in listOf("bed", "soothe")) "" else TimeUtils.formatOffsetMinutes(r.sleepTimeMinutes)
            val wake = r.wakeUpTimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: ""
            val total = r.total24hSleepMinutes?.toString() ?: r.totalNightSleepMinutes?.toString() ?: ""
            val safeNote = r.note.replace(",", "，").replace("\r", " ").replace("\n", " ")
            val special = if (r.excludeFromAnalysis) "是" else "否"
            "${r.date},$bed,$sleep,${r.sleepLatencyMinutes ?: ""},$wake,$total,${r.wakeUpStatus.label},$safeNote,${r.napsSerialized},${r.nightWakingsSerialized},${r.bedtimeTags},$special,${r.stage},${r.completedRituals.replace(",", "，")},${r.lightsOutMinutes?.let(TimeUtils::formatOffsetMinutes).orEmpty()}"
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    private fun parseCsv(rawText: String, babyId: Long): List<SleepRecord> {
            val cleaned = rawText.removePrefix("\uFEFF")
            val lines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
            val importedList = mutableListOf<SleepRecord>()
            for (i in 1 until lines.size) {
                val cols = lines[i].split(",")
                if (cols.size < 3) continue
                val dateStr = cols[0].trim()
                if (!dateRegex.matches(dateStr) || runCatching { LocalDate.parse(dateStr) }.isFailure) continue
                val bed = TimeUtils.parseClockToNightOffset(cols[1]) ?: continue
                val stage = cols.getOrNull(12)?.takeIf { it in listOf("draft","bed","soothe","nap","sleep","awake","again") } ?: "record"
                val lightsRaw = cols.getOrNull(14)?.let(TimeUtils::parseClockToNightOffset)
                val sleep = (TimeUtils.parseClockToNightOffset(cols[2]) ?: lightsRaw ?: bed).coerceAtLeast(bed)
                val lights = lightsRaw?.takeIf { it in bed..sleep }
                val wake = cols.getOrNull(4)?.takeIf { it.isNotBlank() }
                    ?.let { TimeUtils.parseClockToMorningOffset(it) }
                val statusStr = cols.getOrNull(6)?.trim() ?: ""
                val statusCode = when {
                    statusStr.contains("自然醒") || statusStr.contains("精神好") -> WakeUpStatus.REFRESHED.code
                    statusStr.contains("轻度") -> WakeUpStatus.MILD_RELUCTANCE.code
                    statusStr.contains("明显") || statusStr.contains("起床气") -> WakeUpStatus.HEAVY_RELUCTANCE.code
                    else -> WakeUpStatus.PENDING.code
                }
                val excludeFlag = cols.getOrNull(11)?.trim()?.let { it == "是" || it.equals("true", true) } ?: false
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
                        bedtimeTags = cols.getOrNull(10)?.trim() ?: "",
                        excludeFromAnalysis = excludeFlag,
                        lightsOutMinutes = lights,
                        stage = if (stage == "soothe" && lights == null) "bed" else stage,
                        completedRituals = cols.getOrNull(13).orEmpty()
                    )
                )
            }
            return importedList.distinctBy { it.date }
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
