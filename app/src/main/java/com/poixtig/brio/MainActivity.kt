package com.poixtig.brio

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.poixtig.brio.data.api.BiliVideoCard
import com.poixtig.brio.ui.components.BrioExitConfirmDialog
import com.poixtig.brio.ui.components.BrioQrLoginDialog
import com.poixtig.brio.ui.components.BrioSearchOverlay
import com.poixtig.brio.ui.components.BrioSettingsDialog
import com.poixtig.brio.ui.components.BrioSplashScreen
import com.poixtig.brio.ui.home.BrioHomeScreen
import com.poixtig.brio.ui.home.BrioHomeState
import com.poixtig.brio.ui.home.CachedFeed
import com.poixtig.brio.ui.pgc.BrioPgcDetailScreen
import com.poixtig.brio.cast.BrioDlnaCallbacks
import com.poixtig.brio.cast.BrioDlnaCastReceiver
import com.poixtig.brio.cast.BrioDlnaSnapshot
import com.poixtig.brio.ui.player.BrioDlnaCastPlayerScreen
import com.poixtig.brio.ui.player.BrioDlnaPlayerController
import com.poixtig.brio.ui.player.BrioPlayerScreen
import com.poixtig.brio.ui.space.BrioUpSpaceScreen
import com.poixtig.brio.ui.space.BrioUpSpaceState
import com.poixtig.brio.ui.theme.BrioTheme
import com.poixtig.brio.update.BrioUpdateInfo
import com.poixtig.brio.update.BrioUpdater
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private sealed interface BrioRoute {
    data object Home : BrioRoute
    data object Search : BrioRoute
    data class UpSpace(val mid: Long, val name: String) : BrioRoute
    data class PgcDetail(val seasonId: Long) : BrioRoute
    data class Player(val queue: List<BiliVideoCard>, val index: Int) : BrioRoute
    data class DlnaCast(val url: String, val title: String, val nonce: Long) : BrioRoute
}

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val cfg = Configuration(newBase.resources.configuration).apply { fontScale = 1.0f }
        super.attachBaseContext(newBase.createConfigurationContext(cfg))
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as BrioApp
        setContent {
            val settings by app.preferences.settings.collectAsState()
            val scope = rememberCoroutineScope()
            val homeState = remember { BrioHomeState() }
            val upSpaceCache = remember {
                object : LinkedHashMap<Long, BrioUpSpaceState>(8, 0.75f, true) {
                    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, BrioUpSpaceState>?): Boolean = size > 5
                }
            }

            var showSplash by remember { mutableStateOf(true) }
            var routeStack by remember { mutableStateOf<List<BrioRoute>>(listOf(BrioRoute.Home)) }
            var showLogin by remember { mutableStateOf(false) }
            var showSettings by remember { mutableStateOf(false) }
            var showExitDialog by remember { mutableStateOf(false) }
            var jumpToTopSignal by remember { mutableIntStateOf(0) }
            var availableUpdate by remember { mutableStateOf<BrioUpdateInfo?>(null) }
            var toastMsg by remember { mutableStateOf<String?>(null) }
            var homeBackJob by remember { mutableStateOf<Job?>(null) }
            var lastHomeBackMs by remember { mutableLongStateOf(0L) }

            val currentRoute = routeStack.lastOrNull() ?: BrioRoute.Home

            fun pushRoute(r: BrioRoute) { routeStack = routeStack + r }
            fun popRoute() {
                if (routeStack.size > 1) routeStack = routeStack.dropLast(1)
            }
            fun showToast(m: String) {
                toastMsg = m
                scope.launch { delay(2_400L); if (toastMsg == m) toastMsg = null }
            }
            val dlnaController = remember { BrioDlnaPlayerController() }
            var dlnaStatusText by remember { mutableStateOf("") }
            val dlnaReceiver = remember {
                BrioDlnaCastReceiver(
                    context = applicationContext,
                    callbacks = object : BrioDlnaCallbacks {
                        override fun onSetMediaUri(url: String, title: String) {
                            runOnUiThread {
                                showLogin = false
                                showSettings = false
                                showExitDialog = false
                                val cleanStack = routeStack.filterNot { it is BrioRoute.DlnaCast || it is BrioRoute.Player }
                                routeStack = cleanStack + BrioRoute.DlnaCast(url, title.ifBlank { "投屏视频" }, System.currentTimeMillis())
                                showToast("原生投屏已连接：${title.take(20).ifBlank { "正在播放" }}")
                            }
                        }
                        override fun onPlay() { runOnUiThread { dlnaController.play() } }
                        override fun onPause() { runOnUiThread { dlnaController.pause() } }
                        override fun onStop() {
                            runOnUiThread {
                                if (routeStack.any { it is BrioRoute.DlnaCast }) {
                                    routeStack = routeStack.filterNot { it is BrioRoute.DlnaCast }.ifEmpty { listOf(BrioRoute.Home) }
                                }
                            }
                        }
                        override fun onSeek(positionMs: Long) { runOnUiThread { dlnaController.seek(positionMs) } }
                        override fun getSnapshot(): BrioDlnaSnapshot = dlnaController.snapshot()
                    }
                )
            }
            DisposableEffect(Unit) {
                onDispose { dlnaReceiver.stop() }
            }
            LaunchedEffect(settings.dlnaCastEnabled) {
                if (settings.dlnaCastEnabled) {
                    dlnaReceiver.start()
                    delay(350L)
                    dlnaStatusText = dlnaReceiver.statusSummary()
                } else {
                    dlnaReceiver.stop()
                    dlnaStatusText = "已关闭"
                }
            }


            // Cold-start parallel WBI + Recommend preload behind redrawn Little-TV Splash
            LaunchedEffect(Unit) {
                val startMs = System.currentTimeMillis()
                withTimeoutOrNull(3_000L) {
                    app.apiClient.ensureBootstrap()
                    app.apiClient.fetchRecommend(1).onSuccess { list ->
                        if (list.isNotEmpty()) {
                            val cKey = homeState.buildCacheKey(settings.isLoggedIn)
                            homeState.items = list
                            homeState.loadedKey = "$cKey|${homeState.refreshNonce}"
                            homeState.loading = false
                            homeState.tabCache[cKey] = CachedFeed(items = list, pageNum = 1, hasMore = true)
                            if (app.preferences.settings.value.startupAutoPlayRecommend && routeStack.size == 1 && routeStack.first() == BrioRoute.Home) {
                                pushRoute(BrioRoute.Player(list, 0))
                            }
                        }
                    }
                }
                val elapsed = System.currentTimeMillis() - startMs
                if (elapsed < 950L) delay(950L - elapsed)
                showSplash = false
            }

            // Proactively preload all 追番 & 影视 filter conditions in background so switching tabs is 0ms instant
            LaunchedEffect(Unit) {
                delay(1_200L)
                listOf(1, 4, 2, 5, 3, 7).forEach { st ->
                    launch { app.apiClient.fetchPgcConditions(st) }
                }
            }

            LaunchedEffect(Unit) {
                delay(4_500L)
                BrioUpdater.checkLatest(app.httpClient).onSuccess { availableUpdate = it }
            }

            // Home BACK behavior:
            // - Double-BACK within 320ms -> Jump directly to Top Channel Bar!
            // - Single-BACK -> Open Exit Confirmation Dialog ("是" / "否")!
            BackHandler(enabled = (!showSplash && currentRoute == BrioRoute.Home && !showLogin && !showSettings && !showExitDialog)) {
                val now = System.currentTimeMillis()
                if (now - lastHomeBackMs <= 320L) {
                    homeBackJob?.cancel()
                    homeBackJob = null
                    lastHomeBackMs = 0L
                    jumpToTopSignal++
                } else {
                    lastHomeBackMs = now
                    homeBackJob?.cancel()
                    homeBackJob = scope.launch {
                        delay(320L)
                        showExitDialog = true
                    }
                }
            }

            BrioTheme(mode = settings.themeMode) {
                Box(Modifier.fillMaxSize()) {
                    if (!showSplash && !showLogin && !showSettings) {
                        // Keep active Player alive (paused, zero buffer loss) when user opens UP Space from Player!
                        val activePlayerRoute = routeStack.lastOrNull { it is BrioRoute.Player } as? BrioRoute.Player
                        val isPlayerUnderUpSpace = (currentRoute is BrioRoute.UpSpace && activePlayerRoute != null)

                        if (activePlayerRoute != null && (currentRoute == activePlayerRoute || isPlayerUnderUpSpace)) {
                            key(activePlayerRoute) {
                                BrioPlayerScreen(
                                    app = app,
                                    initialQueue = activePlayerRoute.queue,
                                    initialIndex = activePlayerRoute.index,
                                    isBackgrounded = isPlayerUnderUpSpace,
                                    onOpenUpSpace = { mid, name -> pushRoute(BrioRoute.UpSpace(mid, name)) },
                                    onExit = { popRoute() }
                                )
                            }
                        }

                        when (val r = currentRoute) {
                            BrioRoute.Home -> BrioHomeScreen(
                                app = app,
                                settings = settings,
                                homeState = homeState,
                                hasUpdate = availableUpdate != null,
                                jumpToTopSignal = jumpToTopSignal,
                                onToast = { showToast(it) },
                                onOpenPlayer = { list, idx -> pushRoute(BrioRoute.Player(list, idx)) },
                                onOpenPgc = { sid -> pushRoute(BrioRoute.PgcDetail(sid)) },
                                onOpenSearch = { pushRoute(BrioRoute.Search) },
                                onOpenLogin = { showLogin = true },
                                onOpenSettings = { showSettings = true }
                            )
                            BrioRoute.Search -> BrioSearchOverlay(
                                app = app,
                                onPlayQueue = { list, idx -> pushRoute(BrioRoute.Player(list, idx)) },
                                onOpenPgc = { sid -> pushRoute(BrioRoute.PgcDetail(sid)) },
                                onOpenUpSpace = { mid, name -> pushRoute(BrioRoute.UpSpace(mid, name)) },
                                onDismiss = { popRoute() }
                            )
                            is BrioRoute.UpSpace -> {
                                val upSt = remember(r.mid) { upSpaceCache.getOrPut(r.mid) { BrioUpSpaceState(r.mid) } }
                                BrioUpSpaceScreen(
                                    app = app,
                                    upState = upSt,
                                    initialName = r.name,
                                    onOpenPlayer = { list, idx ->
                                        // Replace any backgrounded player cleanly when starting a new video from UP space
                                        routeStack = routeStack.filterNot { it is BrioRoute.Player } + BrioRoute.Player(list, idx)
                                    },
                                    onBack = { popRoute() }
                                )
                            }
                            is BrioRoute.PgcDetail -> BrioPgcDetailScreen(
                                app = app,
                                seasonId = r.seasonId,
                                onPlayQueue = { list, idx -> pushRoute(BrioRoute.Player(list, idx)) },
                                onBack = { popRoute() }
                            )
                            is BrioRoute.Player -> Unit
                            is BrioRoute.DlnaCast -> BrioDlnaCastPlayerScreen(
                                app = app,
                                url = r.url,
                                title = r.title,
                                controller = dlnaController,
                                onExit = {
                                    routeStack = routeStack.filterNot { it is BrioRoute.DlnaCast }.ifEmpty { listOf(BrioRoute.Home) }
                                }
                            )
                        }
                    }

                    if (showLogin) {
                        BrioQrLoginDialog(
                            app = app,
                            onSuccess = { showLogin = false; showToast("登录成功") },
                            onDismiss = { showLogin = false }
                        )
                    }

                    if (showSettings) {
                        BrioSettingsDialog(
                            app = app,
                            settings = settings,
                            availableUpdate = availableUpdate,
                            onUpdateFound = { availableUpdate = it },
                            dlnaStatusText = dlnaReceiver.statusSummary(),
                            onToast = { showToast(it) },
                            onDismiss = { showSettings = false }
                        )
                    }

                    if (showExitDialog) {
                        BrioExitConfirmDialog(
                            onConfirmExit = { finish() },
                            onDismiss = { showExitDialog = false }
                        )
                    }

                    AnimatedVisibility(
                        visible = showSplash,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        BrioSplashScreen()
                    }

                    toastMsg?.let { m ->
                        Box(
                            Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
                                .background(Color(0xEE18191C), RoundedCornerShape(10.dp))
                                .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(10.dp))
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(m, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
