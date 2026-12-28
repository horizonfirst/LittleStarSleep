package com.littlestar.sleep.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.ui.theme.LocalGlassColors

/**
 * 卡通渐变 + 漂浮云朵/泡泡/星光背景层（为前景毛玻璃卡片提供柔和色彩透出）
 */
@Composable
fun CartoonGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val glass = LocalGlassColors.current
    val bgBrush = Brush.verticalGradient(
        colors = listOf(glass.bgTop, glass.bgMid, glass.bgBottom)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        // 卡通光斑与云朵背景（Android 12+ 自动叠加柔和模糊）
        val canvasModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.fillMaxSize().blur(24.dp)
        } else {
            Modifier.fillMaxSize()
        }
        Canvas(modifier = canvasModifier) {
            val w = size.width
            val h = size.height
            if (glass.isUltraDark) {
                drawCircle(Color(0x18312E81), radius = w * 0.36f, center = Offset(w * 0.16f, h * 0.14f))
                drawCircle(Color(0x14581C87), radius = w * 0.32f, center = Offset(w * 0.85f, h * 0.78f))
            } else if (glass.isDark) {
                drawCircle(Color(0x554F46E5), radius = w * 0.42f, center = Offset(w * 0.14f, h * 0.12f))
                drawCircle(Color(0x44EC4899), radius = w * 0.36f, center = Offset(w * 0.88f, h * 0.34f))
                drawCircle(Color(0x4406B6D4), radius = w * 0.40f, center = Offset(w * 0.20f, h * 0.78f))
                drawCircle(Color(0x33F59E0B), radius = w * 0.25f, center = Offset(w * 0.80f, h * 0.85f))
            } else {
                drawCircle(Color(0x7793C5FD), radius = w * 0.42f, center = Offset(w * 0.12f, h * 0.10f))
                drawCircle(Color(0x77F9A8D4), radius = w * 0.38f, center = Offset(w * 0.90f, h * 0.30f))
                drawCircle(Color(0x66A7F3D0), radius = w * 0.40f, center = Offset(w * 0.15f, h * 0.75f))
                drawCircle(Color(0x66FDE68A), radius = w * 0.30f, center = Offset(w * 0.82f, h * 0.82f))
            }
        }

        // 细腻卡通星点与云朵剪影（不模糊，保持轻盈童趣）
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (glass.isUltraDark) {
                drawCircle(Color(0x18312E81), radius = w * 0.36f, center = Offset(w * 0.16f, h * 0.14f))
                drawCircle(Color(0x14581C87), radius = w * 0.32f, center = Offset(w * 0.85f, h * 0.78f))
            } else if (glass.isDark) {
                val starColor = Color(0x66FFF8DC)
                listOf(
                    Offset(w * 0.12f, h * 0.08f) to 3.5f,
                    Offset(w * 0.85f, h * 0.11f) to 4.5f,
                    Offset(w * 0.72f, h * 0.24f) to 3f,
                    Offset(w * 0.18f, h * 0.45f) to 3f,
                    Offset(w * 0.90f, h * 0.62f) to 4f,
                    Offset(w * 0.30f, h * 0.88f) to 3.5f
                ).forEach { (pt, r) ->
                    drawCircle(starColor, radius = r, center = pt)
                }
            } else {
                val cloudColor = Color(0x55FFFFFF)
                drawCloudSilhouette(Offset(w * 0.80f, h * 0.08f), 42f, cloudColor)
                drawCloudSilhouette(Offset(w * 0.15f, h * 0.38f), 36f, cloudColor)
                drawCloudSilhouette(Offset(w * 0.76f, h * 0.68f), 48f, cloudColor)
            }
        }

        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCloudSilhouette(
    center: Offset,
    scale: Float,
    color: Color
) {
    val path = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                center.x - scale,
                center.y - scale * 0.45f,
                center.x + scale,
                center.y + scale * 0.45f
            )
        )
    }
    drawPath(path, color = color)
    drawCircle(color, radius = scale * 0.48f, center = Offset(center.x - scale * 0.35f, center.y - scale * 0.25f))
    drawCircle(color, radius = scale * 0.56f, center = Offset(center.x + scale * 0.15f, center.y - scale * 0.34f))
}

/**
 * 毛玻璃容器卡片（通透渐变磨砂 + 1dp 玻璃高光描边）
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(glass.glassFillTop, glass.glassFillBottom)
            )
        )
        .border(width = 1.dp, color = glass.glassBorder, shape = shape)
        .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }
        .padding(contentPadding)

    Column(modifier = baseModifier, content = content)
}


/**
 * 统一的毛玻璃等宽单选/多选卡片按钮（用于 2x2 / 3x1 / 4x2 规整网格，彻底杜绝左右滑动与文字挤断）
 */
@Composable
fun GlassSelectTile(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    accentColor: Color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(14.dp)
    val bgColor = if (selected) {
        accentColor.copy(alpha = if (glass.isDark) 0.28f else 0.14f)
    } else {
        glass.chipSurface.copy(alpha = 0.55f)
    }
    val borderColor = if (selected) accentColor else glass.glassBorder

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(width = if (selected) 1.5.dp else 1.dp, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
    ) {
        androidx.compose.material3.Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = if (selected) accentColor else glass.textPrimary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            androidx.compose.foundation.layout.Spacer(Modifier.height(2.dp))
            androidx.compose.material3.Text(
                text = subtitle,
                fontSize = 10.sp,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}
