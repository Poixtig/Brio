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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import kotlin.math.abs

/** Crisp vector little-TV brand icon */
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

/** Cold-start brand splash screen (masks initial 2.4s WBI + Recommend preload) */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioSplashScreen(statusText: String = "正在为您准备精彩内容...") {
    val p = LocalBrioPalette.current
    val inf = rememberInfiniteTransition(label = "splash")
    val logoScale by inf.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sp_scale"
    )
    val dotPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing)),
        label = "sp_dots"
    )

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                if (p.isDark) listOf(Color(0xFF14171F), Color(0xFF0E1015))
                else listOf(Color(0xFFFFF5F8), Color(0xFFF4F5F7))
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(
                Modifier.size(92.dp).scale(logoScale)
                    .background(p.pink.copy(alpha = 0.13f), RoundedCornerShape(26.dp))
                    .border(2.dp, p.pink.copy(alpha = 0.35f), RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center
            ) {
                BrioLittleTvLogo(size = 54.dp, tint = p.pink)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Brio", color = p.pink, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                Text("清爽流畅的大屏哔哩哔哩体验", color = p.textSecondary, fontSize = 14.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0..2) {
                    val d = abs(dotPhase - i.toFloat()).coerceAtMost(1.5f)
                    val a = (1f - d * 0.55f).coerceIn(0.25f, 1f)
                    val c = if (i == 1) p.blue else p.pink
                    Box(Modifier.size(8.dp).background(c.copy(alpha = a), CircleShape))
                }
            }
            Text(statusText, color = p.textSecondary, fontSize = 12.sp)
        }
    }
}

/** Refined Bilibili-style vector loading/buffering HUD (zero GIF/bitmap overhead) */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioTvLoadingIndicator(label: String, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "brio_load")
    val rot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "ring_rot"
    )
    val bounce by inf.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(tween(440, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tv_bounce"
    )
    val dotPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(720, easing = LinearEasing)),
        label = "dot_phase"
    )
    val pink = Color(0xFFFB7299)
    val blue = Color(0xFF00AEEC)

    Column(
        modifier = modifier
            .background(Color(0xDC121418), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(18.dp))
            .padding(horizontal = 26.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 3.5.dp.toPx()
                drawCircle(color = Color(0x24FFFFFF), style = Stroke(width = stroke))
                drawArc(pink, startAngle = rot, sweepAngle = 125f, useCenter = false, style = Stroke(width = stroke, cap = StrokeCap.Round))
                drawArc(blue, startAngle = rot + 185f, sweepAngle = 75f, useCenter = false, style = Stroke(width = stroke * 0.85f, cap = StrokeCap.Round))
                val cx = size.width / 2f
                val cy = size.height / 2f + bounce.dp.toPx() * 0.55f
                val tw = size.width * 0.45f
                val th = size.height * 0.34f
                val st = 2.2.dp.toPx()
                // Antennas
                drawLine(pink, Offset(cx - tw * 0.28f, cy - th * 0.86f), Offset(cx - tw * 0.08f, cy - th * 0.50f), strokeWidth = st, cap = StrokeCap.Round)
                drawLine(blue, Offset(cx + tw * 0.28f, cy - th * 0.86f), Offset(cx + tw * 0.08f, cy - th * 0.50f), strokeWidth = st, cap = StrokeCap.Round)
                // TV Frame
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(cx - tw / 2f, cy - th / 2f),
                    size = Size(tw, th),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                    style = Stroke(width = st)
                )
                // Cute happy slanted eyes
                drawLine(pink, Offset(cx - tw * 0.28f, cy - th * 0.05f), Offset(cx - tw * 0.12f, cy + th * 0.08f), strokeWidth = st, cap = StrokeCap.Round)
                drawLine(pink, Offset(cx + tw * 0.28f, cy - th * 0.05f), Offset(cx + tw * 0.12f, cy + th * 0.08f), strokeWidth = st, cap = StrokeCap.Round)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            for (i in 0..2) {
                val d = abs(dotPhase - i.toFloat()).coerceAtMost(1.5f)
                val a = (1f - d * 0.55f).coerceIn(0.25f, 1f)
                Box(Modifier.size(4.dp).background(pink.copy(alpha = a), CircleShape))
            }
        }
    }
}

/** Bilibili-style long-press OK Triple-Like (一键三连) circular charge HUD */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioTripleChargeOverlay(progress: Float, modifier: Modifier = Modifier) {
    val pink = Color(0xFFFB7299)
    val blue = Color(0xFF00AEEC)
    val clamped = progress.coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .background(Color(0xE0121418), RoundedCornerShape(20.dp))
            .border(1.5.dp, pink.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val st = 5.dp.toPx()
                drawCircle(color = Color(0x30FFFFFF), style = Stroke(width = st))
                drawArc(
                    brush = Brush.sweepGradient(listOf(pink, blue, pink)),
                    startAngle = -90f,
                    sweepAngle = 360f * clamped,
                    useCenter = false,
                    style = Stroke(width = st, cap = StrokeCap.Round)
                )
            }
            Text("${(clamped * 100).toInt()}%", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("👍 点赞", color = if (clamped >= 0.33f) pink else Color(0x99FFFFFF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("🪙 投币", color = if (clamped >= 0.66f) pink else Color(0x99FFFFFF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("⭐ 收藏", color = if (clamped >= 0.95f) pink else Color(0x99FFFFFF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Text("持续按住确认键一键三连，松手取消", color = Color(0xBBFFFFFF), fontSize = 11.sp)
    }
}

/** Bilibili-style center animated fast-forward / rewind badge */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioSeekCenterBadge(
    isForward: Boolean,
    deltaSec: Int,
    targetTimeText: String,
    totalTimeText: String,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "seek_chev")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing)),
        label = "chev_phase"
    )
    val pink = Color(0xFFFB7299)
    val chev = if (isForward) "▸" else "◂"
    val sign = if (deltaSec >= 0) "+${deltaSec}s" else "${deltaSec}s"

    Column(
        modifier = modifier
            .background(Color(0xD8121418), RoundedCornerShape(16.dp))
            .border(1.5.dp, pink.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0..2) {
                val idx = if (isForward) i else (2 - i)
                val dist = abs(phase - idx.toFloat()).coerceAtMost(1.5f)
                val alpha = (1f - dist * 0.52f).coerceIn(0.28f, 1f)
                Text(chev, color = pink.copy(alpha = alpha), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.width(6.dp))
            Text(sign, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(targetTimeText, color = pink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("/ $totalTimeText", color = Color(0xCCFFFFFF), fontSize = 14.sp)
        }
    }
}

/** Pulsing skeleton placeholder grid */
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
