package com.littlestar.sleep.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.ChartRange
import com.littlestar.sleep.ui.theme.ChartBedtimeLine
import com.littlestar.sleep.ui.theme.ChartLatencyFill
import com.littlestar.sleep.ui.theme.ChartRecommendLine
import com.littlestar.sleep.ui.theme.ChartSleepLine
import com.littlestar.sleep.ui.theme.StatusHeavy
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusPending
import com.littlestar.sleep.ui.theme.StatusRefreshed
import com.littlestar.sleep.ui.theme.TextSecondary
import java.time.LocalDate
import kotlin.math.abs

/**
 * 一周 / 一月 上床与入睡时间双曲线图
 *
 * 特性：
 * - Y 轴自动适配夜间时间范围（支持跨零点），以 30 分钟或 60 分钟为刻度
 * - 蓝紫折线：上床时间；暖橙折线：实际入睡时间；中间半透明阴影带直观反映「入睡等待耗时」
 * - 绿色虚线：推算的最佳上床时间参考线
 * - 底部圆点颜色反映次日起床状态（绿=自然醒、橙=轻度赖床、红=明显赖床）
 * - 支持点击任意日期节点查看当天详细数据
 */
@Composable
fun SleepTrendChart(
    records: List<SleepRecord>,
    range: ChartRange,
    recommendedBedtimeMinutes: Int?,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val dates = remember(range, today) {
        (0 until range.days).map { offset ->
            today.minusDays((range.days - 1 - offset).toLong())
        }
    }

    val recordMap = remember(records) {
        records.associateBy { it.date }
    }

    val chartSlots = remember(dates, recordMap) {
        dates.map { date ->
            val key = TimeUtils.formatDate(date)
            date to recordMap[key]
        }
    }

    val validRecords = remember(chartSlots) {
        chartSlots.mapNotNull { it.second }
    }

    var selectedIndex by remember(range, records) {
        mutableStateOf(chartSlots.indexOfLast { it.second != null }.takeIf { it >= 0 })
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // 图例
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(color = ChartBedtimeLine, label = "上床时间")
            LegendItem(color = ChartSleepLine, label = "入睡时间")
            if (recommendedBedtimeMinutes != null) {
                LegendItem(color = ChartRecommendLine, label = "推荐上床", isDashed = true)
            }
        }

        if (validRecords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "该时间段内暂无睡眠记录\n记录后将自动绘制上床与入睡趋势曲线",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
            return
        }

        // 计算 Y 轴动态范围（以 30 分钟为步长向下/向上取整，留出舒适边距）
        val allTimes = buildList {
            validRecords.forEach {
                add(it.bedtimeMinutes)
                add(it.sleepTimeMinutes)
            }
            recommendedBedtimeMinutes?.let { add(it) }
        }
        val rawMin = allTimes.min()
        val rawMax = allTimes.max()
        val minYMinutes = Math.floorDiv(rawMin - 20, 30) * 30
        val maxYMinutes = (Math.floorDiv(rawMax + 35, 30) * 30).coerceAtLeast(minYMinutes + 90)
        val ySpan = (maxYMinutes - minYMinutes).toFloat()

        val density = LocalDensity.current
        val labelPaint = remember(density) {
            Paint().apply {
                color = android.graphics.Color.parseColor("#6B7280")
                textSize = with(density) { 10.sp.toPx() }
                isAntiAlias = true
                textAlign = Paint.Align.RIGHT
            }
        }
        val xLabelPaint = remember(density) {
            Paint().apply {
                color = android.graphics.Color.parseColor("#6B7280")
                textSize = with(density) { 10.sp.toPx() }
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
            }
        }
        val recommendTextPaint = remember(density) {
            Paint().apply {
                color = android.graphics.Color.parseColor("#00796B")
                textSize = with(density) { 10.sp.toPx() }
                isAntiAlias = true
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.LEFT
            }
        }

        val leftPaddingPx = with(density) { 44.dp.toPx() }
        val rightPaddingPx = with(density) { 14.dp.toPx() }
        val topPaddingPx = with(density) { 16.dp.toPx() }
        val bottomPaddingPx = with(density) { 36.dp.toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .pointerInput(chartSlots) {
                    detectTapGestures { tapOffset ->
                        val plotWidth = size.width - leftPaddingPx - rightPaddingPx
                        if (plotWidth <= 0f) return@detectTapGestures
                        val count = chartSlots.size
                        val stepX = if (count > 1) plotWidth / (count - 1) else 0f
                        var bestIdx: Int? = null
                        var bestDist = Float.MAX_VALUE
                        chartSlots.forEachIndexed { idx, (_, rec) ->
                            if (rec != null) {
                                val x = leftPaddingPx + idx * stepX
                                val dist = abs(tapOffset.x - x)
                                if (dist < bestDist) {
                                    bestDist = dist
                                    bestIdx = idx
                                }
                            }
                        }
                        if (bestIdx != null) {
                            selectedIndex = bestIdx
                        }
                    }
                }
        ) {
            val plotWidth = size.width - leftPaddingPx - rightPaddingPx
            val plotHeight = size.height - topPaddingPx - bottomPaddingPx
            if (plotWidth <= 0f || plotHeight <= 0f) return@Canvas

            val count = chartSlots.size
            val stepX = if (count > 1) plotWidth / (count - 1) else 0f

            fun xForIndex(index: Int): Float = leftPaddingPx + index * stepX
            fun yForMinutes(minutes: Int): Float {
                // 上方表示更晚的时间，下方表示更早的时间（曲线往下走=早睡，往上翘=晚睡）
                val ratio = (minutes - minYMinutes) / ySpan
                return topPaddingPx + plotHeight * (1f - ratio)
            }

            // 1. 绘制水平网格线与 Y 轴时间刻度
            val stepMinutes = if (maxYMinutes - minYMinutes > 240) 60 else 30
            var tick = minYMinutes
            while (tick <= maxYMinutes) {
                val y = yForMinutes(tick)
                drawLine(
                    color = Color(0xFFE5E7EB),
                    start = Offset(leftPaddingPx, y),
                    end = Offset(size.width - rightPaddingPx, y),
                    strokeWidth = 1.dp.toPx()
                )
                drawContext.canvas.nativeCanvas.drawText(
                    TimeUtils.formatOffsetMinutes(tick),
                    leftPaddingPx - 6.dp.toPx(),
                    y + 3.5.dp.toPx(),
                    labelPaint
                )
                tick += stepMinutes
            }

            // 2. 绘制推算的最佳上床时间参考虚线
            if (recommendedBedtimeMinutes != null &&
                recommendedBedtimeMinutes in minYMinutes..maxYMinutes
            ) {
                val recY = yForMinutes(recommendedBedtimeMinutes)
                drawLine(
                    color = ChartRecommendLine,
                    start = Offset(leftPaddingPx, recY),
                    end = Offset(size.width - rightPaddingPx, recY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )
                drawContext.canvas.nativeCanvas.drawText(
                    "推荐上床 ${TimeUtils.formatOffsetMinutes(recommendedBedtimeMinutes)}",
                    leftPaddingPx + 4.dp.toPx(),
                    recY - 4.dp.toPx(),
                    recommendTextPaint
                )
            }

            // 3. 构建连续点集与入睡耗时阴影带
            val validPoints = chartSlots.mapIndexedNotNull { idx, (_, rec) ->
                if (rec != null) {
                    Triple(
                        idx,
                        Offset(xForIndex(idx), yForMinutes(rec.bedtimeMinutes)),
                        Offset(xForIndex(idx), yForMinutes(rec.sleepTimeMinutes))
                    )
                } else null
            }

            if (validPoints.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(validPoints.first().second.x, validPoints.first().second.y)
                    for (i in 1 until validPoints.size) {
                        lineTo(validPoints[i].second.x, validPoints[i].second.y)
                    }
                    for (i in validPoints.size - 1 downTo 0) {
                        lineTo(validPoints[i].third.x, validPoints[i].third.y)
                    }
                    close()
                }
                drawPath(path = fillPath, color = ChartLatencyFill)

                val bedPath = Path().apply {
                    moveTo(validPoints.first().second.x, validPoints.first().second.y)
                    for (i in 1 until validPoints.size) {
                        lineTo(validPoints[i].second.x, validPoints[i].second.y)
                    }
                }
                drawPath(
                    path = bedPath,
                    color = ChartBedtimeLine,
                    style = Stroke(
                        width = if (range == ChartRange.WEEK) 2.5.dp.toPx() else 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                val sleepPath = Path().apply {
                    moveTo(validPoints.first().third.x, validPoints.first().third.y)
                    for (i in 1 until validPoints.size) {
                        lineTo(validPoints[i].third.x, validPoints[i].third.y)
                    }
                }
                drawPath(
                    path = sleepPath,
                    color = ChartSleepLine,
                    style = Stroke(
                        width = if (range == ChartRange.WEEK) 2.5.dp.toPx() else 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // 4. 选中列的竖直高亮引导线
            selectedIndex?.let { selIdx ->
                if (selIdx in chartSlots.indices) {
                    val selX = xForIndex(selIdx)
                    drawLine(
                        color = Color(0x553949AB),
                        start = Offset(selX, topPaddingPx),
                        end = Offset(selX, topPaddingPx + plotHeight),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }
            }

            // 5. 绘制节点圆点 & 底部起床状态指示点
            val dotRadius = if (range == ChartRange.WEEK) 4.dp.toPx() else 2.8.dp.toPx()
            val statusDotY = topPaddingPx + plotHeight + 10.dp.toPx()

            validPoints.forEach { (idx, bedPt, sleepPt) ->
                val isSelected = idx == selectedIndex
                val r = if (isSelected) dotRadius * 1.5f else dotRadius

                drawLine(
                    color = Color(0x445C6BC0),
                    start = bedPt,
                    end = sleepPt,
                    strokeWidth = 1.dp.toPx()
                )

                drawCircle(color = Color.White, radius = r + 1.5.dp.toPx(), center = bedPt)
                drawCircle(color = ChartBedtimeLine, radius = r, center = bedPt)

                drawCircle(color = Color.White, radius = r + 1.5.dp.toPx(), center = sleepPt)
                drawCircle(color = ChartSleepLine, radius = r, center = sleepPt)

                val rec = chartSlots[idx].second
                if (rec != null) {
                    val statusColor = when (rec.wakeUpStatus) {
                        WakeUpStatus.REFRESHED -> StatusRefreshed
                        WakeUpStatus.MILD_RELUCTANCE -> StatusMild
                        WakeUpStatus.HEAVY_RELUCTANCE -> StatusHeavy
                        WakeUpStatus.PENDING -> StatusPending
                    }
                    drawCircle(
                        color = statusColor,
                        radius = if (range == ChartRange.WEEK) 3.5.dp.toPx() else 2.2.dp.toPx(),
                        center = Offset(bedPt.x, statusDotY)
                    )
                }
            }

            // 6. 绘制 X 轴日期标签
            val xLabelY = size.height - 6.dp.toPx()
            val labelInterval = if (range == ChartRange.WEEK) 1 else 5
            chartSlots.forEachIndexed { idx, (date, _) ->
                val shouldDraw = idx == 0 || idx == count - 1 || idx % labelInterval == 0
                if (shouldDraw) {
                    drawContext.canvas.nativeCanvas.drawText(
                        TimeUtils.formatShortDate(date),
                        xForIndex(idx),
                        xLabelY,
                        xLabelPaint
                    )
                }
            }
        }

        // 起床状态圆点图例说明
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("底部圆点表示次日起床状态：", fontSize = 11.sp, color = TextSecondary)
            StatusMiniDot(StatusRefreshed, "自然醒")
            Spacer(Modifier.width(8.dp))
            StatusMiniDot(StatusMild, "轻度赖床")
            Spacer(Modifier.width(8.dp))
            StatusMiniDot(StatusHeavy, "明显赖床")
        }

        // 选中日期的详情卡片
        val selectedSlot = selectedIndex?.let { chartSlots.getOrNull(it) }
        val selectedRecord = selectedSlot?.second
        if (selectedSlot != null && selectedRecord != null) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = TimeUtils.formatChineseDate(selectedSlot.first),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "上床 ${TimeUtils.formatOffsetMinutes(selectedRecord.bedtimeMinutes)}  ·  " +
                                "入睡 ${TimeUtils.formatOffsetMinutes(selectedRecord.sleepTimeMinutes)} " +
                                "(耗时${selectedRecord.sleepLatencyMinutes}分)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp
                        )
                    }
                    StatusBadge(status = selectedRecord.wakeUpStatus)
                }
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String, isDashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(if (isDashed) 16.dp else 12.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(text = label, fontSize = 12.sp, color = TextSecondary)
    }
}

@Composable
private fun StatusMiniDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(3.dp))
        Text(text = text, fontSize = 11.sp, color = TextSecondary)
    }
}

@Composable
fun StatusBadge(status: WakeUpStatus) {
    val (bg, fg) = when (status) {
        WakeUpStatus.REFRESHED -> Color(0xFFE8F5E9) to StatusRefreshed
        WakeUpStatus.MILD_RELUCTANCE -> Color(0xFFFFF3E0) to StatusMild
        WakeUpStatus.HEAVY_RELUCTANCE -> Color(0xFFFFEBEE) to StatusHeavy
        WakeUpStatus.PENDING -> Color(0xFFECEFF1) to StatusPending
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg
    ) {
        Text(
            text = status.shortLabel,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
