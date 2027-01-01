package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.R
import com.littlestar.sleep.data.*
import com.littlestar.sleep.domain.*
import com.littlestar.sleep.ui.SleepViewModel
import com.littlestar.sleep.ui.components.*
import com.littlestar.sleep.ui.theme.LocalGlassColors
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
internal fun TodayScreen(vm: SleepViewModel, baby: BabyProfile, records: List<SleepRecord>,
    readOnly: Boolean, analysis: OptimalSleepAnalysis, edit: (LocalDate) -> Unit, trends: () -> Unit, history: () -> Unit) {
    var now by remember { mutableStateOf(java.time.LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = java.time.LocalDateTime.now(); delay(1000) } }
    val today = now.toLocalDate()
    val live = CareLogic.liveRecord(records, baby.id)
    val date = live?.let { LocalDate.parse(it.date) } ?: TimeUtils.currentSleepTargetDate(today, now.toLocalTime())
    val stored = records.firstOrNull { it.babyId == baby.id && it.date == date.toString() }
    val row = stored ?: CareLogic.draft(baby.id, date.toString())
    val stamp = CareLogic.offset(row.date, now)
    val minute = now.hour * 60 + now.minute
    val day = records.firstOrNull { it.babyId == baby.id && it.date == today.toString() }
    val previous = records.firstOrNull { it.babyId == baby.id && it.date == today.minusDays(1).toString() }
    val noise by vm.whiteNoiseState.collectAsState()
    val rituals by vm.ritualSteps.collectAsState()
    var page by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("待补充") }
    var note by remember { mutableStateOf("") }
    fun save(next: SleepRecord, after: String = "") {
        vm.saveCare(stored, next) { page = after }
    }
    fun checkIn(next: String) {
        try { save(CareLogic.checkInNight(row, next, stamp)) }
        catch (e: IllegalArgumentException) { vm.postMessage(e.message ?: "请核对时间") }
    }
    fun back() { page = "" }
    fun saveDayNap(change: (SleepRecord) -> SleepRecord) {
        val target = day ?: CareLogic.draft(baby.id, today.toString())
        try { vm.saveCare(day, change(target)) { back() } }
        catch (e: IllegalArgumentException) { vm.postMessage(e.message ?: "请检查小睡时间") }
    }
    when (page) {
        "napEdit" -> {
            var start by remember { mutableIntStateOf((minute - 30).coerceAtLeast(0)) }
            var end by remember { mutableIntStateOf(minute) }
            CarePage("补记小睡", ::back) {
                GlassCard {
                    Hint(TimeUtils.formatChineseDate(today))
                    TimeField("开始时间", start) { start = it }
                    TimeField("醒来时间", end) { end = it }
                    Action("保存小睡 · ${duration((end - start).coerceAtLeast(0))}", end > start) {
                        saveDayNap { CareLogic.addNap(it, start, end) }
                    }
                }
            }
            return
        }
        "morning" -> {
            var wake by remember { mutableIntStateOf(minute) }
            var status by remember { mutableStateOf(WakeUpStatus.PENDING) }
            val end = 720 + wake
            CarePage("晨起记录", ::back) {
                GlassCard {
                    Sticker(R.drawable.q_sun, 55.dp)
                    Heading("早上好，${baby.name}")
                    Hint("${date.plusDays(1)} · 昨晚 ${clock(row.sleepTimeMinutes)} 入睡")
                    TimeField("起床时间", wake) { wake = it }
                    WakeUpStatus.entries.forEach { option ->
                        Row(Modifier.fillMaxWidth().clickable { status = option }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(status == option, { status = option })
                            Text(option.label)
                        }
                    }
                    val valid = end > row.sleepTimeMinutes && end >= (row.nightWakings.lastOrNull()?.timeOffsetMinutes ?: 0)
                    val next = if (row.stage == "awake" && row.nightWakings.isNotEmpty() && valid) CareLogic.endWaking(row, end, reason) else row
                    val done = next.copy(stage = "record", wakeUpStatusCode = status.code, wakeUpTimeMinutes = end)
                    if (valid) Hint("夜睡 ${duration(done.totalNightSleepMinutes)} · 已扣除夜醒 ${done.awakeMinutes} 分钟")
                    Action("确认起床，保存记录", valid && date < today && !readOnly) { save(done) }
                    if (date >= today) Hint("次日再确认晨起。同一天结束的睡眠请记为小睡。")
                }
            }
            return
        }
        "routine" -> {
            CarePage("今晚的睡前仪式", ::back) {
                GlassCard {
                    Heading("已完成 ${rituals.count { it in row.completedRitualSet }} / ${rituals.size} 步")
                    rituals.forEach { step ->
                        val checked = step in row.completedRitualSet
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked, { on ->
                                val items = if (on) row.completedRitualSet + step else row.completedRitualSet - step
                                save(row.copy(completedRituals = SleepExtrasCodec.encodeCsvSet(items)), "routine")
                            }, enabled = !readOnly)
                            Text(step)
                        }
                    }
                    Entry("安抚白噪音", "轻触选择声音和时长", R.drawable.q_headphones) { page = "noise" }
                    Action("完成", onClick = ::back)
                }
            }
            return
        }
        "factors" -> {
            var tags by remember { mutableStateOf(row.bedtimeTagSet) }
            var special by remember { mutableStateOf(row.excludeFromAnalysis) }
            CarePage("睡前标签与备注", ::back) {
                GlassCard {
                    SleepExtrasCodec.DEFAULT_BEDTIME_TAGS.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { tag -> FilterChip(tag in tags, {
                                tags = if (tag in tags) tags - tag else tags + tag
                            }, label = { Text(tag, fontSize = 12.sp) }, modifier = Modifier.weight(1f)) }
                        }
                    }
                    OutlinedTextField(note, { note = it.take(500) }, label = { Text("今天发生了什么？") }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(special, { special = it })
                        Text("特殊日，排除在作息建议之外")
                    }
                    Action("保存", !readOnly) { save(row.copy(note = note, bedtimeTags = SleepExtrasCodec.encodeCsvSet(tags), excludeFromAnalysis = special)) }
                }
            }
            return
        }
        "noise" -> {
            CarePage("安抚白噪音", ::back) {
                GlassCard {
                    Sticker(R.drawable.q_headphones, 52.dp)
                    Heading(if (noise.isPlaying) "剩余 ${noise.remainingSeconds / 60} 分 ${noise.remainingSeconds % 60} 秒" else "选择声音")
                    WhiteNoiseType.entries.forEach { sound ->
                        val label = when(sound) { WhiteNoiseType.PINK -> "粉红噪音"; WhiteNoiseType.RAIN -> "窗外细雨"; else -> "轻柔海浪" }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(noise.type == sound, { vm.selectWhiteNoiseType(sound) })
                            Text(label)
                        }
                    }
                    Hint("播放时长（分钟）")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15,30,45,60).forEach { m ->
                            FilterChip(m == noise.durationMinutes, { vm.selectWhiteNoiseDuration(m) }, { Text("$m") })
                        }
                    }
                    Action(if (noise.isPlaying) "停止播放" else "开始播放") { vm.toggleWhiteNoise() }
                    if (noise.isPlaying) TextButton({ vm.selectWhiteNoiseDuration((noise.remainingSeconds / 60 + 15).coerceAtMost(90)) }) { Text("延长 15 分钟") }
                }
            }
            return
        }
        "log","suggest" -> {
            val log = page == "log"
            CarePage(if (log) "今日足迹" else "今晚作息参考", ::back) {
                GlassCard {
                    if (log) {
                        previous?.wakeUpTimeMinutes?.let { Heading("${clock(it)}  起床") }
                        Events(day)
                        Action("查看历史记录", onClick = history)
                    } else {
                        Heading("建议上床  ${clock(analysis.recommendedBedtimeMinutes)}")
                        Hint("参考入睡时间 ${clock(analysis.recommendedSleepTimeMinutes)} · 有效反馈 ${analysis.evaluatedRecords} 晚")
                        Hint(analysis.confidence.detail)
                        analysis.insights.take(4).forEach { Hint(it) }
                        Action("查看睡眠趋势", onClick = trends)
                    }
                }
            }
            return
        }
    }
    val stage = row.stage
    val active = live != null
    val night = active && stage != "nap"
    val elapsed = when (stage) {
        "nap" -> minute - row.bedtimeMinutes
        "bed" -> 0
        "soothe" -> stamp - (row.lightsOutMinutes ?: stamp)
        "awake" -> stamp - (row.nightWakings.lastOrNull()?.timeOffsetMinutes ?: stamp)
        else -> stamp - row.sleepTimeMinutes - row.awakeMinutes
    }.coerceAtLeast(0)
    val title = when (stage) {
        "nap" -> "正在小睡"
        "bed" -> "已上床 · 睡前时光"
        "soothe" -> "正在哄睡"
        "sleep" -> "夜间睡眠"
        "awake" -> "夜醒照护"
        "again" -> "再次入睡"
        else -> if (row.wakeUpTimeMinutes != null) "今晚已记录" else if (now.hour in 5..16) "今天也要好好睡" else "准备说晚安"
    }
    val action = when (stage) {
        "nap" -> "刚睡醒"
        "bed" -> "熄灯哄睡"
        "soothe" -> "刚睡着"
        "awake" -> "又睡着了"
        "sleep","again" -> "记一次夜醒"
        else -> if (row.stage == "record") "查看并编辑记录" else "现在上床"
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 6.dp, 16.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val dark = night || LocalGlassColors.current.isDark
        val colors = if (dark) listOf(Color(0xFF252147), Color(0xFF373363)) else listOf(Color(0xFF534C99), Color(0xFF8B7DD9))
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(colors), RoundedCornerShape(26.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(TimeUtils.formatChineseDate(date), color = Color.White, fontSize = 13.sp)
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 23.sp)
                    if (stage == "nap") Text("${TimeUtils.formatDayMinutes(row.bedtimeMinutes)} 开始", color = Color.White, fontSize = 13.sp)
                    if (stage == "bed" || stage == "soothe") {
                        Text("上床 ${clock(row.bedtimeMinutes)}" + (row.lightsOutMinutes?.let { "  ·  熄灯 ${clock(it)}" } ?: ""),
                            color = Color.White, fontSize = 13.sp)
                    }
                    if (stage == "sleep") row.sleepLatencyMinutes?.let {
                        Text("哄睡耗时 ${duration(it)}", color = Color.White, fontSize = 13.sp)
                    }
                    if (stage == "bed") {
                        Text("读完绘本再点熄灯，哄睡从那时开始计时。", color = Color.White, fontSize = 13.sp)
                    } else {
                        Text(if (active) "%02d:%02d:%02d".format(elapsed / 60, elapsed % 60, now.second)
                            else analysis.recommendedBedtimeMinutes?.let { "今晚参考上床  ${clock(it)}" } ?: "按宝宝的困倦信号安排休息",
                            color = Color.White, fontSize = if (active) 28.sp else 13.sp)
                    }
                }
                Sticker(if (stage == "nap") R.drawable.q_nap else R.drawable.q_moon, 68.dp)
            }
            if (stage == "awake") {
                Text("这次为什么醒来？", color = Color.White)
                SleepExtrasCodec.DEFAULT_WAKING_REASONS.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { choice ->
                            Surface(onClick = { reason = choice }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = if (choice == reason) .34f else .10f)) {
                                Text(choice, modifier = Modifier.padding(9.dp), color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            if (readOnly) Text("家庭共享 · 仅查看", color = Color.White)
            else Button(onClick = {
                when (stage) {
                    "nap" -> if (date != today) vm.postMessage("小睡已跨日，请撤销后按日期补记") else saveDayNap { CareLogic.finishNap(it, now) }
                    "bed" -> checkIn("soothe")
                    "soothe" -> checkIn("sleep")
                    "awake" -> if (row.nightWakings.isNotEmpty() && stamp >= row.nightWakings.last().timeOffsetMinutes)
                        save(CareLogic.endWaking(row, stamp, reason))
                    "sleep","again" -> {
                        if (stamp !in row.sleepTimeMinutes..1439) vm.postMessage("请先核对本次入睡时间")
                        else {
                            reason = "待补充"
                            save(row.copy(stage = "awake", nightWakingsSerialized = SleepExtrasCodec.encodeNightWakings(
                                row.nightWakings + NightWakingEntry(stamp, reason))))
                        }
                    }
                    "record" -> edit(date)
                    else -> checkIn("bed")
                }
            }, enabled = stage != "draft" || stamp in 0..1439, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (dark) Color(0xFFD6CBFF) else Color.White,
                    contentColor = Color(0xFF534596)), shape = RoundedCornerShape(16.dp)) { Text(action, fontWeight = FontWeight.Bold) }
            if (!readOnly && stage in listOf("awake","sleep","again")) {
                TextButton({ page = "morning" }, modifier = Modifier.fillMaxWidth()) { Text("早晨起床", color = Color.White) }
            }
            if (active && !readOnly) TextButton({
                when (stage) {
                    "nap" -> save(CareLogic.cancelNap(row))
                    "awake" -> save(row.copy(stage = "sleep", nightWakingsSerialized = SleepExtrasCodec.encodeNightWakings(row.nightWakings.dropLast(1))))
                    "again" -> if (row.nightWakings.isEmpty()) save(row.copy(stage = "sleep")) else save(row.copy(stage = "awake", nightWakingsSerialized = SleepExtrasCodec.encodeNightWakings(
                        row.nightWakings.dropLast(1) + row.nightWakings.last().copy(durationMinutes = 0))))
                    else -> save(CareLogic.undoNight(row))
                }
            }) { Text("撤销上一步", color = Color(0xFFE5DFFF)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            val napLabel = if (stage == "nap") "小睡中" else "开始小睡"
            listOf(napLabel to R.drawable.q_nap, "睡前仪式" to R.drawable.q_book, "白噪音" to R.drawable.q_headphones).forEachIndexed { index, entry ->
                Surface(enabled = index != 0 || (!readOnly && stage != "nap"), onClick = {
                    when (index) {
                        0 -> saveDayNap { CareLogic.startNap(it, records, now) }
                        1 -> page = "routine"
                        else -> page = "noise"
                    }
                }, shape = RoundedCornerShape(19.dp), color = LocalGlassColors.current.glassFillTop, modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Sticker(entry.second, 34.dp)
                        Text(entry.first, fontSize = 13.sp, color = LocalGlassColors.current.textPrimary)
                    }
                }
            }
        }
        GlassCard(onClick = trends) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Heading("睡眠小结")
                Text("›", fontSize = 20.sp)
            }
            val sleep = previous?.totalNightSleepMinutes
            val nap = day?.totalDaytimeNapMinutes ?: 0
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Box(Modifier.size(91.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val line = androidx.compose.ui.graphics.drawscope.Stroke(8.dp.toPx())
                        val total = (sleep ?: 0) + nap
                        drawCircle(Color(0x44695CBE), style = line)
                        if (total > 0) {
                            val angle = 360f * (sleep ?: 0) / total
                            drawArc(Color(0xFF8672DE), -90f, angle, false, style = line)
                            drawArc(Color(0xFF4EBBAD), angle - 90f, 360f - angle, false, style = line)
                        }
                    }
                    Text(if (sleep == null && nap == 0) "暂无" else "%dh%02d".format(((sleep ?: 0) + nap) / 60, ((sleep ?: 0) + nap) % 60), fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("昨晚夜睡  ${duration(sleep)}", fontSize = 14.sp)
                    Text("今日小睡  ${duration(nap)}", fontSize = 14.sp)
                    Hint("夜醒 ${previous?.nightWakings?.size ?: 0} 次 · 小睡 ${day?.naps?.size ?: 0} 次")
                }
            }
        }
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading("今日足迹")
                Spacer(Modifier.weight(1f))
                TextButton({ page = "log" }) { Text("查看全部 ›") }
            }
            Events(day, 2)
            if (!readOnly && stage != "nap") TextButton({ page = "napEdit" }) { Text("补记小睡") }
        }
        GlassCard {
            Entry("睡前标签与备注", row.note.take(20).ifBlank { "记录影响睡眠的小事" }, R.drawable.q_clipboard) { note = row.note; page = "factors" }
            Entry("今晚作息参考", "查看建议时间和依据", R.drawable.q_history) { page = "suggest" }
            if (!readOnly) Entry("编辑睡眠记录", "调整时间，补记夜醒、晨起状态", R.drawable.q_edit) { edit(date) }
            if (previous != null && previous.stage == "record" && previous.wakeUpTimeMinutes == null && !readOnly)
                Entry("补记昨晚起床时间", previous.date, R.drawable.q_sun) { edit(today.minusDays(1)) }
            Entry("日历与历史记录", "查询或补录其他日期", R.drawable.q_calendar, history)
        }
    }
}

