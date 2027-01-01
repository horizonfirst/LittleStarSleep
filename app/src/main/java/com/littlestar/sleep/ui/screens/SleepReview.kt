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

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

@Composable
internal fun Timeline(row: SleepRecord) {
    val night = Color(0xFF8779DD)
    val nap = Color(0xFF39AF9D)
    val awake = Color(0xFFED9864)
    Canvas(Modifier.fillMaxWidth().height(20.dp)) {
        val px = size.width / 1440f
        fun segment(start: Int, end: Int, color: Color) {
            if (end <= start) return
            drawRect(color, Offset(start * px, 0f), Size((end - start) * px, size.height))
        }
        drawRect(Color(0x256D7196))
        row.naps.forEach {
            val a = (it.startMinutes + 720) % 1440
            val b = a + it.durationMinutes
            segment(a, b.coerceAtMost(1440), nap)
            if (b > 1440) segment(0, b - 1440, nap)
        }
        row.wakeUpTimeMinutes?.let { end ->
            segment(row.sleepTimeMinutes, end.coerceAtMost(1440), night)
            row.nightWakings.forEach {
                segment(it.timeOffsetMinutes, minOf(end, it.timeOffsetMinutes + maxOf(3, it.durationMinutes)), awake)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("12时","18时","0时","6时","12时").forEach { Text(it, fontSize = 10.sp, color = LocalGlassColors.current.textSecondary) }
    }
}

@Composable
internal fun SleepReview(kind: String, end: LocalDate, days: Int, records: List<SleepRecord>, baby: BabyProfile?,
                         back: () -> Unit, share: () -> Unit) {
    val context = LocalContext.current
    val span = if (kind == "睡眠周报") 7 else days
    val rows = CareLogic.window(records, end, span)
    var anonymous by remember { mutableStateOf(true) }
    val first = end.minusDays(span - 1L)
    val valid = rows.filterNot { it.excludeFromAnalysis }
    val stats = SleepAnalyzer.analyze(valid, baby?.ageInMonths(), end)
    CarePage(kind, back) {
        GlassCard {
            Heading("$first 至 $end")
            Hint("完整记录 ${rows.size} / $span 晚 · 其中特殊日 ${rows.size - valid.size} 晚")
            if (kind != "24 小时时间轴") {
                Text("平均夜眠  ${duration(rows.meanMinutes { it.totalNightSleepMinutes })}")
                Text("平均哄睡耗时  ${duration(rows.meanMinutes { it.sleepLatencyMinutes })}")
                Text("平均已记夜醒时长  ${duration(rows.meanMinutes { it.awakeMinutes })}")
            } else Hint("紫色夜睡 · 绿色小睡 · 橙色夜醒。以中午为起点，上午小睡显示在右侧。")
        }
        if (kind == "近期作息规律" || kind == "睡眠周报") {
            GlassCard {
                Heading("睡眠节律")
                Hint("平均上床 ${clock(stats.avgBedtimeMinutes)} · 平均熄灯 ${clock(valid.meanMinutes { it.lightsOutMinutes })} · 平均入睡 ${clock(stats.avgSleepTimeMinutes)}")
                Hint("工作日 ${clock(stats.weekdayWeekend.weekdayAvgSleepMinutes)} · 周末 ${clock(stats.weekdayWeekend.weekendAvgSleepMinutes)}")
                stats.insights.take(4).forEach { Hint(it) }
                Hint(stats.confidence.detail)
            }
            if (kind == "睡眠周报") Action("分享匿名周报长图", rows.isNotEmpty(), share)
        } else if (kind == "就诊记录预览") {
            val text = buildString {
                appendLine("${if (anonymous) "宝宝" else baby?.name} · ${baby?.formatAgeLabel()} · 作息记录")
                appendLine("$first 至 $end，完整记录 ${rows.size} 晚")
                rows.forEach {
                    appendLine("${it.date} 上床 ${clock(it.bedtimeMinutes)}  熄灯 ${clock(it.lightsOutMinutes)}  入睡 ${clock(it.sleepTimeMinutes)}  起床 ${clock(it.wakeUpTimeMinutes)}")
                    appendLine("夜睡 ${duration(it.totalNightSleepMinutes)}  夜醒 ${it.nightWakings.size} 次/${it.awakeMinutes} 分  小睡 ${it.totalDaytimeNapMinutes} 分  ${it.wakeUpStatus.shortLabel}")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(anonymous, { anonymous = it }); Text("隐藏昵称，不附加备注") }
            GlassCard { Text(text, fontSize = 14.sp) }
            Action("分享以上文字", rows.isNotEmpty()) {
                val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                context.startActivity(Intent.createChooser(intent, "分享作息记录"))
            }
        } else {
            repeat(span) { index ->
                val date = end.minusDays(index.toLong()).toString()
                val r = records.firstOrNull { it.date == date }
                GlassCard {
                    Heading(date)
                    if (r == null) Hint("未记录") else {
                        Timeline(r)
                        Hint("夜睡 ${duration(r.totalNightSleepMinutes)} · 小睡 ${duration(r.totalDaytimeNapMinutes)} · 夜醒 ${r.nightWakings.size} 次")
                    }
                }
            }
        }
    }
}
