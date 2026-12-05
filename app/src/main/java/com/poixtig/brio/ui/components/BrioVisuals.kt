package com.poixtig.brio.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.poixtig.brio.ui.theme.LocalBrioPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatPubDate(sec: Long): String {
    if (sec <= 0L) return ""
    val nowSec = System.currentTimeMillis() / 1000L
    val diff = (nowSec - sec).coerceAtLeast(0L)
    return when {
        diff < 60L -> "刚刚"
        diff < 3600L -> "${diff / 60L}分钟前"
        diff < 86400L -> "${diff / 3600L}小时前"
        diff < 172800L -> "昨天"
        diff < 604800L -> "${diff / 86400L}天前"
        else -> runCatching {
            val nowCal = Calendar.getInstance()
            val tCal = Calendar.getInstance().apply { timeInMillis = sec * 1000L }
            val pattern = if (nowCal.get(Calendar.YEAR) == tCal.get(Calendar.YEAR)) "MM-dd" else "yyyy-MM-dd"
            SimpleDateFormat(pattern, Locale.CHINA).format(Date(sec * 1000L))
        }.getOrDefault("")
    }
}

/** Exact 1:1 120x120 geometry from user's redrawn Little-TV SVG (antennas, body, feet, pill eyes, 'w' mouth) */
private fun DrawScope.drawRedrawnLittleTv(color: Color, eyeScaleY: Float = 1f) {
    val sx = size.width / 120f
    val sy = size.height / 120f
    val st6 = 6f * sx
    val st4 = 4f * sx

    // Antennas: M 38 32 L 24 14 & M 82 32 L 96 14
    drawLine(color, Offset(38f * sx, 32f * sy), Offset(24f * sx, 14f * sy), strokeWidth = st6, cap = StrokeCap.Round)
    drawLine(color, Offset(82f * sx, 32f * sy), Offset(96f * sx, 14f * sy), strokeWidth = st6, cap = StrokeCap.Round)

    // Body frame: rect(16, 32, 88, 64, rx=16)
    drawRoundRect(
        color = color,
        topLeft = Offset(16f * sx, 32f * sy),
        size = Size(88f * sx, 64f * sy),
        cornerRadius = CornerRadius(16f * sx, 16f * sy),
        style = Stroke(width = st6)
    )

    // Cute little feet: M 34 96 L 30 105 & M 86 96 L 90 105
    drawLine(color, Offset(34f * sx, 96f * sy), Offset(30f * sx, 105f * sy), strokeWidth = st6, cap = StrokeCap.Round)
    drawLine(color, Offset(86f * sx, 96f * sy), Offset(90f * sx, 105f * sy), strokeWidth = st6, cap = StrokeCap.Round)

    // Blinking vertical pill eyes centered at cy = 61f
    val eh = (14f * eyeScaleY).coerceAtLeast(1.6f)
    val ey = 61f - eh / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(39f * sx, ey * sy),
        size = Size(8f * sx, eh * sy),
        cornerRadius = CornerRadius(4f * sx, (eh / 2f) * sy)
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(73f * sx, ey * sy),
        size = Size(8f * sx, eh * sy),
        cornerRadius = CornerRadius(4f * sx, (eh / 2f) * sy)
    )

    // Classic 'w' mouth: M 52 72 Q 56 78 60 72 Q 64 78 68 72
    val mouth = Path().apply {
        moveTo(52f * sx, 72f * sy)
        quadraticTo(56f * sx, 78f * sy, 60f * sx, 72f * sy)
        quadraticTo(64f * sx, 78f * sy, 68f * sx, 72f * sy)
    }
    drawPath(mouth, color = color, style = Stroke(width = st4, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Unified top-bar brand icon matching the redrawn Little-TV */
@Composable
fun BrioLittleTvLogo(modifier: Modifier = Modifier, size: Dp = 26.dp, tint: Color = Color(0xFFFB7299)) {
    Canvas(modifier = modifier.size(size)) {
        drawRedrawnLittleTv(tint, eyeScaleY = 1f)
    }
}

/** Exact 1:1 port of user's mode-splash transition: spring pop-in + blink + "哔哩哔哩 (゜-゜)つロ 干杯~" */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioSplashScreen() {
    val p = LocalBrioPalette.current
    val pink = Color(0xFFFB7299)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, animationSpec = tween(durationMillis = 2400, easing = LinearEasing))
    }
    val t = anim.value

    // Map t in [0..1] to the exact HTML splash keyframes
    val tvAlpha = when {
        t < 0.18f -> (t / 0.18f)
        t < 0.82f -> 1f
        else -> (1f - (t - 0.82f) / 0.18f).coerceIn(0f, 1f)
    }
    val tvScale = when {
        t < 0.18f -> 0.65f + (1.06f - 0.65f) * (t / 0.18f)
        t < 0.28f -> 1.06f + (0.98f - 1.06f) * ((t - 0.18f) / 0.10f)
        t < 0.36f -> 0.98f + (1.00f - 0.98f) * ((t - 0.28f) / 0.08f)
        t < 0.82f -> 1.0f
        else -> 1.0f + 0.10f * ((t - 0.82f) / 0.18f)
    }
    val tvTy = when {
        t < 0.18f -> 20f + (-4f - 20f) * (t / 0.18f)
        t < 0.28f -> -4f + (0f - -4f) * ((t - 0.18f) / 0.10f)
        else -> 0f
    }
    val eyeScaleY = when {
        t in 0.42f..0.47f -> 1f - 0.9f * ((t - 0.42f) / 0.05f)
        t in 0.47f..0.52f -> 0.1f + 0.9f * ((t - 0.47f) / 0.05f)
        else -> 1f
    }
    val tagAlpha = when {
        t < 0.16f -> 0f
        t < 0.32f -> (t - 0.16f) / 0.16f
        t < 0.80f -> 1f
        else -> (1f - (t - 0.80f) / 0.20f).coerceIn(0f, 1f)
    }
    val tagTy = if (t < 0.32f) 10f * (1f - ((t - 0.16f).coerceAtLeast(0f) / 0.16f)) else 0f

    Box(Modifier.fillMaxSize().background(p.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Canvas(
                Modifier.size(96.dp).graphicsLayer {
                    alpha = tvAlpha
                    scaleX = tvScale
                    scaleY = tvScale
                    translationY = tvTy.dp.toPx()
                }
            ) {
                drawRedrawnLittleTv(pink, eyeScaleY = eyeScaleY)
            }
            Text(
                "哔哩哔哩 (゜-゜)つロ 干杯~",
                color = p.textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = tagAlpha * 0.82f
                    translationY = tagTy.dp.toPx()
                }
            )
        }
    }
}

