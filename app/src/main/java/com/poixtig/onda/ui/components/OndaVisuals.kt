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

/** Reference official-style 120x120 Little-TV matching the new minimalist sakura-pink & white app icon */
private fun DrawScope.drawRedrawnLittleTv(
    color: Color,
    eyeScaleY: Float = 1f,
    eyeOffsetX: Float = 0f,
    topOffset: Float = 0f
) {
    val sx = size.width / 120f
    val sy = (size.height - topOffset) / 120f
    val oy = topOffset

    // V-shaped chunky round antennae
    drawLine(color, Offset(40f * sx, oy + 20f * sy), Offset(54f * sx, oy + 34f * sy), strokeWidth = 9.2f * sx, cap = StrokeCap.Round)
    drawLine(color, Offset(80f * sx, oy + 20f * sy), Offset(66f * sx, oy + 34f * sy), strokeWidth = 9.2f * sx, cap = StrokeCap.Round)

    // Thick rounded TV frame: rect(14, 34, 92, 64, rx=18)
    drawRoundRect(
        color = color,
        topLeft = Offset(14f * sx, oy + 34f * sy),
        size = Size(92f * sx, 64f * sy),
        cornerRadius = CornerRadius(18f * sx, 18f * sy),
        style = Stroke(width = 10.5f * sx)
    )

    // Stubby round bottom feet
    drawCircle(color, radius = 6.2f * sx, center = Offset(34f * sx, oy + 102f * sy))
    drawCircle(color, radius = 6.2f * sx, center = Offset(86f * sx, oy + 102f * sy))

    // Iconic tilted rectangular bar eyes (-12deg left / +12deg right) with optional blink & horizontal scan offset
    val eh = (7.8f * eyeScaleY).coerceAtLeast(1.4f)
    val ey = 60.75f - eh / 2f
    val ex = eyeOffsetX
    rotate(degrees = -12f, pivot = Offset((41f + ex) * sx, oy + 60.75f * sy)) {
        drawRoundRect(
            color = color,
            topLeft = Offset((31f + ex) * sx, oy + ey * sy),
            size = Size(20f * sx, eh * sy),
            cornerRadius = CornerRadius(1.5f * sx, 1.5f * sy)
        )
    }
    rotate(degrees = 12f, pivot = Offset((79f + ex) * sx, oy + 60.75f * sy)) {
        drawRoundRect(
            color = color,
            topLeft = Offset((69f + ex) * sx, oy + ey * sy),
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
    drawPath(mouth, color = color, style = Stroke(width = 5.4f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Unified top-bar brand icon matching the redrawn Little-TV */
@Composable
fun OndaLittleTvLogo(modifier: Modifier = Modifier, size: Dp = 26.dp, tint: Color = Color(0xFFFB7299)) {
    Canvas(modifier = modifier.size(size)) {
        drawRedrawnLittleTv(tint, eyeScaleY = 1f)
    }
}

/** Redesigned Minimalist Splash Screen: full-bleed Sakura Pink (#FB7299) + pure white Little-TV matching launcher & TV banner 1:1 */
@Composable
fun OndaSplashScreen() {
    val sakuraPink = Color(0xFFFB7299)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, animationSpec = tween(durationMillis = 1450, easing = LinearEasing))
    }
    val t = anim.value

    val tvAlpha = when {
        t < 0.18f -> (t / 0.18f)
        t < 0.78f -> 1f
        else -> (1f - (t - 0.78f) / 0.22f).coerceIn(0f, 1f)
    }
    val tvScale = when {
        t < 0.20f -> 0.74f + (1.05f - 0.74f) * (t / 0.20f)
        t < 0.30f -> 1.05f + (0.985f - 1.05f) * ((t - 0.20f) / 0.10f)
        t < 0.38f -> 0.985f + (1.0f - 0.985f) * ((t - 0.30f) / 0.08f)
        t < 0.78f -> 1.0f
        else -> 1.0f + 0.08f * ((t - 0.78f) / 0.22f)
    }
    val eyeScaleY = when {
        t in 0.40f..0.46f -> 1f - 0.88f * ((t - 0.40f) / 0.06f)
        t in 0.46f..0.52f -> 0.12f + 0.88f * ((t - 0.46f) / 0.06f)
        else -> 1f
    }

    Box(Modifier.fillMaxSize().background(sakuraPink), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.size(124.dp).graphicsLayer {
                alpha = tvAlpha
                scaleX = tvScale
                scaleY = tvScale
            }
        ) {
            drawRedrawnLittleTv(Color.White, eyeScaleY = eyeScaleY)
        }
    }
}

/** Scenario 1: Player buffering / stream startup — compact dark capsule + mini sakura TV + dual radio-wave signal + speed */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaPlayerBufferLoader(label: String, speedText: String = "", modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "player_buf")
    val bobY by inf.animateFloat(
        initialValue = 0f,
        targetValue = -3.2f,
        animationSpec = infiniteRepeatable(tween(680, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bobY"
    )
    val wave1 by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "w1"
    )
    val wave2 by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, delayMillis = 360, easing = LinearEasing), RepeatMode.Restart),
        label = "w2"
    )
    val eyeScaleY by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3000
                1f at 0
                1f at 1280
                0.15f at 1370
                1f at 1460
                1f at 3000
            }
        ),
        label = "blink"
    )
    val pink = Color(0xFFFB7299)
    val lightPink = Color(0xFFFFA8C1)

    Row(
        modifier = modifier
            .background(Color(0xC40B0D12), RoundedCornerShape(999.dp))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(999.dp))
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Canvas(
            Modifier.size(width = 40.dp, height = 44.dp).graphicsLayer {
                translationY = bobY.dp.toPx()
            }
        ) {
            val sx = size.width / 120f
            val topSpace = 16f * sx
            val a1 = if (wave1 < 0.4f) wave1 / 0.4f else (1f - (wave1 - 0.4f) / 0.6f).coerceIn(0f, 1f)
            val dy1 = (4f - 12f * wave1) * sx
            val p1 = Path().apply {
                moveTo(42f * sx, 20f * sx + dy1)
                quadraticTo(60f * sx, 6f * sx + dy1, 78f * sx, 20f * sx + dy1)
            }
            drawPath(p1, color = pink.copy(alpha = a1 * 0.95f), style = Stroke(width = 5.5f * sx, cap = StrokeCap.Round))

            val a2 = if (wave2 < 0.4f) wave2 / 0.4f else (1f - (wave2 - 0.4f) / 0.6f).coerceIn(0f, 1f)
            val dy2 = (4f - 12f * wave2) * sx
            val p2 = Path().apply {
                moveTo(32f * sx, 12f * sx + dy2)
                quadraticTo(60f * sx, -4f * sx + dy2, 88f * sx, 12f * sx + dy2)
            }
            drawPath(p2, color = lightPink.copy(alpha = a2 * 0.85f), style = Stroke(width = 5f * sx, cap = StrokeCap.Round))

            drawRedrawnLittleTv(pink, eyeScaleY = eyeScaleY, topOffset = topSpace)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = Color(0xF2FFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            if (speedText.isNotBlank()) {
                Text(speedText, color = pink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Compatibility alias for player buffering loader */
@Composable
fun OndaTvLoadingIndicator(label: String, speedText: String = "", modifier: Modifier = Modifier) {
    OndaPlayerBufferLoader(label = label, speedText = speedText, modifier = modifier)
}

/** Scenario 3A: Search Results Loader — sleek rotating magnifying-glass & orbiting constellation scanner */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaSearchRadarLoader(label: String, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "search_constellation")
    val orbitDeg by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit"
    )
    val counterDeg by inf.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "counter"
    )
    val lensPulse by inf.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val ringWave by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "wave"
    )
    val pink = Color(0xFFFB7299)
    val cyan = Color(0xFF54D2FF)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = size.minDimension * 0.46f
                val minR = size.minDimension * 0.25f

                // Soft expanding radar wave
                drawCircle(
                    color = pink.copy(alpha = (1f - ringWave) * 0.35f),
                    radius = minR + (maxR - minR) * ringWave,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.8.dp.toPx())
                )

                // Outer dashed-arc scanner ring
                rotate(degrees = orbitDeg, pivot = Offset(cx, cy)) {
                    val rOut = size.minDimension * 0.39f
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Color.Transparent, pink.copy(alpha = 0.88f), Color.Transparent)),
                        startAngle = 0f,
                        sweepAngle = 210f,
                        useCenter = false,
                        topLeft = Offset(cx - rOut, cy - rOut),
                        size = Size(rOut * 2f, rOut * 2f),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Orbiting sakura node
                    drawCircle(color = pink, radius = 3.8.dp.toPx(), center = Offset(cx + rOut, cy))
                }

                // Inner counter-rotating cyan arc
                rotate(degrees = counterDeg, pivot = Offset(cx, cy)) {
                    val rIn = size.minDimension * 0.28f
                    drawArc(
                        color = cyan.copy(alpha = 0.72f),
                        startAngle = 30f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(cx - rIn, cy - rIn),
                        size = Size(rIn * 2f, rIn * 2f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawCircle(color = cyan, radius = 2.6.dp.toPx(), center = Offset(cx - rIn, cy))
                }

                // Crisp Vector Magnifying Glass at center
                val glassR = 13.dp.toPx() * lensPulse
                val gcx = cx - 2.5.dp.toPx()
                val gcy = cy - 2.5.dp.toPx()
                drawCircle(
                    color = Color(0x28FB7299),
                    radius = glassR,
                    center = Offset(gcx, gcy)
                )
                drawCircle(
                    color = Color.White,
                    radius = glassR,
                    center = Offset(gcx, gcy),
                    style = Stroke(width = 2.8.dp.toPx())
                )
                // Lens specular highlight arc
                drawArc(
                    color = Color(0xCCFFFFFF),
                    startAngle = 205f,
                    sweepAngle = 55f,
                    useCenter = false,
                    topLeft = Offset(gcx - glassR * 0.65f, gcy - glassR * 0.65f),
                    size = Size(glassR * 1.3f, glassR * 1.3f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
                // Handle
                val hx1 = gcx + glassR * 0.72f
                val hy1 = gcy + glassR * 0.72f
                val hx2 = gcx + glassR * 1.48f
                val hy2 = gcy + glassR * 1.48f
                drawLine(
                    color = pink,
                    start = Offset(hx1, hy1),
                    end = Offset(hx2, hy2),
                    strokeWidth = 3.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Text(label, color = Color(0xEBFFFFFF), fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
    }
}

/** Scenario 3B: PGC / Media Detail Loader — distinct Cinema Film-Reel & Glowing Play-Prism animation */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaMediaDetailLoader(label: String, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "media_reel")
    val reelDeg by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "reelDeg"
    )
    val prismScale by inf.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "prism"
    )
    val shimmer by inf.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "shimmer"
    )
    val pink = Color(0xFFFB7299)
    val violet = Color(0xFFA78BFA)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerR = size.minDimension * 0.40f

                // Rotating Cinema Film Sprocket Ring
                rotate(degrees = reelDeg, pivot = Offset(cx, cy)) {
                    drawCircle(
                        brush = Brush.sweepGradient(listOf(pink, violet, pink.copy(alpha = 0.35f), pink)),
                        radius = outerR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.6.dp.toPx())
                    )
                    // 6 film-reel perforation dots
                    for (i in 0 until 6) {
                        val a = (i * 60.0) * kotlin.math.PI / 180.0
                        val px = cx + (kotlin.math.cos(a) * (outerR * 0.78f)).toFloat()
                        val py = cy + (kotlin.math.sin(a) * (outerR * 0.78f)).toFloat()
                        drawCircle(
                            color = if (i % 2 == 0) pink.copy(alpha = 0.85f) else violet.copy(alpha = 0.85f),
                            radius = 3.2.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                }

                // Glowing Center Cinema Play-Prism
                val pSize = 18.dp.toPx() * prismScale
                drawCircle(
                    brush = Brush.radialGradient(listOf(pink.copy(alpha = 0.32f), Color.Transparent), center = Offset(cx, cy), radius = pSize * 1.45f),
                    radius = pSize * 1.45f,
                    center = Offset(cx, cy)
                )
                val tri = Path().apply {
                    moveTo(cx - pSize * 0.42f, cy - pSize * 0.56f)
                    lineTo(cx + pSize * 0.62f, cy)
                    lineTo(cx - pSize * 0.42f, cy + pSize * 0.56f)
                    close()
                }
                drawPath(tri, brush = Brush.linearGradient(listOf(Color.White, Color(0xFFFFC2D4))))
            }
        }
        Text(label, color = Color(0xEBFFFFFF), fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
        Box(
            Modifier
                .width(156.dp)
                .height(3.5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0x24FFFFFF))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.45f)
                    .graphicsLayer { translationX = shimmer * size.width * 1.2f }
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, pink, violet, Color.Transparent)))
            )
        }
    }
}

