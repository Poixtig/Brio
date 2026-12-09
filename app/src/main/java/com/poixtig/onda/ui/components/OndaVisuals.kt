package com.poixtig.onda.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import android.view.KeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.poixtig.onda.ui.theme.LocalOndaPalette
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

/** Reference official-style 120x120 Little-TV (chunky rounded frame, V-antennae, stubby feet, tilted bar eyes, w cat mouth) */
private fun DrawScope.drawRedrawnLittleTv(color: Color, eyeScaleY: Float = 1f, topOffset: Float = 0f) {
    val sx = size.width / 120f
    val sy = (size.height - topOffset) / 120f
    val oy = topOffset

    // V-shaped chunky round antennae
    drawLine(color, Offset(40f * sx, oy + 20f * sy), Offset(54f * sx, oy + 34f * sy), strokeWidth = 9f * sx, cap = StrokeCap.Round)
    drawLine(color, Offset(80f * sx, oy + 20f * sy), Offset(66f * sx, oy + 34f * sy), strokeWidth = 9f * sx, cap = StrokeCap.Round)

    // Thick rounded TV frame: rect(14, 34, 92, 64, rx=18)
    drawRoundRect(
        color = color,
        topLeft = Offset(14f * sx, oy + 34f * sy),
        size = Size(92f * sx, 64f * sy),
        cornerRadius = CornerRadius(18f * sx, 18f * sy),
        style = Stroke(width = 10f * sx)
    )

    // Stubby round bottom feet
    drawCircle(color, radius = 6f * sx, center = Offset(34f * sx, oy + 102f * sy))
    drawCircle(color, radius = 6f * sx, center = Offset(86f * sx, oy + 102f * sy))

    // Iconic tilted rectangular sleepy bar eyes (-12deg left / +12deg right) with blink scaling
    val eh = (7.5f * eyeScaleY).coerceAtLeast(1.4f)
    val ey = 60.75f - eh / 2f
    rotate(degrees = -12f, pivot = Offset(41f * sx, oy + 60.75f * sy)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(31f * sx, oy + ey * sy),
            size = Size(20f * sx, eh * sy),
            cornerRadius = CornerRadius(1.5f * sx, 1.5f * sy)
        )
    }
    rotate(degrees = 12f, pivot = Offset(79f * sx, oy + 60.75f * sy)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(69f * sx, oy + ey * sy),
            size = Size(20f * sx, eh * sy),
            cornerRadius = CornerRadius(1.5f * sx, 1.5f * sy)
        )
    }

    // Cute 'w' cat mouth
    val mouth = Path().apply {
        moveTo(49f * sx, oy + 77f * sy)
        quadraticTo(54.5f * sx, oy + 84f * sy, 60f * sx, oy + 77f * sy)
        quadraticTo(65.5f * sx, oy + 84f * sy, 71f * sx, oy + 77f * sy)
    }
    drawPath(mouth, color = color, style = Stroke(width = 5.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Unified top-bar brand icon matching the redrawn Little-TV */
@Composable
fun OndaLittleTvLogo(modifier: Modifier = Modifier, size: Dp = 26.dp, tint: Color = Color(0xFFFB7299)) {
    Canvas(modifier = modifier.size(size)) {
        drawRedrawnLittleTv(tint, eyeScaleY = 1f)
    }
}

/** Exact 1:1 port of user's mode-splash transition: spring pop-in + blink + "哔哩哔哩 (゜-゜)つロ 干杯~" */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaSplashScreen() {
    val p = LocalOndaPalette.current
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

    Box(Modifier.fillMaxSize().background(Color(0xFF12141A)), contentAlignment = Alignment.Center) {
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
                "Onda",
                color = pink,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = tagAlpha
                    translationY = tagTy.dp.toPx()
                }
            )
            Text(
                "哔哩哔哩 (゜-゜)つロ 干杯~",
                color = Color(0xAAFFFFFF),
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

/** Plan C Sakura-Pink Loader: antenna radio-wave signal pulses + gentle bob + blinking tilted eyes */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaTvLoadingIndicator(label: String, speedText: String = "", modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "tv_signal")
    val bobY by inf.animateFloat(
        initialValue = 0f,
        targetValue = -4.5f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bobY"
    )
    val wave1 by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "w1"
    )
    val wave2 by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, delayMillis = 350, easing = LinearEasing), RepeatMode.Restart),
        label = "w2"
    )
    val eyeScaleY by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3200
                1f at 0
                1f at 1344
                0.15f at 1440
                1f at 1536
                1f at 3200
            }
        ),
        label = "blink"
    )
    val dot1 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "d1")
    val dot2 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(700, delayMillis = 180), RepeatMode.Reverse), label = "d2")
    val dot3 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(700, delayMillis = 360), RepeatMode.Reverse), label = "d3")
    val pink = Color(0xFFFB7299)
    val lightPink = Color(0xFFFF9EB8)

    Column(
        modifier = modifier
            .background(Color(0xB80E1014), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(18.dp))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            Modifier.size(width = 72.dp, height = 78.dp).graphicsLayer {
                translationY = bobY.dp.toPx()
            }
        ) {
            val sx = size.width / 120f
            val topSpace = 14f * sx
            // Ascending radio signal wave 1
            val a1 = if (wave1 < 0.4f) wave1 / 0.4f else (1f - (wave1 - 0.4f) / 0.6f).coerceIn(0f, 1f)
            val dy1 = (3f - 10f * wave1) * sx
            val p1 = Path().apply {
                moveTo(44f * sx, 18f * sx + dy1)
                quadraticTo(60f * sx, 6f * sx + dy1, 76f * sx, 18f * sx + dy1)
            }
            drawPath(p1, color = pink.copy(alpha = a1 * 0.95f), style = Stroke(width = 4.5f * sx, cap = StrokeCap.Round))

            // Ascending radio signal wave 2
            val a2 = if (wave2 < 0.4f) wave2 / 0.4f else (1f - (wave2 - 0.4f) / 0.6f).coerceIn(0f, 1f)
            val dy2 = (3f - 10f * wave2) * sx
            val p2 = Path().apply {
                moveTo(35f * sx, 11f * sx + dy2)
                quadraticTo(60f * sx, -4f * sx + dy2, 85f * sx, 11f * sx + dy2)
            }
            drawPath(p2, color = lightPink.copy(alpha = a2 * 0.85f), style = Stroke(width = 4f * sx, cap = StrokeCap.Round))

            drawRedrawnLittleTv(pink, eyeScaleY = eyeScaleY, topOffset = topSpace)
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

/** Official-style Bilibili Triple-Like (一键三连) Charge Ring + Overshoot Spring + Particle Burst! */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaTripleChargeOverlay(progress: Float, burst: Boolean = false, modifier: Modifier = Modifier) {
    val pink = Color(0xFFFB7299)
    val gold = Color(0xFFFFC857)
    val clamped = progress.coerceIn(0f, 1f)
    val burstAnim = remember { Animatable(0f) }
    LaunchedEffect(burst) {
        if (burst) {
            burstAnim.snapTo(0f)
            burstAnim.animateTo(1f, animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing))
        } else {
            burstAnim.snapTo(0f)
        }
    }
    val bt = burstAnim.value
    val scaleBoost = when {
        burst -> {
            if (bt < 0.35f) 1f + 0.28f * (bt / 0.35f)
            else 1.28f - 0.28f * ((bt - 0.35f) / 0.65f)
        }
        else -> 1f + 0.08f * clamped
    }
    val shake = if (!burst && clamped > 0.05f && clamped < 0.99f) {
        (kotlin.math.sin(clamped * 54.0) * 2.2).toFloat()
    } else 0f

    Column(
        modifier = modifier
            .background(Color(0xDC11131A), RoundedCornerShape(22.dp))
            .border(1.5.dp, if (burst) pink else Color(0x2EFFFFFF), RoundedCornerShape(22.dp))
            .padding(horizontal = 30.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("点赞", "投币", "收藏").forEachIndexed { idx, title ->
                val activeColor = if (burst || clamped >= 0.95f) pink else Color(0xEEFFFFFF)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier.size(64.dp).graphicsLayer {
                            translationX = shake.dp.toPx()
                            scaleX = scaleBoost
                            scaleY = scaleBoost
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val r = size.minDimension * 0.42f
                            val st = 3.5.dp.toPx()

                            // Base subtle circle + 360deg sakura-pink charge ring
                            drawCircle(color = Color(0x28FFFFFF), radius = r, style = Stroke(width = st))
                            val sweep = if (burst) 360f else 360f * clamped
                            drawArc(
                                color = pink,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(cx - r, cy - r),
                                size = Size(r * 2f, r * 2f),
                                style = Stroke(width = st, cap = StrokeCap.Round)
                            )

                            // Burst halo & 10 radial sparkle particles
                            if (burst && bt > 0f) {
                                val haloAlpha = (1f - bt).coerceIn(0f, 1f)
                                drawCircle(
                                    color = pink.copy(alpha = haloAlpha * 0.55f),
                                    radius = r * (1f + 0.55f * bt),
                                    style = Stroke(width = (3.dp.toPx() * haloAlpha).coerceAtLeast(0.5f))
                                )
                                for (pIdx in 0 until 10) {
                                    val ang = (pIdx * 36.0 + idx * 12.0) * kotlin.math.PI / 180.0
                                    val dist = r * (0.95f + 0.72f * bt)
                                    val px = cx + (kotlin.math.cos(ang) * dist).toFloat()
                                    val py = cy + (kotlin.math.sin(ang) * dist).toFloat()
                                    val pColor = if (pIdx % 2 == 0) pink else gold
                                    drawCircle(pColor.copy(alpha = haloAlpha), radius = (3.2f * (1f - bt * 0.4f)).dp.toPx(), center = Offset(px, py))
                                }
                            }

                            // Crisp vector icon inside circle (0=Thumb, 1=Bili Coin, 2=Star)
                            val ic = activeColor
                            val s = size.minDimension / 64f
                            when (idx) {
                                0 -> {
                                    // Vector Thumbs-Up
                                    val pThumb = Path().apply {
                                        moveTo(22f * s, 31f * s)
                                        lineTo(29f * s, 31f * s)
                                        lineTo(32f * s, 21f * s)
                                        quadraticTo(33f * s, 19f * s, 35.5f * s, 20f * s)
                                        quadraticTo(37.5f * s, 21f * s, 36.5f * s, 28f * s)
                                        lineTo(43f * s, 28f * s)
                                        quadraticTo(46f * s, 28f * s, 45.2f * s, 32f * s)
                                        lineTo(43.2f * s, 41f * s)
                                        quadraticTo(42.4f * s, 44f * s, 39f * s, 44f * s)
                                        lineTo(22f * s, 44f * s)
                                        close()
                                    }
                                    drawPath(pThumb, color = ic)
                                    drawRoundRect(ic, Offset(18f * s, 31f * s), Size(4.5f * s, 13f * s), CornerRadius(2f * s, 2f * s))
                                }
                                1 -> {
                                    // Vector Bilibili Coin
                                    drawCircle(ic, radius = 13f * s, center = Offset(cx, cy), style = Stroke(width = 2.8f * s))
                                    drawLine(ic, Offset(cx - 5f * s, cy - 5f * s), Offset(cx + 5f * s, cy - 5f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                                    drawLine(ic, Offset(cx, cy - 5f * s), Offset(cx, cy + 7f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                                    drawLine(ic, Offset(cx - 5f * s, cy + 1f * s), Offset(cx + 5f * s, cy + 1f * s), strokeWidth = 2.4f * s, cap = StrokeCap.Round)
                                }
                                else -> {
                                    // Vector 5-point Star
                                    val star = Path()
                                    val outerR = 13.5f * s
                                    val innerR = 6.0f * s
                                    for (k in 0 until 10) {
                                        val rad = if (k % 2 == 0) outerR else innerR
                                        val a = (-90.0 + k * 36.0) * kotlin.math.PI / 180.0
                                        val sx = cx + (kotlin.math.cos(a) * rad).toFloat()
                                        val sy = cy + (kotlin.math.sin(a) * rad).toFloat()
                                        if (k == 0) star.moveTo(sx, sy) else star.lineTo(sx, sy)
                                    }
                                    star.close()
                                    drawPath(star, color = ic)
                                }
                            }
                        }
                    }
                    Text(title, color = if (burst || clamped >= 0.95f) pink else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text(
            if (burst) "一键三连成功！" else "持续按住确认键蓄力三连，松手取消",
            color = if (burst) pink else Color(0xCCFFFFFF),
            fontSize = 12.sp,
            fontWeight = if (burst) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/** Apple tvOS × Bilibili Clean Center Seek Pill */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaSeekCenterBadge(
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
fun OndaSkeletonGrid(modifier: Modifier = Modifier) {
    val p = LocalOndaPalette.current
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


enum class InteractIconType { LIKE, DISLIKE, COIN, FAV }

/** Vector-drawn Like / Coin / Favorite TV button with Default, Focused (1.05x + pink border), and Activated (#FB7299 fill) states */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaInteractIconButton(
    type: InteractIconType,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val pink = Color(0xFFFB7299)
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "ib_sc"
    )
    val bg = when {
        focused -> pink
        active -> pink.copy(alpha = 0.22f)
        else -> Color(0x1EFFFFFF)
    }
    val borderCol = when {
        focused -> Color.White
        active -> pink.copy(alpha = 0.72f)
        else -> Color(0x30FFFFFF)
    }
    val contentCol = when {
        focused -> Color.White
        active -> pink
        else -> Color(0xEEFFFFFF)
    }

    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .background(bg, RoundedCornerShape(999.dp))
            .border(if (focused) 1.8.dp else 1.dp, borderCol, RoundedCornerShape(999.dp))
            .padding(horizontal = 13.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(Modifier.size(16.dp)) {
            val s = size.minDimension / 24f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val fillStyle = if (active || focused) androidx.compose.ui.graphics.drawscope.Fill else Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (type) {
                InteractIconType.LIKE -> {
                    val thumb = Path().apply {
                        moveTo(8.5f * s, 10.5f * s)
                        lineTo(12.2f * s, 4.5f * s)
                        quadraticTo(13.2f * s, 3f * s, 14.8f * s, 3.8f * s)
                        quadraticTo(16f * s, 4.5f * s, 15.2f * s, 9.2f * s)
                        lineTo(19.2f * s, 9.2f * s)
                        quadraticTo(21.4f * s, 9.2f * s, 20.8f * s, 12f * s)
                        lineTo(19.4f * s, 18.2f * s)
                        quadraticTo(18.8f * s, 20.2f * s, 16.6f * s, 20.2f * s)
                        lineTo(8.5f * s, 20.2f * s)
                        close()
                    }
                    drawPath(thumb, color = contentCol, style = fillStyle)
                    drawRoundRect(
                        color = contentCol,
                        topLeft = Offset(3.2f * s, 10.5f * s),
                        size = Size(3.6f * s, 9.7f * s),
                        cornerRadius = CornerRadius(1.4f * s, 1.4f * s),
                        style = fillStyle
                    )
                }
                InteractIconType.DISLIKE -> {
                    val thumbDown = Path().apply {
                        moveTo(8.5f * s, 13.5f * s)
                        lineTo(12.2f * s, 19.5f * s)
                        quadraticTo(13.2f * s, 21f * s, 14.8f * s, 20.2f * s)
                        quadraticTo(16f * s, 19.5f * s, 15.2f * s, 14.8f * s)
                        lineTo(19.2f * s, 14.8f * s)
                        quadraticTo(21.4f * s, 14.8f * s, 20.8f * s, 12f * s)
                        lineTo(19.4f * s, 5.8f * s)
                        quadraticTo(19f * s, 4f * s, 17f * s, 4f * s)
                        lineTo(8.5f * s, 4f * s)
                        close()
                    }
                    drawPath(thumbDown, color = contentCol, style = fillStyle)
                    drawRoundRect(
                        color = contentCol,
                        topLeft = Offset(3f * s, 4f * s),
                        size = Size(3.6f * s, 10.5f * s),
                        cornerRadius = CornerRadius(1.5f * s, 1.5f * s),
                        style = fillStyle
                    )
                }
                InteractIconType.COIN -> {
                    if (active && !focused) {
                        drawCircle(color = contentCol, radius = 9.8f * s, center = Offset(cx, cy))
                        val inner = Color(0xFF16181E)
                        drawLine(inner, Offset(cx - 4f * s, cy - 3.6f * s), Offset(cx + 4f * s, cy - 3.6f * s), strokeWidth = 2.0f * s, cap = StrokeCap.Round)
                        drawLine(inner, Offset(cx, cy - 3.6f * s), Offset(cx, cy + 5.2f * s), strokeWidth = 2.0f * s, cap = StrokeCap.Round)
                        drawLine(inner, Offset(cx - 3.6f * s, cy + 0.8f * s), Offset(cx + 3.6f * s, cy + 0.8f * s), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
                    } else {
                        drawCircle(color = contentCol, radius = 9.4f * s, center = Offset(cx, cy), style = Stroke(width = 1.9f * s))
                        drawLine(contentCol, Offset(cx - 3.8f * s, cy - 3.4f * s), Offset(cx + 3.8f * s, cy - 3.4f * s), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
                        drawLine(contentCol, Offset(cx, cy - 3.4f * s), Offset(cx, cy + 4.8f * s), strokeWidth = 1.8f * s, cap = StrokeCap.Round)
                        drawLine(contentCol, Offset(cx - 3.4f * s, cy + 0.8f * s), Offset(cx + 3.4f * s, cy + 0.8f * s), strokeWidth = 1.7f * s, cap = StrokeCap.Round)
                    }
                }
                InteractIconType.FAV -> {
                    val star = Path()
                    val outerR = 10.0f * s
                    val innerR = 4.5f * s
                    for (k in 0 until 10) {
                        val rad = if (k % 2 == 0) outerR else innerR
                        val a = (-90.0 + k * 36.0) * kotlin.math.PI / 180.0
                        val sx = cx + (kotlin.math.cos(a) * rad).toFloat()
                        val sy = cy + (kotlin.math.sin(a) * rad).toFloat()
                        if (k == 0) star.moveTo(sx, sy) else star.lineTo(sx, sy)
                    }
                    star.close()
                    drawPath(star, color = contentCol, style = fillStyle)
                }
            }
        }
        Text(
            label,
            color = contentCol,
            fontSize = 12.5.sp,
            fontWeight = if (focused || active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}


/**
 * Apple tvOS Liquid / Frosted Glass surface tuned for zero-OOM 60fps Android TV rendering:
 * layered translucent smoked-glass depth + crisp top-to-bottom specular perimeter rim.
 */
@Composable
fun Modifier.tvOsGlassSurface(
    shape: Shape = RoundedCornerShape(22.dp),
    dark: Boolean = true,
    focused: Boolean = false
): Modifier {
    val gMode = com.poixtig.onda.ui.theme.LocalOndaGlassMode.current
    if (gMode == com.poixtig.onda.data.prefs.LiquidGlassMode.SOLID) {
        val solidBg = if (dark) Color(0xFF161820) else Color(0xFFFFFFFF)
        val solidRim = when {
            focused -> if (dark) Color(0xE6FFFFFF) else Color(0xFF141518)
            dark -> Color(0x38FFFFFF)
            else -> Color(0x28000000)
        }
        return this
            .clip(shape)
            .background(solidBg, shape)
            .border(if (focused) 1.5.dp else 1.dp, solidRim, shape)
    }
    val bgBrush = if (dark) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF141927).copy(alpha = gMode.alphaTopDark),
                Color(0xFF0A0D16).copy(alpha = gMode.alphaBottomDark)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFFFFFFF).copy(alpha = gMode.alphaTopLight),
                Color(0xFFEEF2F8).copy(alpha = gMode.alphaBottomLight)
            )
        )
    }
    val rimBrush = if (focused) {
        Brush.linearGradient(
            colors = listOf(Color(0xF2FFFFFF), Color(0x55FFFFFF), Color(0xB8FFFFFF))
        )
    } else if (dark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = gMode.rimAlpha),
                Color(0x16FFFFFF),
                Color.White.copy(alpha = gMode.rimAlpha * 0.52f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0x44FFFFFF), Color(0x18000000), Color(0x2A000000))
        )
    }
    return this
        .clip(shape)
        .background(bgBrush, shape)
        .then(
            run {
                val reduceMotion = com.poixtig.onda.ui.theme.LocalOndaReduceMotion.current
                val glint = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(-0.6f) }
                androidx.compose.runtime.LaunchedEffect(focused, reduceMotion) {
                    if (focused && !reduceMotion) {
                        glint.snapTo(-0.5f)
                        glint.animateTo(1.5f, androidx.compose.animation.core.tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                    }
                }
                val gp = glint.value
                Modifier.drawWithCache {
                    val topSheen = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (dark) (if (focused) 0.18f else 0.11f) else 0.30f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = (size.height * 0.20f).coerceAtLeast(14f)
                    )
                    val bottomCaustic = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (dark) 0.06f else 0.12f)
                        ),
                        startY = (size.height * 0.78f).coerceAtLeast(0f),
                        endY = size.height
                    )
                    onDrawBehind {
                        drawRect(brush = topSheen)
                        drawRect(brush = bottomCaustic)
                        if (focused && gp > -0.45f && gp < 1.45f) {
                            val cx = size.width * gp
                            val sweep = Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color(0x30FFFFFF), Color.Transparent),
                                start = androidx.compose.ui.geometry.Offset(cx - size.height * 0.7f, 0f),
                                end = androidx.compose.ui.geometry.Offset(cx + size.height * 0.7f, size.height)
                            )
                            drawRect(brush = sweep)
                        }
                    }
                }
            }
        )
        .border(if (focused) 1.5.dp else 1.dp, rimBrush, shape)
}


/**
 * Two-stage zero-jank smooth scroll-to-top for Android TV LazyVerticalGrid:
 * - For deep scroll positions (>12 items), silently anchors to index 8 first so intermediate
 *   hundreds of off-screen covers are never decoded, then glides smoothly with FastOutSlowIn.
 * - For shallow positions, glides smoothly with FastOutSlowIn deceleration instead of snapping.
 */
suspend fun LazyGridState.smoothScrollToTop() {
    if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) return
    val rowHeightPx = layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height?.toFloat()?.coerceAtLeast(140f) ?: 220f
    if (firstVisibleItemIndex > 12) {
        scrollToItem(8, 0)
        animateScrollBy(-(rowHeightPx * 2.4f), tween(durationMillis = 270, easing = FastOutSlowInEasing))
        if (firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > 0) scrollToItem(0, 0)
    } else {
        val approxRows = (firstVisibleItemIndex / 4f).coerceAtLeast(0.5f)
        val distPx = (approxRows * rowHeightPx + firstVisibleItemScrollOffset).coerceIn(180f, rowHeightPx * 3.5f)
        animateScrollBy(-distPx, tween(durationMillis = 230, easing = FastOutSlowInEasing))
        if (firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > 0) scrollToItem(0, 0)
    }
}


