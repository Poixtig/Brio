package com.poixtig.brio.ui.player

import android.view.KeyEvent
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.poixtig.brio.BrioApp
import com.poixtig.brio.data.api.BiliPageEpisode
import com.poixtig.brio.data.api.BiliStreamOption
import com.poixtig.brio.data.api.BiliVideoCard
import com.poixtig.brio.data.api.BiliVideoDetail
import com.poixtig.brio.player.BiliDanmakuRepo
import com.poixtig.brio.player.BrioDanmakuView
import com.poixtig.brio.player.BrioPlayerHost
import com.poixtig.brio.ui.components.BrioFocusPill
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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

    var queue by remember { mutableStateOf(initialQueue) }
    var currentIdx by remember { mutableIntStateOf(initialIndex.coerceIn(0, (initialQueue.size - 1).coerceAtLeast(0))) }
    var detail by remember { mutableStateOf<BiliVideoDetail?>(null) }
    var activeEpIdx by remember { mutableIntStateOf(0) }
    var streams by remember { mutableStateOf<List<BiliStreamOption>>(emptyList()) }
    var activeStreamIdx by remember { mutableIntStateOf(0) }
    var activeBackupIdx by remember { mutableIntStateOf(0) }
    var triedDurlFallback by remember { mutableStateOf(false) }
    var loadingHint by remember { mutableStateOf<String?>("正在解析视频...") }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    var pausedBarVisible by remember { mutableStateOf(false) }
    var menuDrawerOpen by remember { mutableStateOf(false) }
    var seekPreviewMs by remember { mutableLongStateOf(-1L) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var seekCommitJob by remember { mutableStateOf<Job?>(null) }
    var danmakuViewRef by remember { mutableStateOf<BrioDanmakuView?>(null) }
    var rcmdFreshIdx by remember { mutableIntStateOf(2) }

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
                if (host != null && curOpt != null && activeBackupIdx < curOpt.backupVideoUrls.size) {
                    activeBackupIdx++
                    showToast("切换备用线路重试中...")
                    host.playStream(curOpt, host.exoPlayer.currentPosition, settings.playbackSpeed, activeBackupIdx)
                } else if (host != null && activeStreamIdx + 1 < streams.size) {
                    activeBackupIdx = 0
                    activeStreamIdx++
                    showToast("自动降级至 ${streams[activeStreamIdx].label}")
                    host.playStream(streams[activeStreamIdx], host.exoPlayer.currentPosition, settings.playbackSpeed, 0)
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
                                showToast("播放失败，可按菜单键开启强制 H.264")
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

    // Load video detail + playurl + danmaku when currentIdx or activeEpIdx changes
    LaunchedEffect(currentIdx, activeEpIdx, settings.forceH264) {
        val card = queue.getOrNull(currentIdx) ?: return@LaunchedEffect
        loadingHint = "正在加载：${card.title.take(18)}"
        pausedBarVisible = false
        seekPreviewMs = -1L
        val d = app.apiClient.fetchVideoDetail(card.bvid).getOrNull()
        detail = d
        val targetCid = d?.pages?.getOrNull(activeEpIdx)?.cid ?: d?.cid ?: card.cid
        if (targetCid <= 0L) {
            loadingHint = "未获取到视频分P信息"
            return@LaunchedEffect
        }
        val bundle = app.apiClient.fetchPlayBundle(card.bvid, targetCid, settings.qualityPref, settings.forceH264)
            .onFailure { loadingHint = "解析失败：${it.message}"; showToast("解析失败：${it.message}") }
            .getOrNull() ?: return@LaunchedEffect
        streams = bundle.streams
        activeStreamIdx = 0
        activeBackupIdx = 0
        triedDurlFallback = false
        val startMs = if (bundle.resumeMs > 3_000L) {
            showToast("已从云端进度 ${formatTime(bundle.resumeMs)} 续播")
            bundle.resumeMs
        } else 0L
        loadingHint = null
        playerHost.playStream(bundle.streams[0], startMs, settings.playbackSpeed)

        // Prefetch segment 1 & 2 danmaku
        val seg1 = BiliDanmakuRepo.fetchSegment(app.httpClient, targetCid, 1)
        val filtered = BiliDanmakuRepo.applyFilters(seg1, settings.danmakuDedupMerge, settings.danmakuBlockColor)
        danmakuViewRef?.setTimeline(filtered, startMs)
        scope.launch { BiliDanmakuRepo.fetchSegment(app.httpClient, targetCid, 2) }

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

    // Switch quality stream when user changes activeStreamIdx
    LaunchedEffect(activeStreamIdx) {
        val st = streams.getOrNull(activeStreamIdx) ?: return@LaunchedEffect
        if (loadingHint == null && activeStreamIdx > 0) {
            playerHost.playStream(st, playerHost.exoPlayer.currentPosition, settings.playbackSpeed)
        }
    }

    // Sync danmaku config & 15s cloud heartbeat + position ticker when bar visible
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

    LaunchedEffect(pausedBarVisible, menuDrawerOpen) {
        delay(50)
        when {
            menuDrawerOpen -> runCatching { drawerFirstFocus.requestFocus() }
            pausedBarVisible -> runCatching { pauseFirstFocus.requestFocus() }
            else -> runCatching { rootFocus.requestFocus() }
        }
    }

    BackHandler(enabled = true) {
        when {
            menuDrawerOpen -> menuDrawerOpen = false
            pausedBarVisible -> { pausedBarVisible = false; if (!playerState.isPlaying) playerHost.togglePlayPause() }
            else -> onExit()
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
                    if (menuDrawerOpen) pausedBarVisible = false
                    return@onPreviewKeyEvent true
                }
                if (menuDrawerOpen || pausedBarVisible) return@onPreviewKeyEvent false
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
        // Video SurfaceView layer
        AndroidView(
            factory = { c -> SurfaceView(c).also { playerHost.attachSurface(it) } },
            modifier = Modifier.fillMaxSize()
        )

        // 60fps Danmaku overlay strictly above video and strictly below all menus/bars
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
        if (pausedBarVisible && !menuDrawerOpen) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Color(0xDD121418))
                    .padding(horizontal = 28.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(curCard?.title.orEmpty(), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

        // Right-side translucent settings drawer (MENU)
        if (menuDrawerOpen) {
            Column(
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.36f)
                    .background(Color(0xE8121418)).border(1.dp, Color(0x28FFFFFF))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("播放设置", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        val curQ = streams.getOrNull(activeStreamIdx)?.label ?: settings.qualityPref.label
                        BrioFocusPill("清晰度：$curQ", active = true, modifier = Modifier.fillMaxWidth().focusRequester(drawerFirstFocus)) {
                            if (streams.size > 1) {
                                activeStreamIdx = (activeStreamIdx + 1) % streams.size
                                playerHost.playStream(streams[activeStreamIdx], playerHost.exoPlayer.currentPosition, settings.playbackSpeed)
                                showToast("已切换至 ${streams[activeStreamIdx].label}")
                            }
                        }
                    }
                    item {
                        BrioFocusPill("编码：${if (settings.forceH264) "强制 H.264" else "自动 HEVC"}", modifier = Modifier.fillMaxWidth()) {
                            app.preferences.update { it.copy(forceH264 = !it.forceH264) }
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
                        item { Text("分 P 选集 (${eps.size})", color = Color(0xBBFFFFFF), fontSize = 13.sp) }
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