@Composable
private fun Events(row: SleepRecord?, limit: Int = Int.MAX_VALUE) {
    if (row == null) { Hint("今天还没有记录"); return }
    val events = buildList<Pair<Int,String>> {
        row.naps.forEach { add(it.startMinutes to "小睡  ${it.formatRange()}  ·  ${duration(it.durationMinutes)}") }
        if (row.stage !in listOf("draft","nap")) {
            add(row.bedtimeMinutes + 720 to "上床  ${clock(row.bedtimeMinutes)}")
            row.lightsOutMinutes?.let { add(it + 720 to "熄灯哄睡  ${clock(it)}") }
            if (row.stage != "bed" && row.stage != "soothe") {
                val latency = row.sleepLatencyMinutes?.let { "  ·  哄睡 ${duration(it)}" }.orEmpty()
                add(row.sleepTimeMinutes + 720 to "入睡  ${clock(row.sleepTimeMinutes)}$latency")
            }
        }
        row.nightWakings.forEach { add(it.timeOffsetMinutes + 720 to "夜醒  ${it.formatClock()}  ·  ${it.reason}  ${it.durationMinutes}分") }
    }
    if (events.isEmpty()) Hint("暂无已完成的记录")
    events.sortedByDescending { it.first }.take(limit).forEach { Hint(it.second) }
}

@Composable
internal fun TimeField(label: String, minute: Int, update: (Int) -> Unit) {
    var show by remember { mutableStateOf(false) }
    Entry(label, TimeUtils.formatDayMinutes(minute), R.drawable.q_history) { show = true }
    if (show) WheelTimePickerDialog(label, minute / 60, minute % 60, { show = false }) { h, m ->
        update(h * 60 + m)
        show = false
    }
}
