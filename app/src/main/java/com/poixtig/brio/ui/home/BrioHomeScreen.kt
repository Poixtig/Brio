package com.poixtig.brio.ui.home

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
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
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.poixtig.brio.BrioApp
import com.poixtig.brio.data.api.BiliPartition
import com.poixtig.brio.data.api.BiliPgcSearchItem
import com.poixtig.brio.data.api.BiliVideoCard
import com.poixtig.brio.data.prefs.BrioSettings
import com.poixtig.brio.diag.BrioDiagnostics
import com.poixtig.brio.ui.components.BrioFocusPill
import com.poixtig.brio.ui.components.BrioLittleTvLogo
import com.poixtig.brio.ui.components.BrioSkeletonGrid
import com.poixtig.brio.ui.components.formatPubDate
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) {
    RECOMMEND("推荐"),
    POPULAR("热门"),
    ANIME("追番"),
    CINEMA("影视"),
    DYNAMIC("动态"),
    PARTITION("分区"),
    MINE("我的")
}

enum class AnimeSubTab(val label: String) {
    BANGUMI_RANK("番剧榜"),
    GUOCHUANG_RANK("国创榜"),
    BANGUMI_INDEX("番剧"),
    GUOCHUANG_INDEX("国创"),
    TIMELINE("时间表")
}

enum class CinemaSubTab(val label: String, val seasonType: Int) {
    MOVIE("电影", 2),
    TV_DRAMA("电视剧", 5),
    DOC("纪录片", 3),
    VARIETY("综艺", 7)
}

enum class MineSubTab(val label: String) {
    HISTORY("观看历史"), WATCH_LATER("稍后再看"), FAV("默认收藏夹")
}

data class CachedFeed(
    val items: List<BiliVideoCard> = emptyList(),
    val pgcItems: List<BiliPgcSearchItem> = emptyList(),
    val pageNum: Int = 1,
    val hasMore: Boolean = true
)