/** Scenario 4: Lightweight overlay / drawer / AI summary loader — mini sakura TV + 3 bouncing dots (+ shimmer bar for AI mode) */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaInlineWaveLoader(label: String, isAiMode: Boolean = false, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "inline_wave")
    val d1 by inf.animateFloat(0f, -5f, infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "d1")
    val d2 by inf.animateFloat(0f, -5f, infiniteRepeatable(tween(520, delayMillis = 140, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "d2")
    val d3 by inf.animateFloat(0f, -5f, infiniteRepeatable(tween(520, delayMillis = 280, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "d3")
    val barShift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "bar")
    val pink = Color(0xFFFB7299)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OndaLittleTvLogo(size = 24.dp, tint = pink)
            Text(label, color = Color(0xE5FFFFFF), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(d1, d2, d3).forEach { dy ->
                    Box(
                        Modifier
                            .size(5.dp)
                            .graphicsLayer { translationY = dy.dp.toPx() }
                            .clip(RoundedCornerShape(999.dp))
                            .background(pink)
                    )
                }
            }
        }
        if (isAiMode) {
            Box(
                Modifier
                    .width(220.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x26FFFFFF))
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.42f)
                        .graphicsLayer { translationX = (barShift * 2.2f - 0.6f) * size.width }
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, pink, Color(0xFFFFB2C8), Color.Transparent)))
                )
            }
        }
    }
}

