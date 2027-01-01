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
internal fun AdvisorTools(baby: BabyProfile, profile: AiModelProfile?, records: List<SleepRecord>,
    report: String, busy: Boolean, send: (AiSleepClient.Preview) -> Unit, configure: () -> Unit) {
    val context = LocalContext.current
    var screen by remember(baby.id) { mutableStateOf("") }
    var days by remember { mutableIntStateOf(7) }
    var question by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf(false) }
    var plan by remember(baby) { mutableStateOf(SleepPlan.read(context, baby)) }
    val today = LocalDate.now()
    val recent = CareLogic.window(records, today.minusDays(1), days).filterNot { it.excludeFromAnalysis }
    val topics = listOf("入睡耗时" to "哪些日子的入睡时间较长？有哪些值得观察的因素？",
        "夜醒规律" to "夜醒集中在哪些时段？比较夜醒次数和清醒时间。",
        "小睡影响" to "小睡时间与当晚入睡有什么关系？", "晨起状态" to "比较晨起精神状态与前一晚的记录。")
    fun ask(text: String) { question = text; screen = "ask" }
    GlassCard {
        Heading("想了解宝宝的哪些变化？")
        Entry("向睡眠顾问提问", "在发送前核对数据", R.drawable.q_robot) { ask("") }
        topics.chunked(2).forEachIndexed { i, pair ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { j, item ->
                    Surface(onClick = { ask(item.second) }, shape = RoundedCornerShape(15.dp),
                        color = LocalGlassColors.current.chipSurface, modifier = Modifier.weight(1f)) {
                        Row(Modifier.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Sticker(listOf(R.drawable.q_history, R.drawable.q_moon, R.drawable.q_nap, R.drawable.q_sun)[2*i+j], 23.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(item.first, fontSize = 13.sp, color = LocalGlassColors.current.textPrimary)
                        }
                    }
                }
            }
        }
        Action(if (busy) "报告生成中…" else "生成周报或月报", !busy) { ask("回顾这段时间的睡眠变化，给出下一周可以尝试的计划。") }
    }
    GlassCard {
        Entry("7 天睡眠改善计划", plan?.let { "已完成 ${it.done.size} / ${it.actions.size * 7} 项" }
            ?: "从睡前阅读开始，或选用最新报告的建议", R.drawable.q_book) {
            screen = if (plan == null) "create" else "plan"
        }
    }
    if (screen.isBlank()) return
    androidx.compose.ui.window.Dialog(onDismissRequest = { screen = "" },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = LocalGlassColors.current.dialogFillTop, shape = RoundedCornerShape(24.dp),
            modifier = Modifier.padding(14.dp).fillMaxWidth().fillMaxHeight(.9f)) {
            CarePage(when(screen) {
                "ask" -> "选择分析范围"; "preview" -> "发送前预览"; "progress" -> "计划前后对比"
                "create" -> "制定 7 天计划"; else -> "我的改善计划"
            }, { screen = when(screen) { "preview" -> "ask"; "progress" -> "plan"; else -> "" } }) {
                when (screen) {
                    "ask" -> {
                        OutlinedTextField(question, { question = it.take(500) }, label = { Text("你的问题") }, modifier = Modifier.fillMaxWidth())
                        ChoicePair("近 7 晚", "近 30 晚", days == 30) { days = if (it) 30 else 7 }
                        Hint("${recent.size} / $days 晚记录完整。已排除特殊日和缺少起床时间的记录。")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(tags, { tags = it }); Text("包含睡前标签")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(notes, { notes = it }); Text("包含自由备注")
                        }
                        Hint("不自动发送姓名、照片和出生日期。请检查问题、偏好和备注中是否有隐私信息。")
                        if (profile?.isConfigured == true) Action("预览发给 ${profile.name} 的内容", recent.isNotEmpty() && question.isNotBlank()) { screen = "preview" }
                        else Action("选择并配置模型") { screen = ""; configure() }
                    }
                    "preview" -> if (profile != null) {
                        val preview = remember(profile, baby, recent, tags, notes, question, days) {
                            AiSleepClient.preview(profile, baby, recent.map { it.copy(note = if (notes) it.note else "",
                                bedtimeTags = if (tags) it.bedtimeTags else "") }, days, question)
                        }
                        Heading("${profile.name} · ${profile.modelName}")
                        Hint(profile.displayHost())
                        Text(preview.system, fontSize = 13.sp)
                        HorizontalDivider()
                        Text(preview.details, fontSize = 13.sp)
                        Action("确认并发送", !busy && recent.isNotEmpty()) { screen = ""; send(preview) }
                    }
                    "create" -> {
                        var steps by remember { mutableStateOf(SleepPlan.suggested(report).joinToString("\n")) }
                        Hint("每行一项，最多三项。确认适合家庭后再开始。新计划将替换原计划。")
                        OutlinedTextField(steps, { steps = it.take(480) }, minLines = 4, modifier = Modifier.fillMaxWidth())
                        TextButton({ steps = "睡前一起读一本绘本\n记录上床和入睡时间" }) { Text("使用睡前阅读计划") }
                        val items = steps.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        Action("从今天开始", items.size in 1..3 && items.all { it.length <= 160 }) {
                            plan = SleepPlan(today, items)
                            SleepPlan.save(context, baby, plan)
                            screen = "plan"
                        }
                    }
                    "plan" -> plan?.let { current ->
                        val elapsed = java.time.temporal.ChronoUnit.DAYS.between(current.start, today).toInt()
                        var day by remember { mutableIntStateOf(elapsed.coerceIn(0,6)) }
                        Heading("${current.start} 至 ${current.start.plusDays(6)}")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(7) { d ->
                                val checked = current.actions.indices.all { "$d-$it" in current.done }
                                FilterChip(day == d, { day = d }, { Text(if (checked) "✓ ${d+1}" else "${d+1}") }, enabled = d <= elapsed)
                            }
                        }
                        Hint("第 ${day+1} 天  ·  ${current.start.plusDays(day.toLong())}")
                        current.actions.forEachIndexed { i, step ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox("$day-$i" in current.done, {
                                    plan = current.toggle(day, i)
                                    SleepPlan.save(context, baby, plan)
                                }, enabled = day <= elapsed)
                                Text(step, fontSize = 14.sp)
                            }
                        }
                        Action("查看前后对比") { screen = "progress" }
                        TextButton({ screen = "create" }) { Text("根据最新报告新建计划") }
                    }
                    "progress" -> plan?.let { current ->
                        val before = CareLogic.window(records, current.start.minusDays(1), 7)
                        val after = CareLogic.window(records, current.start.plusDays(6), 7).filter { it.date < today.toString() }
                        Heading("计划前 7 晚  →  计划期间")
                        Hint("有效记录 ${before.size} 晚  →  ${after.size} 晚")
                        listOf<Pair<String,(SleepRecord)->Int?>>("夜间睡眠" to { it.totalNightSleepMinutes },
                            "入睡耗时" to { it.sleepLatencyMinutes }, "夜醒时长" to { it.awakeMinutes }).forEach { (title, metric) ->
                            GlassCard { Heading(title); Text("${duration(before.meanMinutes(metric))}  →  ${duration(after.meanMinutes(metric))}") }
                        }
                        Hint("打卡 ${current.done.size} / ${current.actions.size * 7} 项。只统计完成的夜晚，变化不代表因果关系。")
                    }
                }
            }
        }
    }
}
