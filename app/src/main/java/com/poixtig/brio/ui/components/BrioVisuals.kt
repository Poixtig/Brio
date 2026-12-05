package com.poixtig.brio.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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

/** Shared Bilibili-style relative/date publish timestamp formatter */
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

/** Authentic Bilibili vector little-TV icon */
@Composable
fun BrioLittleTvLogo(modifier: Modifier = Modifier, size: Dp = 26.dp, tint: Color = Color(0xFFFB7299)) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.095f
        drawLine(tint, Offset(w * 0.28f, h * 0.08f), Offset(w * 0.42f, h * 0.25f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.72f, h * 0.08f), Offset(w * 0.58f, h * 0.25f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.08f, h * 0.24f),
            size = Size(w * 0.84f, h * 0.66f),
            cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
            style = Stroke(width = stroke)
        )
        drawLine(tint, Offset(w * 0.29f, h * 0.52f), Offset(w * 0.40f, h * 0.57f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.71f, h * 0.52f), Offset(w * 0.60f, h * 0.57f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

/** Authentic Official Bilibili-style clean Splash Screen (solid light/dark bg, iconic pink TV + blinking eyes, zero gimmicks) */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioSplashScreen() {
    val p = LocalBrioPalette.current
    val inf = rememberInfiniteTransition(label = "bili_splash")
    val blink by inf.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2200
                1f at 0
                1f at 1650
                0.15f at 1800
                1f at 1950
                1f at 2200
            }
        ),
        label = "tv_blink"
    )
    val pink = Color(0xFFFB7299)

    Box(Modifier.fillMaxSize().background(p.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Canvas(Modifier.size(84.dp, 74.dp)) {
                val w = size.width
                val h = size.height
                val antStroke = w * 0.07f
                // Iconic tilted antennas
                drawLine(pink, Offset(w * 0.27f, h * 0.06f), Offset(w * 0.41f, h * 0.25f), strokeWidth = antStroke, cap = StrokeCap.Round)
                drawLine(pink, Offset(w * 0.73f, h * 0.06f), Offset(w * 0.59f, h * 0.25f), strokeWidth = antStroke, cap = StrokeCap.Round)
                // Solid rounded pink TV shell
                drawRoundRect(
                    color = pink,
                    topLeft = Offset(w * 0.06f, h * 0.24f),
                    size = Size(w * 0.88f, h * 0.68f),
                    cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
                )
                // Clean inner screen
                drawRoundRect(
                    color = if (p.isDark) Color(0xFF181A20) else Color.White,
                    topLeft = Offset(w * 0.15f, h * 0.34f),
                    size = Size(w * 0.70f, h * 0.48f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                )
                // Blinking happy eyes
                val eyeH = h * 0.08f * blink
                val eyeY = h * 0.58f
                drawLine(pink, Offset(w * 0.29f, eyeY - eyeH), Offset(w * 0.38f, eyeY + eyeH * 0.4f), strokeWidth = antStroke * 0.85f, cap = StrokeCap.Round)
                drawLine(pink, Offset(w * 0.71f, eyeY - eyeH), Offset(w * 0.62f, eyeY + eyeH * 0.4f), strokeWidth = antStroke * 0.85f, cap = StrokeCap.Round)
            }
            Text("Brio", color = pink, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
        }
        Text(
            "干杯 []~(￣▽￣)~*",
            color = p.textSecondary.copy(alpha = 0.72f),
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp)
        )
    }
}