@Stable
class BrioHomeState {
    var activeTab by mutableStateOf(HomeTab.RECOMMEND)
    var activeAnimeSub by mutableStateOf(AnimeSubTab.BANGUMI_RANK)
    var activeCinemaSub by mutableStateOf(CinemaSubTab.MOVIE)
    var activePartition by mutableStateOf(BiliPartition.ANIME)
    var activeMineSub by mutableStateOf(MineSubTab.HISTORY)
    var refreshNonce by mutableIntStateOf(1)
    var pageNum by mutableIntStateOf(1)
    var items by mutableStateOf<List<BiliVideoCard>>(emptyList())
    var pgcItems by mutableStateOf<List<BiliPgcSearchItem>>(emptyList())
    var loading by mutableStateOf(true)
    var loadingMore by mutableStateOf(false)
    var hasMore by mutableStateOf(true)
    var errorMsg by mutableStateOf<String?>(null)
    var loadedKey by mutableStateOf("")
    val tabCache = mutableMapOf<String, CachedFeed>()
    val gridState = LazyGridState()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioHomeScreen(
    app: BrioApp,
    settings: BrioSettings,
    homeState: BrioHomeState,
    hasUpdate: Boolean,
    onToast: (String) -> Unit,
    onOpenPlayer: (List<BiliVideoCard>, Int) -> Unit,
    onOpenPgc: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalBrioPalette.current
    val scope = rememberCoroutineScope()
    val tabRequesters = remember { HomeTab.values().map { FocusRequester() } }
    var upPressTimes by remember { mutableStateOf<List<Long>>(emptyList()) }

    val isPgcTab = (homeState.activeTab == HomeTab.ANIME || homeState.activeTab == HomeTab.CINEMA)

    fun jumpToTopNav(showHint: Boolean) {
        scope.launch {
            runCatching { homeState.gridState.animateScrollToItem(0) }
            delay(40)
            val idx = HomeTab.values().indexOf(homeState.activeTab).coerceAtLeast(0)
            runCatching { tabRequesters[idx].requestFocus() }
            if (showHint) onToast("已回到顶部频道栏")
        }
    }

    LaunchedEffect(Unit) {
        delay(60)
        if (homeState.items.isEmpty() && homeState.pgcItems.isEmpty()) runCatching { tabRequesters[0].requestFocus() }
    }

    val cacheKey = "${homeState.activeTab.name}|${homeState.activeAnimeSub.name}|${homeState.activeCinemaSub.name}|${homeState.activePartition.rid}|${homeState.activeMineSub.name}|${settings.isLoggedIn}"
    val currentKey = "$cacheKey|${homeState.refreshNonce}"

    fun supportsPaging(): Boolean = when (homeState.activeTab) {
        HomeTab.RECOMMEND, HomeTab.POPULAR, HomeTab.PARTITION, HomeTab.CINEMA -> true
        HomeTab.ANIME -> homeState.activeAnimeSub == AnimeSubTab.BANGUMI_INDEX || homeState.activeAnimeSub == AnimeSubTab.GUOCHUANG_INDEX
        else -> false
    }

    fun triggerLoadMore(silent: Boolean = false) {
        if (!supportsPaging() || !homeState.hasMore || homeState.loading || homeState.loadingMore) return
        homeState.loadingMore = true
        val targetTab = homeState.activeTab
        val targetAnime = homeState.activeAnimeSub
        val targetCinema = homeState.activeCinemaSub
        val targetRid = homeState.activePartition.rid
        val targetCacheKey = cacheKey
        val nextPage = homeState.pageNum + 1
        val nonce = homeState.refreshNonce
        scope.launch {
            try {
                if (targetTab == HomeTab.ANIME || targetTab == HomeTab.CINEMA) {
                    val st = when {
                        targetTab == HomeTab.CINEMA -> targetCinema.seasonType
                        targetAnime == AnimeSubTab.BANGUMI_INDEX -> 1
                        else -> 4
                    }
                    app.apiClient.fetchPgcIndex(st, nextPage).onSuccess { more ->
                        if (homeState.activeTab != targetTab) return@onSuccess
                        val seen = homeState.pgcItems.map { it.seasonId }.toHashSet()
                        val fresh = more.filter { it.seasonId !in seen }
                        if (fresh.isNotEmpty()) {
                            homeState.pgcItems = homeState.pgcItems + fresh
                            homeState.pageNum = nextPage
                            homeState.tabCache[targetCacheKey] = CachedFeed(pgcItems = homeState.pgcItems, pageNum = nextPage, hasMore = true)
                        } else {
                            homeState.hasMore = false
                        }
                    }
                } else {
                    val res = when (targetTab) {
                        HomeTab.RECOMMEND -> app.apiClient.fetchRecommend(nonce + nextPage * 2)
                        HomeTab.POPULAR -> app.apiClient.fetchPopular(nextPage)
                        HomeTab.PARTITION -> app.apiClient.fetchPartition(targetRid, nextPage)
                        else -> Result.success(emptyList())
                    }
                    res.onSuccess { more ->
                        if (homeState.activeTab != targetTab) return@onSuccess
                        if (more.isEmpty()) {
                            homeState.hasMore = false
                        } else {
                            val seen = homeState.items.map { it.bvid }.toHashSet()
                            val fresh = more.filter { it.bvid !in seen }
                            if (fresh.isNotEmpty()) {
                                homeState.items = homeState.items + fresh
                                homeState.pageNum = nextPage
                            } else if (targetTab == HomeTab.RECOMMEND) {
                                homeState.pageNum = nextPage
                            } else {
                                homeState.hasMore = false
                            }
                            homeState.tabCache[targetCacheKey] = CachedFeed(items = homeState.items, pageNum = homeState.pageNum, hasMore = homeState.hasMore)
                        }
                    }.onFailure { err ->
                        if (!silent) BrioDiagnostics.log("Home", "LoadMore ${targetTab.name} p=$nextPage failed: ${err.message}")
                    }
                }
            } finally {
                homeState.loadingMore = false
            }
        }
    }

    LaunchedEffect(currentKey) {
        val alreadyHas = if (isPgcTab) homeState.pgcItems.isNotEmpty() else homeState.items.isNotEmpty()
        if (homeState.loadedKey == currentKey && alreadyHas) {
            homeState.loading = false
            return@LaunchedEffect
        }
        val cached = homeState.tabCache[cacheKey]
        if (cached != null && !homeState.loadedKey.startsWith(cacheKey) && (cached.items.isNotEmpty() || cached.pgcItems.isNotEmpty())) {
            homeState.items = cached.items
            homeState.pgcItems = cached.pgcItems
            homeState.pageNum = cached.pageNum
            homeState.hasMore = cached.hasMore
            homeState.errorMsg = null
            homeState.loading = false
            homeState.loadedKey = currentKey
            scope.launch { runCatching { homeState.gridState.scrollToItem(0) } }
            return@LaunchedEffect
        }

        homeState.loading = true
        homeState.loadingMore = false
        homeState.errorMsg = null
        homeState.items = emptyList()
        homeState.pgcItems = emptyList()
        homeState.pageNum = 1
        val canPage = supportsPaging()
        homeState.hasMore = canPage

        if (isPgcTab) {
            val res = when (homeState.activeTab) {
                HomeTab.ANIME -> when (homeState.activeAnimeSub) {
                    AnimeSubTab.BANGUMI_RANK -> app.apiClient.fetchPgcRank(1)
                    AnimeSubTab.GUOCHUANG_RANK -> app.apiClient.fetchPgcRank(4)
                    AnimeSubTab.BANGUMI_INDEX -> app.apiClient.fetchPgcIndex(1, 1)
                    AnimeSubTab.GUOCHUANG_INDEX -> app.apiClient.fetchPgcIndex(4, 1)
                    AnimeSubTab.TIMELINE -> app.apiClient.fetchPgcTimeline()
                }
                else -> app.apiClient.fetchPgcIndex(homeState.activeCinemaSub.seasonType, 1)
            }
            res.onSuccess { list ->
                homeState.pgcItems = list
                homeState.loadedKey = currentKey
                if (list.isEmpty()) { homeState.errorMsg = "暂无内容"; homeState.hasMore = false }
                else homeState.tabCache[cacheKey] = CachedFeed(pgcItems = list, pageNum = 1, hasMore = homeState.hasMore)
            }.onFailure { err ->
                BrioDiagnostics.log("Home", "Load PGC failed: ${err.message}")
                homeState.errorMsg = err.message ?: "加载失败"
                homeState.hasMore = false
            }
        } else {
            val res = when (homeState.activeTab) {
                HomeTab.RECOMMEND -> app.apiClient.fetchRecommend(homeState.refreshNonce)
                HomeTab.POPULAR -> app.apiClient.fetchPopular(1)
                HomeTab.DYNAMIC -> app.apiClient.fetchDynamic()
                HomeTab.PARTITION -> app.apiClient.fetchPartition(homeState.activePartition.rid, 1)
                HomeTab.MINE -> when (homeState.activeMineSub) {
                    MineSubTab.HISTORY -> app.apiClient.fetchHistory()
                    MineSubTab.WATCH_LATER -> app.apiClient.fetchWatchLater()
                    MineSubTab.FAV -> app.apiClient.fetchDefaultFavorites()
                }
                else -> Result.success(emptyList())
            }
            res.onSuccess { list ->
                homeState.items = list
                homeState.loadedKey = currentKey
                if (list.isEmpty()) {
                    homeState.errorMsg = "暂无内容"
                    homeState.hasMore = false
                } else {
                    homeState.tabCache[cacheKey] = CachedFeed(items = list, pageNum = 1, hasMore = homeState.hasMore)
                    if (homeState.gridState.firstVisibleItemIndex > 0) {
                        scope.launch { runCatching { homeState.gridState.scrollToItem(0) } }
                    }
                }
            }.onFailure { err ->
                BrioDiagnostics.log("Home", "Load ${homeState.activeTab.name} failed: ${err.message}")
                homeState.errorMsg = err.message ?: "加载失败"
                homeState.hasMore = false
            }
        }
        homeState.loading = false

        if (canPage && homeState.hasMore && (homeState.items.isNotEmpty() || homeState.pgcItems.isNotEmpty())) {
            delay(180)
            triggerLoadMore(silent = true)
        }
    }

    val nearBottom by remember {
        derivedStateOf {
            val lastIdx = homeState.gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = homeState.gridState.layoutInfo.totalItemsCount
            total > 0 && lastIdx >= total - 16
        }
    }
    val scrolledDown by remember {
        derivedStateOf { homeState.gridState.firstVisibleItemIndex >= 4 }
    }

    LaunchedEffect(nearBottom, homeState.items.size, homeState.pgcItems.size) {
        if (nearBottom) triggerLoadMore()
    }

    Box(
        Modifier.fillMaxSize()
            .background(p.background)
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = ev.nativeKeyEvent.keyCode
                if (code == KeyEvent.KEYCODE_MENU) {
                    jumpToTopNav(showHint = true)
                    return@onPreviewKeyEvent true
                }
                if (code == KeyEvent.KEYCODE_DPAD_UP && scrolledDown) {
                    val now = System.currentTimeMillis()
                    val recent = (upPressTimes + now).filter { now - it <= 900L }
                    upPressTimes = recent
                    if (recent.size >= 3) {
                        upPressTimes = emptyList()
                        jumpToTopNav(showHint = true)
                        return@onPreviewKeyEvent true
                    }
                }
                false
            }
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Bilibili Tablet HD Style Top Navigation Bar
            Row(
                Modifier.fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(16.dp))
                    .background(p.surface, RoundedCornerShape(16.dp))
                    .border(1.dp, p.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BrioLittleTvLogo(size = 22.dp, tint = p.pink)
                        Text("Brio", color = p.pink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.width(4.dp))
                    HomeTab.values().forEachIndexed { idx, tab ->
                        BrioFocusPill(
                            label = tab.label,
                            active = (homeState.activeTab == tab),
                            modifier = Modifier.focusRequester(tabRequesters[idx])
                        ) {
                            if (homeState.activeTab == tab) {
                                homeState.tabCache.remove(cacheKey)
                                homeState.refreshNonce++
                                onToast("正在刷新 ${tab.label}...")
                            } else {
                                homeState.activeTab = tab
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BrioFocusPill("搜索", onClick = onOpenSearch)
                    BrioFocusPill(
                        label = if (settings.isLoggedIn) settings.nickname.ifBlank { "已登录" } else "登录",
                        active = settings.isLoggedIn,
                        onClick = onOpenLogin
                    )
                    Box {
                        BrioFocusPill("设置", onClick = onOpenSettings)
                        if (hasUpdate) {
                            Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(8.dp).background(p.pink, CircleShape))
                        }
                    }
                }
            }

            // Secondary Sub-Tabs (Tablet HD layout: 追番 / 影视 / 分区 / 我的)
            when (homeState.activeTab) {
                HomeTab.ANIME -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimeSubTab.values().forEach { sub ->
                            BrioFocusPill(sub.label, active = (homeState.activeAnimeSub == sub)) {
                                if (homeState.activeAnimeSub == sub) {
                                    homeState.tabCache.remove(cacheKey)
                                    homeState.refreshNonce++
                                } else homeState.activeAnimeSub = sub
                            }
                        }
                    }
                }
                HomeTab.CINEMA -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CinemaSubTab.values().forEach { sub ->
                            BrioFocusPill(sub.label, active = (homeState.activeCinemaSub == sub)) {
                                if (homeState.activeCinemaSub == sub) {
                                    homeState.tabCache.remove(cacheKey)
                                    homeState.refreshNonce++
                                } else homeState.activeCinemaSub = sub
                            }
                        }
                    }
                }
                HomeTab.PARTITION -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BiliPartition.values().size) { i ->
                            val part = BiliPartition.values()[i]
                            BrioFocusPill(part.label, active = (homeState.activePartition == part)) {
                                if (homeState.activePartition == part) {
                                    homeState.tabCache.remove(cacheKey)
                                    homeState.refreshNonce++
                                } else homeState.activePartition = part
                            }
                        }
                    }
                }
                HomeTab.MINE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MineSubTab.values().forEach { sub ->
                            BrioFocusPill(sub.label, active = (homeState.activeMineSub == sub)) {
                                if (homeState.activeMineSub == sub) {
                                    homeState.tabCache.remove(cacheKey)
                                    homeState.refreshNonce++
                                } else homeState.activeMineSub = sub
                            }
                        }
                    }
                }
                else -> {}
            }

            // Content Area
            val isEmpty = if (isPgcTab) homeState.pgcItems.isEmpty() else homeState.items.isEmpty()
            when {
                homeState.loading && isEmpty -> BrioSkeletonGrid()
                !homeState.errorMsg.isNullOrBlank() && isEmpty -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(homeState.errorMsg!!, color = p.textSecondary, fontSize = 15.sp)
                            BrioFocusPill("重试", active = true) { homeState.refreshNonce++ }
                        }
                    }
                }
                isPgcTab -> {
                    // 5-column 3:4 Poster Grid for 追番 & 影视 (Bilibili Tablet HD style!)
                    LazyVerticalGrid(
                        state = homeState.gridState,
                        columns = GridCells.Fixed(5),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(homeState.pgcItems, key = { i, v -> "${v.seasonId}_$i" }) { _, item ->
                            BrioPgcPosterCard(item = item) { onOpenPgc(item.seasonId) }
                        }
                        if (homeState.hasMore) {
                            item(span = { GridItemSpan(5) }) {
                                Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    if (homeState.loadingMore) Text("正在加载更多剧集...", color = p.pink, fontSize = 13.sp)
                                    else BrioFocusPill("加载更多剧集") { triggerLoadMore() }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        state = homeState.gridState,
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(homeState.items, key = { i, v -> "${v.bvid}_$i" }, contentType = { _, _ -> "bcard" }) { idx, card ->
                            BrioVideoCardItem(card = card) { onOpenPlayer(homeState.items, idx) }
                        }
                        if (homeState.hasMore) {
                            item(span = { GridItemSpan(4) }) {
                                Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    if (homeState.loadingMore) Text("正在预加载更多视频...", color = p.pink, fontSize = 13.sp)
                                    else BrioFocusPill("加载更多视频") { triggerLoadMore() }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = scrolledDown,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 16.dp)
        ) {
            Box(
                Modifier.background(Color(0xC818191C), RoundedCornerShape(20.dp))
                    .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text("菜单键 / 连按3次↑ 快速回顶部", color = Color(0xEEFFFFFF), fontSize = 11.sp)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun BrioPgcPosterCard(item: BiliPgcSearchItem, onClick: () -> Unit) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (focused) 1.045f else 1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "pgc_card")

    Column(
        Modifier.fillMaxWidth()
            .scale(sc)
            .shadow(if (focused) 14.dp else 2.dp, RoundedCornerShape(12.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .background(p.surface, RoundedCornerShape(12.dp))
            .border(if (focused) 2.5.dp else 1.dp, if (focused) p.pink else p.border, RoundedCornerShape(12.dp))
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(8.dp)).background(p.surfaceElevated)) {
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(item.coverUrl).size(270, 360).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build(),
                contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
            if (item.badge.isNotBlank()) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(5.dp)
                        .background(p.pink, RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(item.badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
            )
            Row(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.desc, color = Color(0xEEFFFFFF), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (item.score.isNotBlank()) {
                    Text(item.score, color = Color(0xFFFFB84D), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(
            item.title,
            color = if (focused) p.pink else p.textPrimary,
            fontSize = 12.sp,
            fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun BrioVideoCardItem(card: BiliVideoCard, onClick: () -> Unit) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val cardScale by animateFloatAsState(
        targetValue = if (focused) 1.048f else 1.0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "card_scale"
    )
    val borderColor by animateColorAsState(targetValue = if (focused) p.pink else p.border, label = "card_border")
    val titleColor by animateColorAsState(targetValue = if (focused) p.pink else p.textPrimary, label = "card_title")
    val pubTxt = remember(card.pubDate) { formatPubDate(card.pubDate) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .scale(cardScale)
            .shadow(if (focused) 16.dp else 2.dp, RoundedCornerShape(12.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .background(p.surface, RoundedCornerShape(12.dp))
            .border(if (focused) 2.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(8.dp)).background(p.surfaceElevated)) {
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(card.coverUrl).size(384, 240).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build(),
                contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
            )
            Row(
                Modifier.align(Alignment.BottomStart).padding(horizontal = 7.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (card.viewCount > 0) Text("▶ ${formatCount(card.viewCount)}", color = Color(0xF0FFFFFF), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                if (card.danmakuCount > 0) Text("弹 ${formatCount(card.danmakuCount)}", color = Color(0xDDFFFFFF), fontSize = 10.sp)
            }
            if (card.durationSec > 0) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(5.dp)
                        .background(Color(0xC0000000), RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(formatDur(card.durationSec), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Column(Modifier.padding(horizontal = 3.dp, vertical = 1.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                card.title, color = titleColor, fontSize = 13.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp,
                modifier = Modifier.height(34.dp)
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                    Box(Modifier.background(p.pink.copy(alpha = 0.14f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)) {
                        Text("UP", color = p.pink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(card.authorName.ifBlank { "哔哩哔哩" }, color = p.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (pubTxt.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(pubTxt, color = p.textSecondary, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}

private fun formatDur(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private fun formatCount(v: Long): String = when {
    v >= 100_000_000L -> "%.1f亿".format(v / 100_000_000.0)
    v >= 10_000L -> "%.1f万".format(v / 10_000.0)
    else -> v.toString()
}