/** Scenario 5: Bottom pagination load-more bar — 18dp nodding mini sakura TV + animated dots */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaFooterLoadMoreBar(label: String = "正在加载更多", modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "footer_more")
    val nodY by inf.animateFloat(0f, -2.5f, infiniteRepeatable(tween(560, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "nod")
    val a1 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "a1")
    val a2 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600, delayMillis = 160), RepeatMode.Reverse), label = "a2")
    val a3 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600, delayMillis = 320), RepeatMode.Reverse), label = "a3")
    val pink = Color(0xFFFB7299)

    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OndaLittleTvLogo(
            size = 18.dp,
            tint = pink,
            modifier = Modifier.graphicsLayer { translationY = nodY.dp.toPx() }
        )
        Spacer(Modifier.width(8.dp))
        Text(label.trimEnd('.', '…'), color = Color(0xCCFFFFFF), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        Text(".", color = pink.copy(alpha = a1), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(".", color = pink.copy(alpha = a2), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(".", color = pink.copy(alpha = a3), fontSize = 13.sp, fontWeight = FontWeight.Bold)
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

/** Scenario 2: Feed & UP Space first-screen Skeleton Grid with subtle Sakura-Pink shimmer sweep */
@Composable
fun OndaSkeletonGrid(modifier: Modifier = Modifier) {
    val p = LocalOndaPalette.current
    val inf = rememberInfiniteTransition(label = "skel_sakura")
    val shift by inf.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "skel_shift"
    )
    val baseCol = p.surfaceElevated.copy(alpha = 0.65f)
    val sakuraHighlight = Color(0x38FB7299)
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(baseCol, sakuraHighlight, baseCol),
        start = Offset(shift * 420f - 220f, 0f),
        end = Offset(shift * 420f + 220f, 220f)
    )
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        modifier = modifier.fillMaxSize()
    ) {
        items(8) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(14.dp)).background(shimmerBrush))
                Box(Modifier.fillMaxWidth(0.84f).height(14.dp).clip(RoundedCornerShape(5.dp)).background(shimmerBrush))
                Box(Modifier.fillMaxWidth(0.52f).height(11.dp).clip(RoundedCornerShape(5.dp)).background(shimmerBrush))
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