/** Authentic Official Bilibili Player Buffering Indicator: lightweight floating pink ring + little TV + live speed (no clunky box!) */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioTvLoadingIndicator(label: String, speedText: String = "", modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "bili_buf")
    val rot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(880, easing = LinearEasing)),
        label = "spin"
    )
    val bob by inf.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val pink = Color(0xFFFB7299)

    Column(
        modifier = modifier
            .background(Color(0x99000000), RoundedCornerShape(12.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val st = 3.dp.toPx()
                drawCircle(color = Color(0x33FFFFFF), style = Stroke(width = st))
                drawArc(
                    color = pink,
                    startAngle = rot,
                    sweepAngle = 105f,
                    useCenter = false,
                    style = Stroke(width = st, cap = StrokeCap.Round)
                )
                // Clean little white TV inside
                val cx = size.width / 2f
                val cy = size.height / 2f + bob.dp.toPx() * 0.45f
                val tw = size.width * 0.42f
                val th = size.height * 0.30f
                val tSt = 1.8.dp.toPx()
                drawLine(Color.White, Offset(cx - tw * 0.26f, cy - th * 0.85f), Offset(cx - tw * 0.08f, cy - th * 0.50f), strokeWidth = tSt, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(cx + tw * 0.26f, cy - th * 0.85f), Offset(cx + tw * 0.08f, cy - th * 0.50f), strokeWidth = tSt, cap = StrokeCap.Round)
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(cx - tw / 2f, cy - th / 2f),
                    size = Size(tw, th),
                    cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx()),
                    style = Stroke(width = tSt)
                )
            }
        }
        val text = if (speedText.isNotBlank()) "$label $speedText" else label
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** Authentic Official Bilibili Long-Press Triple-Like: 3 horizontal icons each filling a synchronized sakura-pink ring */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioTripleChargeOverlay(progress: Float, modifier: Modifier = Modifier) {
    val pink = Color(0xFFFB7299)
    val clamped = progress.coerceIn(0f, 1f)
    val inf = rememberInfiniteTransition(label = "triple_shake")
    val shake by inf.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(tween(70, easing = LinearEasing), RepeatMode.Reverse),
        label = "sh"
    )
    val items = listOf("👍" to "点赞", "🪙" to "投币", "⭐" to "收藏")

    Column(
        modifier = modifier
            .background(Color(0xB8000000), RoundedCornerShape(16.dp))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { (icon, title) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier.size(52.dp).offset(x = if (clamped < 0.99f) shake.dp else 0.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val st = 3.5.dp.toPx()
                            drawCircle(color = Color(0x38FFFFFF), style = Stroke(width = st))
                            drawArc(
                                color = pink,
                                startAngle = -90f,
                                sweepAngle = 360f * clamped,
                                useCenter = false,
                                style = Stroke(width = st, cap = StrokeCap.Round)
                            )
                        }
                        Text(icon, fontSize = 20.sp)
                    }
                    Text(title, color = if (clamped >= 0.95f) pink else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Text(
            if (clamped >= 0.98f) "一键三连！" else "持续按住确认键三连，松手取消",
            color = Color(0xCCFFFFFF), fontSize = 11.sp
        )
    }
}

/** Authentic Official Bilibili Center Seek Pill: clean translucent pill + time + mini sakura-pink progress bar */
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
            .background(Color(0xB8000000), RoundedCornerShape(12.dp))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(arrow, color = pink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(targetTimeText, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("/ $totalTimeText", color = Color(0xAAFFFFFF), fontSize = 14.sp)
            Text(sign, color = pink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.width(160.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x44FFFFFF))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(ratio.coerceIn(0f, 1f)).background(pink))
        }
    }
}

/** Clean pulsing skeleton grid */
@Composable
fun BrioSkeletonGrid(modifier: Modifier = Modifier) {
    val p = LocalBrioPalette.current
    val inf = rememberInfiniteTransition(label = "skel")
    val alpha by inf.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "skel_alpha"
    )
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        modifier = modifier.fillMaxSize()
    ) {
        items(8) {
            Column(
                Modifier.fillMaxWidth()
                    .background(p.surface.copy(alpha = alpha), RoundedCornerShape(12.dp))
                    .border(1.dp, p.border, RoundedCornerShape(12.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(8.dp)).background(p.surfaceElevated.copy(alpha = alpha)))
                Box(Modifier.fillMaxWidth(0.86f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(p.surfaceElevated.copy(alpha = alpha)))
                Box(Modifier.fillMaxWidth(0.55f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(p.surfaceElevated.copy(alpha = alpha)))
            }
        }
    }
}
