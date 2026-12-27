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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.littlestar.sleep.ui.components.SleepTrendChart
import com.littlestar.sleep.ui.theme.ChartBedtimeLine
import com.littlestar.sleep.ui.theme.ChartRecommendLine
import com.littlestar.sleep.ui.theme.ChartSleepLine
import com.littlestar.sleep.ui.theme.LocalGlassColors
import com.littlestar.sleep.ui.theme.StatusHeavy
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusRefreshed
import kotlin.math.abs

@Composable
fun TrendAnalysisScreen(
    activeBaby: BabyProfile?,
    records: List<SleepRecord>,
    chartRange: ChartRange,
    analysis: OptimalSleepAnalysis,
    onRangeChange: (ChartRange) -> Unit,
    onShareWeeklyReport: () -> Unit
) {
    val glass = LocalGlassColors.current
    val benchmark = SleepBenchmark.forAgeMonths(activeBaby?.ageInMonths())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. 一周 / 一月 双曲线图 + [H] 一键分享周报长图
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("上床与入睡曲线", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChartRange.entries.forEach { range ->
                        FilterChip(
                            selected = chartRange == range,
                            onClick = { onRangeChange(range) },
                            label = { Text(if (range == ChartRange.WEEK) "一周" else "一月", fontSize = 12.sp) }
                        )
                    }
                }
            }
            Text(
                text = "曲线越靠下表示越早入睡；两线间阴影越窄说明入睡越快",
                fontSize = 12.sp,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(10.dp))
            SleepTrendChart(
                records = records,
                range = chartRange,
                recommendedBedtimeMinutes = analysis.recommendedBedtimeMinutes
            )
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(
                onClick = onShareWeeklyReport,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("一键生成「睡眠周报长图」保存并分享", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // 2. [C] 按月龄/岁数匹配科学睡眠基准 (AASM)
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatPill("24h 日均总睡", analysis.avgTotal24hSleepMinutes?.let { TimeUtils.formatDuration(it) } ?: "--")
                StatPill("夜间日均", analysis.avgNightSleepMinutes?.let { TimeUtils.formatDuration(it) } ?: "--")
                StatPill("日均夜醒", analysis.avgNightWakings?.let { String.format("%.1f次", it) } ?: "--")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "推荐白天小睡节奏：${benchmark.recommendedNapText}",
                fontSize = 12.sp,
                color = glass.textSecondary
            )
        }

        // 3. 白天小睡联合分析
        GlassCard {
            Text("白天小睡 vs 晚上入睡分析", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(Modifier.height(10.dp))
            val nap = analysis.napAnalysis
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatPill("记录小睡天数", "${nap.daysWithNaps}天")
                StatPill("小睡日均时长", nap.avgNapMinutesOnNapDays?.let { TimeUtils.formatDuration(it) } ?: "--")
                StatPill("长午睡入睡耗时", nap.avgLatencyWithLongNap?.let { "${it}分" } ?: "--")
                StatPill("短/无午睡耗时", nap.avgLatencyWithShortNap?.let { "${it}分" } ?: "--")
            }
            if (nap.lateNapEndWarning != null) {
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = glass.mildBg, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "提示：${nap.lateNapEndWarning}",
                        fontSize = 12.sp,
                        color = StatusMild,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // 4. [D] 工作日 vs 周末作息对比（防“周一赖床”）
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
                        Text(
                            text = "自然醒率 ${ww.weekdayRefreshedRate?.let { "$it%" } ?: "--"}",
                            fontSize = 12.sp,
                            color = StatusRefreshed
                        )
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
                        Text(
                            text = "自然醒率 ${ww.weekendRefreshedRate?.let { "$it%" } ?: "--"}",
                            fontSize = 12.sp,
                            color = StatusMild
                        )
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
            Text("${analysis.confidence.detail}（已有效评估 ${analysis.evaluatedRecords} 天）", fontSize = 12.sp, color = glass.textSecondary)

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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatPill("平均上床", TimeUtils.formatOffsetMinutes(analysis.avgBedtimeMinutes))
                    StatPill("平均入睡", TimeUtils.formatOffsetMinutes(analysis.avgSleepTimeMinutes))
                    StatPill("入睡耗时", "${analysis.avgLatencyMinutes ?: 0}分")
                    StatPill("自然醒率", analysis.refreshedRatePercent?.let { "$it%" } ?: "--", StatusRefreshed)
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
private fun StatPill(label: String, value: String, highlight: Color? = null) {
    val glass = LocalGlassColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = glass.textSecondary)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = highlight ?: glass.textPrimary
        )
    }
}