/** Exact 1:1 port of user's mode-bounce (经典 Q 弹抖动) Little-TV loader + fading dots + live speed */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioTvLoadingIndicator(label: String, speedText: String = "", modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "tv_bounce")
    val ty by inf.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 750
                0f at 0
                3f at 150
                -12f at 375
                1f at 600
                0f at 750
            }
        ),
        label = "ty"
    )
    val sx by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 750
                1f at 0
                1.07f at 150
                0.95f at 375
                1.03f at 600
                1f at 750
            }
        ),
        label = "sx"
    )
    val sy by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 750
                1f at 0
                0.91f at 150
                1.06f at 375
                0.96f at 600
                1f at 750
            }
        ),
        label = "sy"
    )
    val rot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 750
                0f at 0
                -2f at 150
                2f at 375
                -1f at 600
                0f at 750
            }
        ),
        label = "rot"
    )
    val eyeScaleY by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2600
                1f at 0
                1f at 2288
                0.1f at 2366
                1f at 2444
                1f at 2600
            }
        ),
        label = "blink"
    )
    val dot1 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "d1")
    val dot2 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(700, delayMillis = 180), RepeatMode.Reverse), label = "d2")
    val dot3 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(700, delayMillis = 360), RepeatMode.Reverse), label = "d3")
    val pink = Color(0xFFFB7299)

    Column(
        modifier = modifier
            .background(Color(0xA60E1014), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(18.dp))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            Modifier.size(64.dp).graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                translationY = ty.dp.toPx() * 0.65f
                scaleX = sx
                scaleY = sy
                rotationZ = rot
            }
        ) {
            drawRedrawnLittleTv(pink, eyeScaleY = eyeScaleY)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val baseText = label.trimEnd('.', '…')
            Text(baseText, color = Color(0xEEFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(".", color = Color.White.copy(alpha = dot1), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(".", color = Color.White.copy(alpha = dot2), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(".", color = Color.White.copy(alpha = dot3), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (speedText.isNotBlank()) {
                Spacer(Modifier.width(6.dp))
                Text(speedText, color = pink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Authentic Bilibili Long-Press Triple-Like HUD */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioTripleChargeOverlay(progress: Float, modifier: Modifier = Modifier) {
    val pink = Color(0xFFFB7299)
    val clamped = progress.coerceIn(0f, 1f)
    val inf = rememberInfiniteTransition(label = "triple_shake")
    val shake by inf.animateFloat(-1.5f, 1.5f, infiniteRepeatable(tween(70, easing = LinearEasing), RepeatMode.Reverse), label = "sh")
    val items = listOf("👍" to "点赞", "🪙" to "投币", "⭐" to "收藏")

    Column(
        modifier = modifier
            .background(Color(0xCC111318), RoundedCornerShape(20.dp))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(20.dp))
            .padding(horizontal = 26.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { (icon, title) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(52.dp).offset(x = if (clamped < 0.99f) shake.dp else 0.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val st = 3.5.dp.toPx()
                            drawCircle(color = Color(0x38FFFFFF), style = Stroke(width = st))
                            drawArc(color = pink, startAngle = -90f, sweepAngle = 360f * clamped, useCenter = false, style = Stroke(width = st, cap = StrokeCap.Round))
                        }
                        Text(icon, fontSize = 20.sp)
                    }
                    Text(title, color = if (clamped >= 0.95f) pink else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Text(if (clamped >= 0.98f) "一键三连！" else "持续按住确认键三连，松手取消", color = Color(0xCCFFFFFF), fontSize = 11.sp)
    }
}

/** Apple tvOS × Bilibili Clean Center Seek Pill */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioSeekCenterBadge(
    isForward: Boolean,
    deltaSec: Int,
    targetTimeText: String,
    totalTimeText: String,
    ratio: Float,
    modifier: Modifier = Modifier
) {
    val pink = Color(0xFFFB7299)
    val arrow = if (isForward) "▸▸" else "◂◂"
    val sign = if (deltaSec >= 0) "+${deltaSec}s" else "${deltaSec}s"

    Column(
        modifier = modifier
            .background(Color(0xC8111318), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(16.dp))
            .padding(horizontal = 24.dp, vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(arrow, color = pink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(targetTimeText, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("/ $totalTimeText", color = Color(0xAAFFFFFF), fontSize = 14.sp)
            Text(sign, color = pink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.width(170.dp).height(3.5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x38FFFFFF))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(ratio.coerceIn(0f, 1f)).background(pink))
        }
    }
}

/** Apple tvOS Clean Borderless Skeleton Grid */
@Composable
fun BrioSkeletonGrid(modifier: Modifier = Modifier) {
    val p = LocalBrioPalette.current
    val inf = rememberInfiniteTransition(label = "skel")
    val alpha by inf.animateFloat(0.42f, 0.85f, infiniteRepeatable(tween(720, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "skel_a")
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        modifier = modifier.fillMaxSize()
    ) {
        items(8) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(14.dp)).background(p.surfaceElevated.copy(alpha = alpha)))
                Box(Modifier.fillMaxWidth(0.84f).height(14.dp).clip(RoundedCornerShape(5.dp)).background(p.surfaceElevated.copy(alpha = alpha)))
                Box(Modifier.fillMaxWidth(0.52f).height(11.dp).clip(RoundedCornerShape(5.dp)).background(p.surfaceElevated.copy(alpha = alpha)))
            }
        }
    }
}
