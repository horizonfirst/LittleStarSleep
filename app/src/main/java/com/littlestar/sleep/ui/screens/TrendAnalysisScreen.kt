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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.littlestar.sleep.R
import com.littlestar.sleep.ui.components.Sticker
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.littlestar.sleep.domain.meanMinutes
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.SleepBenchmark
import com.littlestar.sleep.domain.SleepSufficiency
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.ChartRange
import com.littlestar.sleep.ui.components.GlassCard
import com.littlestar.sleep.ui.components.GlassSelectTile
import com.littlestar.sleep.ui.components.SleepTrendChart
import com.littlestar.sleep.ui.components.TotalSleepBarChart
import com.littlestar.sleep.ui.theme.ChartBedtimeLine
import com.littlestar.sleep.ui.theme.ChartRecommendLine
import com.littlestar.sleep.ui.theme.ChartSleepLine
import com.littlestar.sleep.ui.theme.LocalGlassColors
import com.littlestar.sleep.ui.theme.StatusHeavy
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusRefreshed
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun TrendAnalysisScreen(
    activeBaby: BabyProfile?,
    records: List<SleepRecord>,
    chartRange: ChartRange,
    chartPageOffset: Int,
    analysis: OptimalSleepAnalysis,
    onRangeChange: (ChartRange) -> Unit,
    onShiftPage: (Int) -> Unit,
    onShareWeeklyReport: () -> Unit
) {
    val glass = LocalGlassColors.current
    val benchmark = SleepBenchmark.forAgeMonths(activeBaby?.ageInMonths())
    var chartMode by remember { mutableIntStateOf(1) } // 0 = 上床入睡曲线, 1 = 24h总睡眠柱状图

    val today = LocalDate.now().minusDays(1)
    val endDate = remember(chartRange, chartPageOffset, today) {
        today.minusDays(chartPageOffset.toLong() * chartRange.days)
    }
    val startDate = remember(chartRange, endDate) {
        endDate.minusDays((chartRange.days - 1).toLong())
    }

    var review by remember { androidx.compose.runtime.mutableStateOf("") }
    if (review.isNotBlank()) {
        SleepReview(review, if (review == "睡眠周报") today else endDate, chartRange.days,
            records, activeBaby, { review = "" }, onShareWeeklyReport)
        return
    }
    val entries = com.littlestar.sleep.domain.CareLogic.window(records, endDate, chartRange.days)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. 趋势图表主卡片（支持周/月切换 + 翻页回看 + 24h 总睡眠视图切换）
        GlassCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSelectTile(
                    title = "上床入睡曲线",
                    selected = chartMode == 0,
                    onClick = { chartMode = 0 },
                    modifier = Modifier.weight(1f)
                )
                GlassSelectTile(
                    title = "24h 总睡眠时长",
                    selected = chartMode == 1,
                    onClick = { chartMode = 1 },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartRange.entries.forEach { range ->
                    GlassSelectTile(
                        title = if (range == ChartRange.WEEK) "一周视图 (7天)" else "一月视图 (30天)",
                        selected = chartRange == range,
                        onClick = { onRangeChange(range) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            // 周期翻页条（回看历史周 / 历史月）
            Surface(shape = RoundedCornerShape(12.dp), color = glass.chipSurface.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onShiftPage(1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一周期", tint = glass.textPrimary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${TimeUtils.formatShortDate(startDate)} ~ ${TimeUtils.formatShortDate(endDate)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = glass.textPrimary
                        )
                        Text(
                            text = if (chartPageOffset == 0) {
                                if (chartRange == ChartRange.WEEK) "最近 7 天" else "最近 30 天"
                            } else {
                                "前第 ${chartPageOffset} 个周期"
                            },
                            fontSize = 10.sp,
                            color = glass.textSecondary
                        )
                    }
                    IconButton(onClick = { onShiftPage(-1) }, enabled = chartPageOffset > 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一周期", tint = glass.textPrimary)
                    }
                }
            }

            Hint("已记录 ${entries.size} / ${chartRange.days} 晚 · 平均总睡 ${duration(entries.meanMinutes { it.total24hSleepMinutes })}")
            Spacer(Modifier.height(10.dp))
            if (chartMode == 0) {
                SleepTrendChart(
                records = entries,
                    range = chartRange,
                    endDate = endDate,
                    recommendedBedtimeMinutes = analysis.recommendedBedtimeMinutes
                )
            } else {
                TotalSleepBarChart(
                records = entries,
                    range = chartRange,
                    endDate = endDate,
                    benchmark = benchmark
                )
            }

        }
        GlassCard {
            Entry("24 小时时间轴", "夜睡、小睡与夜醒", R.drawable.q_history) { review = "24 小时时间轴" }
            Entry("近期作息规律", "比较工作日与周末", R.drawable.q_chart) { review = "近期作息规律" }
            Entry("睡眠周报", "近 7 晚 · 分享匿名长图", R.drawable.q_share) { review = "睡眠周报" }
            Entry("就诊记录预览", "核对后分享，不附带备注", R.drawable.q_clipboard) { review = "就诊记录预览" }
        }

        // 2. 科学睡眠基准 (AASM)
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("科学睡眠基准（AASM）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text(
                        text = "${benchmark.ageGroupLabel} · 建议 ${benchmark.minTotalMinutes / 60}~${benchmark.maxTotalMinutes / 60} 小时/天",
                        fontSize = 12.sp,
                        color = glass.textSecondary
                    )
                }
                val avg24 = analysis.avgTotal24hSleepMinutes
                if (avg24 != null) {
                    val eval = benchmark.evaluateTotalSleep(avg24)
                    val (bg, fg) = when (eval) {
                        SleepSufficiency.OPTIMAL -> glass.refreshedBg to StatusRefreshed
                        SleepSufficiency.INSUFFICIENT -> glass.heavyBg to StatusHeavy
                        SleepSufficiency.ABUNDANT -> glass.mildBg to StatusMild
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = bg) {
                        Text(
                            text = eval.label,
                            color = fg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStatCard("24h 日均总睡", analysis.avgTotal24hSleepMinutes?.let { TimeUtils.formatDuration(it) } ?: "--", Modifier.weight(1f))
                MiniStatCard("夜间日均", analysis.avgNightSleepMinutes?.let { TimeUtils.formatDuration(it) } ?: "--", Modifier.weight(1f))
                MiniStatCard("日均夜醒", analysis.avgNightWakings?.let { String.format("%.1f次", it) } ?: "--", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text("推荐白天小睡节奏：${benchmark.recommendedNapText}", fontSize = 12.sp, color = glass.textSecondary)
        }

        // 3. 白天小睡联合分析（2×2 网格）
        GlassCard {
            Text("白天小睡 vs 晚上入睡分析", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(Modifier.height(10.dp))
            val nap = analysis.napAnalysis
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStatCard("记录小睡天数", "${nap.daysWithNaps} 天", Modifier.weight(1f))
                    MiniStatCard("小睡日均时长", nap.avgNapMinutesOnNapDays?.let { TimeUtils.formatDuration(it) } ?: "--", Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStatCard("长午睡(>90分)耗时", nap.avgLatencyWithLongNap?.let { "${it} 分钟" } ?: "--", Modifier.weight(1f))
                    MiniStatCard("短/无午睡耗时", nap.avgLatencyWithShortNap?.let { "${it} 分钟" } ?: "--", Modifier.weight(1f))
                }
            }
            if (nap.lateNapEndWarning != null) {
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = glass.mildBg, modifier = Modifier.fillMaxWidth()) {
                    Text("提示：${nap.lateNapEndWarning}", fontSize = 12.sp, color = StatusMild, modifier = Modifier.padding(10.dp))
                }
            }
        }

        // 4. 工作日 vs 周末作息对比
        GlassCard {
            val ww = analysis.weekdayWeekend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("工作日 vs 周末作息对比", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                if (ww.socialJetlagMinutes != null) {
                    val shift = ww.socialJetlagMinutes
                    val isRisk = abs(shift) >= 30
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isRisk) glass.mildBg else glass.refreshedBg
                    ) {
                        Text(
                            text = if (shift >= 0) "周末晚睡 ${shift}分" else "周末早睡 ${abs(shift)}分",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isRisk) StatusMild else StatusRefreshed,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = glass.chipSurface, modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("工作日（${ww.weekdayCount}天）", fontSize = 12.sp, color = glass.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = ww.weekdayAvgSleepMinutes?.let { "入睡 ${TimeUtils.formatOffsetMinutes(it)}" } ?: "暂无",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = glass.textPrimary
                        )
                        Text("自然醒率 ${ww.weekdayRefreshedRate?.let { "$it%" } ?: "--"}", fontSize = 12.sp, color = StatusRefreshed)
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = glass.chipSurface, modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("周末（${ww.weekendCount}天）", fontSize = 12.sp, color = glass.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = ww.weekendAvgSleepMinutes?.let { "入睡 ${TimeUtils.formatOffsetMinutes(it)}" } ?: "暂无",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = glass.textPrimary
                        )
                        Text("自然醒率 ${ww.weekendRefreshedRate?.let { "$it%" } ?: "--"}", fontSize = 12.sp, color = StatusMild)
                    }
                }
            }
        }

        // 5. 智能推算最佳时间总览
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("最佳作息本地推算", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Surface(shape = RoundedCornerShape(16.dp), color = glass.chipSurface) {
                    Text(
                        text = analysis.confidence.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (analysis.evaluatedRecords / 14f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = ChartRecommendLine
            )
            Spacer(Modifier.height(4.dp))
            val specialHint = if (analysis.excludedSpecialDays > 0) " · 已排除 ${analysis.excludedSpecialDays} 天特殊日" else ""
            Text("${analysis.confidence.detail}（已评估 ${analysis.evaluatedRecords} 天$specialHint）", fontSize = 12.sp, color = glass.textSecondary)

            if (analysis.recommendedBedtimeMinutes != null && analysis.recommendedSleepTimeMinutes != null) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricBox("推算最佳上床", TimeUtils.formatOffsetMinutes(analysis.recommendedBedtimeMinutes), ChartBedtimeLine, Modifier.weight(1f))
                    MetricBox("推算最佳入睡", TimeUtils.formatOffsetMinutes(analysis.recommendedSleepTimeMinutes), ChartSleepLine, Modifier.weight(1f))
                }
            }

            if (analysis.avgBedtimeMinutes != null && analysis.avgSleepTimeMinutes != null) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = glass.glassBorder)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStatCard("平均上床", TimeUtils.formatOffsetMinutes(analysis.avgBedtimeMinutes), Modifier.weight(1f))
                        MiniStatCard("平均入睡", TimeUtils.formatOffsetMinutes(analysis.avgSleepTimeMinutes), Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStatCard("平均入睡耗时", "${analysis.avgLatencyMinutes ?: 0} 分钟", Modifier.weight(1f))
                        MiniStatCard("自然醒比例", analysis.refreshedRatePercent?.let { "$it%" } ?: "--", Modifier.weight(1f), StatusRefreshed)
                    }
                }
            }
        }

        // 6. 规律解读列表
        GlassCard {
            Text("作息规律解读", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                analysis.insights.forEachIndexed { idx, txt ->
                    Surface(shape = RoundedCornerShape(12.dp), color = glass.chipSurface, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${idx + 1}. $txt",
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = glass.textPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MetricBox(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val glass = LocalGlassColors.current
    Surface(shape = RoundedCornerShape(16.dp), color = accent.copy(alpha = 0.14f), modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 12.sp, color = glass.textSecondary)
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

@Composable
private fun MiniStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Color? = null
) {
    val glass = LocalGlassColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = glass.chipSurface.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 11.sp, color = glass.textSecondary, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = highlight ?: glass.textPrimary,
                maxLines = 1
            )
        }
    }
}
