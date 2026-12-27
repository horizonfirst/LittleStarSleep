package com.littlestar.sleep.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.littlestar.sleep.data.BabyAvatar

enum class CartoonIconKind {
    BEDTIME,
    SLEEP_MOON,
    WAKE_SUN,
    NAP_CLOUD,
    AI_SPARKLE,
    NAV_RECORD,
    NAV_CHART,
    NAV_AI,
    NAV_HISTORY,
    NAV_PROFILE
}

/**
 * 统一重绘的圆润卡通双色图标集（替代系统默认冰冷线条图标）
 */
@Composable
fun CartoonIcon(
    kind: CartoonIconKind,
    size: Dp = 26.dp,
    selected: Boolean = true,
    modifier: Modifier = Modifier
) {
    val alpha = if (selected) 1f else 0.55f
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        when (kind) {
            CartoonIconKind.BEDTIME -> {
                // 小床架 + 软枕头
                drawRoundRect(
                    color = Color(0xFF6366F1).copy(alpha = alpha),
                    topLeft = Offset(w * 0.10f, h * 0.45f),
                    size = Size(w * 0.80f, h * 0.35f),
                    cornerRadius = CornerRadius(w * 0.14f)
                )
                drawRoundRect(
                    color = Color(0xFFFFD166).copy(alpha = alpha),
                    topLeft = Offset(w * 0.16f, h * 0.28f),
                    size = Size(w * 0.30f, h * 0.20f),
                    cornerRadius = CornerRadius(w * 0.10f)
                )
                drawRoundRect(
                    color = Color(0xFFFF8FA3).copy(alpha = alpha),
                    topLeft = Offset(w * 0.42f, h * 0.34f),
                    size = Size(w * 0.46f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.12f)
                )
            }
            CartoonIconKind.SLEEP_MOON -> {
                // 弯月 + 闪光星星
                drawCircle(
                    color = Color(0xFFFFD166).copy(alpha = alpha),
                    radius = w * 0.36f,
                    center = Offset(w * 0.46f, h * 0.52f)
                )
                drawCircle(
                    color = Color(0xFF5B5FC7).copy(alpha = alpha * 0.85f),
                    radius = w * 0.27f,
                    center = Offset(w * 0.62f, h * 0.40f)
                )
                drawStar(Offset(w * 0.76f, h * 0.25f), w * 0.15f, Color(0xFFFF9EBB).copy(alpha = alpha))
            }
            CartoonIconKind.WAKE_SUN -> {
                drawCircle(
                    color = Color(0xFFFFB703).copy(alpha = alpha),
                    radius = w * 0.26f,
                    center = Offset(w * 0.5f, h * 0.5f)
                )
                drawCircle(
                    color = Color(0x55FFD166).copy(alpha = alpha),
                    radius = w * 0.42f,
                    center = Offset(w * 0.5f, h * 0.5f)
                )
            }
            CartoonIconKind.NAP_CLOUD -> {
                // 天蓝色软云 + 小太阳角
                drawCircle(
                    color = Color(0xFFFFD166).copy(alpha = alpha),
                    radius = w * 0.18f,
                    center = Offset(w * 0.72f, h * 0.30f)
                )
                drawRoundRect(
                    color = Color(0xFF38BDF8).copy(alpha = alpha),
                    topLeft = Offset(w * 0.14f, h * 0.46f),
                    size = Size(w * 0.72f, h * 0.34f),
                    cornerRadius = CornerRadius(w * 0.17f)
                )
                drawCircle(
                    color = Color(0xFF7DD3FC).copy(alpha = alpha),
                    radius = w * 0.22f,
                    center = Offset(w * 0.40f, h * 0.46f)
                )
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = alpha),
                    radius = w * 0.18f,
                    center = Offset(w * 0.62f, h * 0.48f)
                )
            }
            CartoonIconKind.AI_SPARKLE, CartoonIconKind.NAV_AI -> {
                // AI 梦幻双星
                drawStar(Offset(w * 0.44f, h * 0.52f), w * 0.38f, Color(0xFF8B5CF6).copy(alpha = alpha))
                drawStar(Offset(w * 0.78f, h * 0.26f), w * 0.18f, Color(0xFFFF7AA2).copy(alpha = alpha))
                drawCircle(
                    color = Color(0xFFFFD166).copy(alpha = alpha),
                    radius = w * 0.08f,
                    center = Offset(w * 0.22f, h * 0.25f)
                )
            }
            CartoonIconKind.NAV_RECORD -> {
                drawRoundRect(
                    color = Color(0xFF6366F1).copy(alpha = alpha),
                    topLeft = Offset(w * 0.14f, h * 0.16f),
                    size = Size(w * 0.72f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.22f)
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(w * 0.32f, h * 0.42f),
                    end = Offset(w * 0.68f, h * 0.42f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFFFD166).copy(alpha = alpha),
                    start = Offset(w * 0.32f, h * 0.62f),
                    end = Offset(w * 0.58f, h * 0.62f),
                    strokeWidth = w * 0.09f,
                    cap = StrokeCap.Round
                )
            }
            CartoonIconKind.NAV_CHART -> {
                drawRoundRect(
                    color = Color(0xFF2EC4B6).copy(alpha = alpha * 0.22f),
                    topLeft = Offset(w * 0.10f, h * 0.14f),
                    size = Size(w * 0.80f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.20f)
                )
                val path = Path().apply {
                    moveTo(w * 0.20f, h * 0.68f)
                    lineTo(w * 0.42f, h * 0.42f)
                    lineTo(w * 0.60f, h * 0.56f)
                    lineTo(w * 0.80f, h * 0.28f)
                }
                drawPath(
                    path = path,
                    color = Color(0xFF0EA5E9).copy(alpha = alpha),
                    style = Stroke(width = w * 0.10f, cap = StrokeCap.Round)
                )
                drawCircle(Color(0xFFFF7AA2).copy(alpha = alpha), radius = w * 0.09f, center = Offset(w * 0.80f, h * 0.28f))
            }
            CartoonIconKind.NAV_HISTORY -> {
                drawRoundRect(
                    color = Color(0xFFFF9F1C).copy(alpha = alpha),
                    topLeft = Offset(w * 0.14f, h * 0.20f),
                    size = Size(w * 0.72f, h * 0.66f),
                    cornerRadius = CornerRadius(w * 0.20f)
                )
                drawRoundRect(
                    color = Color(0xFFFFE082).copy(alpha = alpha),
                    topLeft = Offset(w * 0.26f, h * 0.12f),
                    size = Size(w * 0.48f, h * 0.18f),
                    cornerRadius = CornerRadius(w * 0.09f)
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(w * 0.30f, h * 0.50f),
                    end = Offset(w * 0.70f, h * 0.50f),
                    strokeWidth = w * 0.08f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(w * 0.30f, h * 0.68f),
                    end = Offset(w * 0.58f, h * 0.68f),
                    strokeWidth = w * 0.08f,
                    cap = StrokeCap.Round
                )
            }
            CartoonIconKind.NAV_PROFILE -> {
                drawCircle(
                    color = Color(0xFFFF7AA2).copy(alpha = alpha),
                    radius = w * 0.22f,
                    center = Offset(w * 0.50f, h * 0.34f)
                )
                drawRoundRect(
                    color = Color(0xFF818CF8).copy(alpha = alpha),
                    topLeft = Offset(w * 0.20f, h * 0.58f),
                    size = Size(w * 0.60f, h * 0.30f),
                    cornerRadius = CornerRadius(w * 0.22f)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStar(
    center: Offset,
    radius: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = color)
}

/**
 * 6 款可爱卡通宝宝头像徽章（小暖熊 / 棉花兔 / 奶糖猫 / 小黄鸭 / 青苹果龙 / 小星星）
 */
@Composable
fun BabyAvatarBadge(
    avatar: BabyAvatar,
    size: Dp = 44.dp,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (bg, primary, accent) = when (avatar) {
        BabyAvatar.BEAR -> Triple(Color(0xFFFFEBD6), Color(0xFFC68B59), Color(0xFFFAD2B8))
        BabyAvatar.RABBIT -> Triple(Color(0xFFFFE5F1), Color(0xFFFFFFFF), Color(0xFFFF9EBB))
        BabyAvatar.CAT -> Triple(Color(0xFFE8EDFF), Color(0xFF8EA4FF), Color(0xFFFFC2D4))
        BabyAvatar.DUCK -> Triple(Color(0xFFFFF6CC), Color(0xFFFFD166), Color(0xFFFF8C42))
        BabyAvatar.DINO -> Triple(Color(0xFFE2F9EE), Color(0xFF52C493), Color(0xFFA7F3D0))
        BabyAvatar.STAR -> Triple(Color(0xFFEDE9FE), Color(0xFFFFD166), Color(0xFFA78BFA))
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) Color(0xFF6366F1) else Color(0xAAFFFFFF),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.74f)) {
            val w = this.size.width
            val h = this.size.height
            when (avatar) {
                BabyAvatar.BEAR -> {
                    drawCircle(primary, radius = w * 0.16f, center = Offset(w * 0.24f, h * 0.24f))
                    drawCircle(primary, radius = w * 0.16f, center = Offset(w * 0.76f, h * 0.24f))
                    drawCircle(primary, radius = w * 0.38f, center = Offset(w * 0.50f, h * 0.54f))
                    drawCircle(accent, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.62f))
                }
                BabyAvatar.RABBIT -> {
                    drawOval(primary, topLeft = Offset(w * 0.22f, h * 0.04f), size = Size(w * 0.20f, h * 0.44f))
                    drawOval(primary, topLeft = Offset(w * 0.58f, h * 0.04f), size = Size(w * 0.20f, h * 0.44f))
                    drawOval(accent, topLeft = Offset(w * 0.27f, h * 0.10f), size = Size(w * 0.10f, h * 0.30f))
                    drawOval(accent, topLeft = Offset(w * 0.63f, h * 0.10f), size = Size(w * 0.10f, h * 0.30f))
                    drawCircle(primary, radius = w * 0.36f, center = Offset(w * 0.50f, h * 0.62f))
                }
                BabyAvatar.CAT -> {
                    val leftEar = Path().apply {
                        moveTo(w * 0.18f, h * 0.46f)
                        lineTo(w * 0.24f, h * 0.14f)
                        lineTo(w * 0.46f, h * 0.30f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(w * 0.82f, h * 0.46f)
                        lineTo(w * 0.76f, h * 0.14f)
                        lineTo(w * 0.54f, h * 0.30f)
                        close()
                    }
                    drawPath(leftEar, color = primary)
                    drawPath(rightEar, color = primary)
                    drawCircle(primary, radius = w * 0.36f, center = Offset(w * 0.50f, h * 0.56f))
                }
                BabyAvatar.DUCK -> {
                    drawCircle(primary, radius = w * 0.38f, center = Offset(w * 0.50f, h * 0.54f))
                    drawOval(accent, topLeft = Offset(w * 0.36f, h * 0.58f), size = Size(w * 0.28f, h * 0.16f))
                }
                BabyAvatar.DINO -> {
                    drawCircle(accent, radius = w * 0.11f, center = Offset(w * 0.34f, h * 0.22f))
                    drawCircle(accent, radius = w * 0.12f, center = Offset(w * 0.50f, h * 0.16f))
                    drawCircle(accent, radius = w * 0.11f, center = Offset(w * 0.66f, h * 0.22f))
                    drawCircle(primary, radius = w * 0.36f, center = Offset(w * 0.50f, h * 0.56f))
                }
                BabyAvatar.STAR -> {
                    drawStar(Offset(w * 0.50f, h * 0.52f), w * 0.44f, primary)
                }
            }
            // 可爱豆豆眼 + 腮红
            val eyeColor = Color(0xFF2D2A4A)
            drawCircle(eyeColor, radius = w * 0.055f, center = Offset(w * 0.36f, h * 0.52f))
            drawCircle(eyeColor, radius = w * 0.055f, center = Offset(w * 0.64f, h * 0.52f))
            drawCircle(Color(0x77FF7AA2), radius = w * 0.07f, center = Offset(w * 0.26f, h * 0.60f))
            drawCircle(Color(0x77FF7AA2), radius = w * 0.07f, center = Offset(w * 0.74f, h * 0.60f))
        }
    }
}
