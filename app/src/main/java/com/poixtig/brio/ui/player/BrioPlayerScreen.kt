package com.poixtig.brio.ui.player

import android.graphics.Bitmap
import android.view.KeyEvent
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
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
import com.poixtig.brio.BrioApp
import com.poixtig.brio.data.api.BiliPageEpisode
import com.poixtig.brio.data.api.BiliStreamOption
import com.poixtig.brio.data.api.BiliVideoCard
import com.poixtig.brio.data.api.BiliVideoDetail
import com.poixtig.brio.data.prefs.CodecPref
import com.poixtig.brio.data.prefs.QualityPref
import com.poixtig.brio.player.BiliDanmakuRepo
import com.poixtig.brio.player.BrioDanmakuView
import com.poixtig.brio.player.BrioPlayerHost
import com.poixtig.brio.ui.components.BrioFocusPill
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioPlayerScreen(
    app: BrioApp,
    initialQueue: List<BiliVideoCard>,
    initialIndex: Int,
    onExit: () -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalBrioPalette.current
    val scope = rememberCoroutineScope()
    val settings by app.preferences.settings.collectAsState()

    val rootFocus = remember { FocusRequester() }
    val pauseFirstFocus = remember { FocusRequester() }
    val drawerFirstFocus = remember { FocusRequester() }
    val detailFirstFocus = remember { FocusRequester() }

    var queue by remember { mutableStateOf(initialQueue) }
    var currentIdx by remember { mutableIntStateOf(initialIndex.coerceIn(0, (initialQueue.size - 1).coerceAtLeast(0))) }
    var detail by remember { mutableStateOf<BiliVideoDetail?>(null) }
    var relatedVideos by remember { mutableStateOf<List<BiliVideoCard>>(emptyList()) }
    var streams by remember { mutableStateOf<List<BiliStreamOption>>(emptyList()) }
    var activeStreamIdx by remember { mutableIntStateOf(0) }
    var activeBackupIdx by remember { mutableIntStateOf(0) }
    var triedAltCodec by remember { mutableStateOf(false) }
    var triedDurlFallback by remember { mutableStateOf(false) }
    var activeEpIdx by remember { mutableIntStateOf(0) }
    var loadingHint by remember { mutableStateOf<String?>("正在解析视频...") }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    var pausedBarVisible by remember { mutableStateOf(false) }
    var menuDrawerOpen by remember { mutableStateOf(false) }
    var detailSheetOpen by remember { mutableStateOf(false) }
    var seekPreviewMs by remember { mutableLongStateOf(-1L) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var seekCommitJob by remember { mutableStateOf<Job?>(null) }
    var danmakuViewRef by remember { mutableStateOf<BrioDanmakuView?>(null) }
    var rcmdFreshIdx by remember { mutableIntStateOf(2) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    fun showToast(m: String) {
        toastMsg = m
        scope.launch { delay(2_400L); if (toastMsg == m) toastMsg = null }
    }

    val hostRef = remember { arrayOfNulls<BrioPlayerHost>(1) }
    val playerHost = remember {
        BrioPlayerHost(
            context = ctx,
            httpClient = app.httpClient,
            onVideoEnded = {
                if (app.preferences.settings.value.autoPlayNext && currentIdx + 1 < queue.size) {
                    currentIdx++
                }
            },
            onErrorFallback = { err ->
                val host = hostRef[0]
                val curOpt = streams.getOrNull(activeStreamIdx)
                if (host != null && curOpt != null && !triedAltCodec && curOpt.altVideoUrl.isNotBlank()) {
                    triedAltCodec = true
                    activeBackupIdx = 0
                    showToast("自动切换同画质兼容编码重试中...")
                    host.playStream(curOpt, host.exoPlayer.currentPosition, settings.playbackSpeed, 0, useAltCodec = true)
                } else if (host != null && curOpt != null && activeBackupIdx < curOpt.backupVideoUrls.size.coerceAtMost(2)) {
                    activeBackupIdx++
                    showToast("切换备用线路重试中...")
                    host.playStream(curOpt, host.exoPlayer.currentPosition, settings.playbackSpeed, activeBackupIdx, useAltCodec = false)
                } else if (host != null && activeStreamIdx + 1 < streams.size) {
                    activeBackupIdx = 0
                    triedAltCodec = false
                    activeStreamIdx++
                    showToast("自动降级至 ${streams[activeStreamIdx].displayLabel}")
                    host.playStream(streams[activeStreamIdx], host.exoPlayer.currentPosition, settings.playbackSpeed, 0, useAltCodec = false)
                } else if (host != null && !triedDurlFallback) {
                    triedDurlFallback = true
                    val cCard = queue.getOrNull(currentIdx)
                    val cid = detail?.pages?.getOrNull(activeEpIdx)?.cid ?: detail?.cid ?: cCard?.cid ?: 0L
                    if (cCard != null && cid > 0L) {
                        scope.launch {
                            val durl = app.apiClient.fetchPlayDurlFallback(cCard.bvid, cid)
                            if (durl != null) {
                                showToast("已切换至兼容 MP4 线路")
                                host.playStream(durl, host.exoPlayer.currentPosition, settings.playbackSpeed, 0)
                            } else {
                                showToast("播放失败，可按菜单键切换编码")
                            }
                        }
                    }
                } else {
                    showToast("播放失败：$err")
                }
            }
        ).also { hostRef[0] = it }
    }
    val playerState by playerHost.state.collectAsState()

    DisposableEffect(Unit) {
        onDispose { playerHost.releaseSafely() }
    }

    // Load video detail + playurl + danmaku + related videos
    LaunchedEffect(currentIdx, activeEpIdx, settings.effectiveCodecPref) {
        val card = queue.getOrNull(currentIdx) ?: return@LaunchedEffect
        loadingHint = "正在加载：${card.title.take(18)}"
        pausedBarVisible = false
        detailSheetOpen = false
        seekPreviewMs = -1L
        relatedVideos = emptyList()

        val d = app.apiClient.fetchVideoDetail(card.bvid).getOrNull()
        detail = d
        val targetCid = d?.pages?.getOrNull(activeEpIdx)?.cid ?: d?.cid ?: card.cid
        if (targetCid <= 0L) {
            loadingHint = "未获取到视频分P信息"
            return@LaunchedEffect
        }
        val bundle = app.apiClient.fetchPlayBundle(card.bvid, targetCid, settings.qualityPref, settings.effectiveCodecPref)
            .onFailure { loadingHint = "解析失败：${it.message}"; showToast("解析失败：${it.message}") }
            .getOrNull() ?: return@LaunchedEffect
        streams = bundle.streams
        val pickedIdx = playerHost.pickBestStreamIndex(bundle.streams, settings.qualityPref)
        activeStreamIdx = pickedIdx
        activeBackupIdx = 0
        triedAltCodec = false
        triedDurlFallback = false
        val startMs = if (bundle.resumeMs > 3_000L) {
            showToast("已从云端进度 ${formatTime(bundle.resumeMs)} 续播")
            bundle.resumeMs
        } else 0L
        loadingHint = null
        playerHost.playStream(bundle.streams[pickedIdx], startMs, settings.playbackSpeed)

        // Prefetch segment 1 & 2 danmaku + related videos in background
        scope.launch {
            val seg1 = BiliDanmakuRepo.fetchSegment(app.httpClient, targetCid, 1)
            val filtered = BiliDanmakuRepo.applyFilters(seg1, settings.danmakuDedupMerge, settings.danmakuBlockColor)
            danmakuViewRef?.setTimeline(filtered, startMs)
            BiliDanmakuRepo.fetchSegment(app.httpClient, targetCid, 2)
        }
        scope.launch {
            relatedVideos = app.apiClient.fetchRelatedVideos(card.bvid).getOrDefault(emptyList())
        }

        // Auto-append recommend feed when near queue end
        if (queue.size - currentIdx <= 3) {
            scope.launch {
                val more = app.apiClient.fetchRecommend(rcmdFreshIdx++).getOrDefault(emptyList())
                if (more.isNotEmpty()) {
                    val existing = queue.map { it.bvid }.toHashSet()
                    queue = queue + more.filter { it.bvid !in existing }
                }
            }
        }
    }

    // Sync danmaku config & 15s cloud heartbeat
    LaunchedEffect(settings.danmakuEnabled, playerState.isPlaying, settings.danmakuOpacity, playerState.playbackSpeed) {
        danmakuViewRef?.updateConfig(settings.danmakuEnabled, playerState.isPlaying, settings.danmakuOpacity, playerState.playbackSpeed)
    }

    LaunchedEffect(Unit) {
        var tick = 0
        while (isActive) {
            delay(500L)
            currentPosMs = playerHost.exoPlayer.currentPosition.coerceAtLeast(0L)
            tick++
            if (tick % 30 == 0 && playerState.isPlaying) {
                val d = detail
                if (d != null) app.apiClient.reportHeartbeat(d.aid, d.cid, currentPosMs / 1000L)
            }
        }
    }

    LaunchedEffect(pausedBarVisible, menuDrawerOpen, detailSheetOpen) {
        delay(50)
        when {
            detailSheetOpen -> runCatching { detailFirstFocus.requestFocus() }
            menuDrawerOpen -> runCatching { drawerFirstFocus.requestFocus() }
            pausedBarVisible -> runCatching { pauseFirstFocus.requestFocus() }
            else -> runCatching { rootFocus.requestFocus() }
        }
    }

    // Layered BACK handling + Double-press BACK confirmation to exit playback
    BackHandler(enabled = true) {
        when {
            detailSheetOpen -> detailSheetOpen = false
            menuDrawerOpen -> menuDrawerOpen = false
            pausedBarVisible -> { pausedBarVisible = false; if (!playerState.isPlaying) playerHost.togglePlayPause() }
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2_200L) {
                    onExit()
                } else {
                    lastBackPressMs = now
                    showToast("再按一次返回键退出播放")
                }
            }
        }
    }

    fun stepSeek(forward: Boolean) {
        val dur = playerState.durationMs.coerceAtLeast(10_000L)
        val base = if (seekPreviewMs >= 0L) seekPreviewMs else playerHost.exoPlayer.currentPosition.coerceAtLeast(0L)
        val next = (base + if (forward) 10_000L else -10_000L).coerceIn(0L, dur)
        seekPreviewMs = next
        seekCommitJob?.cancel()
        seekCommitJob = scope.launch {
            delay(250L)
            playerHost.seekTo(next)
            danmakuViewRef?.syncClock(next, playerState.isPlaying, playerState.playbackSpeed)
            seekPreviewMs = -1L
        }
    }

    val curCard = queue.getOrNull(currentIdx)
    val curStream = streams.getOrNull(activeStreamIdx)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = ev.nativeKeyEvent.keyCode
                if (code == KeyEvent.KEYCODE_MENU) {
                    menuDrawerOpen = !menuDrawerOpen
                    if (menuDrawerOpen) { pausedBarVisible = false; detailSheetOpen = false }
                    return@onPreviewKeyEvent true
                }
                if (menuDrawerOpen || pausedBarVisible || detailSheetOpen) return@onPreviewKeyEvent false
                when (code) {
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (currentIdx + 1 < queue.size) { activeEpIdx = 0; currentIdx++ } else showToast("已是最后一条")
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (currentIdx > 0) { activeEpIdx = 0; currentIdx-- } else showToast("已是第一条")
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { stepSeek(true); true }
                    KeyEvent.KEYCODE_DPAD_LEFT -> { stepSeek(false); true }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        val playing = playerHost.togglePlayPause()
                        pausedBarVisible = !playing
                        true
                    }
                    else -> false
                }
            }
    ) {
        // Video SurfaceView
        AndroidView(
            factory = { c -> SurfaceView(c).also { playerHost.attachSurface(it) } },
            modifier = Modifier.fillMaxSize()
        )

        // 60fps Danmaku overlay
        AndroidView(
            factory = { c -> BrioDanmakuView(c).also { it.bindPlayer(playerHost.exoPlayer); danmakuViewRef = it } },
            modifier = Modifier.fillMaxSize()
        )

        // Loading / buffering hint
        if (loadingHint != null || playerState.isBuffering) {
            Box(
                Modifier.align(Alignment.Center)
                    .background(Color(0xB8000000), RoundedCornerShape(12.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(loadingHint ?: "缓冲中...", color = Color.White, fontSize = 14.sp)
            }
        }

        // Debounced seek preview pill
        if (seekPreviewMs >= 0L) {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 42.dp)
                    .background(Color(0xCC121418), RoundedCornerShape(14.dp))
                    .border(1.dp, p.pink, RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text("${formatTime(seekPreviewMs)} / ${formatTime(playerState.durationMs)}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Bottom compact pause control bar
        if (pausedBarVisible && !menuDrawerOpen && !detailSheetOpen) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Color(0xE2121418))
                    .padding(horizontal = 28.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(curCard?.title.orEmpty(), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${curStream?.displayLabel ?: settings.qualityPref.label} · ${settings.playbackSpeed}x",
                        color = p.pink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                    )
                }
                val dur = playerState.durationMs.coerceAtLeast(1L)
                val ratio = (currentPosMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(formatTime(currentPosMs), color = Color.White, fontSize = 12.sp)
                    Box(Modifier.weight(1f).height(4.dp).background(Color(0x44FFFFFF), RoundedCornerShape(2.dp))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(ratio).background(p.pink, RoundedCornerShape(2.dp)))
                    }
                    Text(formatTime(dur), color = Color(0xCCFFFFFF), fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrioFocusPill("继续播放", active = true, modifier = Modifier.focusRequester(pauseFirstFocus)) {
                        pausedBarVisible = false; playerHost.togglePlayPause()
                    }
                    BrioFocusPill("视频详情") { pausedBarVisible = false; detailSheetOpen = true }
                    BrioFocusPill("上一条") { if (currentIdx > 0) { activeEpIdx = 0; currentIdx-- } }
                    BrioFocusPill("下一条") { if (currentIdx + 1 < queue.size) { activeEpIdx = 0; currentIdx++ } }
                    BrioFocusPill("点赞") {
                        val bvid = curCard?.bvid ?: return@BrioFocusPill
                        scope.launch {
                            app.apiClient.likeVideo(bvid, true)
                                .onSuccess { showToast("已点赞") }
                                .onFailure { showToast(it.message ?: "点赞失败") }
                        }
                    }
                    BrioFocusPill(if (settings.danmakuEnabled) "弹幕：开" else "弹幕：关") {
                        app.preferences.update { it.copy(danmakuEnabled = !it.danmakuEnabled) }
                    }
                    BrioFocusPill("画质 / 设置") { pausedBarVisible = false; menuDrawerOpen = true }
                }
            }
        }

        // Video Detail Sheet (UP简介 + 统计数据 + 分P + 相关推荐)
        if (detailSheetOpen) {
            Box(Modifier.fillMaxSize().background(Color(0xC8000000)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth(0.84f).fillMaxHeight(0.86f)
                        .background(p.surface, RoundedCornerShape(18.dp))
                        .border(1.dp, p.border, RoundedCornerShape(18.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            detail?.title ?: curCard?.title.orEmpty(),
                            color = p.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        BrioFocusPill("关闭", active = true, modifier = Modifier.focusRequester(detailFirstFocus)) {
                            detailSheetOpen = false
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("UP：${detail?.authorName ?: curCard?.authorName.orEmpty()}", color = p.pink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (!detail?.tname.isNullOrBlank()) Text("分区：${detail!!.tname}", color = p.textSecondary, fontSize = 12.sp)
                        if ((detail?.pubDate ?: 0L) > 0L) Text("发布：${formatDate(detail!!.pubDate)}", color = p.textSecondary, fontSize = 12.sp)
                        Text("播放 ${formatStat(detail?.viewCount ?: curCard?.viewCount ?: 0L)}", color = p.textSecondary, fontSize = 12.sp)
                        Text("点赞 ${formatStat(detail?.likeCount ?: 0L)}", color = p.textSecondary, fontSize = 12.sp)
                        Text("投币 ${formatStat(detail?.coinCount ?: 0L)}", color = p.textSecondary, fontSize = 12.sp)
                        Text("收藏 ${formatStat(detail?.favCount ?: 0L)}", color = p.textSecondary, fontSize = 12.sp)
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Column(
                                Modifier.fillMaxWidth().background(p.surfaceElevated, RoundedCornerShape(12.dp)).padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("视频简介", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    detail?.desc?.ifBlank { "UP 主很懒，没有写简介~" } ?: "正在加载简介...",
                                    color = p.textSecondary, fontSize = 13.sp, lineHeight = 19.sp
                                )
                            }
                        }
                        val eps: List<BiliPageEpisode> = detail?.pages.orEmpty()
                        if (eps.size > 1) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("分 P 选集 (${eps.size})", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        itemsIndexed(eps) { i, ep ->
                                            BrioFocusPill("P${ep.page} ${ep.partTitle}", active = (i == activeEpIdx)) {
                                                activeEpIdx = i
                                                detailSheetOpen = false
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (relatedVideos.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("相关推荐 (${relatedVideos.size})", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        itemsIndexed(relatedVideos) { idx, item ->
                                            var rf by remember { mutableStateOf(false) }
                                            Column(
                                                Modifier.width(180.dp)
                                                    .onFocusChanged { rf = it.isFocused }
                                                    .focusable()
                                                    .onPreviewKeyEvent { ev ->
                                                        if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                                            queue = relatedVideos
                                                            activeEpIdx = 0
                                                            currentIdx = idx
                                                            detailSheetOpen = false
                                                            true
                                                        } else false
                                                    }
                                                    .background(p.surfaceElevated, RoundedCornerShape(10.dp))
                                                    .border(if (rf) 2.5.dp else 1.dp, if (rf) p.pink else p.border, RoundedCornerShape(10.dp))
                                                    .padding(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                AsyncImage(
                                                    model = ImageRequest.Builder(ctx).data(item.coverUrl).size(300, 180).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build(),
                                                    contentDescription = null, contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(6.dp))
                                                )
                                                Text(item.title, color = if (rf) p.pink else p.textPrimary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                                                Text(item.authorName, color = p.textSecondary, fontSize = 10.sp, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right-side translucent settings drawer (MENU)
        if (menuDrawerOpen) {
            Column(
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.38f)
                    .background(Color(0xEB121418)).border(1.dp, Color(0x28FFFFFF))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("播放设置", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    val mbps = playerHost.estimatedBandwidthBps() / 1_000_000.0
                    if (mbps > 0.1) {
                        Text("估算网速 %.1f Mbps".format(mbps), color = Color(0xAAFFFFFF), fontSize = 11.sp)
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        BrioFocusPill("查看视频详情 / 简介", active = false, modifier = Modifier.fillMaxWidth().focusRequester(drawerFirstFocus)) {
                            menuDrawerOpen = false
                            detailSheetOpen = true
                        }
                    }
                    item { Text("清晰度切换（当前视频可用源）", color = Color(0xBBFFFFFF), fontSize = 12.sp) }
                    item {
                        BrioFocusPill(
                            label = if (settings.qualityPref == QualityPref.AUTO) "✓ 自动 (按网速 · 当前 ${curStream?.label ?: "自动"})" else "自动 (按网速切换)",
                            active = (settings.qualityPref == QualityPref.AUTO),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            app.preferences.update { it.copy(qualityPref = QualityPref.AUTO) }
                            val best = playerHost.pickBestStreamIndex(streams, QualityPref.AUTO)
                            if (streams.isNotEmpty()) {
                                activeStreamIdx = best
                                activeBackupIdx = 0
                                triedAltCodec = false
                                playerHost.playStream(streams[best], playerHost.exoPlayer.currentPosition, settings.playbackSpeed)
                                showToast("已开启自动清晰度（当前 ${streams[best].displayLabel}）")
                            }
                        }
                    }
                    itemsIndexed(streams) { idx, opt ->
                        val isSel = (idx == activeStreamIdx && settings.qualityPref != QualityPref.AUTO)
                        val resTxt = if (opt.width > 0 && opt.height > 0) " (${opt.width}×${opt.height})" else ""
                        BrioFocusPill(
                            label = "${if (isSel) "✓ " else ""}${opt.displayLabel}$resTxt",
                            active = (idx == activeStreamIdx),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val matchingPref = QualityPref.values().firstOrNull { it != QualityPref.AUTO && it.qn == opt.qn } ?: QualityPref.Q_1080P
                            app.preferences.update { it.copy(qualityPref = matchingPref) }
                            activeStreamIdx = idx
                            activeBackupIdx = 0
                            triedAltCodec = false
                            playerHost.playStream(opt, playerHost.exoPlayer.currentPosition, settings.playbackSpeed)
                            showToast("已切换至 ${opt.displayLabel}")
                        }
                    }
                    item { Text("编码与播放", color = Color(0xBBFFFFFF), fontSize = 12.sp) }
                    item {
                        BrioFocusPill("编码偏好：${settings.effectiveCodecPref.label}", modifier = Modifier.fillMaxWidth()) {
                            val all = CodecPref.values()
                            val next = all[(all.indexOf(settings.effectiveCodecPref) + 1) % all.size]
                            app.preferences.update { it.copy(codecPref = next, forceH264 = (next == CodecPref.AVC)) }
                            showToast("编码已切换：${next.label}")
                        }
                    }
                    item {
                        BrioFocusPill("倍速：${settings.playbackSpeed}x", modifier = Modifier.fillMaxWidth()) {
                            val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                            val next = speeds[(speeds.indexOf(settings.playbackSpeed).coerceAtLeast(0) + 1) % speeds.size]
                            app.preferences.update { it.copy(playbackSpeed = next) }
                            playerHost.setSpeed(next)
                        }
                    }
                    item {
                        BrioFocusPill("弹幕：${if (settings.danmakuEnabled) "开" else "关"}", modifier = Modifier.fillMaxWidth()) {
                            app.preferences.update { it.copy(danmakuEnabled = !it.danmakuEnabled) }
                        }
                    }
                    item {
                        BrioFocusPill("5秒重复合并：${if (settings.danmakuDedupMerge) "开" else "关"}", modifier = Modifier.fillMaxWidth()) {
                            app.preferences.update { it.copy(danmakuDedupMerge = !it.danmakuDedupMerge) }
                        }
                    }
                    item {
                        BrioFocusPill("屏蔽彩色弹幕：${if (settings.danmakuBlockColor) "开" else "关"}", modifier = Modifier.fillMaxWidth()) {
                            app.preferences.update { it.copy(danmakuBlockColor = !it.danmakuBlockColor) }
                        }
                    }
                    item {
                        BrioFocusPill("播完自动连播：${if (settings.autoPlayNext) "开" else "关"}", modifier = Modifier.fillMaxWidth()) {
                            app.preferences.update { it.copy(autoPlayNext = !it.autoPlayNext) }
                        }
                    }
                    val eps: List<BiliPageEpisode> = detail?.pages.orEmpty()
                    if (eps.size > 1) {
                        item { Text("分 P 选集 (${eps.size})", color = Color(0xBBFFFFFF), fontSize = 12.sp) }
                        items(eps.size) { i ->
                            val ep = eps[i]
                            BrioFocusPill("P${ep.page} ${ep.partTitle}", active = (i == activeEpIdx), modifier = Modifier.fillMaxWidth()) {
                                activeEpIdx = i
                                menuDrawerOpen = false
                            }
                        }
                    }
                }
            }
        }

        // Toast
        toastMsg?.let { m ->
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
                    .background(Color(0xDD121418), RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(m, color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    val m = s / 60L
    val rem = s % 60L
    return "%02d:%02d".format(m, rem)
}

private fun formatDate(sec: Long): String = runCatching {
    SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(sec * 1000L))
}.getOrDefault("")

private fun formatStat(v: Long): String = when {
    v >= 100_000_000L -> "%.1f亿".format(v / 100_000_000.0)
    v >= 10_000L -> "%.1f万".format(v / 10_000.0)
    else -> v.toString()
}
