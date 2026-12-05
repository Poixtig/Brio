package com.poixtig.brio.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import kotlin.math.abs

/** Crisp vector little-TV brand icon for the Home navigation bar */
@Composable
fun BrioLittleTvLogo(modifier: Modifier = Modifier, size: Dp = 26.dp, tint: Color = Color(0xFFFB7299)) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.095f
        // Antennas
        drawLine(tint, Offset(w * 0.28f, h * 0.08f), Offset(w * 0.42f, h * 0.25f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.72f, h * 0.08f), Offset(w * 0.58f, h * 0.25f), strokeWidth = stroke, cap = StrokeCap.Round)
        // TV body
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.08f, h * 0.24f),
            size = Size(w * 0.84f, h * 0.66f),
            cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
            style = Stroke(width = stroke)
        )
        // Cute slanted eyes
        drawLine(tint, Offset(w * 0.29f, h * 0.52f), Offset(w * 0.40f, h * 0.57f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.71f, h * 0.52f), Offset(w * 0.60f, h * 0.57f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

/** Bilibili-style animated little-TV + sakura-pink arc loading/buffering HUD */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioTvLoadingIndicator(label: String, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "brio_load")
    val sweepAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing)),
        label = "ring_rot"
    )
    val bounce by inf.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "tv_bounce"
    )
    val eyePulse by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eye_pulse"
    )
    val pink = Color(0xFFFB7299)
    val blue = Color(0xFF00AEEC)

    Column(
        modifier = modifier
            .background(Color(0xD6121418), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(18.dp))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 3.5.dp.toPx()
                // Subtle track circle
                drawCircle(color = Color(0x28FFFFFF), style = Stroke(width = stroke))
                // Rotating pink arc
                drawArc(
                    color = pink,
                    startAngle = sweepAngle,
                    sweepAngle = 115f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                // Secondary blue counter-arc
                drawArc(
                    color = blue.copy(alpha = 0.75f),
                    startAngle = sweepAngle + 180f,
                    sweepAngle = 60f,
                    useCenter = false,
                    style = Stroke(width = stroke * 0.8f, cap = StrokeCap.Round)
                )
                // Little bouncing TV inside
                val cx = size.width / 2f
                val cy = size.height / 2f + bounce.dp.toPx() * 0.5f
                val tw = size.width * 0.44f
                val th = size.height * 0.34f
                val st = 2.2.dp.toPx()
                drawLine(pink, Offset(cx - tw * 0.28f, cy - th * 0.85f), Offset(cx - tw * 0.08f, cy - th * 0.5f), strokeWidth = st, cap = StrokeCap.Round)
                drawLine(pink, Offset(cx + tw * 0.28f, cy - th * 0.85f), Offset(cx + tw * 0.08f, cy - th * 0.5f), strokeWidth = st, cap = StrokeCap.Round)
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(cx - tw / 2f, cy - th / 2f),
                    size = Size(tw, th),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                    style = Stroke(width = st)
                )
                // Blinking eyes
                drawCircle(pink.copy(alpha = eyePulse), radius = 2.2.dp.toPx(), center = Offset(cx - tw * 0.2f, cy + th * 0.02f))
                drawCircle(pink.copy(alpha = eyePulse), radius = 2.2.dp.toPx(), center = Offset(cx + tw * 0.2f, cy + th * 0.02f))
            }
        }
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/** Bilibili-style center animated fast-forward / rewind badge with sequential glowing chevrons */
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

/** Pulsing skeleton placeholder grid for Home feeds */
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