fun formatOndaStatCount(count: Long): String = when {
    count <= 0L -> ""
    count >= 100_000_000L -> "%.1f亿".format(count / 100_000_000f)
    count >= 10_000L -> "%.1f万".format(count / 10_000f)
    else -> count.toString()
}

fun formatOndaDuration(sec: Long): String {
    if (sec <= 0L) return ""
    val h = sec / 3600L
    val m = (sec % 3600L) / 60L
    val s = sec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/** Bilibili-style bottom stat bar for video cards: [PlayIcon count] [DanmakuIcon count] ... [Duration] */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaVideoStatBar(
    viewCount: Long,
    danmakuCount: Long,
    durationSec: Long,
    progressSec: Long = 0L,
    modifier: Modifier = Modifier
) {
    val p = LocalOndaPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (viewCount > 0L) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(12.dp)) {
                        val s = size.minDimension / 24f
                        drawRoundRect(
                            color = Color(0xEEFFFFFF),
                            topLeft = Offset(2f * s, 4.5f * s),
                            size = Size(20f * s, 15f * s),
                            cornerRadius = CornerRadius(4f * s, 4f * s),
                            style = Stroke(width = 2.0f * s)
                        )
                        val tri = Path().apply {
                            moveTo(9.8f * s, 8.6f * s)
                            lineTo(16.2f * s, 12f * s)
                            lineTo(9.8f * s, 15.4f * s)
                            close()
                        }
                        drawPath(tri, color = Color(0xEEFFFFFF))
                    }
                    Text(formatOndaStatCount(viewCount), color = Color(0xF2FFFFFF), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(12.dp)) {
                    val s = size.minDimension / 24f
                    drawRoundRect(
                        color = Color(0xEEFFFFFF),
                        topLeft = Offset(2f * s, 4.5f * s),
                        size = Size(20f * s, 15f * s),
                        cornerRadius = CornerRadius(4f * s, 4f * s),
                        style = Stroke(width = 2.0f * s)
                    )
                    drawLine(Color(0xEEFFFFFF), Offset(6f * s, 9.5f * s), Offset(13.5f * s, 9.5f * s), strokeWidth = 2.0f * s, cap = StrokeCap.Round)
                    drawLine(Color(0xEEFFFFFF), Offset(16f * s, 9.5f * s), Offset(18f * s, 9.5f * s), strokeWidth = 2.0f * s, cap = StrokeCap.Round)
                    drawLine(Color(0xEEFFFFFF), Offset(6f * s, 14.5f * s), Offset(9.5f * s, 14.5f * s), strokeWidth = 2.0f * s, cap = StrokeCap.Round)
                    drawLine(Color(0xEEFFFFFF), Offset(12f * s, 14.5f * s), Offset(18f * s, 14.5f * s), strokeWidth = 2.0f * s, cap = StrokeCap.Round)
                }
                Text(
                    if (danmakuCount > 0L) formatOndaStatCount(danmakuCount) else "-",
                    color = Color(0xF2FFFFFF),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        if (durationSec > 0L) {
            val isDone = progressSec > 0L && progressSec >= (durationSec * 0.95).toLong()
            Text(
                if (isDone) "已看完" else formatOndaDuration(durationSec),
                color = if (isDone) p.pink else Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** Bilibili-style bottom stat bar for live cards: [EyeIcon watchedCount] [ThumbIcon likeCount] */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaLiveStatBar(
    watchedCount: Long,
    viewCount: Long,
    likeCount: Long,
    modifier: Modifier = Modifier
) {
    val shownWatched = if (watchedCount > 0L) watchedCount else viewCount
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (shownWatched > 0L) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(12.5.dp)) {
                    val s = size.minDimension / 24f
                    val eye = Path().apply {
                        moveTo(2f * s, 12f * s)
                        quadraticTo(12f * s, 4f * s, 22f * s, 12f * s)
                        quadraticTo(12f * s, 20f * s, 2f * s, 12f * s)
                        close()
                    }
                    drawPath(eye, color = Color(0xF2FFFFFF), style = Stroke(width = 2.0f * s, join = StrokeJoin.Round))
                    drawCircle(Color(0xF2FFFFFF), radius = 2.8f * s, center = Offset(12f * s, 12f * s))
                }
                Text(formatOndaStatCount(shownWatched), color = Color(0xF2FFFFFF), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            }
        }
        if (likeCount > 0L) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(12.dp)) {
                    val s = size.minDimension / 24f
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
                    drawPath(thumb, color = Color(0xF2FFFFFF), style = Stroke(width = 1.9f * s, join = StrokeJoin.Round))
                    drawRoundRect(
                        color = Color(0xF2FFFFFF),
                        topLeft = Offset(3.2f * s, 10.5f * s),
                        size = Size(3.4f * s, 9.7f * s),
                        cornerRadius = CornerRadius(1.2f * s, 1.2f * s),
                        style = Stroke(width = 1.9f * s)
                    )
                }
                Text(formatOndaStatCount(likeCount), color = Color(0xF2FFFFFF), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
