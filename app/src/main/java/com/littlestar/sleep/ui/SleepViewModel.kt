package com.littlestar.sleep.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.littlestar.sleep.data.SampleDataGenerator
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.SleepRepository
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.SleepAnalyzer
import com.littlestar.sleep.domain.TimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class ChartRange(val days: Int, val label: String) {
    WEEK(7, "近一周 (7天)"),
    MONTH(30, "近一月 (30天)")
}

data class RecordEditorState(
    val selectedDate: LocalDate = LocalDate.now(),
    val bedtimeMinutes: Int = TimeUtils.nightClockToOffsetMinutes(20, 45),
    val sleepTimeMinutes: Int = TimeUtils.nightClockToOffsetMinutes(21, 5),
    val wakeUpTimeMinutes: Int? = null,
    val wakeUpStatus: WakeUpStatus = WakeUpStatus.PENDING,
    val note: String = "",
    val isExistingRecord: Boolean = false
)

class SleepViewModel(private val repository: SleepRepository) : ViewModel() {

    val allRecords: StateFlow<List<SleepRecord>> = repository.allRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val analysis: StateFlow<OptimalSleepAnalysis> = allRecords
        .map { SleepAnalyzer.analyze(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            SleepAnalyzer.analyze(emptyList())
        )

    /** 若昨晚已记录上床/入睡但尚未填写今早起床状态，首页顶部自动弹出快捷补填卡片 */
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

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        selectDate(LocalDate.now())
    }

    fun selectDate(date: LocalDate) {
        viewModelScope.launch {
            val dateStr = TimeUtils.formatDate(date)
            val existing = repository.getByDate(dateStr)
            if (existing != null) {
                _editorState.value = RecordEditorState(
                    selectedDate = date,
                    bedtimeMinutes = existing.bedtimeMinutes,
                    sleepTimeMinutes = existing.sleepTimeMinutes,
                    wakeUpTimeMinutes = existing.wakeUpTimeMinutes,
                    wakeUpStatus = existing.wakeUpStatus,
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
                    note = "",
                    isExistingRecord = false
                )
            }
        }
    }

    fun updateBedtime(offsetMinutes: Int) {
        val current = _editorState.value
        val adjustedSleep = if (current.sleepTimeMinutes < offsetMinutes) {
            offsetMinutes
        } else {
            current.sleepTimeMinutes
        }
        _editorState.value = current.copy(
            bedtimeMinutes = offsetMinutes,
            sleepTimeMinutes = adjustedSleep
        )
    }

    fun updateSleepTime(offsetMinutes: Int) {
        val current = _editorState.value
        val safeSleep = offsetMinutes.coerceAtLeast(current.bedtimeMinutes)
        _editorState.value = current.copy(sleepTimeMinutes = safeSleep)
    }

    fun updateWakeUpTime(offsetMinutes: Int?) {
        _editorState.value = _editorState.value.copy(wakeUpTimeMinutes = offsetMinutes)
    }

    fun updateWakeUpStatus(status: WakeUpStatus) {
        _editorState.value = _editorState.value.copy(wakeUpStatus = status)
    }

    fun updateNote(note: String) {
        _editorState.value = _editorState.value.copy(note = note)
    }

    fun saveCurrentRecord() {
        val state = _editorState.value
        viewModelScope.launch {
            val record = SleepRecord(
                date = TimeUtils.formatDate(state.selectedDate),
                bedtimeMinutes = state.bedtimeMinutes,
                sleepTimeMinutes = state.sleepTimeMinutes.coerceAtLeast(state.bedtimeMinutes),
                wakeUpTimeMinutes = state.wakeUpTimeMinutes,
                wakeUpStatusCode = state.wakeUpStatus.code,
                note = state.note.trim(),
                updatedAt = System.currentTimeMillis()
            )
            repository.saveRecord(record)
            _editorState.value = state.copy(isExistingRecord = true)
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
            _snackbarMessage.value = "已更新 ${record.date} 起床状态：${status.shortLabel}"
        }
    }

    fun deleteRecord(record: SleepRecord) {
        viewModelScope.launch {
            repository.deleteRecord(record)
            if (TimeUtils.formatDate(_editorState.value.selectedDate) == record.date) {
                selectDate(_editorState.value.selectedDate)
            }
            _snackbarMessage.value = "已删除 ${record.date} 的记录"
        }
    }

    fun setChartRange(range: ChartRange) {
        _chartRange.value = range
    }

    fun loadSampleData() {
        viewModelScope.launch {
            repository.saveAll(SampleDataGenerator.generateLast21Days())
            selectDate(_editorState.value.selectedDate)
            _snackbarMessage.value = "已导入 21 天演示数据，快去「曲线与分析」查看效果吧！"
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAll()
            selectDate(LocalDate.now())
            _snackbarMessage.value = "已清空所有记录"
        }
    }

    fun buildCsvContent(): String {
        val header = "日期,上床时间,入睡时间,入睡耗时(分钟),起床时间,总睡眠(分钟),起床状态,备注"
        val rows = allRecords.value.sortedBy { it.date }.map { r ->
            val bed = TimeUtils.formatOffsetMinutes(r.bedtimeMinutes)
            val sleep = TimeUtils.formatOffsetMinutes(r.sleepTimeMinutes)
            val wake = r.wakeUpTimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: ""
            val total = r.totalSleepMinutes?.toString() ?: ""
            val safeNote = r.note.replace(",", "，").replace("\r", " ").replace("\n", " ")
            "${r.date},$bed,$sleep,${r.sleepLatencyMinutes},$wake,$total,${r.wakeUpStatus.label},$safeNote"
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    class Factory(private val repository: SleepRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SleepViewModel(repository) as T
        }
    }
}
