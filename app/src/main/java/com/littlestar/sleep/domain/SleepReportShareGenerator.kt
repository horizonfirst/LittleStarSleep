package com.littlestar.sleep.domain

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.data.WakeUpStatus
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

data class ReportExportResult(
    val savedToGallery: Boolean,
    val shareUri: Uri?
)

/**
 * [H] 一键生成「小星眠」卡通毛玻璃风格睡眠周报分享长图，支持保存相册并唤起系统分享
 */
object SleepReportShareGenerator {

    fun generateAndSave(
        context: Context,
        baby: BabyProfile,
        records: List<SleepRecord>,
        analysis: OptimalSleepAnalysis,
        aiSummarySnippet: String?
    ): ReportExportResult {
        val bitmap = renderBitmap(baby, records, analysis, aiSummarySnippet)

        // 1. 写入缓存目录用于 FileProvider 系统分享
        val cacheDir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
        val fileName = "小星眠周报_${baby.name}_${TimeUtils.formatDate(LocalDate.now())}.png"
        val cacheFile = File(cacheDir, fileName)
        FileOutputStream(cacheFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            cacheFile
        )

        // 2. Android 10+ 同步保存到系统相册 Pictures/LittleStarSleep
        var savedGallery = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LittleStarSleep")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                    savedGallery = true
                }
            } catch (_: Exception) {
                savedGallery = false
            }
        }

        bitmap.recycle()
        return ReportExportResult(savedToGallery = savedGallery, shareUri = shareUri)
    }

    fun launchShareSheet(context: Context, uri: Uri, babyName: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "这是「${babyName}」本周的睡眠规律周报，由小星眠生成。")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享宝宝睡眠周报"))
    }

    private fun renderBitmap(
        baby: BabyProfile,
        records: List<SleepRecord>,
        analysis: OptimalSleepAnalysis,
        aiSummarySnippet: String?
    ): Bitmap {
        val width = 1080
        val height = 1680
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // 背景渐变（卡通浅蓝紫粉）
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#E3ECFF"),
                    Color.parseColor("#F5E9FF"),
                    Color.parseColor("#FFEFF4")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 装饰卡通光斑
        val blobPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        blobPaint.color = Color.parseColor("#44A5B4FC")
        c.drawCircle(140f, 160f, 180f, blobPaint)
        blobPaint.color = Color.parseColor("#44FBCFE8")
        c.drawCircle(940f, 480f, 210f, blobPaint)
        blobPaint.color = Color.parseColor("#44A7F3D0")
        c.drawCircle(200f, 1380f, 220f, blobPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#23254A")
            textSize = 54f
            typeface = Typeface.DEFAULT_BOLD
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A607F")
            textSize = 30f
        }
        val cardTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#23254A")
            textSize = 36f
            typeface = Typeface.DEFAULT_BOLD
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#39405E")
            textSize = 29f
        }

        // 顶部标题区
        c.drawText("小星眠 · 宝宝睡眠周报", 64f, 118f, titlePaint)
        c.drawText(
            "${baby.name}（${baby.formatAgeLabel()}）  ·  生成日期 ${TimeUtils.formatDate(LocalDate.now())}",
            64f,
            168f,
            subPaint
        )

        // 卡片1：推荐最佳作息（深蓝渐变卡片）
        val heroRect = RectF(56f, 210f, width - 56f, 430f)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                heroRect.left, heroRect.top, heroRect.right, heroRect.bottom,
                Color.parseColor("#4C52C4"), Color.parseColor("#8B7BFF"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(heroRect, 36f, 36f, heroPaint)

        val heroLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE0FF")
            textSize = 28f
        }
        val heroValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 64f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        c.drawText("智能推算最佳作息（${analysis.confidence.label}）", 96f, 268f, heroLabelPaint)
        val recBedText = analysis.recommendedBedtimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: "积累中"
        val recSleepText = analysis.recommendedSleepTimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: "积累中"
        heroValPaint.color = Color.parseColor("#FFE082")
        c.drawText(recBedText, 300f, 362f, heroValPaint)
        heroValPaint.color = Color.WHITE
        c.drawText(recSleepText, 780f, 362f, heroValPaint)

        heroLabelPaint.textAlign = Paint.Align.CENTER
        c.drawText("建议上床时间", 300f, 404f, heroLabelPaint)
        c.drawText("最佳入睡时间", 780f, 404f, heroLabelPaint)

        // 卡片2：近7天上床/入睡双曲线
        val chartCard = RectF(56f, 462f, width - 56f, 940f)
        drawGlassRect(c, chartCard)
        c.drawText("近 7 天上床与入睡曲线", 96f, 524f, cardTitlePaint)
        drawMini7DayChart(c, records, analysis.recommendedBedtimeMinutes, RectF(130f, 560f, width - 96f, 880f))

        // 卡片3：关键统计 & 科学基准
        val statCard = RectF(56f, 970f, width - 56f, 1210f)
        drawGlassRect(c, statCard)
        c.drawText("核心睡眠指标", 96f, 1030f, cardTitlePaint)

        val stats = listOf(
            "平均上床" to (analysis.avgBedtimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: "--"),
            "平均入睡" to (analysis.avgSleepTimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: "--"),
            "哄睡耗时" to (analysis.avgLatencyMinutes?.let { "${it}分" } ?: "--"),
            "自然醒率" to (analysis.refreshedRatePercent?.let { "$it%" } ?: "--")
        )
        val statValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4C52C4")
            textSize = 42f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val statLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#666D8A")
            textSize = 25f
            textAlign = Paint.Align.CENTER
        }
        stats.forEachIndexed { idx, (k, v) ->
            val cx = 176f + idx * 242f
            c.drawText(v, cx, 1122f, statValPaint)
            c.drawText(k, cx, 1166f, statLblPaint)
        }

        // 卡片4：规律洞察 / AI 建议摘要
        val insightCard = RectF(56f, 1240f, width - 56f, 1570f)
        drawGlassRect(c, insightCard)
        c.drawText(
            if (!aiSummarySnippet.isNullOrBlank()) "AI 与规律建议摘要" else "作息规律解读",
            96f,
            1300f,
            cardTitlePaint
        )

        val textLines = if (!aiSummarySnippet.isNullOrBlank()) {
            wrapText(aiSummarySnippet.replace("\n", " "), bodyPaint, width - 196f, maxLines = 6)
        } else {
            val combined = analysis.insights.take(3).mapIndexed { i, s -> "${i + 1}. $s" }.joinToString(" ")
            wrapText(combined, bodyPaint, width - 196f, maxLines = 6)
        }
        textLines.forEachIndexed { idx, line ->
            c.drawText(line, 96f, 1356f + idx * 38f, bodyPaint)
        }

        // 页脚免责声明
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7A809C")
            textSize = 23f
            textAlign = Paint.Align.CENTER
        }
        c.drawText("由「小星眠 v2.0」本地离线生成 · 统计与建议仅供家庭日常作息参考", width / 2f, 1632f, footPaint)

        return bmp
    }

    private fun drawGlassRect(c: Canvas, rect: RectF) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCFFFFFF")
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#EEFFFFFF")
        }
        c.drawRoundRect(rect, 34f, 34f, fill)
        c.drawRoundRect(rect, 34f, 34f, stroke)
    }

    private fun drawMini7DayChart(
        c: Canvas,
        records: List<SleepRecord>,
        recBed: Int?,
        plot: RectF
    ) {
        val today = LocalDate.now().minusDays(1)
        val dates = (0 until 7).map { today.minusDays((6 - it).toLong()) }
        val map = records.filter { it.stage == "record" }.associateBy { it.date }
        val slots = dates.map { d -> d to map[TimeUtils.formatDate(d)] }
        val valid = slots.mapNotNull { it.second }

        if (valid.isEmpty()) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7A809C")
                textSize = 30f
                textAlign = Paint.Align.CENTER
            }
            c.drawText("近 7 天暂无记录", plot.centerX(), plot.centerY(), p)
            return
        }

        val allTimes = buildList {
            valid.forEach { add(it.bedtimeMinutes); add(it.sleepTimeMinutes) }
            recBed?.let { add(it) }
        }
        val minY = Math.floorDiv(allTimes.min() - 20, 30) * 30
        val maxY = (Math.floorDiv(allTimes.max() + 35, 30) * 30).coerceAtLeast(minY + 90)
        val span = (maxY - minY).toFloat()

        val stepX = plot.width() / 6f
        fun xOf(i: Int) = plot.left + i * stepX
        fun yOf(m: Int) = plot.top + plot.height() * (1f - (m - minY) / span)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DFE3F0")
            strokeWidth = 2f
        }
        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 24f
            textAlign = Paint.Align.RIGHT
        }

        val tickStep = if (maxY - minY > 240) 60 else 30
        var tick = minY
        while (tick <= maxY) {
            val y = yOf(tick)
            c.drawLine(plot.left, y, plot.right, y, gridPaint)
            c.drawText(TimeUtils.formatOffsetMinutes(tick), plot.left - 12f, y + 8f, axisPaint)
            tick += tickStep
        }

        if (recBed != null && recBed in minY..maxY) {
            val ry = yOf(recBed)
            val recPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00897B")
                strokeWidth = 3f
                pathEffect = DashPathEffect(floatArrayOf(16f, 10f), 0f)
            }
            c.drawLine(plot.left, ry, plot.right, ry, recPaint)
        }

        val pts = slots.mapIndexedNotNull { idx, (_, rec) ->
            rec?.let { Triple(idx, xOf(idx) to yOf(it.bedtimeMinutes), xOf(idx) to yOf(it.sleepTimeMinutes)) }
        }
        if (pts.size >= 2) {
            val bedPath = Path().apply {
                moveTo(pts.first().second.first, pts.first().second.second)
                pts.drop(1).forEach { lineTo(it.second.first, it.second.second) }
            }
            val sleepPath = Path().apply {
                moveTo(pts.first().third.first, pts.first().third.second)
                pts.drop(1).forEach { lineTo(it.third.first, it.third.second) }
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            linePaint.color = Color.parseColor("#5C6BC0")
            c.drawPath(bedPath, linePaint)
            linePaint.color = Color.parseColor("#FF8A65")
            c.drawPath(sleepPath, linePaint)
        }

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val xLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        slots.forEachIndexed { idx, (d, rec) ->
            val x = xOf(idx)
            c.drawText(TimeUtils.formatShortDate(d), x, plot.bottom + 36f, xLblPaint)
            if (rec != null) {
                dotPaint.color = Color.parseColor("#5C6BC0")
                c.drawCircle(x, yOf(rec.bedtimeMinutes), 9f, dotPaint)
                dotPaint.color = Color.parseColor("#FF8A65")
                c.drawCircle(x, yOf(rec.sleepTimeMinutes), 9f, dotPaint)
                dotPaint.color = when (rec.wakeUpStatus) {
                    WakeUpStatus.REFRESHED -> Color.parseColor("#2E7D32")
                    WakeUpStatus.MILD_RELUCTANCE -> Color.parseColor("#EF6C00")
                    WakeUpStatus.HEAVY_RELUCTANCE -> Color.parseColor("#C62828")
                    WakeUpStatus.PENDING -> Color.parseColor("#607D8B")
                }
                c.drawCircle(x, plot.bottom + 8f, 6f, dotPaint)
            }
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val result = mutableListOf<String>()
        var current = StringBuilder()
        for (ch in text) {
            val candidate = current.toString() + ch
            if (paint.measureText(candidate) > maxWidth) {
                result.add(current.toString())
                if (result.size >= maxLines) break
                current = StringBuilder().append(ch)
            } else {
                current.append(ch)
            }
        }
        if (result.size < maxLines && current.isNotEmpty()) {
            result.add(current.toString())
        }
        return result
    }
}