private const val ONDA_AGSL_LENS_SHADER = """
    uniform shader content;
    uniform float2 resolution;
    uniform float strength;
    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        float2 centered = uv - float2(0.5, 0.5);
        float dist = length(centered);
        float warp = 1.0 - strength * smoothstep(0.28, 0.72, dist);
        float2 refracted = (centered * warp + float2(0.5, 0.5)) * resolution;
        half4 col = content.eval(clamp(refracted, float2(0.0), resolution - float2(1.0)));
        return col;
    }
"""

@Composable
fun Modifier.ondaLiquidGlassBackdrop(active: Boolean): Modifier {
    if (com.poixtig.onda.ui.theme.LocalOndaGlassMode.current == com.poixtig.onda.data.prefs.LiquidGlassMode.SOLID) return this
    val blurRadius by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (active) 18f else 0f,
        animationSpec = androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "lg_blur"
    )
    val lensStrength by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (active) 0.035f else 0f,
        animationSpec = androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "lg_lens"
    )
    val cachedShader = androidx.compose.runtime.remember {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            runCatching { android.graphics.RuntimeShader(ONDA_AGSL_LENS_SHADER) }.getOrNull()
        } else null
    }
    if (!blurRadius.isFinite() || blurRadius < 1.5f) return this
    val safeR = blurRadius.coerceIn(1.5f, 20f)
    return this.graphicsLayer {
        renderEffect = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                val blur = android.graphics.RenderEffect.createBlurEffect(
                    safeR, safeR, android.graphics.Shader.TileMode.CLAMP
                )
                val sh = cachedShader
                if (sh != null && size.width > 1f && size.height > 1f && lensStrength > 0.002f) {
                    sh.setFloatUniform("resolution", size.width, size.height)
                    sh.setFloatUniform("strength", lensStrength.coerceIn(0f, 0.05f))
                    android.graphics.RenderEffect.createChainEffect(
                        android.graphics.RenderEffect.createRuntimeShaderEffect(sh, "content"),
                        blur
                    ).asComposeRenderEffect()
                } else {
                    blur.asComposeRenderEffect()
                }
            } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                android.graphics.RenderEffect.createBlurEffect(
                    safeR, safeR, android.graphics.Shader.TileMode.CLAMP
                ).asComposeRenderEffect()
            } else null
        }.getOrNull()
    }
}
