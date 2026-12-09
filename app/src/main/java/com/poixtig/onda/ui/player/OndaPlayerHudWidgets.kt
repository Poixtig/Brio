package com.poixtig.onda.ui.player

import android.graphics.Bitmap
import android.view.KeyEvent
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import com.poixtig.onda.player.BiliLiveDanmakuMsg
import com.poixtig.onda.player.BiliLiveDanmakuClient
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import com.poixtig.onda.ui.components.OndaSeekCenterBadge
import com.poixtig.onda.ui.components.OndaTvLoadingIndicator
import com.poixtig.onda.ui.components.formatPubDate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.poixtig.onda.OndaApp
import com.poixtig.onda.data.api.BiliPageEpisode
import com.poixtig.onda.data.api.BiliAiSummary
import com.poixtig.onda.data.api.BiliChapter
import com.poixtig.onda.data.api.BiliPlayerExtras
import com.poixtig.onda.data.api.BiliStreamOption
import com.poixtig.onda.data.api.BiliSubtitleCue
import com.poixtig.onda.data.api.BiliSubtitleTrack
import com.poixtig.onda.data.api.BiliVideoshotInfo
import com.poixtig.onda.data.api.SponsorSegment
import com.poixtig.onda.data.api.BiliVideoCard
import com.poixtig.onda.data.api.BiliVideoDetail
import com.poixtig.onda.data.prefs.AspectMode
import com.poixtig.onda.data.prefs.CodecPref
import com.poixtig.onda.ui.components.OndaTripleChargeOverlay
import com.poixtig.onda.data.prefs.QualityPref
import com.poixtig.onda.player.BiliDanmakuRepo
import com.poixtig.onda.player.BiliWebMaskRepo
import com.poixtig.onda.player.BiliWebMaskSession
import com.poixtig.onda.player.OndaDanmakuView
import com.poixtig.onda.player.OndaPlayerHost
import com.poixtig.onda.ui.components.OndaFocusPill
import com.poixtig.onda.ui.components.OndaInteractIconButton
import com.poixtig.onda.ui.components.InteractIconType
import com.poixtig.onda.ui.components.tvOsGlassSurface
import com.poixtig.onda.ui.theme.LocalOndaPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun OndaPlayerClockCapsule(modifier: Modifier = Modifier) {
    var timeText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        while (true) {
            timeText = fmt.format(java.util.Date())
            delay(15_000L)
        }
    }
    if (timeText.isNotBlank()) {
        Box(
            modifier
                .background(Color(0x660B0E14), RoundedCornerShape(999.dp))
                .border(0.75.dp, Color(0x28FFFFFF), RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(timeText, color = Color(0xCCFFFFFF), fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun OndaVideoshotPreviewBox(
    info: BiliVideoshotInfo,
    posMs: Long,
    durationMs: Long
) {
    val ctx = LocalContext.current
    val perSheet = (info.imgXLen * info.imgYLen).coerceAtLeast(1)
    val sec = (posMs / 1000L).toInt().coerceAtLeast(0)
    val frameIdx = if (info.indexSec.isNotEmpty()) {
        var lo = 0
        var hi = info.indexSec.lastIndex
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (info.indexSec[mid] <= sec) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        best
    } else {
        val totalFrames = (info.images.size * perSheet).coerceAtLeast(1)
        val ratio = (posMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 0.999f)
        (ratio * totalFrames).toInt().coerceIn(0, totalFrames - 1)
    }
    val sheetIdx = (frameIdx / perSheet).coerceIn(0, info.images.lastIndex)
    val inSheet = frameIdx % perSheet
    val row = inSheet / info.imgXLen
    val col = inSheet % info.imgXLen
    val sheetUrl = info.images[sheetIdx]

    var sheetBitmap by remember(sheetUrl) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(sheetUrl) {
        val loader = coil.Coil.imageLoader(ctx)
        val req = coil.request.ImageRequest.Builder(ctx)
            .data(sheetUrl)
            .size(coil.size.Size.ORIGINAL)
            .addHeader("Referer", "https://www.bilibili.com/")
            .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
            .allowHardware(false)
            .build()
        val res = loader.execute(req)
        val bmp = (res.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
        if (bmp != null) sheetBitmap = bmp.asImageBitmap()
    }
    val bmp = sheetBitmap ?: return
    val cellW = (bmp.width / info.imgXLen.coerceAtLeast(1)).coerceAtLeast(1)
    val cellH = (bmp.height / info.imgYLen.coerceAtLeast(1)).coerceAtLeast(1)
    val srcX = (col * cellW).coerceIn(0, (bmp.width - cellW).coerceAtLeast(0))
    val srcY = (row * cellH).coerceIn(0, (bmp.height - cellH).coerceAtLeast(0))

    Box(
        Modifier
            .width(192.dp)
            .height(108.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xCC0B0E14))
            .border(1.2.dp, Color(0x55FFFFFF), RoundedCornerShape(12.dp))
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            drawImage(
                image = bmp,
                srcOffset = androidx.compose.ui.unit.IntOffset(srcX, srcY),
                srcSize = androidx.compose.ui.unit.IntSize(cellW, cellH),
                dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
            )
        }
    }
}
