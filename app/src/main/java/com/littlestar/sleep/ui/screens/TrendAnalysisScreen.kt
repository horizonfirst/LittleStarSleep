package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.ChartRange
import com.littlestar.sleep.ui.components.SleepTrendChart
import com.littlestar.sleep.ui.theme.ChartBedtimeLine
import com.littlestar.sleep.ui.theme.ChartRecommendLine
import com.littlestar.sleep.ui.theme.ChartSleepLine
import com.littlestar.sleep.ui.theme.StatusRefreshed
import com.littlestar.sleep.ui.theme.TextSecondary

@Composable
fun TrendAnalysisScreen(
    records: List<SleepRecord>,
    chartRange: ChartRange,
    analysis: OptimalSleepAnalysis,
    onRangeChange: (ChartRange) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 曲线图卡片（一周 / 一月）
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "上床与入睡时间曲线",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChartRange.entries.forEach { range ->
                            FilterChip(
                                selected = chartRange == range,
                                onClick = { onRangeChange(range) },
                                label = {
                                    Text(
                                        text = if (range == ChartRange.WEEK) "一周" else "一月",
                                        fontSize = 12.sp
                                    )
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "曲线越靠下表示越早入睡；两线之间的阴影越窄，说明上床后入睡越快（点击节点可看当日详情）",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                SleepTrendChart(
                    records = records,
                    range = chartRange,
                    recommendedBedtimeMinutes = analysis.recommendedBedtimeMinutes
                )
            }
        }

        // 2. 智能推算最佳时间卡片
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "最佳作息智能推算",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = analysis.confidence.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val progress = (analysis.evaluatedRecords / 14f).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = ChartRecommendLine
                    )
                    Text(
                        text = "${analysis.confidence.detail}（已有效评估 ${analysis.evaluatedRecords} 天）",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }

                if (analysis.recommendedBedtimeMinutes != null &&
                    analysis.recommendedSleepTimeMinutes != null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricBox(
                            title = "推算最佳上床",
                            value = TimeUtils.formatOffsetMinutes(analysis.recommendedBedtimeMinutes),
                            accent = ChartBedtimeLine,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBox(
                            title = "推算最佳入睡",
                            value = TimeUtils.formatOffsetMinutes(analysis.recommendedSleepTimeMinutes),
                            accent = ChartSleepLine,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (analysis.avgBedtimeMinutes != null && analysis.avgSleepTimeMinutes != null) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SmallStat("平均上床", TimeUtils.formatOffsetMinutes(analysis.avgBedtimeMinutes))
                        SmallStat("平均入睡", TimeUtils.formatOffsetMinutes(analysis.avgSleepTimeMinutes))
                        SmallStat("入睡耗时", "${analysis.avgLatencyMinutes ?: 0}分")
                        SmallStat(
                            "自然醒率",
                            analysis.refreshedRatePercent?.let { "$it%" } ?: "--",
                            highlightColor = StatusRefreshed
                        )
                    }
                }
            }
        }

        // 3. 规律解读与行动建议卡片
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "作息规律解读",
                    style = MaterialTheme.typography.titleMedium
                )
                analysis.insights.forEachIndexed { idx, insight ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${idx + 1}. $insight",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MetricBox(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.1f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = title, fontSize = 12.sp, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun SmallStat(
    label: String,
    value: String,
    highlightColor: Color? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontSize = 11.sp, color = TextSecondary)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
