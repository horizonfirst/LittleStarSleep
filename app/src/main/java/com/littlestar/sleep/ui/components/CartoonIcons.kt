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
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.littlestar.sleep.R
import com.littlestar.sleep.data.AiProviderPreset
import com.littlestar.sleep.data.AvatarPhotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.littlestar.sleep.data.BabyAvatar

enum class CartoonIconKind(val drawable: Int) {
    BEDTIME(R.drawable.q_bed),
    SLEEP_MOON(R.drawable.q_moon),
    WAKE_SUN(R.drawable.q_sun),
    NAP_CLOUD(R.drawable.q_nap),
    AI_SPARKLE(R.drawable.q_star),
    NAV_RECORD(R.drawable.q_home),
    NAV_CHART(R.drawable.q_chart),
    NAV_AI(R.drawable.q_star),
    NAV_HISTORY(R.drawable.q_calendar),
    NAV_PROFILE(R.drawable.q_bear)
}

@Composable
fun CartoonIcon(kind: CartoonIconKind, size: Dp = 26.dp, selected: Boolean = true, modifier: Modifier = Modifier) {
    Image(painterResource(kind.drawable), null, modifier.size(size), alpha = if (selected) 1f else 0.76f)
}

@Composable
fun Sticker(drawable: Int, size: Dp = 24.dp, description: String? = null) {
    Image(painterResource(drawable), description, Modifier.size(size))
}

@Composable
fun ModelBadge(presetId: String) {
    val (image, background) = when (AiProviderPreset.fromId(presetId)) {
        AiProviderPreset.DEEPSEEK -> R.drawable.q_deepseek to Color(0xFFE5EDFF)
        AiProviderPreset.OPENAI -> R.drawable.q_openai to Color(0xFFDEF4ED)
        AiProviderPreset.GEMINI -> R.drawable.q_gemini to Color(0xFFF1EBFF)
        AiProviderPreset.CUSTOM -> R.drawable.q_robot to Color(0xFFFFEADA)
    }
    Box(Modifier.size(40.dp).background(background, androidx.compose.foundation.shape.RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center) {
        Sticker(image, 27.dp)
    }
}

@Composable
fun BabyAvatarBadge(avatarKey: String, size: Dp, selected: Boolean = false, preview: Bitmap? = null) {
    val context = LocalContext.current
    key(avatarKey) {
        val saved by produceState<Bitmap?>(null) {
            if (AvatarPhotos.isPhoto(avatarKey)) {
                value = withContext(Dispatchers.IO) { AvatarPhotos.load(context, avatarKey) }
            }
        }
        val photo = preview ?: saved
        if (photo == null) {
            BabyAvatarBadge(BabyAvatar.fromKey(avatarKey), size, selected)
        } else {
            Image(photo.asImageBitmap(), null, Modifier.size(size).clip(CircleShape)
                .border(if (selected) 2.5.dp else 1.dp,
                    if (selected) Color(0xFF6366F1) else Color(0xAAFFFFFF), CircleShape))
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
