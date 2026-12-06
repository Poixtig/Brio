package com.poixtig.brio.ui.pgc

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.poixtig.brio.BrioApp
import com.poixtig.brio.data.api.BiliPgcEpisode
import com.poixtig.brio.data.api.BiliPgcSeasonDetail
import com.poixtig.brio.data.api.BiliVideoCard
import com.poixtig.brio.ui.components.BrioFocusPill
import com.poixtig.brio.ui.components.BrioTvLoadingIndicator
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioPgcDetailScreen(
    app: BrioApp,
    seasonId: Long,
    onPlayQueue: (List<BiliVideoCard>, Int) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val playCtaFocus = remember { FocusRequester() }
    val rangeBarFocus = remember { FocusRequester() }
    val firstEpFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }

    var detail by remember { mutableStateOf<BiliPgcSeasonDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }
    var activeChunk by remember { mutableIntStateOf(0) }

    // Last watched episode & progress ratio persisted in BrioPrefs
    var lastWatch by remember(seasonId) { mutableStateOf(app.preferences.getPgcProgress(seasonId)) }

    BackHandler(enabled = true) { onBack() }

    LaunchedEffect(seasonId) {
        loading = true; err = null
        app.apiClient.fetchPgcSeason(seasonId)
            .onSuccess { d ->
                detail = d
                val lw = app.preferences.getPgcProgress(seasonId)
                lastWatch = lw
                if (lw != null && lw.epIdx in d.episodes.indices) {
                    activeChunk = lw.epIdx / 20
                } else {
                    activeChunk = 0
                }
            }
            .onFailure { err = it.message ?: "加载番剧/影视详情失败" }
        loading = false
        delay(70)
        if (detail?.episodes?.isNotEmpty() == true) runCatching { playCtaFocus.requestFocus() }
        else runCatching { backFocus.requestFocus() }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0E1016))) {
        // Subtle atmospheric backdrop using poster with heavy dark scrim (zero RenderEffect blur!)
        detail?.coverUrl?.takeIf { it.isNotBlank() }?.let { bgUrl ->
            val bgReq = remember(bgUrl) {
                ImageRequest.Builder(ctx).data(bgUrl).size(320, 180).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
            }
            AsyncImage(
                model = bgReq,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.16f }
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color(0xBB0E1016), Color(0xEA0E1016), Color(0xFA0E1016))
                    )
                )
            )
        }

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { BrioTvLoadingIndicator("正在加载剧集信息...") }
            detail == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(err ?: "未找到剧集信息", color = Color(0xCCFFFFFF), fontSize = 15.sp)
                    BrioFocusPill("返回", active = true, modifier = Modifier.focusRequester(backFocus)) { onBack() }
                }
            }
            else -> {
                val d = detail!!
                val playCards = remember(d) {
                    d.episodes.map { ep ->
                        BiliVideoCard(
                            bvid = ep.bvid.ifBlank { "ep${ep.epId}" },
                            aid = ep.aid,
                            cid = ep.cid,
                            title = "${d.title} 第${ep.title}话 ${ep.longTitle}".trim(),
                            coverUrl = ep.coverUrl.ifBlank { d.coverUrl },
                            authorName = d.title,
                            epId = ep.epId,
                            seasonId = seasonId,
                            isPgc = true
                        )
                    }
                }
                val chunkCount = ((d.episodes.size + 19) / 20).coerceAtLeast(1)
                val safeChunk = activeChunk.coerceIn(0, chunkCount - 1)
                val startIdx = safeChunk * 20
                val endIdx = (startIdx + 20).coerceAtMost(d.episodes.size)
                val pageEpisodes = remember(d, safeChunk) { d.episodes.subList(startIdx, endIdx) }

                val resumeEpIdx = (lastWatch?.epIdx ?: 0).coerceIn(0, (d.episodes.size - 1).coerceAtLeast(0))
                val resumeLabel = if (lastWatch != null && d.episodes.isNotEmpty()) {
                    "继续观看 · 第 ${d.episodes[resumeEpIdx].title} 集"
                } else {
                    "立即播放"
                }

                Column(
                    Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // YunShiTing-style Hero Header Card
                    Row(
                        Modifier.fillMaxWidth()
                            .background(Color(0xB8181B24), RoundedCornerShape(18.dp))
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(18.dp))
                            .padding(16.dp)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                    val t = if (chunkCount > 1) rangeBarFocus else firstEpFocus
                                    runCatching { t.requestFocus() }
                                    true
                                } else false
                            },
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val posterReq = remember(d.coverUrl) {
                            ImageRequest.Builder(ctx).data(d.coverUrl).size(240, 320).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
                        }
                        AsyncImage(
                            model = posterReq,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(106.dp).height(142.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x22FFFFFF))
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(d.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (d.score.isNotBlank()) {
                                    Box(Modifier.background(Color(0x33FFB84D), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) {
                                        Text("${d.score} 分", color = Color(0xFFFFC857), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (d.statusText.isNotBlank()) Text(d.statusText, color = p.pink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("共 ${d.episodes.size} 集", color = Color(0xCCFFFFFF), fontSize = 12.5.sp)
                            }
                            Text(
                                d.evaluate.ifBlank { "暂无简介" },
                                color = Color(0xAAFFFFFF), fontSize = 12.5.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                BrioFocusPill(
                                    label = "▶ $resumeLabel",
                                    active = true,
                                    modifier = Modifier.focusRequester(playCtaFocus)
                                ) {
                                    if (playCards.isNotEmpty()) {
                                        val nr = lastWatch?.progressRatio ?: 0.05f
                                        app.preferences.savePgcProgress(seasonId, d.episodes[resumeEpIdx].epId, resumeEpIdx, nr)
                                        lastWatch = com.poixtig.brio.data.prefs.PgcWatchProgress(d.episodes[resumeEpIdx].epId, resumeEpIdx, nr)
                                        onPlayQueue(playCards, resumeEpIdx)
                                    }
                                }
                                BrioFocusPill("返回", modifier = Modifier.focusRequester(backFocus)) { onBack() }
                            }
                        }
                    }

                    // 20-episode segment range bar (1-20, 21-40, 41-60...)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.width(4.dp).height(16.dp).background(p.pink, RoundedCornerShape(2.dp)))
                            Text("选集列表", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        if (chunkCount > 1) {
                            LazyRow(
                                Modifier.weight(1f).padding(start = 16.dp)
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                            runCatching { firstEpFocus.requestFocus() }; true
                                        } else false
                                    },
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(chunkCount) { cIdx ->
                                    val s = cIdx * 20 + 1
                                    val e = ((cIdx + 1) * 20).coerceAtMost(d.episodes.size)
                                    val mod = if (cIdx == safeChunk) Modifier.focusRequester(rangeBarFocus) else Modifier
                                    BrioFocusPill("$s-$e", active = (cIdx == safeChunk), modifier = mod) {
                                        activeChunk = cIdx
                                        scope.launch { runCatching { gridState.scrollToItem(0) } }
                                    }
                                }
                            }
                        }
                    }

                    // 4-column YunShiTing-style Episode Cards with thumbnails, badges & watch status
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 20.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(pageEpisodes, key = { i, ep -> "${ep.epId}_${startIdx + i}" }, contentType = { _, _ -> "pgc_ep" }) { localIdx, ep ->
                            val globalIdx = startIdx + localIdx
                            val lwCur = lastWatch
                            val isCurrent = (lwCur != null && (lwCur.epId == ep.epId || lwCur.epIdx == globalIdx))
                            val watchedRatio = when {
                                isCurrent && lwCur != null -> lwCur.progressRatio.coerceIn(0.05f, 1f)
                                lwCur != null && globalIdx < lwCur.epIdx -> 1f
                                else -> 0f
                            }
                            PgcEpisodeCard(
                                ep = ep,
                                fallbackCover = d.coverUrl,
                                isCurrent = isCurrent,
                                watchedRatio = watchedRatio,
                                modifier = if (localIdx == 0) Modifier.focusRequester(firstEpFocus) else Modifier
                            ) {
                                val nr = if (isCurrent) watchedRatio else 0.05f
                                app.preferences.savePgcProgress(seasonId, ep.epId, globalIdx, nr)
                                lastWatch = com.poixtig.brio.data.prefs.PgcWatchProgress(ep.epId, globalIdx, nr)
                                onPlayQueue(playCards, globalIdx)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PgcEpisodeCard(
    ep: BiliPgcEpisode,
    fallbackCover: String,
    isCurrent: Boolean,
    watchedRatio: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "ep_sc"
    )
    val coverUrl = ep.coverUrl.ifBlank { fallbackCover }
    val imgReq = remember(coverUrl) {
        ImageRequest.Builder(ctx).data(coverUrl).size(320, 180).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
    }

    Column(
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .background(if (focused) Color(0x28FFFFFF) else Color(0x16FFFFFF), RoundedCornerShape(12.dp))
            .border(if (focused) 2.dp else 1.dp, if (focused) p.pink else if (isCurrent) p.pink.copy(alpha = 0.55f) else Color(0x1EFFFFFF), RoundedCornerShape(12.dp))
            .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x22FFFFFF))
        ) {
            AsyncImage(
                model = imgReq,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Top-right badge (会员 / 限免 / 预告)
            if (ep.badge.isNotBlank()) {
                val badgeBg = if (ep.badge.contains("会员")) p.pink else Color(0xCC00A1D6)
                Box(
                    Modifier.align(Alignment.TopEnd).padding(5.dp)
                        .background(badgeBg, RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(ep.badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            // Top-left active playing / last watched indicator
            if (isCurrent) {
                Row(
                    Modifier.align(Alignment.TopStart).padding(5.dp)
                        .background(Color(0xD8FB7299), RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    MiniEqualizerBars()
                    Text("上次看到", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            // Bottom watched progress bar
            if (watchedRatio > 0f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color(0x55000000))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(watchedRatio).background(p.pink))
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "第 ${ep.title} 集",
                    color = if (focused || isCurrent) p.pink else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                val statusTag = when {
                    isCurrent -> "观看中"
                    watchedRatio >= 0.99f -> "已看完"
                    else -> ""
                }
                if (statusTag.isNotBlank()) {
                    Text(statusTag, color = if (isCurrent) p.pink else Color(0x88FFFFFF), fontSize = 10.sp)
                }
            }
            Text(
                ep.longTitle.ifBlank { "正片" },
                color = Color(0xBBFFFFFF),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniEqualizerBars() {
    val inf = rememberInfiniteTransition(label = "eq")
    val b1 by inf.animateFloat(0.3f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val b2 by inf.animateFloat(1f, 0.25f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "b2")
    val b3 by inf.animateFloat(0.45f, 0.95f, infiniteRepeatable(tween(480), RepeatMode.Reverse), label = "b3")
    Row(Modifier.height(9.dp), horizontalArrangement = Arrangement.spacedBy(1.5.dp), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.width(2.dp).fillMaxHeight(b1).background(Color.White, RoundedCornerShape(1.dp)))
        Box(Modifier.width(2.dp).fillMaxHeight(b2).background(Color.White, RoundedCornerShape(1.dp)))
        Box(Modifier.width(2.dp).fillMaxHeight(b3).background(Color.White, RoundedCornerShape(1.dp)))
    }
}
