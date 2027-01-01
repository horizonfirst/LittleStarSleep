package com.littlestar.sleep.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.littlestar.sleep.domain.AgeSleepBenchmark
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.ui.ChartRange
import com.littlestar.sleep.ui.theme.ChartBedtimeLine
import com.littlestar.sleep.ui.theme.ChartNapBar
import com.littlestar.sleep.ui.theme.ChartRecommendLine
import com.littlestar.sleep.ui.theme.ChartSleepLine
import com.littlestar.sleep.ui.theme.LocalGlassColors
import com.littlestar.sleep.ui.theme.StatusHeavy
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusPending
import com.littlestar.sleep.ui.theme.StatusRefreshed
import java.time.LocalDate
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTrendChart(
    records: List<SleepRecord>,
    range: ChartRange,
    endDate: LocalDate,
    recommendedBedtimeMinutes: Int?,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    val dates = remember(range, endDate) {
        (0 until range.days).map { offset ->
            endDate.minusDays((range.days - 1 - offset).toLong())
        }
    }

    val recordMap = remember(records) { records.associateBy { it.date } }
    val chartSlots = remember(dates, recordMap) {
        dates.map { date -> date to recordMap[TimeUtils.formatDate(date)] }
    }
    val validRecords = remember(chartSlots) { chartSlots.mapNotNull { it.second } }

    var selectedIndex by remember(range, endDate, records) {
        mutableStateOf(chartSlots.indexOfLast { it.second != null }.takeIf { it >= 0 })
    }

    val lightsColor = if (glass.isDark) Color(0xFFFFD788) else Color(0xFFB5740A)
    Column(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LegendItem(color = ChartBedtimeLine, label = "上床")
            LegendItem(color = lightsColor, label = "熄灯")
            LegendItem(color = ChartSleepLine, label = "入睡")
            if (recommendedBedtimeMinutes != null) {
                LegendItem(color = ChartRecommendLine, label = "推荐上床", isDashed = true)
            }
        }

        if (validRecords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.chipSurface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "该周期内暂无睡眠记录\n记录后将自动绘制上床与入睡曲线",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
            return
        }

        val allTimes = buildList {
            validRecords.forEach {
                add(it.bedtimeMinutes)
                add(it.sleepTimeMinutes)
            }
            recommendedBedtimeMinutes?.let { add(it) }
        }
        val minYMinutes = Math.floorDiv(allTimes.min() - 20, 30) * 30
        val maxYMinutes = (Math.floorDiv(allTimes.max() + 35, 30) * 30).coerceAtLeast(minYMinutes + 90)
        val ySpan = (maxYMinutes - minYMinutes).toFloat()

        val density = LocalDensity.current
        val axisHex = if (glass.isDark) "#9CA3C4" else "#64748B"
        val gridColor = if (glass.isDark) Color(0x28FFFFFF) else Color(0x266366F1)

        val labelPaint = remember(density, axisHex) {
            Paint().apply {
                color = android.graphics.Color.parseColor(axisHex)
                textSize = with(density) { 10.sp.toPx() }
                isAntiAlias = true
                textAlign = Paint.Align.RIGHT
            }
        }
        val xLabelPaint = remember(density, axisHex) {
            Paint().apply {
                color = android.graphics.Color.parseColor(axisHex)
                textSize = with(density) { 10.sp.toPx() }
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
            }
        }
        val recommendTextPaint = remember(density) {
            Paint().apply {
                color = android.graphics.Color.parseColor("#10B981")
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
                                val dist = abs(tapOffset.x - (leftPaddingPx + idx * stepX))
                                if (dist < bestDist) {
                                    bestDist = dist
                                    bestIdx = idx
                                }
                            }
                        }
                        if (bestIdx != null) selectedIndex = bestIdx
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
                val ratio = (minutes - minYMinutes) / ySpan
                return topPaddingPx + plotHeight * (1f - ratio)
            }

            val stepMinutes = if (maxYMinutes - minYMinutes > 240) 60 else 30
            var tick = minYMinutes
            while (tick <= maxYMinutes) {
                val y = yForMinutes(tick)
                drawLine(
                    color = gridColor,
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

            val validPoints = chartSlots.mapIndexedNotNull { idx, (_, rec) ->
                rec?.let {
                    Triple(
                        idx,
                        Offset(xForIndex(idx), yForMinutes(it.bedtimeMinutes)),
                        Offset(xForIndex(idx), yForMinutes(it.sleepTimeMinutes))
                    )
                }
            }

            if (validPoints.size >= 2) {
                val bedPath = Path().apply {
                    moveTo(validPoints.first().second.x, validPoints.first().second.y)
                    for (i in 1 until validPoints.size) lineTo(validPoints[i].second.x, validPoints[i].second.y)
                }
                drawPath(
                    path = bedPath,
                    color = ChartBedtimeLine,
                    style = Stroke(
                        width = if (range == ChartRange.WEEK) 2.8.dp.toPx() else 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                val sleepPath = Path().apply {
                    moveTo(validPoints.first().third.x, validPoints.first().third.y)
                    for (i in 1 until validPoints.size) lineTo(validPoints[i].third.x, validPoints[i].third.y)
                }
                drawPath(
                    path = sleepPath,
                    color = ChartSleepLine,
                    style = Stroke(
                        width = if (range == ChartRange.WEEK) 2.8.dp.toPx() else 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // 只连接相邻且都记录了熄灯时间的日期。
            var previousLights: Offset? = null
            chartSlots.forEachIndexed { index, slot ->
                val point = slot.second?.lightsOutMinutes?.let { Offset(xForIndex(index), yForMinutes(it)) }
                val last = previousLights
                if (point != null && last != null) {
                    drawLine(lightsColor, last, point, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                }
                previousLights = point
            }

            selectedIndex?.let { selIdx ->
                if (selIdx in chartSlots.indices) {
                    val selX = xForIndex(selIdx)
                    drawLine(
                        color = Color(0x666366F1),
                        start = Offset(selX, topPaddingPx),
                        end = Offset(selX, topPaddingPx + plotHeight),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }
            }

            val dotRadius = if (range == ChartRange.WEEK) 4.2.dp.toPx() else 2.8.dp.toPx()
            val statusDotY = topPaddingPx + plotHeight + 10.dp.toPx()

            validPoints.forEach { (idx, bedPt, sleepPt) ->
                val r = if (idx == selectedIndex) dotRadius * 1.45f else dotRadius
                drawLine(Color(0x556366F1), start = bedPt, end = sleepPt, strokeWidth = 1.dp.toPx())
                drawCircle(Color.White, radius = r + 1.5.dp.toPx(), center = bedPt)
                drawCircle(ChartBedtimeLine, radius = r, center = bedPt)
                drawCircle(Color.White, radius = r + 1.5.dp.toPx(), center = sleepPt)
                drawCircle(ChartSleepLine, radius = r, center = sleepPt)

                val rec = chartSlots[idx].second
                if (rec != null) {
                    rec.lightsOutMinutes?.let {
                        val point = Offset(bedPt.x, yForMinutes(it))
                        drawCircle(Color.White, radius = r + 1.dp.toPx(), center = point)
                        drawCircle(lightsColor, radius = r, center = point)
                    }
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

            val xLabelY = size.height - 6.dp.toPx()
            val labelInterval = if (range == ChartRange.WEEK) 1 else 5
            chartSlots.forEachIndexed { idx, (date, _) ->
                if (idx == 0 || idx == count - 1 || idx % labelInterval == 0) {
                    drawContext.canvas.nativeCanvas.drawText(
                        TimeUtils.formatShortDate(date),
                        xForIndex(idx),
                        xLabelY,
                        xLabelPaint
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("底部圆点：", fontSize = 11.sp, color = glass.textSecondary)
            StatusMiniDot(StatusRefreshed, "自然醒")
            Spacer(Modifier.width(8.dp))
            StatusMiniDot(StatusMild, "轻度赖床")
            Spacer(Modifier.width(8.dp))
            StatusMiniDot(StatusHeavy, "明显赖床")
        }

        val selectedSlot = selectedIndex?.let { chartSlots.getOrNull(it) }
        val selectedRecord = selectedSlot?.second
        if (selectedSlot != null && selectedRecord != null) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = glass.chipSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val specialSuffix = if (selectedRecord.excludeFromAnalysis) " · 特殊日" else ""
                        Text(TimeUtils.formatChineseDate(selectedSlot.first) + specialSuffix,
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                        StatusBadge(status = selectedRecord.wakeUpStatus)
                    }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LegendItem(ChartBedtimeLine, "上床 ${TimeUtils.formatOffsetMinutes(selectedRecord.bedtimeMinutes)}")
                        LegendItem(lightsColor, "熄灯 ${selectedRecord.lightsOutMinutes?.let(TimeUtils::formatOffsetMinutes) ?: "未记录"}")
                        LegendItem(ChartSleepLine, "入睡 ${TimeUtils.formatOffsetMinutes(selectedRecord.sleepTimeMinutes)}")
                    }
                    Text(selectedRecord.sleepLatencyMinutes?.let { "哄睡耗时 ${TimeUtils.formatDuration(it)}" }
                        ?: "未记录熄灯时间，无法计算哄睡耗时",
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                    if (selectedRecord.totalDaytimeNapMinutes > 0 || selectedRecord.nightWakings.isNotEmpty()) {
                        val napStr = if (selectedRecord.totalDaytimeNapMinutes > 0) {
                            "白天小睡 ${TimeUtils.formatDuration(selectedRecord.totalDaytimeNapMinutes)}"
                        } else "无白天小睡"
                        val wakStr = if (selectedRecord.nightWakings.isNotEmpty()) {
                            " · 夜醒${selectedRecord.nightWakings.size}次"
                        } else ""
                        Text(text = napStr + wakStr, fontSize = 11.sp, color = glass.textSecondary)
                    }
                }
            }
        }
    }
}

/**
 * 24 小时总睡眠时长堆叠柱状图（夜间睡眠 + 白天小睡 + AASM 推荐区间阴影带）
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TotalSleepBarChart(
    records: List<SleepRecord>,
    range: ChartRange,
    endDate: LocalDate,
    benchmark: AgeSleepBenchmark,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    val dates = remember(range, endDate) {
        (0 until range.days).map { offset ->
            endDate.minusDays((range.days - 1 - offset).toLong())
        }
    }
    val recordMap = remember(records) { records.associateBy { it.date } }
    val slots = remember(dates, recordMap) {
        dates.map { d -> d to recordMap[TimeUtils.formatDate(d)] }
    }
    val hasAnyDuration = remember(slots) {
        slots.any { (_, r) -> r != null && ((r.totalNightSleepMinutes ?: 0) + r.totalDaytimeNapMinutes) > 0 }
    }
    var selectedIdx by remember(range, endDate, records) {
        mutableStateOf(slots.indexOfLast { (_, r) -> r != null && ((r.totalNightSleepMinutes ?: 0) + r.totalDaytimeNapMinutes) > 0 }.takeIf { it >= 0 })
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(color = ChartBedtimeLine, label = "夜间睡眠")
            LegendItem(color = ChartNapBar, label = "白天小睡")
            LegendItem(color = ChartRecommendLine, label = "推荐区间", isDashed = true)
        }

        if (!hasAnyDuration) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.chipSurface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "该周期内尚未记录起床时间或白天小睡\n补充起床时间后即可查看 24 小时总睡眠柱状图",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
            return
        }

        val maxHours = maxOf(
            14f,
            (benchmark.maxTotalMinutes / 60f) + 1f,
            slots.maxOf { (_, r) -> ((r?.totalNightSleepMinutes ?: 0) + (r?.totalDaytimeNapMinutes ?: 0)) / 60f } + 1f
        )

        val density = LocalDensity.current
        val axisHex = if (glass.isDark) "#9CA3C4" else "#64748B"
        val gridColor = if (glass.isDark) Color(0x28FFFFFF) else Color(0x266366F1)
        val labelPaint = remember(density, axisHex) {
            Paint().apply {
                color = android.graphics.Color.parseColor(axisHex)
                textSize = with(density) { 10.sp.toPx() }
                isAntiAlias = true
                textAlign = Paint.Align.RIGHT
            }
        }
        val xLabelPaint = remember(density, axisHex) {
            Paint().apply {
                color = android.graphics.Color.parseColor(axisHex)
                textSize = with(density) { 10.sp.toPx() }
                isAntiAlias = true
                textAlign = Paint.Align.CENTER
            }
        }

        val leftPad = with(density) { 36.dp.toPx() }
        val rightPad = with(density) { 12.dp.toPx() }
        val topPad = with(density) { 14.dp.toPx() }
        val bottomPad = with(density) { 26.dp.toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .pointerInput(slots) {
                    detectTapGestures { tapOffset ->
                        val plotW = size.width - leftPad - rightPad
                        if (plotW <= 0f) return@detectTapGestures
                        val cellW = plotW / slots.size
                        val idx = ((tapOffset.x - leftPad) / cellW).toInt().coerceIn(0, slots.lastIndex)
                        if (slots[idx].second != null) selectedIdx = idx
                    }
                }
        ) {
            val plotW = size.width - leftPad - rightPad
            val plotH = size.height - topPad - bottomPad
            if (plotW <= 0f || plotH <= 0f) return@Canvas

            fun yForHours(h: Float) = topPad + plotH * (1f - (h / maxHours).coerceIn(0f, 1f))

            // AASM 推荐总睡眠区间柔和绿带
            val recTopY = yForHours(benchmark.maxTotalMinutes / 60f)
            val recBotY = yForHours(benchmark.minTotalMinutes / 60f)
            drawRect(
                color = Color(0x2210B981),
                topLeft = Offset(leftPad, recTopY),
                size = Size(plotW, (recBotY - recTopY).coerceAtLeast(2f))
            )

            // Y 轴网格（每 3 小时）
            var hTick = 0
            while (hTick <= maxHours.toInt()) {
                val y = yForHours(hTick.toFloat())
                drawLine(gridColor, Offset(leftPad, y), Offset(size.width - rightPad, y), strokeWidth = 1.dp.toPx())
                drawContext.canvas.nativeCanvas.drawText("${hTick}h", leftPad - 6.dp.toPx(), y + 3.dp.toPx(), labelPaint)
                hTick += 3
            }

            val cellW = plotW / slots.size
            val barW = (cellW * if (range == ChartRange.WEEK) 0.52f else 0.68f).coerceAtLeast(4f)
            val xLabelInterval = if (range == ChartRange.WEEK) 1 else 5

            slots.forEachIndexed { idx, (date, rec) ->
                val cx = leftPad + cellW * idx + cellW / 2f
                val leftX = cx - barW / 2f

                if (rec != null) {
                    val nightH = (rec.totalNightSleepMinutes ?: 0) / 60f
                    val napH = rec.totalDaytimeNapMinutes / 60f
                    val baseY = topPad + plotH
                    val nightTopY = yForHours(nightH)
                    val totalTopY = yForHours(nightH + napH)

                    if (nightH > 0f) {
                        drawRoundRect(
                            color = if (idx == selectedIdx) ChartBedtimeLine else ChartBedtimeLine.copy(alpha = 0.85f),
                            topLeft = Offset(leftX, nightTopY),
                            size = Size(barW, (baseY - nightTopY).coerceAtLeast(1f)),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                    }
                    if (napH > 0f) {
                        drawRoundRect(
                            color = ChartNapBar,
                            topLeft = Offset(leftX, totalTopY),
                            size = Size(barW, (nightTopY - totalTopY).coerceAtLeast(1f)),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                    }
                }

                if (idx == 0 || idx == slots.lastIndex || idx % xLabelInterval == 0) {
                    drawContext.canvas.nativeCanvas.drawText(
                        TimeUtils.formatShortDate(date),
                        cx,
                        size.height - 4.dp.toPx(),
                        xLabelPaint
                    )
                }
            }
        }

        val sel = selectedIdx?.let { slots.getOrNull(it) }
        val selRec = sel?.second
        if (sel != null && selRec != null) {
            Spacer(Modifier.height(8.dp))
            val nightMin = selRec.totalNightSleepMinutes ?: 0
            val napMin = selRec.totalDaytimeNapMinutes
            Surface(shape = RoundedCornerShape(14.dp), color = glass.chipSurface, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            TimeUtils.formatChineseDate(sel.first),
                            modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp),
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary
                        )
                        Text(
                            text = "合计 ${TimeUtils.formatDuration(nightMin + napMin)}",
                            fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LegendItem(ChartBedtimeLine, "夜睡 ${TimeUtils.formatDuration(nightMin)}")
                        LegendItem(ChartNapBar, "小睡 ${TimeUtils.formatDuration(napMin)}")
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String, isDashed: Boolean = false) {
    val glass = LocalGlassColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(if (isDashed) 16.dp else 12.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(text = label, fontSize = 12.sp, color = glass.textSecondary)
    }
}

@Composable
private fun StatusMiniDot(color: Color, text: String) {
    val glass = LocalGlassColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(3.dp))
        Text(text = text, fontSize = 11.sp, color = glass.textSecondary)
    }
}

@Composable
fun StatusBadge(status: WakeUpStatus) {
    val glass = LocalGlassColors.current
    val (bg, fg) = when (status) {
        WakeUpStatus.REFRESHED -> glass.refreshedBg to StatusRefreshed
        WakeUpStatus.MILD_RELUCTANCE -> glass.mildBg to StatusMild
        WakeUpStatus.HEAVY_RELUCTANCE -> glass.heavyBg to StatusHeavy
        WakeUpStatus.PENDING -> glass.pendingBg to StatusPending
    }
    Surface(shape = RoundedCornerShape(20.dp), color = bg) {
        Text(
            text = status.shortLabel,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
