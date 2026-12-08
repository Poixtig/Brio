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

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaPlayerScreen(
    app: OndaApp,
    initialQueue: List<BiliVideoCard>,
    initialIndex: Int,
    fromUpSpace: Boolean = false,
    isBackgrounded: Boolean = false,
    onOpenUpSpace: (Long, String, String) -> Unit,
    onExit: (OndaExitTarget) -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalOndaPalette.current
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
    var pauseBarTouchNonce by remember { mutableIntStateOf(0) }
    var menuTouchNonce by remember { mutableIntStateOf(0) }
    var pausedBarVisible by remember { mutableStateOf(false) }
    var menuDrawerOpen by remember { mutableStateOf(false) }
    var detailSheetOpen by remember { mutableStateOf(false) }
    var collectionSheetOpen by remember { mutableStateOf(false) }
    var pagePickerOpen by remember { mutableStateOf(false) }
    var commentDrawerOpen by remember { mutableStateOf(false) }
    var coinDialogOpen by remember { mutableStateOf(false) }
    var favDialogOpen by remember { mutableStateOf(false) }
    var tripleBurst by remember { mutableStateOf(false) }
    var liked by remember { mutableStateOf(false) }
    var disliked by remember { mutableStateOf(false) }
    var coinCount by remember { mutableIntStateOf(0) }
    var favoured by remember { mutableStateOf(false) }
    var seekPreviewMs by remember { mutableLongStateOf(-1L) }
    var seekOriginMs by remember { mutableLongStateOf(0L) }
    var seekIsForward by remember { mutableStateOf(true) }
    var seekBarVisible by remember { mutableStateOf(false) }
    var seekHideJob by remember { mutableStateOf<Job?>(null) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var bufferedPosMs by remember { mutableLongStateOf(0L) }
    var showTitleBanner by remember { mutableStateOf(false) }
    var restartPromptVisible by remember { mutableStateOf(false) }
    var restartPromptFromMs by remember { mutableLongStateOf(0L) }
    var restartPromptJob by remember { mutableStateOf<Job?>(null) }
    var seekCommitJob by remember { mutableStateOf<Job?>(null) }
    var danmakuViewRef by remember { mutableStateOf<OndaDanmakuView?>(null) }
    var webMaskSession by remember { mutableStateOf<BiliWebMaskSession?>(null) }
    var hasWebMask by remember { mutableStateOf(false) }
    var rcmdFreshIdx by remember { mutableIntStateOf(2) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    var okHoldJob by remember { mutableStateOf<Job?>(null) }
    var tripleChargeProgress by remember { mutableFloatStateOf(-1f) }
    var okConsumedAsLongPress by remember { mutableStateOf(false) }
    var okDownOnRoot by remember { mutableStateOf(false) }
    var udHoldJob by remember { mutableStateOf<Job?>(null) }
    var udConsumedAsLongPress by remember { mutableStateOf(false) }
    var activeCid by remember { mutableLongStateOf(0L) }
    var opStartMs by remember { mutableLongStateOf(0L) }
    var opEndMs by remember { mutableLongStateOf(0L) }
    var edStartMs by remember { mutableLongStateOf(0L) }
    var skippedOpThisEp by remember { mutableStateOf(false) }
    var skippedEdThisEp by remember { mutableStateOf(false) }
    var triedAacAudioFallback by remember { mutableStateOf(false) }
    var chapters by remember { mutableStateOf<List<BiliChapter>>(emptyList()) }
    var chapterSheetOpen by remember { mutableStateOf(false) }
    var subtitleTracks by remember { mutableStateOf<List<BiliSubtitleTrack>>(emptyList()) }
    var activeSubtitleIdx by remember { mutableStateOf(0) }
    var subtitleCues by remember { mutableStateOf<List<BiliSubtitleCue>>(emptyList()) }
    var subtitleTrackLabel by remember { mutableStateOf("") }
    var videoshotInfo by remember { mutableStateOf<BiliVideoshotInfo?>(null) }
    val inFlightDmSegs = remember { java.util.Collections.synchronizedSet(HashSet<Int>()) }
    var activeSubtitleText by remember { mutableStateOf<String?>(null) }
    var onlineTotal by remember { mutableStateOf("") }
    var sponsorSegments by remember { mutableStateOf<List<SponsorSegment>>(emptyList()) }
    val skippedSponsorStarts = remember { mutableSetOf<Long>() }
    var aiSummary by remember { mutableStateOf<BiliAiSummary?>(null) }
    var aiSummaryCid by remember { mutableLongStateOf(0L) }
    var aiSummaryLoading by remember { mutableStateOf(false) }
    var aiSummaryOpen by remember { mutableStateOf(false) }
    val loadedDmSegs = remember { mutableSetOf<Int>() }
    var liveDanmakuList by remember { mutableStateOf<List<BiliLiveDanmakuMsg>>(emptyList()) }
    val liveDanmakuEnabledRef = remember { arrayOf(true, true) } // [0]=enabled, [1]=waterfall
    liveDanmakuEnabledRef[0] = settings.danmakuEnabled
    liveDanmakuEnabledRef[1] = settings.liveDanmakuWaterfall
    val liveDanmakuClient = remember {
        BiliLiveDanmakuClient(
            httpClient = app.httpClient,
            scope = scope,
            cookieProvider = { app.preferences.settings.value.buildCookieHeader() },
            uidProvider = { app.preferences.settings.value.dedeUserId.toLongOrNull() ?: 0L },
            buvidProvider = { app.preferences.settings.value.buvid3 },
            onMessage = { msg ->
                if (!liveDanmakuEnabledRef[0]) return@BiliLiveDanmakuClient
                if (liveDanmakuEnabledRef[1]) {
                    scope.launch {
                        liveDanmakuList = (liveDanmakuList + msg).takeLast(6)
                    }
                } else {
                    scope.launch {
                        danmakuViewRef?.enqueueLiveText(msg.text, msg.colorRgb)
                    }
                }
            }
        )
    }
    DisposableEffect(Unit) {
        onDispose { liveDanmakuClient.stop() }
    }

    fun showToast(m: String) {
        toastMsg = m
        scope.launch { delay(2_400L); if (toastMsg == m) toastMsg = null }
    }

    val hostRef = remember { arrayOfNulls<OndaPlayerHost>(1) }
    val playerHost = remember {
        OndaPlayerHost(
            context = ctx,
            httpClient = app.httpClient,
            onVideoEnded = {
                val stNow = app.preferences.settings.value
                if (stNow.sleepTimerMinutes == -1) {
                    app.preferences.update { it.copy(sleepTimerMinutes = 0) }
                    showToast("已播完本集，自动停止连播")
                } else if (fromUpSpace) {
                    when (stNow.upBingeMode) {
                        com.poixtig.onda.data.prefs.UpBingeMode.ASCENDING -> {
                            if (currentIdx > 0) {
                                currentIdx--
                                showToast("正序连播：下一条更新（剩余 ${currentIdx} 条）")
                            } else {
                                showToast("已追完该 UP 主全部最新更新")
                            }
                        }
                        com.poixtig.onda.data.prefs.UpBingeMode.DESCENDING -> {
                            if (currentIdx + 1 < queue.size) {
                                currentIdx++
                            } else {
                                showToast("已是已加载的最早投稿")
                            }
                        }
                        com.poixtig.onda.data.prefs.UpBingeMode.OFF -> Unit
                    }
                } else if (stNow.autoPlayNext && currentIdx + 1 < queue.size) {
                    currentIdx++
                }
            },
            onErrorFallback = errCb@{ err ->
                val host = hostRef[0]
                if (host == null || !host.isAppForeground || isBackgrounded) return@errCb
                val curOpt = streams.getOrNull(activeStreamIdx)
                val isDecodeErr = com.poixtig.onda.player.OndaCdnHealthTracker.isDecodeError(err)
                val canTryBackupCdn = host != null && curOpt != null && activeBackupIdx < curOpt.backupVideoUrls.size.coerceAtMost(2)
                if (!isDecodeErr && canTryBackupCdn) {
                    activeBackupIdx++
                    showToast("切换健康备用线路重试中...")
                    if (queue.getOrNull(currentIdx)?.isLive == true) host!!.playLiveStream(curOpt!!, activeBackupIdx)
                    else host!!.playStream(curOpt!!, host.exoPlayer.currentPosition, settings.playbackSpeed, activeBackupIdx, useAltCodec = triedAltCodec, forceStandardAudio = triedAacAudioFallback)
                } else if (host != null && curOpt != null && !triedAltCodec && curOpt.altVideoUrl.isNotBlank()) {
                    triedAltCodec = true
                    activeBackupIdx = 0
                    showToast("自动切换同画质兼容编码重试中...")
                    host.playStream(curOpt, host.exoPlayer.currentPosition, settings.playbackSpeed, 0, useAltCodec = true)
                } else if (host != null && curOpt != null && !triedAacAudioFallback && queue.getOrNull(currentIdx)?.isLive != true && curOpt.backupAudioUrls.isNotEmpty()) {
                    triedAacAudioFallback = true
                    showToast("切换标准 AAC 音轨保画质重试中...")
                    host.playStream(curOpt, host.exoPlayer.currentPosition, settings.playbackSpeed, 0, useAltCodec = triedAltCodec, forceStandardAudio = true)
                } else if (canTryBackupCdn) {
                    activeBackupIdx++
                    showToast("切换备用线路重试中...")
                    if (queue.getOrNull(currentIdx)?.isLive == true) host!!.playLiveStream(curOpt!!, activeBackupIdx)
                    else host!!.playStream(curOpt!!, host.exoPlayer.currentPosition, settings.playbackSpeed, activeBackupIdx, useAltCodec = false, forceStandardAudio = triedAacAudioFallback)
                } else if (host != null && streams.indices.any { it > activeStreamIdx && !streams[it].isLocked }) {
                    val nextPlayable = streams.indices.first { it > activeStreamIdx && !streams[it].isLocked }
                    activeBackupIdx = 0
                    triedAltCodec = false
                    triedAacAudioFallback = false
                    activeStreamIdx = nextPlayable
                    showToast("自动降级至 ${streams[activeStreamIdx].displayLabel}")
                    if (queue.getOrNull(currentIdx)?.isLive == true) host.playLiveStream(streams[activeStreamIdx], 0)
                    else host.playStream(streams[activeStreamIdx], host.exoPlayer.currentPosition, settings.playbackSpeed, 0, useAltCodec = false)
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
    LaunchedEffect(settings.sleepTimerMinutes) {
        val mins = settings.sleepTimerMinutes
        if (mins > 0) {
            delay(mins * 60_000L)
            playerHost.setPlaying(false)
            app.preferences.update { it.copy(sleepTimerMinutes = 0) }
            showToast("定时休眠时间到，已自动暂停")
        }
    }
    LaunchedEffect(pausedBarVisible, playerState.isPlaying, pauseBarTouchNonce) {
        if (pausedBarVisible && playerState.isPlaying) {
            delay(6_000L)
            if (pausedBarVisible && playerState.isPlaying) {
                pausedBarVisible = false
                runCatching { rootFocus.requestFocus() }
            }
        }
    }

    var wasPlayingBeforeBg by remember { mutableStateOf(false) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var wasPlayingBeforeStop by remember { mutableStateOf(false) }
    var savedResumePosMs by remember { mutableLongStateOf(0L) }
    var bgStoppedAtMs by remember { mutableLongStateOf(0L) }
    DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    if (playerHost.isAppForeground) {
                        wasPlayingBeforeStop = playerHost.exoPlayer.playWhenReady || playerHost.state.value.isPlaying
                        val pos = runCatching { playerHost.exoPlayer.currentPosition }.getOrDefault(0L)
                        if (pos > 0L) savedResumePosMs = pos
                        bgStoppedAtMs = System.currentTimeMillis()
                    }
                    playerHost.setScrubbingMode(false)
                    playerHost.pauseForBackground()
                    runCatching { playerHost.exoPlayer.stop() }
                    liveDanmakuClient.stop()
                }
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    if (!isBackgrounded) {
                        playerHost.resumeForeground()
                        val cNow = queue.getOrNull(currentIdx)
                        val curOpt = streams.getOrNull(activeStreamIdx)
                        val shouldAutoPlay = wasPlayingBeforeStop && !pausedBarVisible
                        wasPlayingBeforeStop = false
                        val awayMs = if (bgStoppedAtMs > 0L) System.currentTimeMillis() - bgStoppedAtMs else 0L
                        bgStoppedAtMs = 0L
                        val needsRecover = playerHost.exoPlayer.playbackState == androidx.media3.common.Player.STATE_IDLE || playerHost.exoPlayer.playerError != null
                        if (cNow?.isLive == true && cNow.liveRoomId > 0L) {
                            liveDanmakuClient.start(cNow.liveRoomId)
                            if (curOpt != null && (needsRecover || shouldAutoPlay)) {
                                playerHost.playLiveStream(curOpt, activeBackupIdx)
                            }
                        } else if (curOpt != null && !curOpt.isLocked && needsRecover) {
                            if (awayMs > 40 * 60_000L && cNow != null && cNow.bvid.isNotBlank()) {
                                scope.launch {
                                    val targetCid = detail?.pages?.getOrNull(activeEpIdx)?.cid ?: detail?.cid ?: cNow.cid
                                    val fresh = if (cNow.isPgc && cNow.epId > 0L) {
                                        app.apiClient.fetchPgcPlayBundle(cNow.epId, targetCid, settings.qualityPref, settings.effectiveCodecPref)
                                    } else {
                                        app.apiClient.fetchPlayBundle(cNow.bvid, targetCid, settings.qualityPref, settings.effectiveCodecPref)
                                    }.getOrNull()
                                    if (fresh != null && fresh.streams.isNotEmpty() && playerHost.isAppForeground) {
                                        streams = fresh.streams
                                        val nextIdx = playerHost.pickBestStreamIndex(fresh.streams, settings.qualityPref)
                                        activeStreamIdx = nextIdx
                                        playerHost.playStream(fresh.streams[nextIdx], savedResumePosMs, settings.playbackSpeed, 0, autoPlay = shouldAutoPlay)
                                    } else if (playerHost.isAppForeground) {
                                        playerHost.playStream(curOpt, savedResumePosMs, settings.playbackSpeed, activeBackupIdx, useAltCodec = triedAltCodec, forceStandardAudio = triedAacAudioFallback, autoPlay = shouldAutoPlay)
                                    }
                                }
                            } else {
                                playerHost.playStream(curOpt, savedResumePosMs, settings.playbackSpeed, activeBackupIdx, useAltCodec = triedAltCodec, forceStandardAudio = triedAacAudioFallback, autoPlay = shouldAutoPlay)
                            }
                        } else if (shouldAutoPlay) {
                            playerHost.setPlaying(true)
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // 5.5s First-Frame Buffering Stall Watchdog: auto-switch backup CDN or H.264 if stuck buffering with no video frame
    LaunchedEffect(currentIdx, activeStreamIdx, activeBackupIdx, triedAltCodec, playerState.isBuffering, playerState.videoWidth, isBackgrounded) {
        val curOpt = streams.getOrNull(activeStreamIdx)
        val cNow = queue.getOrNull(currentIdx)
        if (isBackgrounded || !playerHost.isAppForeground || curOpt == null || curOpt.isLocked) return@LaunchedEffect
        if (playerState.isBuffering && playerState.videoWidth == 0 && playerHost.exoPlayer.playWhenReady) {
            delay(5_500L)
            if (playerHost.isAppForeground && !isBackgrounded && playerHost.state.value.isBuffering && playerHost.state.value.videoWidth == 0) {
                if (activeBackupIdx < curOpt.backupVideoUrls.size.coerceAtMost(2)) {
                    activeBackupIdx++
                    showToast("当前线路较慢，自动切换备用线路...")
                    if (cNow?.isLive == true) playerHost.playLiveStream(curOpt, activeBackupIdx)
                    else playerHost.playStream(curOpt, playerHost.exoPlayer.currentPosition.coerceAtLeast(savedResumePosMs), settings.playbackSpeed, activeBackupIdx, useAltCodec = triedAltCodec, forceStandardAudio = triedAacAudioFallback)
                } else if (!triedAltCodec && curOpt.altVideoUrl.isNotBlank() && cNow?.isLive != true) {
                    triedAltCodec = true
                    activeBackupIdx = 0
                    showToast("当前线路缓慢，自动切换兼容编码...")
                    playerHost.playStream(curOpt, playerHost.exoPlayer.currentPosition.coerceAtLeast(savedResumePosMs), settings.playbackSpeed, 0, useAltCodec = true, forceStandardAudio = triedAacAudioFallback)
                }
            }
        }
    }
    DisposableEffect(playerState.isPlaying, isBackgrounded) {
        val win = (ctx as? android.app.Activity)?.window
        if (playerState.isPlaying && !isBackgrounded) {
            win?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            win?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose { win?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(isBackgrounded) {
        if (isBackgrounded) {
            wasPlayingBeforeBg = playerHost.exoPlayer.playWhenReady
            playerHost.pauseForBackground()
        } else {
            playerHost.resumeForeground()
            if (wasPlayingBeforeBg) playerHost.exoPlayer.playWhenReady = true
            delay(50)
            if (pausedBarVisible) runCatching { pauseFirstFocus.requestFocus() }
            else runCatching { rootFocus.requestFocus() }
        }
    }

    DisposableEffect(Unit) {
        onDispose { liveDanmakuClient.stop(); webMaskSession?.clear(); webMaskSession = null; playerHost.releaseSafely() }
    }

    // Load video detail + playurl + danmaku + related videos
    var autoAppendPage by remember { mutableIntStateOf(2) }
    var autoAppending by remember { mutableStateOf(false) }
    LaunchedEffect(currentIdx, queue.size) {
        val c = queue.getOrNull(currentIdx)
        if (!autoAppending && c != null && !c.isLive && !c.isPgc && detail?.ugcSeasonEpisodes.isNullOrEmpty() && queue.size - currentIdx <= 3) {
            autoAppending = true
            app.apiClient.fetchRecommend(autoAppendPage++).onSuccess { more ->
                val seen = queue.map { it.bvid }.toHashSet()
                val fresh = more.filter { it.bvid.isNotBlank() && seen.add(it.bvid) }
                if (fresh.isNotEmpty()) queue = queue + fresh
            }
            autoAppending = false
        }
    }

    LaunchedEffect(currentIdx, activeEpIdx, settings.effectiveCodecPref) {
        val card = queue.getOrNull(currentIdx) ?: return@LaunchedEffect
        loadingHint = "正在加载：${card.title.take(18)}"
        pausedBarVisible = false
        detailSheetOpen = false; collectionSheetOpen = false; pagePickerOpen = false
        seekPreviewMs = -1L
        relatedVideos = emptyList()
        liked = false; coinCount = 0; favoured = false
        disliked = card.bvid.isNotBlank() && (card.bvid in app.preferences.settings.value.dislikedBvids)

        liveDanmakuClient.stop()
        liveDanmakuList = emptyList()
        if (card.isLive && card.liveRoomId > 0L) {
            liveDanmakuClient.start(card.liveRoomId)
            detail = null
            val liveStreams = app.apiClient.fetchLivePlayBundle(card.liveRoomId, settings.qualityPref)
                .onFailure { loadingHint = "直播加载失败：${it.message}"; showToast("直播加载失败：${it.message}") }
                .getOrNull() ?: return@LaunchedEffect
            streams = liveStreams
            activeStreamIdx = 0
            activeBackupIdx = 0
            loadingHint = null
            playerHost.playLiveStream(liveStreams[0], 0)
            showTitleBanner = true
            scope.launch { delay(3_000L); showTitleBanner = false }
            return@LaunchedEffect
        }
        val d = if (card.isPgc) null else app.apiClient.fetchVideoDetail(card.bvid).getOrNull()
        detail = d
        if (d != null && d.dimWidth > 0 && d.dimHeight > 0) {
            playerHost.setInitialHintRatio(d.dimWidth, d.dimHeight, d.dimRotate)
        }
        val targetCid = d?.pages?.getOrNull(activeEpIdx)?.cid ?: d?.cid ?: card.cid
        if (targetCid <= 0L && !card.isPgc) {
            loadingHint = "未获取到视频分P信息"
            return@LaunchedEffect
        }
        val bundle = if (card.isPgc && card.epId > 0L) {
            app.apiClient.fetchPgcPlayBundle(card.epId, targetCid, settings.qualityPref, settings.effectiveCodecPref)
        } else {
            app.apiClient.fetchPlayBundle(card.bvid, targetCid, settings.qualityPref, settings.effectiveCodecPref)
        }
            .onFailure { loadingHint = "解析失败：${it.message}"; showToast("解析失败：${it.message}") }
            .getOrNull() ?: return@LaunchedEffect
        streams = bundle.streams
        opStartMs = bundle.opStartMs
        opEndMs = bundle.opEndMs
        edStartMs = bundle.edStartMs
        skippedOpThisEp = false
        skippedEdThisEp = false
        val pickedIdx = playerHost.pickBestStreamIndex(bundle.streams, settings.qualityPref)
        activeStreamIdx = pickedIdx
        activeBackupIdx = 0
        triedAltCodec = false
        triedDurlFallback = false
        restartPromptJob?.cancel()
        restartPromptVisible = false
        val estDurMs = card.durationSec * 1000L
        val nearEnd = estDurMs > 25_000L && (bundle.resumeMs >= estDurMs - 20_000L || bundle.resumeMs.toFloat() / estDurMs.toFloat() >= 0.92f)
        val startMs = when {
            bundle.resumeMs <= 3_000L -> 0L
            nearEnd -> {
                showToast("上次已接近播完，已从头播放")
                0L
            }
            else -> {
                restartPromptFromMs = bundle.resumeMs
                restartPromptVisible = true
                restartPromptJob = scope.launch {
                    delay(5_000L)
                    restartPromptVisible = false
                }
                bundle.resumeMs
            }
        }
        loadingHint = null
        playerHost.playStream(bundle.streams[pickedIdx], startMs, settings.playbackSpeed)
        showTitleBanner = true
        scope.launch { delay(2_800L); showTitleBanner = false }

        activeCid = targetCid
        loadedDmSegs.clear()
        inFlightDmSegs.clear()
        videoshotInfo = null
        webMaskSession?.clear()
        webMaskSession = null
        hasWebMask = false
        danmakuViewRef?.setMaskSession(null)
        triedAacAudioFallback = false
        chapters = emptyList()
        chapterSheetOpen = false
        subtitleTracks = emptyList()
        activeSubtitleIdx = 0
        subtitleCues = emptyList()
        subtitleTrackLabel = ""
        activeSubtitleText = null
        onlineTotal = ""
        sponsorSegments = emptyList()
        skippedSponsorStarts.clear()
        aiSummary = null
        aiSummaryCid = 0L
        aiSummaryOpen = false
        if (!card.isLive) {
            liveDanmakuClient.stop()
            val eBvid = d?.bvid?.ifBlank { card.bvid } ?: card.bvid
            val eAid = d?.aid ?: card.aid
            scope.launch {
                val ck = app.preferences.settings.value.buildCookieHeader()
                val meta = BiliPlayerExtras.fetchPlayerV2Meta(app.httpClient, eBvid, eAid, targetCid, ck)
                if (activeCid == targetCid) {
                    chapters = meta.chapters
                    subtitleTracks = meta.subtitles
                    activeSubtitleIdx = 0
                    val firstSub = meta.subtitles.firstOrNull()
                    if (firstSub != null) {
                        subtitleTrackLabel = firstSub.lanDoc
                        val cues = BiliPlayerExtras.fetchSubtitleCues(app.httpClient, firstSub.url)
                        if (activeCid == targetCid) subtitleCues = cues
                    }
                }
            }
            scope.launch {
                val ck = app.preferences.settings.value.buildCookieHeader()
                val ot = BiliPlayerExtras.fetchOnlineTotal(app.httpClient, eBvid, targetCid, ck)
                if (activeCid == targetCid && ot.isNotBlank()) onlineTotal = ot
            }
            if (!card.isPgc && eBvid.isNotBlank()) {
                scope.launch {
                    val segs = BiliPlayerExtras.fetchSponsorSegments(app.httpClient, eBvid)
                    if (activeCid == targetCid) sponsorSegments = segs
                }
                scope.launch {
                    delay(800L)
                    if (activeCid != targetCid) return@launch
                    val ck = app.preferences.settings.value.buildCookieHeader()
                    val vs = BiliPlayerExtras.fetchVideoshot(app.httpClient, eBvid, targetCid, ck)
                    if (activeCid == targetCid) videoshotInfo = vs
                }
            }
        }
        val maskAid = d?.aid ?: card.aid
        val maskBvid = d?.bvid?.ifBlank { card.bvid } ?: card.bvid
        val isVerticalVideo = d != null && d.dimWidth > 0 && d.dimHeight > d.dimWidth
        if (!isVerticalVideo && (maskAid > 0L || maskBvid.isNotBlank()) && targetCid > 0L) {
            scope.launch {
                val ck = app.preferences.settings.value.buildCookieHeader()
                val mUrl = BiliWebMaskRepo.fetchMaskUrl(app.httpClient, maskAid, targetCid, ck, maskBvid)
                if (!mUrl.isNullOrBlank() && activeCid == targetCid) {
                    val sess = BiliWebMaskSession(app.httpClient, mUrl)
                    if (sess.initIndex() && activeCid == targetCid) {
                        sess.ensureSegmentFor(startMs)
                        webMaskSession = sess
                        hasWebMask = true
                        danmakuViewRef?.setMaskSession(sess)
                    }
                }
            }
        }
        // Fetch ONLY current danmaku segment on startup with in-flight dedup (lazy-load next at 75%)
        val initSeg = ((startMs / 360_000L).toInt() + 1).coerceAtLeast(1)
        if (inFlightDmSegs.add(initSeg)) {
            scope.launch {
                try {
                    val ck = app.preferences.settings.value.buildCookieHeader()
                    val segA = BiliDanmakuRepo.fetchSegment(app.httpClient, targetCid, initSeg, ck)
                    if (activeCid == targetCid) {
                        loadedDmSegs.add(initSeg)
                        val fA = BiliDanmakuRepo.applyFilters(segA, settings.danmakuDedupMerge, settings.danmakuBlockColor, settings.danmakuAiLevel)
                        danmakuViewRef?.setTimeline(fA, startMs)
                    }
                } finally {
                    inFlightDmSegs.remove(initSeg)
                }
            }
        }
        scope.launch {
            relatedVideos = app.apiClient.fetchRelatedVideos(card.bvid).getOrDefault(emptyList())
        }
        if (!card.isPgc && card.bvid.isNotBlank()) {
            scope.launch {
                val rel = app.apiClient.fetchVideoRelation(card.bvid, d?.aid ?: card.aid)
                liked = rel.liked
                coinCount = rel.coinCount
                favoured = rel.favoured
            }
        }


    }

    // Sync danmaku config & 15s cloud heartbeat
    LaunchedEffect(settings.danmakuEnabled, playerState.isPlaying, settings.danmakuOpacity, playerState.playbackSpeed, settings.danmakuAreaRatio, settings.danmakuAntiBlock) {
        danmakuViewRef?.updateConfig(settings.danmakuEnabled, playerState.isPlaying, settings.danmakuOpacity, playerState.playbackSpeed, settings.danmakuAreaRatio, settings.danmakuAntiBlock)
    }

    LaunchedEffect(webMaskSession, settings.danmakuAntiBlock, settings.danmakuEnabled) {
        val sess = webMaskSession ?: return@LaunchedEffect
        if (!settings.danmakuEnabled || !settings.danmakuAntiBlock) return@LaunchedEffect
        while (true) {
            sess.ensureSegmentFor(playerHost.exoPlayer.currentPosition.coerceAtLeast(0L))
            delay(1_500L)
        }
    }

    LaunchedEffect(Unit) {
        var tick = 0
        while (isActive) {
            delay(500L)
            val posNow = playerHost.exoPlayer.currentPosition.coerceAtLeast(0L)
            // Only mutate Compose state when progress bar or buffering HUD is visible -> ZERO recompositions during fullscreen playback!
            if (pausedBarVisible || seekBarVisible) {
                currentPosMs = posNow
                bufferedPosMs = playerHost.exoPlayer.bufferedPosition.coerceAtLeast(0L)
            }
            if (playerState.isBuffering || loadingHint != null) {
                playerHost.sampleRealtimeSpeed()
            }
            tick++
            if (settings.skipOpEd && playerState.isPlaying) {
                if (!skippedOpThisEp && opEndMs > opStartMs + 2_000L && posNow in opStartMs until (opEndMs - 1_500L)) {
                    skippedOpThisEp = true
                    playerHost.seekTo(opEndMs)
                    showToast("已自动跳过片头")
                } else if (!skippedEdThisEp && edStartMs > 10_000L && posNow >= edStartMs && currentIdx + 1 < queue.size) {
                    skippedEdThisEp = true
                    showToast("已自动跳过片尾，即将播放下一集")
                    currentIdx++
                }
            }
            if (settings.subtitleEnabled && subtitleCues.isNotEmpty()) {
                activeSubtitleText = BiliPlayerExtras.findActiveCue(subtitleCues, posNow)
            } else if (activeSubtitleText != null) {
                activeSubtitleText = null
            }
            if (settings.sponsorBlockEnabled && playerState.isPlaying && sponsorSegments.isNotEmpty()) {
                val hit = sponsorSegments.firstOrNull { seg ->
                    posNow in seg.startMs until (seg.endMs - 1_200L) && skippedSponsorStarts.add(seg.startMs)
                }
                if (hit != null) {
                    playerHost.seekTo(hit.endMs)
                    showToast("空降助手：已跳过恰饭片段")
                }
            }
            val cidNow = activeCid
            if (cidNow > 0L) {
                val curSeg = ((posNow / 360_000L).toInt() + 1).coerceAtLeast(1)
                val segPosMs = posNow % 360_000L
                val targets = if (segPosMs >= 270_000L) listOf(curSeg, curSeg + 1) else listOf(curSeg)
                for (sIdx in targets) {
                    if (!loadedDmSegs.contains(sIdx) && inFlightDmSegs.add(sIdx)) {
                        scope.launch {
                            try {
                                val ck = app.preferences.settings.value.buildCookieHeader()
                                val raw = BiliDanmakuRepo.fetchSegment(app.httpClient, cidNow, sIdx, ck)
                                if (activeCid == cidNow) {
                                    loadedDmSegs.add(sIdx)
                                    val flt = BiliDanmakuRepo.applyFilters(raw, settings.danmakuDedupMerge, settings.danmakuBlockColor, settings.danmakuAiLevel)
                                    danmakuViewRef?.appendTimeline(flt)
                                }
                            } finally {
                                inFlightDmSegs.remove(sIdx)
                            }
                        }
                    }
                }
            }
            if ((tick == 2 || tick % 15 == 0) && playerState.isPlaying) {
                val d = detail
                if (d != null) scope.launch { app.apiClient.reportHeartbeat(d.aid, d.cid, posNow / 1000L) }
            }
        }
    }

    LaunchedEffect(pausedBarVisible, menuDrawerOpen, detailSheetOpen, commentDrawerOpen, coinDialogOpen, favDialogOpen, collectionSheetOpen, aiSummaryOpen, pagePickerOpen, chapterSheetOpen) {
        if (coinDialogOpen || favDialogOpen) return@LaunchedEffect
        delay(50)
        when {
            detailSheetOpen -> runCatching { detailFirstFocus.requestFocus() }
            menuDrawerOpen -> runCatching { drawerFirstFocus.requestFocus() }
            pausedBarVisible -> runCatching { pauseFirstFocus.requestFocus() }
            collectionSheetOpen || aiSummaryOpen || pagePickerOpen || chapterSheetOpen || commentDrawerOpen -> Unit
            else -> runCatching { rootFocus.requestFocus() }
        }
    }

    // Layered BACK handling + Double-press BACK confirmation to exit playback
    BackHandler(enabled = !isBackgrounded) {
        when {
            coinDialogOpen -> coinDialogOpen = false
            favDialogOpen -> favDialogOpen = false
            commentDrawerOpen -> commentDrawerOpen = false
            detailSheetOpen -> detailSheetOpen = false
            menuDrawerOpen -> menuDrawerOpen = false
            pausedBarVisible -> { pausedBarVisible = false; if (!playerState.isPlaying) playerHost.togglePlayPause() }
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2_200L) {
                    run { val _c = queue.getOrNull(currentIdx); onExit(OndaExitTarget(_c?.bvid.orEmpty(), _c?.liveRoomId ?: 0L, _c?.epId ?: 0L)) }
                } else {
                    lastBackPressMs = now
                    showToast("再按一次返回键退出播放")
                }
            }
        }
    }

    fun stepSeek(forward: Boolean) {
        val dur = playerState.durationMs.coerceAtLeast(10_000L)
        if (seekPreviewMs < 0L) {
            seekOriginMs = playerHost.exoPlayer.currentPosition.coerceAtLeast(0L)
        }
        val base = if (seekPreviewMs >= 0L) seekPreviewMs else seekOriginMs
        val deltaNow = kotlin.math.abs(base - seekOriginMs)
        val stepMs = if (deltaNow >= 25_000L) 15_000L else 5_000L
        val next = (base + if (forward) stepMs else -stepMs).coerceIn(0L, dur)
        playerHost.setScrubbingMode(true)
        seekIsForward = forward
        seekPreviewMs = next
        seekBarVisible = true
        seekCommitJob?.cancel()
        seekHideJob?.cancel()
        seekCommitJob = scope.launch {
            delay(280L)
            playerHost.setScrubbingMode(false)
            playerHost.seekTo(next)
            currentPosMs = next
            danmakuViewRef?.syncClock(next, playerState.isPlaying, playerState.playbackSpeed)
            seekHideJob = scope.launch {
                delay(1_100L)
                seekPreviewMs = -1L
                seekBarVisible = false
            }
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
                val code = ev.nativeKeyEvent.keyCode
                // Direct single-BACK handling on KeyDown: 1 press immediately closes detail/menu/info bar and resumes playback!
                if (code == KeyEvent.KEYCODE_BACK && ev.type == KeyEventType.KeyDown) {
                    when {
                        coinDialogOpen -> { coinDialogOpen = false; return@onPreviewKeyEvent true }
                        favDialogOpen -> { favDialogOpen = false; return@onPreviewKeyEvent true }
                        commentDrawerOpen -> return@onPreviewKeyEvent false
                        detailSheetOpen -> {
                            detailSheetOpen = false
                            if (!playerState.isPlaying) playerHost.exoPlayer.playWhenReady = true
                            scope.launch { delay(30); runCatching { rootFocus.requestFocus() } }
                            return@onPreviewKeyEvent true
                        }
                        menuDrawerOpen -> {
                            menuDrawerOpen = false
                            scope.launch { delay(30); runCatching { rootFocus.requestFocus() } }
                            return@onPreviewKeyEvent true
                        }
                        pausedBarVisible -> {
                            pausedBarVisible = false
                            if (!playerState.isPlaying) playerHost.exoPlayer.playWhenReady = true
                            scope.launch { delay(30); runCatching { rootFocus.requestFocus() } }
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
                    if (menuDrawerOpen || pausedBarVisible || detailSheetOpen || commentDrawerOpen || coinDialogOpen || favDialogOpen || collectionSheetOpen || aiSummaryOpen || pagePickerOpen || chapterSheetOpen) {
                        if (ev.type == KeyEventType.KeyUp) okDownOnRoot = false
                        return@onPreviewKeyEvent false
                    }
                    if (ev.type == KeyEventType.KeyDown) {
                    if (pausedBarVisible && playerState.isPlaying) pauseBarTouchNonce++
                        if (ev.nativeKeyEvent.repeatCount == 0) {
                            okDownOnRoot = true
                            okConsumedAsLongPress = false
                            okHoldJob?.cancel()
                            okHoldJob = scope.launch {
                                delay(320L)
                                okConsumedAsLongPress = true
                                val steps = 26
                                for (i in 1..steps) {
                                    tripleChargeProgress = i.toFloat() / steps.toFloat()
                                    delay(45L)
                                }
                                val bvid = queue.getOrNull(currentIdx)?.bvid
                                if (bvid.isNullOrBlank() || queue.getOrNull(currentIdx)?.isPgc == true) {
                                    tripleChargeProgress = -1f
                                    showToast("当前内容暂不支持一键三连")
                                } else {
                                    tripleBurst = true
                                    tripleChargeProgress = 1f
                                    app.apiClient.tripleVideo(bvid)
                                        .onSuccess {
                                            liked = true; coinCount = 2; favoured = true
                                            showToast(it)
                                        }
                                        .onFailure { showToast(it.message ?: "一键三连失败") }
                                    delay(950L)
                                    tripleBurst = false
                                    tripleChargeProgress = -1f
                                }
                            }
                        }
                        return@onPreviewKeyEvent true
                    } else if (ev.type == KeyEventType.KeyUp) {
                        if (!okDownOnRoot) return@onPreviewKeyEvent false
                        okDownOnRoot = false
                        okHoldJob?.cancel()
                        okHoldJob = null
                        if (tripleChargeProgress >= 0f) {
                            tripleChargeProgress = -1f
                            showToast("松手已取消一键三连")
                        } else if (!okConsumedAsLongPress) {
                            if (restartPromptVisible) {
                                restartPromptJob?.cancel()
                                restartPromptVisible = false
                                playerHost.seekTo(0L)
                                currentPosMs = 0L
                                if (!playerState.isPlaying) playerHost.exoPlayer.playWhenReady = true
                                showToast("已从头开始播放")
                            } else {
                                val playing = playerHost.togglePlayPause()
                                currentPosMs = playerHost.exoPlayer.currentPosition.coerceAtLeast(0L); bufferedPosMs = playerHost.exoPlayer.bufferedPosition.coerceAtLeast(0L); pausedBarVisible = !playing
                            }
                        }
                        return@onPreviewKeyEvent true
                    }
                }

                if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (menuDrawerOpen) { menuTouchNonce++; return@onPreviewKeyEvent false }
                if (pausedBarVisible || detailSheetOpen || commentDrawerOpen || coinDialogOpen || favDialogOpen || collectionSheetOpen || aiSummaryOpen || pagePickerOpen || chapterSheetOpen) return@onPreviewKeyEvent false
                    if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.repeatCount == 0) {
                        if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                            if (fromUpSpace && settings.upBingeMode == com.poixtig.onda.data.prefs.UpBingeMode.ASCENDING) {
                                if (currentIdx > 0) { activeEpIdx = 0; currentIdx-- } else showToast("已是该 UP 主最新一条")
                            } else {
                                if (currentIdx + 1 < queue.size) { activeEpIdx = 0; currentIdx++ } else showToast(if (fromUpSpace) "已是已加载的最早投稿" else "正在加载更多推荐...")
                            }
                        } else {
                            if (fromUpSpace && settings.upBingeMode == com.poixtig.onda.data.prefs.UpBingeMode.ASCENDING) {
                                if (currentIdx + 1 < queue.size) { activeEpIdx = 0; currentIdx++ } else showToast("已是已加载的最早投稿")
                            } else {
                                if (currentIdx > 0) { activeEpIdx = 0; currentIdx-- } else showToast("已是第一条")
                            }
                        }
                    }
                    return@onPreviewKeyEvent true
                }

                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (code == KeyEvent.KEYCODE_MENU) {
                    menuDrawerOpen = !menuDrawerOpen
                    if (menuDrawerOpen) { pausedBarVisible = false; detailSheetOpen = false }
                    return@onPreviewKeyEvent true
                }
                if (menuDrawerOpen || pausedBarVisible || detailSheetOpen || commentDrawerOpen || coinDialogOpen || favDialogOpen || collectionSheetOpen || aiSummaryOpen || pagePickerOpen || chapterSheetOpen) return@onPreviewKeyEvent false
                when (code) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { if (curCard?.isLive != true) stepSeek(true); true }
                    KeyEvent.KEYCODE_DPAD_LEFT -> { if (curCard?.isLive != true) stepSeek(false); true }
                    else -> false
                }
            }
    ) {
        // Aspect-ratio-aware Video SurfaceView (fixes portrait & non-16:9 videos cleanly!)
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else (16f / 9f)
            val targetRatio = when (settings.aspectMode) {
                AspectMode.FIT -> playerState.videoAspectRatio
                AspectMode.R16_9 -> 16f / 9f
                AspectMode.R4_3 -> 4f / 3f
                AspectMode.FILL -> containerRatio
            }
            val surfaceMod = when {
                settings.aspectMode == AspectMode.FILL -> Modifier.fillMaxSize()
                targetRatio > containerRatio -> Modifier.fillMaxWidth().aspectRatio(targetRatio)
                else -> Modifier.fillMaxHeight().aspectRatio(targetRatio)
            }
            AndroidView(
                factory = { c -> SurfaceView(c).also { playerHost.attachSurface(it) } },
                modifier = surfaceMod
            )
        }

        // 60fps Danmaku overlay
        AndroidView(
            factory = { c -> OndaDanmakuView(c).also { it.bindPlayer(playerHost.exoPlayer); danmakuViewRef = it } },
            modifier = Modifier.fillMaxSize()
        )

        // Brief Bilibili-style top-left video title banner when switching videos
        AnimatedVisibility(
            visible = showTitleBanner && !pausedBarVisible && !menuDrawerOpen && !detailSheetOpen,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopStart).padding(24.dp)
        ) {
            Column(
                Modifier.background(Color(0xB8121418), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(curCard?.title.orEmpty(), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val pub = formatPubDate(detail?.pubDate ?: curCard?.pubDate ?: 0L)
                val pubPart = if (pub.isNotBlank()) "  ·  发布于 $pub" else ""
                Text("UP · ${curCard?.authorName.orEmpty()}$pubPart  ·  ${curStream?.displayLabel ?: settings.qualityPref.label}", color = p.pink, fontSize = 11.sp)
            }
        }

        // Native Bilibili-style animated loading / buffering indicator
        AnimatedVisibility(
            visible = (loadingHint != null || playerState.isBuffering) && seekPreviewMs < 0L,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val realBps = playerState.realtimeBytesPerSec
            val spd = when {
                realBps >= 1_048_576L -> "%.1f MB/s".format(realBps / 1_048_576.0)
                realBps >= 1_024L -> "${realBps / 1_024L} KB/s"
                else -> ""
            }
            OndaTvLoadingIndicator(label = loadingHint ?: "正在缓冲...", speedText = spd)
        }

        // Top-right isolated clock capsule (updates every 15s without recomposing player screen)
        if (settings.showClockCapsule && !menuDrawerOpen && !detailSheetOpen && !commentDrawerOpen) {
            OndaPlayerClockCapsule(
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 28.dp, top = 22.dp)
            )
        }

        // Center animated fast-forward / rewind chevrons HUD + official Videoshot sprite preview
        AnimatedVisibility(
            visible = seekPreviewMs >= 0L,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val deltaSec = ((seekPreviewMs - seekOriginMs) / 1000L).toInt()
            val dur = playerState.durationMs.coerceAtLeast(1L)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val vs = videoshotInfo
                if (vs != null) {
                    OndaVideoshotPreviewBox(info = vs, posMs = seekPreviewMs, durationMs = dur)
                }
                OndaSeekCenterBadge(
                    isForward = seekIsForward,
                    deltaSec = deltaSec,
                    targetTimeText = formatTime(seekPreviewMs),
                    totalTimeText = formatTime(playerState.durationMs),
                    ratio = (seekPreviewMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                )
            }
        }

        // Long-press OK Triple-Like (一键三连) Charge HUD
        AnimatedVisibility(
            visible = tripleChargeProgress >= 0f || tripleBurst,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            OndaTripleChargeOverlay(progress = tripleChargeProgress, burst = tripleBurst)
        }

        // Full-width Bilibili-style bottom seek progress bar while seeking
        AnimatedVisibility(
            visible = seekBarVisible && seekPreviewMs < 0L && !pausedBarVisible && !menuDrawerOpen && !detailSheetOpen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        ) {
            val dur = playerState.durationMs.coerceAtLeast(1L)
            val dispMs = if (seekPreviewMs >= 0L) seekPreviewMs else currentPosMs
            val playRatio = (dispMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            val bufRatio = (bufferedPosMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE00A0B0E))))
                    .padding(horizontal = 32.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(curCard?.title.orEmpty(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Text("${formatTime(dispMs)} / ${formatTime(dur)}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.fillMaxWidth().height(12.dp), contentAlignment = Alignment.CenterStart) {
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x40FFFFFF))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(bufRatio).background(Color(0x66FFFFFF)))
                        Box(Modifier.fillMaxHeight().fillMaxWidth(playRatio).background(p.pink))
                    }
                    // Glowing sakura-pink thumb
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (playRatio > 0.005f) Spacer(Modifier.weight(playRatio))
                        Box(Modifier.size(12.dp).background(Color.White, CircleShape).border(2.5.dp, p.pink, CircleShape))
                        val rem = (1f - playRatio).coerceAtLeast(0.001f)
                        Spacer(Modifier.weight(rem))
                    }
                }
            }
        }

        // Live Waterfall Danmaku Overlay (bottom-left frosted stream, shifts up when pause bar opens)
        val showLiveWaterfall = curCard?.isLive == true && settings.danmakuEnabled && settings.liveDanmakuWaterfall && liveDanmakuList.isNotEmpty() && !menuDrawerOpen && !detailSheetOpen
        AnimatedVisibility(
            visible = showLiveWaterfall,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.BottomStart)
                .padding(start = 28.dp, bottom = if (pausedBarVisible) 132.dp else 28.dp)
                .widthIn(max = 420.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val totalCnt = liveDanmakuList.size
                liveDanmakuList.forEachIndexed { idx, dm ->
                    val alpha = if (idx == 0 && totalCnt >= 5) 0.55f else if (idx == 1 && totalCnt >= 6) 0.78f else 0.96f
                    Row(
                        Modifier
                            .background(Color(0x880B0E14), RoundedCornerShape(10.dp))
                            .border(0.6.dp, Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (dm.user.isNotBlank()) {
                            Text(
                                "${dm.user}：",
                                color = Color(0xFF7CE8FF).copy(alpha = alpha),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 120.dp)
                            )
                        }
                        Text(
                            dm.text,
                            color = Color.White.copy(alpha = alpha),
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Official CC / AI Subtitle Overlay (non-live)
        val subText = activeSubtitleText
        if (settings.subtitleEnabled && !subText.isNullOrBlank() && curCard?.isLive != true && !menuDrawerOpen && !detailSheetOpen && !commentDrawerOpen) {
            val subPadBottom = if (pausedBarVisible) 142.dp else if (seekBarVisible) 112.dp else 28.dp
            val subShadow = androidx.compose.ui.graphics.Shadow(Color(0xE6000000), androidx.compose.ui.geometry.Offset(0f, 1.5f), 5f)
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .padding(horizontal = 64.dp, vertical = subPadBottom)
                    .background(Color(0x88000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    subText,
                    color = Color.White,
                    fontSize = (20f * settings.subtitleSizeScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = (26f * settings.subtitleSizeScale).sp,
                    style = androidx.compose.ui.text.TextStyle(shadow = subShadow)
                )
            }
        }

        // Bottom compact pause control bar (animated slide-up)
        AnimatedVisibility(
            visible = pausedBarVisible && !menuDrawerOpen && !detailSheetOpen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD90A0B0F), Color(0xF60A0B0F))))
                    .padding(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(curCard?.title.orEmpty(), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val pt = formatPubDate(detail?.pubDate ?: curCard?.pubDate ?: 0L)
                        val meta = buildString {
                            append("UP：${detail?.authorName ?: curCard?.authorName.orEmpty()}")
                            if (pt.isNotBlank()) append("  ·  发布于 $pt")
                            val vc = detail?.viewCount ?: curCard?.viewCount ?: 0L
                            if (vc > 0L) append("  ·  播放 ${formatStat(vc)}")
                            val lc = detail?.likeCount ?: 0L
                            if (lc > 0L) append("  ·  点赞 ${formatStat(lc)}")
                            if (onlineTotal.isNotBlank() && curCard?.isLive != true) append("  ·  $onlineTotal 人正在看")
                            val curChapNow = chapters.lastOrNull { (currentPosMs / 1000L) >= it.fromSec }?.title.orEmpty()
                            if (curChapNow.isNotBlank()) append("  ·  $curChapNow")
                        }
                        Text(meta, color = Color(0xCCFFFFFF), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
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
                    Box(Modifier.weight(1f).height(5.dp).background(Color(0x44FFFFFF), RoundedCornerShape(3.dp))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(ratio).background(p.pink, RoundedCornerShape(3.dp)))
                        if (chapters.isNotEmpty() && dur > 1_000L) {
                            chapters.forEach { ch ->
                                val f = ((ch.fromSec * 1000f) / dur.toFloat()).coerceIn(0.01f, 0.99f)
                                Row(Modifier.fillMaxSize()) {
                                    Spacer(Modifier.weight(f))
                                    Box(Modifier.width(2.dp).fillMaxHeight().background(Color(0xE6FFFFFF)))
                                    Spacer(Modifier.weight((1f - f).coerceAtLeast(0.001f)))
                                }
                            }
                        }
                    }
                    Text(formatTime(dur), color = Color(0xCCFFFFFF), fontSize = 12.sp)
                }
                val isLiveNow = curCard?.isLive == true
                androidx.compose.foundation.lazy.LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        OndaFocusPill(if (playerState.isPlaying) "收起" else "继续播放", active = true, modifier = Modifier.focusRequester(pauseFirstFocus)) {
                            pausedBarVisible = false
                            playerHost.exoPlayer.playWhenReady = true
                            scope.launch { delay(30); runCatching { rootFocus.requestFocus() } }
                        }
                    }
                    if (isLiveNow) {
                        item {
                            OndaFocusPill("清晰度：${curStream?.displayLabel ?: "原画"}") {
                                pausedBarVisible = false
                                menuDrawerOpen = true
                            }
                        }
                        item {
                            OndaFocusPill(if (settings.danmakuEnabled) "直播弹幕：开" else "直播弹幕：关", active = settings.danmakuEnabled) {
                                app.preferences.update { it.copy(danmakuEnabled = !it.danmakuEnabled) }
                            }
                        }
                        item {
                            OndaFocusPill(if (settings.liveDanmakuWaterfall) "弹幕样式：瀑布流" else "弹幕样式：滚屏") {
                                val nextWf = !settings.liveDanmakuWaterfall
                                app.preferences.update { it.copy(liveDanmakuWaterfall = nextWf) }
                                showToast(if (nextWf) "已切换为左下角瀑布流弹幕" else "已切换为传统滚动弹幕")
                            }
                        }
                        item {
                            OndaFocusPill("刷新直播") {
                                val opt = streams.getOrNull(activeStreamIdx)
                                if (opt != null) {
                                    pausedBarVisible = false
                                    playerHost.playLiveStream(opt, activeBackupIdx)
                                    showToast("正在重新拉取直播流...")
                                }
                            }
                        }
                        val liveUpMid = curCard?.authorMid ?: 0L
                        if (liveUpMid > 0L) {
                            item {
                                OndaFocusPill("主播空间") {
                                    pausedBarVisible = false
                                    onOpenUpSpace(liveUpMid, curCard?.authorName.orEmpty(), curCard?.bvid.orEmpty())
                                }
                            }
                        }
                        if (currentIdx > 0) item { OndaFocusPill("上一台") { activeEpIdx = 0; currentIdx-- } }
                        if (currentIdx + 1 < queue.size) item { OndaFocusPill("下一台") { activeEpIdx = 0; currentIdx++ } }
                        item { OndaFocusPill("直播设置") { pausedBarVisible = false; menuDrawerOpen = true } }
                    } else {
                        val pagesList = detail?.pages.orEmpty()
                        if (pagesList.size > 1) {
                            item {
                                OndaFocusPill("选集 P${activeEpIdx + 1}/${pagesList.size}", active = true) {
                                    pausedBarVisible = false
                                    pagePickerOpen = true
                                }
                            }
                        }
                        if (detail?.ugcSeasonEpisodes?.isNotEmpty() == true) {
                            item {
                                OndaFocusPill("合集 (${detail!!.ugcSeasonEpisodes.size})") {
                                    pausedBarVisible = false
                                    collectionSheetOpen = true
                                }
                            }
                        }
                        if (chapters.isNotEmpty()) {
                            item {
                                OndaFocusPill("看点 (${chapters.size})") {
                                    pausedBarVisible = false
                                    chapterSheetOpen = true
                                }
                            }
                        }
                        item {
                            OndaFocusPill(if (settings.danmakuEnabled) "弹幕：开" else "弹幕：关", active = settings.danmakuEnabled) {
                                app.preferences.update { it.copy(danmakuEnabled = !it.danmakuEnabled) }
                            }
                        }
                        item {
                            val rc = detail?.replyCount ?: 0L
                            val cmLbl = if (rc >= 10_000L) "评论 %.1f万".format(rc / 10_000f) else if (rc > 0L) "评论 $rc" else "评论"
                            OndaFocusPill(cmLbl) { pausedBarVisible = false; commentDrawerOpen = true }
                        }
                        if (!isLiveNow && curCard?.isPgc != true && curCard?.bvid?.isNotBlank() == true) {
                            item {
                                OndaFocusPill("不感兴趣") {
                                    val bv = curCard.bvid
                                    app.preferences.update { st ->
                                        st.copy(dislikedBvids = (listOf(bv) + st.dislikedBvids).distinct().take(120))
                                    }
                                    pausedBarVisible = false
                                    val disSet = app.preferences.settings.value.dislikedBvids.toHashSet() + bv
                                    val nextPlayable = findNextNonDislikedIndex(queue, currentIdx, disSet)
                                    if (nextPlayable >= 0) {
                                        showToast("已标记不感兴趣，已切换下一条")
                                        currentIdx = nextPlayable
                                    } else {
                                        showToast("已标记不感兴趣")
                                        run { val _c = queue.getOrNull(currentIdx); onExit(OndaExitTarget(bv, _c?.liveRoomId ?: 0L, _c?.epId ?: 0L)) }
                                    }
                                }
                            }
                        }
                        item { OndaFocusPill("详情") { pausedBarVisible = false; detailSheetOpen = true } }
                        item { OndaFocusPill("更多设置") { pausedBarVisible = false; menuDrawerOpen = true } }
                    }
                }
                // SmartTube-style Up-Next / Related Suggestions horizontal 16:9 rail (press DOWN from controls!)
                val upNextList: List<BiliVideoCard> = remember(queue, currentIdx, detail?.ugcSeasonEpisodes) {
                    val tail = if (currentIdx + 1 < queue.size) queue.subList(currentIdx + 1, (currentIdx + 11).coerceAtMost(queue.size)) else emptyList()
                    if (tail.isNotEmpty()) tail else detail?.ugcSeasonEpisodes.orEmpty().take(10)
                }
                if (!isLiveNow && upNextList.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                        Text("接下来播放 · 按下键直接挑选", color = Color(0x99FFFFFF), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                        androidx.compose.foundation.lazy.LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(upNextList.size, key = { i -> "upnext_${upNextList[i].bvid}_$i" }) { uIdx ->
                                val uCard = upNextList[uIdx]
                                var uf by remember { mutableStateOf(false) }
                                val uReq = remember(uCard.coverUrl) {
                                    coil.request.ImageRequest.Builder(ctx).data(uCard.coverUrl).size(240, 136).bitmapConfig(android.graphics.Bitmap.Config.RGB_565).crossfade(false).build()
                                }
                                Row(
                                    Modifier.width(236.dp)
                                        .onFocusChanged { uf = it.isFocused }
                                        .focusable()
                                        .onPreviewKeyEvent { ev ->
                                            if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                                val existIdx = queue.indexOfFirst { it.bvid == uCard.bvid }
                                                pausedBarVisible = false
                                                if (existIdx >= 0) {
                                                    activeEpIdx = 0
                                                    currentIdx = existIdx
                                                } else {
                                                    queue = listOf(uCard) + upNextList.filter { it.bvid != uCard.bvid }
                                                    activeEpIdx = 0
                                                    currentIdx = 0
                                                }
                                                true
                                            } else false
                                        }
                                        .background(if (uf) Color(0x36FB7299) else Color(0x26FFFFFF), RoundedCornerShape(9.dp))
                                        .border(if (uf) 1.8.dp else 0.8.dp, if (uf) p.pink else Color(0x24FFFFFF), RoundedCornerShape(9.dp))
                                        .padding(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    coil.compose.AsyncImage(
                                        model = uReq,
                                        contentDescription = null,
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        modifier = Modifier.width(86.dp).height(48.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF1F2430))
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(uCard.title, color = Color.White, fontSize = 11.5.sp, lineHeight = 14.5.sp, fontWeight = if (uf) FontWeight.Bold else FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (uCard.authorName.isNotBlank()) {
                                            Text(uCard.authorName, color = Color(0x99FFFFFF), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val upMid = detail?.authorMid ?: curCard?.authorMid ?: 0L
                            val upName = detail?.authorName ?: curCard?.authorName.orEmpty()
                            if (upMid > 0L) {
                                OndaFocusPill("进入 UP 主主页") {
                                    detailSheetOpen = false
                                    onOpenUpSpace(upMid, upName, curCard?.bvid.orEmpty())
                                }
                            }
                            OndaFocusPill("关闭", active = true, modifier = Modifier.focusRequester(detailFirstFocus)) {
                                detailSheetOpen = false
                            }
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
                    if (curCard?.isPgc != true) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            OndaInteractIconButton(InteractIconType.LIKE, if (liked) "已赞" else "点赞", liked) {
                                val bvid = curCard?.bvid ?: return@OndaInteractIconButton
                                val nextLike = !liked
                                scope.launch {
                                    app.apiClient.likeVideo(bvid, nextLike)
                                        .onSuccess { liked = nextLike; if (nextLike) { disliked = false; app.preferences.update { st -> st.copy(dislikedBvids = st.dislikedBvids.filter { it != bvid }) } }; showToast(if (nextLike) "已点赞" else "已取消点赞") }
                                        .onFailure { showToast(it.message ?: "操作失败") }
                                }
                            }
                            OndaInteractIconButton(InteractIconType.DISLIKE, if (disliked) "已踩" else "点踩", disliked) {
                                val bvid = curCard?.bvid ?: return@OndaInteractIconButton
                                val nextDislike = !disliked
                                scope.launch {
                                    app.apiClient.dislikeVideo(bvid, nextDislike)
                                        .onSuccess {
                                            disliked = nextDislike
                                            if (nextDislike) liked = false
                                            showToast(if (nextDislike) "已点踩，将减少类似推荐" else "已取消点踩")
                                        }
                                        .onFailure { showToast(it.message ?: "点踩失败") }
                                }
                            }
                            OndaInteractIconButton(InteractIconType.COIN, if (coinCount > 0) "已投${coinCount}币" else "投币", coinCount > 0) {
                                if (coinCount >= 2) showToast("该视频已投满 2 枚硬币") else coinDialogOpen = true
                            }
                            OndaInteractIconButton(InteractIconType.FAV, if (favoured) "已收藏" else "收藏", favoured) {
                                favDialogOpen = true
                            }
                        }
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            val descScroll = rememberScrollState()
                            var descFocused by remember { mutableStateOf(false) }
                            Column(
                                Modifier.fillMaxWidth()
                                    .onFocusChanged { descFocused = it.isFocused }
                                    .focusable()
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        when (ev.nativeKeyEvent.keyCode) {
                                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                if (descScroll.value < descScroll.maxValue) {
                                                    scope.launch { descScroll.animateScrollBy(140f) }
                                                    true
                                                } else false
                                            }
                                            KeyEvent.KEYCODE_DPAD_UP -> {
                                                if (descScroll.value > 0) {
                                                    scope.launch { descScroll.animateScrollBy(-140f) }
                                                    true
                                                } else false
                                            }
                                            else -> false
                                        }
                                    }
                                    .background(p.surfaceElevated, RoundedCornerShape(12.dp))
                                    .border(if (descFocused) 2.dp else 1.dp, if (descFocused) p.pink else p.border, RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("视频简介", color = if (descFocused) p.pink else p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    if (descScroll.maxValue > 0) {
                                        val pct = ((descScroll.value.toFloat() / descScroll.maxValue.coerceAtLeast(1)) * 100).toInt()
                                        Text("↑/↓ 分段浏览简介 ($pct%)", color = p.pink, fontSize = 11.sp)
                                    }
                                }
                                Box(Modifier.fillMaxWidth().heightIn(max = 150.dp).verticalScroll(descScroll)) {
                                    Text(
                                        detail?.desc?.ifBlank { "UP 主很懒，没有写简介~" } ?: "正在加载简介...",
                                        color = p.textSecondary, fontSize = 13.sp, lineHeight = 20.sp
                                    )
                                }
                            }
                        }
                        val eps: List<BiliPageEpisode> = detail?.pages.orEmpty()
                        if (eps.size > 1) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("分 P 选集 (${eps.size})", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                                        itemsIndexed(eps) { i, ep ->
                                            OndaFocusPill("P${ep.page} ${ep.partTitle}", active = (i == activeEpIdx)) {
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
                                                    model = remember(item.coverUrl) { ImageRequest.Builder(ctx).data(item.coverUrl).size(300, 180).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build() },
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

        // 6-second Apple tvOS Frosted-Glass "Press OK to Play from Start" prompt on cloud resume
        AnimatedVisibility(
            visible = restartPromptVisible && !menuDrawerOpen && !pausedBarVisible && !commentDrawerOpen && !detailSheetOpen,
            enter = fadeIn() + slideInHorizontally { -it / 2 },
            exit = fadeOut() + slideOutHorizontally { -it / 2 },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 28.dp, bottom = 32.dp)
        ) {
            Row(
                Modifier
                    .tvOsGlassSurface(RoundedCornerShape(999.dp), dark = true)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(8.dp).background(p.pink, CircleShape))
                Text(
                    "已续播至 ${formatTime(restartPromptFromMs)}",
                    color = Color(0xCCFFFFFF),
                    fontSize = 13.sp
                )
                Text(
                    "· 按确认键从头播放",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Apple tvOS Bottom-Docked Frosted Glass Control Bar + Vertical Multi-Choice Drawer (MENU)
        var activeSubPanel by remember(menuDrawerOpen) { mutableStateOf("") } // "", "quality", "speed", "more", "episodes"
        var verticalPickerKey by remember(menuDrawerOpen) { mutableStateOf("") } // "", "sleep", "aspect", "codec", "area", "ai"
        LaunchedEffect(menuDrawerOpen, menuTouchNonce, verticalPickerKey, activeSubPanel) {
            if (menuDrawerOpen) {
                val timeoutMs = if (verticalPickerKey.isNotEmpty() || activeSubPanel.isNotEmpty()) 10_000L else 6_000L
                delay(timeoutMs)
                if (menuDrawerOpen) {
                    menuDrawerOpen = false
                    verticalPickerKey = ""
                    activeSubPanel = ""
                    runCatching { rootFocus.requestFocus() }
                }
            }
        }
        val moreBtnFocus = remember { FocusRequester() }
        val subPanelFirstFocus = remember { FocusRequester() }
        val verticalPickerFocus = remember { FocusRequester() }
        val sleepFocus = remember { FocusRequester() }
        val aspectFocus = remember { FocusRequester() }
        val codecFocus = remember { FocusRequester() }
        val areaFocus = remember { FocusRequester() }
        val aiFocus = remember { FocusRequester() }
        var prevSubPanel by remember { mutableStateOf("") }
        var prevVerticalKey by remember { mutableStateOf("") }

        LaunchedEffect(activeSubPanel, verticalPickerKey, menuDrawerOpen) {
            if (!menuDrawerOpen) {
                prevSubPanel = ""; prevVerticalKey = ""
                return@LaunchedEffect
            }
            if (verticalPickerKey.isNotEmpty()) {
                delay(60)
                runCatching { verticalPickerFocus.requestFocus() }
            } else if (prevVerticalKey.isNotEmpty() && activeSubPanel == "more") {
                val targetReq = when (prevVerticalKey) {
                    "sleep" -> sleepFocus
                    "aspect" -> aspectFocus
                    "codec" -> codecFocus
                    "area" -> areaFocus
                    "ai" -> aiFocus
                    else -> subPanelFirstFocus
                }
                delay(60)
                val ok = runCatching { targetReq.requestFocus(); true }.getOrDefault(false)
                if (!ok) runCatching { moreBtnFocus.requestFocus() }
            } else if (activeSubPanel.isNotEmpty() && prevSubPanel != activeSubPanel) {
                delay(50)
                runCatching { subPanelFirstFocus.requestFocus() }
            } else if (activeSubPanel.isEmpty() && prevSubPanel == "more") {
                delay(50)
                runCatching { moreBtnFocus.requestFocus() }
            } else if (activeSubPanel.isEmpty() && prevSubPanel.isNotEmpty()) {
                delay(50)
                runCatching { drawerFirstFocus.requestFocus() }
            }
            prevSubPanel = activeSubPanel
            prevVerticalKey = verticalPickerKey
        }

        // Vertical Apple tvOS Frosted-Glass Drawer for 3+ choice items inside "更多"
        AnimatedVisibility(
            visible = menuDrawerOpen && verticalPickerKey.isNotEmpty(),
            enter = fadeIn() + slideInHorizontally { it / 2 },
            exit = fadeOut() + slideOutHorizontally { it / 2 },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(300.dp)
                .padding(end = 26.dp, bottom = 120.dp)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .tvOsGlassSurface(RoundedCornerShape(24.dp), dark = true)
                    .padding(18.dp)
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown &&
                            (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK ||
                                ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT)
                        ) {
                            verticalPickerKey = ""
                            true
                        } else false
                    },
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (verticalPickerKey) {
                    "sleep" -> {
                        Text("定时休眠", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        val opts = listOf(0 to "关闭", -1 to "播完本集停播", 15 to "15 分钟后", 30 to "30 分钟后", 60 to "60 分钟后", 90 to "90 分钟后")
                        opts.forEach { (mins, lbl) ->
                            val act = (settings.sleepTimerMinutes == mins)
                            OndaFocusPill(lbl, active = act, modifier = Modifier.fillMaxWidth().then(if (act) Modifier.focusRequester(verticalPickerFocus) else Modifier)) {
                                app.preferences.update { it.copy(sleepTimerMinutes = mins) }
                                showToast("定时休眠：$lbl")
                                verticalPickerKey = ""
                            }
                        }
                    }
                    "aspect" -> {
                        Text("画面比例", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        AspectMode.values().forEach { mode ->
                            val act = (settings.aspectMode == mode)
                            OndaFocusPill(mode.label, active = act, modifier = Modifier.fillMaxWidth().then(if (act) Modifier.focusRequester(verticalPickerFocus) else Modifier)) {
                                app.preferences.update { it.copy(aspectMode = mode) }
                                showToast("画面比例：${mode.label}")
                                verticalPickerKey = ""
                            }
                        }
                    }
                    "codec" -> {
                        Text("视频解码偏好", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        CodecPref.values().forEach { cp ->
                            val act = (settings.effectiveCodecPref == cp)
                            OndaFocusPill(cp.label, active = act, modifier = Modifier.fillMaxWidth().then(if (act) Modifier.focusRequester(verticalPickerFocus) else Modifier)) {
                                app.preferences.update { it.copy(codecPref = cp, forceH264 = (cp == CodecPref.AVC)) }
                                showToast("解码已切换：${cp.label}")
                                verticalPickerKey = ""
                            }
                        }
                    }
                    "area" -> {
                        Text("弹幕占屏区域", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        val areas = listOf(0.25f to "1/4 屏 (顶部)", 0.50f to "半屏 (1/2)", 0.75f to "3/4 屏", 1.0f to "全屏 (100%)")
                        areas.forEach { (ratio, lbl) ->
                            val act = kotlin.math.abs(settings.danmakuAreaRatio - ratio) < 0.08f
                            OndaFocusPill(lbl, active = act, modifier = Modifier.fillMaxWidth().then(if (act) Modifier.focusRequester(verticalPickerFocus) else Modifier)) {
                                app.preferences.update { it.copy(danmakuAreaRatio = ratio) }
                                showToast("弹幕占屏：$lbl")
                                verticalPickerKey = ""
                            }
                        }
                    }
                    "ai" -> {
                        Text("弹幕智能云屏蔽", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        val levels = listOf(0 to "关闭", 2 to "2 级 (宽松)", 4 to "4 级 (适中)", 6 to "6 级 (严格)", 8 to "8 级 (极严)", 10 to "10 级 (最高)")
                        val closest = levels.minByOrNull { kotlin.math.abs(it.first - settings.danmakuAiLevel) }?.first ?: 0
                        levels.forEach { (lv, lbl) ->
                            val act = (closest == lv)
                            OndaFocusPill(lbl, active = act, modifier = Modifier.fillMaxWidth().then(if (act) Modifier.focusRequester(verticalPickerFocus) else Modifier)) {
                                app.preferences.update { it.copy(danmakuAiLevel = lv) }
                                showToast("云屏蔽：$lbl")
                                verticalPickerKey = ""
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = menuDrawerOpen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.92f)
                .padding(bottom = 22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown &&
                            (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
                                ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK)
                        ) {
                            when {
                                verticalPickerKey.isNotEmpty() -> { verticalPickerKey = ""; true }
                                activeSubPanel.isNotEmpty() -> { activeSubPanel = ""; true }
                                else -> { menuDrawerOpen = false; true }
                            }
                        } else false
                    },
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Contextual Floating Glass Popover Shelf (only visible when a sub-control is expanded)
                AnimatedVisibility(
                    visible = activeSubPanel.isNotEmpty(),
                    enter = fadeIn() + slideInVertically { it / 3 },
                    exit = fadeOut() + slideOutVertically { it / 3 }
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .tvOsGlassSurface(RoundedCornerShape(22.dp), dark = true)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (activeSubPanel) {
                            "quality" -> {
                                Text("选择画质清晰度", color = Color(0xCCFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    items(streams.size) { idx ->
                                        val opt = streams[idx]
                                        OndaFocusPill(
                                            label = opt.displayLabel,
                                            active = (!opt.isLocked && idx == activeStreamIdx),
                                            badgeText = opt.lockTag,
                                            badgeColor = if (opt.lockTag == "大会员") Color(0xFFFB7299) else Color(0xFF00AEEC),
                                            modifier = if (idx == 0) Modifier.focusRequester(subPanelFirstFocus) else Modifier
                                        ) {
                                            if (opt.isLocked) {
                                                showToast("${opt.displayLabel}需要 B 站${opt.lockTag}解锁，可在设置中扫码登录大会员账号")
                                            } else {
                                                val matchingPref = QualityPref.values().firstOrNull { it != QualityPref.AUTO && it.qn == opt.qn } ?: QualityPref.Q_1080P
                                                app.preferences.update { it.copy(qualityPref = matchingPref) }
                                                activeStreamIdx = idx; activeBackupIdx = 0; triedAltCodec = false
                                                if (curCard?.isLive == true) playerHost.playLiveStream(opt, 0) else playerHost.playStream(opt, playerHost.exoPlayer.currentPosition, settings.playbackSpeed)
                                                showToast("清晰度：${opt.displayLabel}")
                                                activeSubPanel = ""
                                            }
                                        }
                                    }
                                }
                            }
                            "speed" -> {
                                Text("播放倍速", color = Color(0xCCFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                                    items(speeds.size) { idx ->
                                        val sp = speeds[idx]
                                        OndaFocusPill(
                                            "${sp}x",
                                            active = (settings.playbackSpeed == sp),
                                            modifier = if (idx == 0) Modifier.focusRequester(subPanelFirstFocus) else Modifier
                                        ) {
                                            app.preferences.update { it.copy(playbackSpeed = sp) }
                                            playerHost.setSpeed(sp)
                                            showToast("倍速：${sp}x")
                                            activeSubPanel = ""
                                        }
                                    }
                                }
                            }
                            "episodes" -> {
                                val eps: List<BiliPageEpisode> = detail?.pages.orEmpty()
                                Text("分 P 选集 (${eps.size})", color = Color(0xCCFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                                    items(eps.size) { i ->
                                        val ep = eps[i]
                                        OndaFocusPill(
                                            "P${ep.page} ${ep.partTitle.take(14)}",
                                            active = (i == activeEpIdx),
                                            modifier = if (i == 0) Modifier.focusRequester(subPanelFirstFocus) else Modifier
                                        ) {
                                            activeEpIdx = i
                                            activeSubPanel = ""
                                            menuDrawerOpen = false
                                        }
                                    }
                                }
                            }
                            "more" -> {
                                val upMid = detail?.authorMid ?: curCard?.authorMid ?: 0L
                                val upName = detail?.authorName ?: curCard?.authorName.orEmpty()
                                Text("更多播控与弹幕偏好（含多项选择的项目点击弹出竖向抽屉）", color = Color(0xCCFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                                    if (curCard?.isLive != true) {
                                        item {
                                            OndaFocusPill("从头播放", modifier = Modifier.focusRequester(subPanelFirstFocus)) {
                                                verticalPickerKey = ""; activeSubPanel = ""; menuDrawerOpen = false
                                                restartPromptJob?.cancel(); restartPromptVisible = false
                                                playerHost.seekTo(0L); currentPosMs = 0L
                                                if (!playerState.isPlaying) playerHost.exoPlayer.playWhenReady = true
                                                showToast("已从头开始播放")
                                            }
                                        }
                                        item {
                                            OndaFocusPill("视频详情 / 简介") {
                                                verticalPickerKey = ""; activeSubPanel = ""; menuDrawerOpen = false; detailSheetOpen = true
                                            }
                                        }
                                    }
                                    if (upMid > 0L) {
                                        item {
                                            OndaFocusPill("UP 主：${upName.take(8)}", modifier = if (curCard?.isLive == true) Modifier.focusRequester(subPanelFirstFocus) else Modifier) {
                                                verticalPickerKey = ""; activeSubPanel = ""; menuDrawerOpen = false; onOpenUpSpace(upMid, upName, curCard?.bvid.orEmpty())
                                            }
                                        }
                                    }
                                    if (curCard?.isLive != true && curCard?.isPgc != true) {
                                        item {
                                            OndaFocusPill("AI 视频解读") {
                                                verticalPickerKey = ""; activeSubPanel = ""; menuDrawerOpen = false; aiSummaryOpen = true
                                                val cBvid = detail?.bvid?.ifBlank { curCard?.bvid.orEmpty() } ?: curCard?.bvid.orEmpty()
                                                val cCid = activeCid
                                                if (aiSummaryCid != cCid || aiSummary == null) {
                                                    aiSummaryLoading = true; aiSummaryCid = cCid
                                                    scope.launch {
                                                        val ck = app.preferences.settings.value.buildCookieHeader()
                                                        aiSummary = BiliPlayerExtras.fetchAiSummary(app.httpClient, cBvid, cCid, upMid, ck)
                                                        aiSummaryLoading = false
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    item {
                                        val sleepLbl = when (settings.sleepTimerMinutes) { -1 -> "播完本集"; 0 -> "关"; else -> "${settings.sleepTimerMinutes}分" }
                                        OndaFocusPill("定时：$sleepLbl ▸", active = settings.sleepTimerMinutes != 0 || verticalPickerKey == "sleep", modifier = Modifier.focusRequester(sleepFocus)) {
                                            verticalPickerKey = if (verticalPickerKey == "sleep") "" else "sleep"
                                        }
                                    }
                                    item {
                                        OndaFocusPill("比例：${settings.aspectMode.label} ▸", active = verticalPickerKey == "aspect", modifier = Modifier.focusRequester(aspectFocus)) {
                                            verticalPickerKey = if (verticalPickerKey == "aspect") "" else "aspect"
                                        }
                                    }
                                    item {
                                        OndaFocusPill("解码：${settings.effectiveCodecPref.label} ▸", active = verticalPickerKey == "codec", modifier = Modifier.focusRequester(codecFocus)) {
                                            verticalPickerKey = if (verticalPickerKey == "codec") "" else "codec"
                                        }
                                    }
                                    if (subtitleTracks.isNotEmpty()) {
                                        item {
                                            val curSubLabel = if (!settings.subtitleEnabled) "关" else subtitleTrackLabel.ifBlank { "开" }
                                            OndaFocusPill("字幕：$curSubLabel", active = settings.subtitleEnabled) {
                                                if (!settings.subtitleEnabled) {
                                                    activeSubtitleIdx = 0
                                                    val tr = subtitleTracks[0]
                                                    subtitleTrackLabel = tr.lanDoc
                                                    app.preferences.update { it.copy(subtitleEnabled = true) }
                                                    scope.launch {
                                                        val cidSnap = activeCid
                                                        val cues = BiliPlayerExtras.fetchSubtitleCues(app.httpClient, tr.url)
                                                        if (activeCid == cidSnap) subtitleCues = cues
                                                    }
                                                } else if (activeSubtitleIdx + 1 < subtitleTracks.size) {
                                                    activeSubtitleIdx++
                                                    val tr = subtitleTracks[activeSubtitleIdx]
                                                    subtitleTrackLabel = tr.lanDoc
                                                    scope.launch {
                                                        val cidSnap = activeCid
                                                        val cues = BiliPlayerExtras.fetchSubtitleCues(app.httpClient, tr.url)
                                                        if (activeCid == cidSnap) subtitleCues = cues
                                                    }
                                                } else {
                                                    app.preferences.update { it.copy(subtitleEnabled = false) }
                                                }
                                            }
                                        }
                                    }
                                    item {
                                        OndaFocusPill("人像防挡：${if (settings.danmakuAntiBlock) "开" else "关"}", active = settings.danmakuAntiBlock) {
                                            app.preferences.update { it.copy(danmakuAntiBlock = !it.danmakuAntiBlock) }
                                        }
                                    }
                                    item {
                                        val areaLabel = when { settings.danmakuAreaRatio <= 0.30f -> "1/4屏"; settings.danmakuAreaRatio <= 0.55f -> "半屏"; settings.danmakuAreaRatio <= 0.80f -> "3/4屏"; else -> "全屏" }
                                        OndaFocusPill("弹幕占屏：$areaLabel ▸", active = verticalPickerKey == "area", modifier = Modifier.focusRequester(areaFocus)) {
                                            verticalPickerKey = if (verticalPickerKey == "area") "" else "area"
                                        }
                                    }
                                    item {
                                        val aiLabel = if (settings.danmakuAiLevel == 0) "关" else "${settings.danmakuAiLevel}级"
                                        OndaFocusPill("云屏蔽：$aiLabel ▸", active = settings.danmakuAiLevel > 0 || verticalPickerKey == "ai", modifier = Modifier.focusRequester(aiFocus)) {
                                            verticalPickerKey = if (verticalPickerKey == "ai") "" else "ai"
                                        }
                                    }
                                    item {
                                        if (fromUpSpace) {
                                            OndaFocusPill("连播：${settings.upBingeMode.shortLabel}", active = settings.upBingeMode != com.poixtig.onda.data.prefs.UpBingeMode.OFF) {
                                                val all = com.poixtig.onda.data.prefs.UpBingeMode.entries
                                                val next = all[(all.indexOf(settings.upBingeMode) + 1) % all.size]
                                                app.preferences.update { it.copy(upBingeMode = next) }
                                            }
                                        } else {
                                            OndaFocusPill("自动连播：${if (settings.autoPlayNext) "开" else "关"}", active = settings.autoPlayNext) {
                                                app.preferences.update { it.copy(autoPlayNext = !it.autoPlayNext) }
                                            }
                                        }
                                    }
                                    item {
                                        OndaFocusPill("极客浮窗：${if (settings.showPlayerStats) "开" else "关"}", active = settings.showPlayerStats) {
                                            app.preferences.update { it.copy(showPlayerStats = !it.showPlayerStats) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Primary Apple tvOS Frosted Glass Single-Row Quick Control Dock
                Column(
                    Modifier
                        .fillMaxWidth()
                        .tvOsGlassSurface(RoundedCornerShape(24.dp), dark = true)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            curCard?.title?.ifBlank { "播放控制" } ?: "播放控制",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val mbps = playerHost.estimatedBandwidthBps() / 1_000_000.0
                        val hintText = if (mbps > 0.1) "%.1f Mbps · 下键/返回收起".format(mbps) else "左右选功能 · 下键/返回收起"
                        Text(hintText, color = Color(0x99FFFFFF), fontSize = 11.sp, modifier = Modifier.padding(start = 12.dp))
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (curCard?.isLive == true) {
                            item {
                                OndaFocusPill(
                                    if (settings.liveDanmakuWaterfall) "弹幕：瀑布流" else "弹幕：滚屏",
                                    active = true,
                                    modifier = Modifier.focusRequester(drawerFirstFocus)
                                ) {
                                    val nextWf = !settings.liveDanmakuWaterfall
                                    app.preferences.update { it.copy(liveDanmakuWaterfall = nextWf) }
                                    showToast(if (nextWf) "已切换为瀑布流弹幕" else "已切换为滚动弹幕")
                                }
                            }
                            item {
                                val qLabel = curStream?.displayLabel ?: settings.qualityPref.label
                                OndaFocusPill("清晰度：$qLabel", active = activeSubPanel == "quality") {
                                    verticalPickerKey = ""; activeSubPanel = if (activeSubPanel == "quality") "" else "quality"
                                }
                            }
                            item {
                                OndaFocusPill("刷新直播流") {
                                    val opt = streams.getOrNull(activeStreamIdx)
                                    if (opt != null) {
                                        menuDrawerOpen = false
                                        playerHost.playLiveStream(opt, activeBackupIdx)
                                        showToast("正在重新拉取直播流...")
                                    }
                                }
                            }
                            item {
                                OndaFocusPill("更多", active = activeSubPanel == "more", modifier = Modifier.focusRequester(moreBtnFocus)) {
                                    verticalPickerKey = ""; activeSubPanel = if (activeSubPanel == "more") "" else "more"
                                }
                            }
                        } else {
                            item {
                                val rc2 = detail?.replyCount ?: 0L
                                val cmLbl2 = if (rc2 >= 10_000L) "评论 %.1f万".format(rc2 / 10_000f) else if (rc2 > 0L) "评论 $rc2" else "评论"
                                OndaFocusPill(
                                    cmLbl2,
                                    active = true,
                                    modifier = Modifier.focusRequester(drawerFirstFocus)
                                ) {
                                    verticalPickerKey = ""; activeSubPanel = ""
                                    menuDrawerOpen = false
                                    commentDrawerOpen = true
                                }
                            }
                            if (curCard?.isLive != true && curCard?.isPgc != true && curCard?.bvid?.isNotBlank() == true) {
                                item {
                                    OndaFocusPill("不感兴趣") {
                                        val bv = curCard.bvid
                                        app.preferences.update { st ->
                                            st.copy(dislikedBvids = (listOf(bv) + st.dislikedBvids).distinct().take(120))
                                        }
                                        verticalPickerKey = ""; activeSubPanel = ""
                                        menuDrawerOpen = false
                                        val disSet = app.preferences.settings.value.dislikedBvids.toHashSet() + bv
                                        val nextPlayable = findNextNonDislikedIndex(queue, currentIdx, disSet)
                                        if (nextPlayable >= 0) {
                                            showToast("已标记不感兴趣，已切换下一条")
                                            currentIdx = nextPlayable
                                        } else {
                                            showToast("已标记不感兴趣")
                                            run { val _c = queue.getOrNull(currentIdx); onExit(OndaExitTarget(bv, _c?.liveRoomId ?: 0L, _c?.epId ?: 0L)) }
                                        }
                                    }
                                }
                            }
                            if (!detail?.ugcSeasonEpisodes.isNullOrEmpty()) {
                                item {
                                    OndaFocusPill("合集 (${detail?.ugcSeasonEpisodes?.size ?: 0})") {
                                        verticalPickerKey = ""; activeSubPanel = ""
                                        menuDrawerOpen = false
                                        collectionSheetOpen = true
                                    }
                                }
                            }
                            if (curCard?.isPgc != true) {
                                item {
                                    OndaFocusPill(if (liked) "已赞" else "点赞", active = liked) {
                                        val bvid = curCard?.bvid ?: return@OndaFocusPill
                                        val nextLike = !liked
                                        scope.launch {
                                            app.apiClient.likeVideo(bvid, nextLike)
                                                .onSuccess { liked = nextLike; if (nextLike) { disliked = false; app.preferences.update { st -> st.copy(dislikedBvids = st.dislikedBvids.filter { it != bvid }) } }; showToast(if (nextLike) "已点赞" else "已取消点赞") }
                                                .onFailure { showToast(it.message ?: "操作失败") }
                                        }
                                    }
                                }
                                item {
                                    OndaFocusPill(if (disliked) "已踩" else "点踩", active = disliked) {
                                        val bvid = curCard?.bvid ?: return@OndaFocusPill
                                        val nextDislike = !disliked
                                        scope.launch {
                                            app.apiClient.dislikeVideo(bvid, nextDislike)
                                                .onSuccess { disliked = nextDislike; if (nextDislike) liked = false; app.preferences.update { st -> st.copy(dislikedBvids = if (nextDislike) (listOf(bvid) + st.dislikedBvids.filter { it != bvid }).take(120) else st.dislikedBvids.filter { it != bvid }) }; showToast(if (nextDislike) "已点踩" else "已取消点踩") }
                                                .onFailure { showToast(it.message ?: "点踩失败") }
                                        }
                                    }
                                }
                                item {
                                    OndaFocusPill(if (coinCount > 0) "已投币" else "投币", active = coinCount > 0) {
                                        verticalPickerKey = ""; activeSubPanel = ""; menuDrawerOpen = false
                                        if (coinCount >= 2) showToast("该视频已投满 2 枚硬币") else coinDialogOpen = true
                                    }
                                }
                                item {
                                    OndaFocusPill(if (favoured) "已收藏" else "收藏", active = favoured) {
                                        verticalPickerKey = ""; activeSubPanel = ""; menuDrawerOpen = false; favDialogOpen = true
                                    }
                                }
                            }
                            item {
                                val qLabel = curStream?.displayLabel ?: settings.qualityPref.label
                                OndaFocusPill("画质：$qLabel", active = activeSubPanel == "quality") {
                                    verticalPickerKey = ""; activeSubPanel = if (activeSubPanel == "quality") "" else "quality"
                                }
                            }
                            item {
                                OndaFocusPill("倍速 ${settings.playbackSpeed}x", active = activeSubPanel == "speed") {
                                    verticalPickerKey = ""; activeSubPanel = if (activeSubPanel == "speed") "" else "speed"
                                }
                            }
                            item {
                                OndaFocusPill("弹幕：${if (settings.danmakuEnabled) "开" else "关"}", active = settings.danmakuEnabled) {
                                    app.preferences.update { it.copy(danmakuEnabled = !it.danmakuEnabled) }
                                }
                            }
                            if ((detail?.pages?.size ?: 0) > 1) {
                                item {
                                    OndaFocusPill("选集 (${detail?.pages?.size})", active = activeSubPanel == "episodes") {
                                        verticalPickerKey = ""; activeSubPanel = if (activeSubPanel == "episodes") "" else "episodes"
                                    }
                                }
                            }
                            item {
                                OndaFocusPill("更多", active = activeSubPanel == "more", modifier = Modifier.focusRequester(moreBtnFocus)) {
                                    verticalPickerKey = ""; activeSubPanel = if (activeSubPanel == "more") "" else "more"
                                }
                            }
                        }
                    }
                }
            }
        }

        if (coinDialogOpen) {
            val aidNow = detail?.aid ?: curCard?.aid ?: 0L
            OndaCoinDialog(
                currentCoins = coinCount,
                onConfirm = { mult, selLike ->
                    coinDialogOpen = false
                    if (aidNow <= 0L) { showToast("无法获取视频信息"); return@OndaCoinDialog }
                    scope.launch {
                        app.apiClient.coinVideo(aidNow, mult, selLike)
                            .onSuccess { msg ->
                                coinCount = (coinCount + mult).coerceAtMost(2)
                                if (selLike) liked = true
                                showToast(msg)
                            }
                            .onFailure { showToast(it.message ?: "投币失败") }
                    }
                },
                onDismiss = { coinDialogOpen = false }
            )
        }

        if (favDialogOpen) {
            val aidNow = detail?.aid ?: curCard?.aid ?: 0L
            OndaFavPickerDialog(
                app = app,
                aid = aidNow,
                onSaved = { isFavNow, msg ->
                    favDialogOpen = false
                    favoured = isFavNow
                    showToast(msg)
                },
                onDismiss = { favDialogOpen = false }
            )
        }

        if (pagePickerOpen && (detail?.pages?.size ?: 0) > 1) {
            val pages = detail!!.pages
            val pgFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) { delay(60); runCatching { pgFocus.requestFocus() } }
            BackHandler(enabled = !isBackgrounded) { pagePickerOpen = false; runCatching { rootFocus.requestFocus() } }
            Box(Modifier.fillMaxSize().background(Color(0xCC0A0C12)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth(0.72f).fillMaxHeight(0.74f)
                        .background(Color(0xF5141720), RoundedCornerShape(18.dp))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("分P选集 (共 ${pages.size} P)", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        OndaFocusPill("关闭") { pagePickerOpen = false; runCatching { rootFocus.requestFocus() } }
                    }
                    androidx.compose.foundation.lazy.LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(pages.size) { pIdx ->
                            val pg = pages[pIdx]
                            val isCur = (pIdx == activeEpIdx)
                            var f by remember { mutableStateOf(false) }
                            Row(
                                (if (pIdx == activeEpIdx) Modifier.focusRequester(pgFocus) else Modifier)
                                    .fillMaxWidth()
                                    .background(if (f) p.pink else if (isCur) Color(0x33FB7299) else Color(0xFF1C202B), RoundedCornerShape(10.dp))
                                    .border(1.dp, if (f) Color.White else if (isCur) p.pink else Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                                    .onFocusChanged { f = it.isFocused }
                                    .focusable()
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                            activeEpIdx = pIdx
                                            pagePickerOpen = false
                                            true
                                        } else false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "P${pg.page}  ${pg.partTitle.ifBlank { "第 ${pg.page} 集" }}",
                                    color = Color.White, fontSize = 13.5.sp, fontWeight = if (isCur || f) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                                )
                                Text(
                                    if (isCur) "播放中" else formatTime(pg.durationSec * 1000L),
                                    color = if (f) Color.White else if (isCur) p.pink else Color(0xAAFFFFFF),
                                    fontSize = 11.5.sp, fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = collectionSheetOpen && detail?.ugcSeasonEpisodes?.isNotEmpty() == true,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = spring(0.84f, 440f)),
            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.94f, animationSpec = tween(130)),
            modifier = Modifier.fillMaxSize()
        ) {
            val eps = detail?.ugcSeasonEpisodes.orEmpty(); if (eps.isEmpty()) return@AnimatedVisibility
            val colTitle = detail?.ugcSeasonTitle.orEmpty().ifBlank { "视频合集" }
            val curBvidNow = queue.getOrNull(currentIdx)?.bvid.orEmpty()
            val curEpIdx = eps.indexOfFirst { it.bvid == curBvidNow }.coerceAtLeast(0)
            val colListState = androidx.compose.foundation.lazy.rememberLazyListState(
                initialFirstVisibleItemIndex = (curEpIdx - 1).coerceAtLeast(0)
            )
            val colFocus = remember(curEpIdx) { FocusRequester() }
            LaunchedEffect(collectionSheetOpen, curEpIdx) {
                runCatching { colListState.scrollToItem((curEpIdx - 1).coerceAtLeast(0)) }
                delay(70)
                if (runCatching { colFocus.requestFocus() }.isFailure) {
                    delay(90)
                    runCatching { colFocus.requestFocus() }
                }
            }
            BackHandler(enabled = true) { collectionSheetOpen = false; runCatching { rootFocus.requestFocus() } }
            Box(Modifier.fillMaxSize().background(Color(0xCC0A0C12)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth(0.76f).fillMaxHeight(0.80f)
                        .background(Color(0xF5141720), RoundedCornerShape(18.dp))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("合集 · $colTitle (${curEpIdx + 1}/${eps.size})", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        OndaFocusPill("关闭") { collectionSheetOpen = false; runCatching { rootFocus.requestFocus() } }
                    }
                    androidx.compose.foundation.lazy.LazyColumn(
                        state = colListState,
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(eps.size, key = { eps[it].bvid }) { eIdx ->
                            val epCard = eps[eIdx]
                            val isCur = epCard.bvid == curBvidNow
                            var f by remember { mutableStateOf(false) }
                            val thumbReq = remember(epCard.coverUrl) {
                                coil.request.ImageRequest.Builder(ctx)
                                    .data(epCard.coverUrl)
                                    .size(240, 136)
                                    .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
                                    .crossfade(false)
                                    .build()
                            }
                            Row(
                                (if (eIdx == curEpIdx) Modifier.focusRequester(colFocus) else Modifier)
                                    .fillMaxWidth()
                                    .background(if (f) p.pink else if (isCur) Color(0x33FB7299) else Color(0xFF1C202B), RoundedCornerShape(11.dp))
                                    .border(1.2.dp, if (f) Color.White else if (isCur) p.pink else Color(0x22FFFFFF), RoundedCornerShape(11.dp))
                                    .onFocusChanged { f = it.isFocused }
                                    .focusable()
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                            queue = eps
                                            currentIdx = eIdx
                                            activeEpIdx = 0
                                            collectionSheetOpen = false
                                            true
                                        } else false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.width(116.dp).height(65.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0xFF252A36))
                                ) {
                                    if (epCard.coverUrl.isNotBlank()) {
                                        coil.compose.AsyncImage(
                                            model = thumbReq,
                                            contentDescription = null,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    if (epCard.durationSec > 0L) {
                                        val dm = epCard.durationSec / 60L
                                        val ds = epCard.durationSec % 60L
                                        Text(
                                            String.format("%02d:%02d", dm, ds),
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            modifier = Modifier.align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .background(Color(0xB8000000), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "${eIdx + 1}. ${epCard.title}",
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = if (isCur || f) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (epCard.viewCount > 0L) {
                                            val vText = if (epCard.viewCount >= 10_000L) String.format("%.1f万播放", epCard.viewCount / 10_000.0) else "${epCard.viewCount}播放"
                                            Text(vText, color = if (f) Color(0xE6FFFFFF) else Color(0x99FFFFFF), fontSize = 11.sp)
                                        }
                                        if (isCur) {
                                            Text("播放中", color = if (f) Color.White else p.pink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = commentDrawerOpen,
            enter = fadeIn(tween(180)) + slideInHorizontally(animationSpec = spring(0.88f, 460f)) { it / 2 } + scaleIn(initialScale = 0.96f, animationSpec = spring(0.88f, 460f)),
            exit = fadeOut(tween(140)) + slideOutHorizontally(animationSpec = tween(150)) { it / 2 } + scaleOut(targetScale = 0.97f, animationSpec = tween(150)),
            modifier = Modifier.fillMaxSize()
        ) {
            val aidNow = detail?.aid ?: curCard?.aid ?: 0L
            OndaCommentDrawer(app = app, aid = aidNow, onDismiss = {
                commentDrawerOpen = false
                scope.launch { delay(30); runCatching { rootFocus.requestFocus() } }
            })
        }

        if (chapterSheetOpen && chapters.isNotEmpty()) {
            val curSecNow = currentPosMs / 1000L
            val curChIdx = chapters.indexOfLast { curSecNow >= it.fromSec }.coerceAtLeast(0)
            val chFocus = remember(curChIdx) { FocusRequester() }
            LaunchedEffect(chapterSheetOpen, curChIdx) { delay(50); runCatching { chFocus.requestFocus() } }
            BackHandler(enabled = !isBackgrounded) { chapterSheetOpen = false; runCatching { rootFocus.requestFocus() } }
            Box(Modifier.fillMaxSize().background(Color(0xCC0A0C12)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth(0.62f).fillMaxHeight(0.72f)
                        .background(Color(0xF5141720), RoundedCornerShape(18.dp))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("视频章节看点 (${chapters.size})", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        OndaFocusPill("关闭") { chapterSheetOpen = false; runCatching { rootFocus.requestFocus() } }
                    }
                    androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(chapters.size) { idx ->
                            val ch = chapters[idx]
                            val isCur = idx == curChIdx
                            var f by remember { mutableStateOf(false) }
                            Row(
                                (if (isCur) Modifier.focusRequester(chFocus) else Modifier)
                                    .fillMaxWidth()
                                    .background(if (f) p.pink else if (isCur) Color(0x33FB7299) else Color(0xFF1C202B), RoundedCornerShape(10.dp))
                                    .border(1.dp, if (f) Color.White else if (isCur) p.pink else Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                                    .onFocusChanged { f = it.isFocused }
                                    .focusable()
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                            val targetMs = ch.fromSec * 1000L
                                            playerHost.seekTo(targetMs)
                                            currentPosMs = targetMs
                                            playerHost.exoPlayer.playWhenReady = true
                                            chapterSheetOpen = false
                                            showToast("已跳转至：${ch.title}")
                                            runCatching { rootFocus.requestFocus() }
                                            true
                                        } else false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(formatTime(ch.fromSec * 1000L), color = if (f) Color.White else Color(0xFF7CE8FF), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                Text(ch.title, color = Color.White, fontSize = 14.sp, fontWeight = if (isCur || f) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = aiSummaryOpen,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = spring(0.84f, 440f)),
            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.94f, animationSpec = tween(130)),
            modifier = Modifier.fillMaxSize()
        ) {
            val aiCloseFocus = remember { FocusRequester() }
            val aiContentFocus = remember { FocusRequester() }
            val hasAiContent = !aiSummaryLoading && aiSummary != null && aiSummary?.errorHint == null && (aiSummary!!.summary.isNotBlank() || aiSummary!!.points.isNotEmpty())
            LaunchedEffect(aiSummaryOpen, aiSummaryLoading, hasAiContent) {
                delay(70)
                if (hasAiContent) {
                    if (runCatching { aiContentFocus.requestFocus() }.isFailure) {
                        delay(80)
                        runCatching { aiContentFocus.requestFocus() }
                    }
                } else {
                    runCatching { aiCloseFocus.requestFocus() }
                }
            }
            BackHandler(enabled = !isBackgrounded) { aiSummaryOpen = false; runCatching { rootFocus.requestFocus() } }
            Box(Modifier.fillMaxSize().background(Color(0xCC0A0C12)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth(0.72f).fillMaxHeight(0.76f)
                        .background(Color(0xF5141720), RoundedCornerShape(18.dp))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("B 站官方 AI 视频解读", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        OndaFocusPill("关闭", modifier = Modifier.focusRequester(aiCloseFocus)) { aiSummaryOpen = false; runCatching { rootFocus.requestFocus() } }
                    }
                    when {
                        aiSummaryLoading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("正在获取官方 AI 解读...", color = Color(0xCCFFFFFF), fontSize = 14.sp)
                            }
                        }
                        aiSummary?.errorHint != null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(aiSummary!!.errorHint!!, color = Color(0xCCFFFFFF), fontSize = 14.sp)
                            }
                        }
                        aiSummary != null -> {
                            val sum = aiSummary!!
                            androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                if (sum.summary.isNotBlank()) {
                                    item {
                                        var sumF by remember { mutableStateOf(false) }
                                        Text(
                                            sum.summary,
                                            color = Color(0xF5FFFFFF),
                                            fontSize = 14.sp,
                                            lineHeight = 21.sp,
                                            modifier = Modifier.fillMaxWidth()
                                                .focusRequester(aiContentFocus)
                                                .onFocusChanged { sumF = it.isFocused }
                                                .focusable()
                                                .background(if (sumF) Color(0xFF262C3D) else Color(0xFF1C202B), RoundedCornerShape(10.dp))
                                                .border(if (sumF) 1.5.dp else 1.dp, if (sumF) p.pink else Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                                                .padding(14.dp)
                                        )
                                    }
                                }
                                items(sum.points.size) { idx ->
                                    val pt = sum.points[idx]
                                    var f by remember { mutableStateOf(false) }
                                    Row(
                                        (if (idx == 0 && sum.summary.isBlank()) Modifier.focusRequester(aiContentFocus) else Modifier).fillMaxWidth()
                                            .background(if (f) p.pink else Color(0xFF1C202B), RoundedCornerShape(10.dp))
                                            .border(1.dp, if (f) Color.White else Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                                            .onFocusChanged { f = it.isFocused }
                                            .focusable()
                                            .onPreviewKeyEvent { ev ->
                                                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                                    val targetMs = pt.timestampSec * 1000L
                                                    playerHost.seekTo(targetMs)
                                                    currentPosMs = targetMs
                                                    playerHost.exoPlayer.playWhenReady = true
                                                    aiSummaryOpen = false
                                                    showToast("已空降至 ${formatTime(targetMs)}")
                                                    runCatching { rootFocus.requestFocus() }
                                                    true
                                                } else false
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(formatTime(pt.timestampSec * 1000L), color = if (f) Color.White else Color(0xFF7CE8FF), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                        Text(pt.content, color = Color.White, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // SmartTube-style compact Stats-for-Nerds HUD (zero overhead when disabled)
        if (settings.showPlayerStats && !pausedBarVisible && !menuDrawerOpen && !detailSheetOpen && !commentDrawerOpen) {
            var statsTxt by remember { mutableStateOf("") }
            LaunchedEffect(curCard?.bvid, curCard?.liveRoomId, settings.showPlayerStats) {
                while (true) {
                    val bps = playerHost.sampleRealtimeSpeed()
                    val spd = when {
                        bps >= 1_048_576L -> "%.1f MB/s".format(bps / 1_048_576.0)
                        bps >= 1024L -> "${bps / 1024L} KB/s"
                        else -> "0 KB/s"
                    }
                    val host = playerHost.currentHost().ifBlank { "-" }
                    val buf = "%.1fs".format(playerHost.bufferedAheadSec())
                    val qLbl = curStream?.displayLabel ?: "-"
                    statsTxt = "${playerState.videoWidth}×${playerState.videoHeight} · $qLbl · ${settings.playbackSpeed}x\nCDN: $host\n网速: $spd · 缓冲: $buf"
                    delay(1_000L)
                }
            }
            if (statsTxt.isNotBlank()) {
                Box(
                    Modifier.align(Alignment.TopStart)
                        .padding(start = 24.dp, top = 24.dp)
                        .background(Color(0xAA0B0E14), RoundedCornerShape(10.dp))
                        .border(0.8.dp, Color(0x28FFFFFF), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(statsTxt, color = Color(0xDD7CE8FF), fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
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



@Composable
private fun OndaPlayerClockCapsule(modifier: Modifier = Modifier) {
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
private fun OndaVideoshotPreviewBox(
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
            .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
            .allowHardware(false)
            .build()
        val res = loader.execute(req)
        val bmp = (res.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
        if (bmp != null) sheetBitmap = bmp.asImageBitmap()
    }
    val bmp = sheetBitmap ?: return
    val cellW = info.imgXSize.coerceAtMost(bmp.width)
    val cellH = info.imgYSize.coerceAtMost(bmp.height)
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
