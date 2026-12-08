package com.poixtig.onda.ui.home
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import com.poixtig.onda.OndaApp
import com.poixtig.onda.data.api.BiliFavFolder
import com.poixtig.onda.data.api.BiliLiveArea
import com.poixtig.onda.data.api.BiliPartition
import com.poixtig.onda.data.api.BiliPgcFilterGroup
import com.poixtig.onda.data.api.BiliPgcSearchItem
import com.poixtig.onda.data.api.BiliVideoCard
import com.poixtig.onda.data.prefs.OndaSettings
import com.poixtig.onda.ui.components.OndaFocusPill
import com.poixtig.onda.ui.components.OndaSkeletonGrid
import com.poixtig.onda.ui.components.formatPubDate
import com.poixtig.onda.ui.components.smoothScrollToTop
import com.poixtig.onda.ui.components.tvOsGlassSurface
import com.poixtig.onda.ui.theme.LocalOndaPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Clean 5-Tab Top Navigation modeled on newBV */
enum class HomeTab(val label: String) {
    HOME("首页"),
    PARTITION("分区"),
    PGC("影视"),
    LIVE("直播"),
    MINE("我的")
}

enum class HomeSubTab(val label: String) {
    RECOMMEND("推荐"),
    POPULAR("热门"),
    DYNAMIC("动态")
}

enum class PgcSubTab(val label: String, val seasonType: Int?) {
    BANGUMI_RANK("番剧榜", null),
    GUOCHUANG_RANK("国创榜", null),
    BANGUMI_INDEX("番剧", 1),
    GUOCHUANG_INDEX("国创", 4),
    MOVIE("电影", 2),
    TV_DRAMA("电视剧", 5),
    DOC("纪录片", 3),
    VARIETY("综艺", 7),
    TIMELINE("时间表", null)
}

enum class MineSubTab(val label: String) {
    HISTORY("观看历史"),
    FAV("我的收藏"),
    FOLLOW_BANGUMI("我的追番"),
    FOLLOW_CINEMA("我的追剧"),
    WATCH_LATER("稍后再看")
}

data class CachedFeed(
    val items: List<BiliVideoCard> = emptyList(),
    val pgcItems: List<BiliPgcSearchItem> = emptyList(),
    val pageNum: Int = 1,
    val hasMore: Boolean = true
)

@Stable
class OndaHomeState {
    var activeTab by mutableStateOf(HomeTab.HOME)
    var activeHomeSub by mutableStateOf(HomeSubTab.RECOMMEND)
    var activePgcSub by mutableStateOf(PgcSubTab.BANGUMI_RANK)
    var activePartition by mutableStateOf(BiliPartition.ANIME)
    var activeLiveArea by mutableStateOf(BiliLiveArea.RECOMMEND)
    var activeMineSub by mutableStateOf(MineSubTab.HISTORY)

    var refreshNonce by mutableIntStateOf(1)
    var recommendRefreshOffset by mutableIntStateOf(0)
    var pinnedRecommendFeed: CachedFeed? = null
    var pageNum by mutableIntStateOf(1)
    var historyCursorMax by mutableLongStateOf(0L)
    var historyCursorViewAt by mutableLongStateOf(0L)
    var dynamicOffset by mutableStateOf("")
    var items by mutableStateOf<List<BiliVideoCard>>(emptyList())
    var pgcItems by mutableStateOf<List<BiliPgcSearchItem>>(emptyList())
    var loading by mutableStateOf(true)
    var loadingMore by mutableStateOf(false)
    var hasMore by mutableStateOf(true)
    var errorMsg by mutableStateOf<String?>(null)
    var loadedKey by mutableStateOf("")
    var lastClickedIndex by mutableIntStateOf(-1)
    val lastClickedIndexByTab = mutableMapOf<String, Int>()

    // Horizontal PGC Filter state
    var pgcFilters by mutableStateOf<Map<String, String>>(emptyMap())
    var pgcFilterGroups by mutableStateOf<List<BiliPgcFilterGroup>>(emptyList())
    var pgcOrder by mutableStateOf("2")
    var expandedFilterField by mutableStateOf<String?>(null)

    var favFolders by mutableStateOf<List<BiliFavFolder>>(emptyList())
    var activeFavId by mutableLongStateOf(0L)

    val tabCache: MutableMap<String, CachedFeed> = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, CachedFeed>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedFeed>?): Boolean = size > 24
        }
    )
    val gridState = LazyGridState()

    fun buildCacheKey(isLoggedIn: Boolean): String {
        val filterSig = pgcFilters.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }
        return "${activeTab.name}|${activeHomeSub.name}|${activePgcSub.name}|$filterSig|o=$pgcOrder|p=${activePartition.rid}|l=${activeLiveArea.parentAreaId}|m=${activeMineSub.name}|fav=$activeFavId|$isLoggedIn"
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaHomeScreen(
    app: OndaApp,
    settings: OndaSettings,
    homeState: OndaHomeState,
    hasUpdate: Boolean,
    jumpToTopSignal: Int,
    onToast: (String) -> Unit,
    onOpenPlayer: (List<BiliVideoCard>, Int) -> Unit,
    onOpenPgc: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tabRequesters = remember { HomeTab.values().map { FocusRequester() } }
    val avatarFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }
    val subBarFirstFocus = remember { FocusRequester() }
    val cardRequesters = remember { mutableMapOf<Int, FocusRequester>() }
    val bvidFocusMap = remember { mutableMapOf<String, FocusRequester>() }
    var suppressOkUntilMs by remember { mutableLongStateOf(0L) }
    var upPressTimes by remember { mutableStateOf<List<Long>>(emptyList()) }
    var selfAvatarUrl by remember(settings.dedeUserId) { mutableStateOf("") }
    LaunchedEffect(settings.isLoggedIn, settings.dedeUserId) {
        val mid = settings.dedeUserId.toLongOrNull() ?: 0L
        if (settings.isLoggedIn && mid > 0L && selfAvatarUrl.isBlank()) {
            app.apiClient.fetchUpProfile(mid).onSuccess { prof ->
                if (prof.faceUrl.isNotBlank()) selfAvatarUrl = prof.faceUrl
            }
        }
    }

    val isPosterGrid = (homeState.activeTab == HomeTab.PGC) ||
        (homeState.activeTab == HomeTab.MINE && (homeState.activeMineSub == MineSubTab.FOLLOW_BANGUMI || homeState.activeMineSub == MineSubTab.FOLLOW_CINEMA))

    val activePgcSeasonType: Int? = if (homeState.activeTab == HomeTab.PGC) homeState.activePgcSub.seasonType else null
    BackHandler(enabled = homeState.expandedFilterField != null) { homeState.expandedFilterField = null }

    var jumpTopJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val navLandingPulse = remember { Animatable(0f) }

    fun jumpToTopNav(showHint: Boolean) {
        jumpTopJob?.cancel()
        jumpTopJob = scope.launch {
            runCatching { homeState.gridState.smoothScrollToTop() }
            val idx = HomeTab.values().indexOf(homeState.activeTab).coerceAtLeast(0)
            runCatching { tabRequesters[idx].requestFocus() }
            launch {
                navLandingPulse.snapTo(0f)
                navLandingPulse.animateTo(1f, tween(130, easing = FastOutSlowInEasing))
                navLandingPulse.animateTo(0f, tween(210, easing = FastOutSlowInEasing))
            }
            if (showHint) onToast("已回到顶部频道栏")
        }
    }

    LaunchedEffect(Unit) {
        delay(70)
        val curKey = homeState.buildCacheKey(settings.isLoggedIn)
        val total = if (isPosterGrid) homeState.pgcItems.size else homeState.items.size
        val targetIdx = homeState.lastClickedIndexByTab[curKey] ?: homeState.lastClickedIndex
        if (targetIdx in 0 until total) {
            val hasPgcBanner = isPosterGrid && homeState.activeTab == HomeTab.PGC && homeState.pgcItems.size >= 3 && homeState.expandedFilterField == null
            val gridPos = targetIdx + if (hasPgcBanner) 1 else 0
            val visible = homeState.gridState.layoutInfo.visibleItemsInfo.any { it.index == gridPos }
            if (!visible) {
                runCatching { homeState.gridState.scrollToItem(gridPos) }
                delay(60)
            }
            val focused = runCatching { cardRequesters[targetIdx]?.requestFocus() }.isSuccess && cardRequesters[targetIdx] != null
            if (!focused) {
                delay(80)
                runCatching { cardRequesters[targetIdx]?.requestFocus() }
            }
        } else if (total == 0) {
            runCatching { tabRequesters[0].requestFocus() }
        }
    }

    LaunchedEffect(jumpToTopSignal) {
        if (jumpToTopSignal > 0) jumpToTopNav(showHint = true)
    }

    LaunchedEffect(activePgcSeasonType) {
        homeState.expandedFilterField = null
        if (activePgcSeasonType != null) {
            val cached = app.apiClient.getCachedPgcConditions(activePgcSeasonType)
            homeState.pgcFilterGroups = if (!cached.isNullOrEmpty()) cached
            else app.apiClient.fetchPgcConditions(activePgcSeasonType).getOrDefault(emptyList())
        } else {
            homeState.pgcFilterGroups = emptyList()
        }
    }

    LaunchedEffect(homeState.activeTab, homeState.activeMineSub, settings.isLoggedIn) {
        if (homeState.activeTab == HomeTab.MINE && homeState.activeMineSub == MineSubTab.FAV && settings.isLoggedIn) {
            app.apiClient.fetchUserFavFolders().onSuccess { folders ->
                homeState.favFolders = folders
                if (homeState.activeFavId == 0L && folders.isNotEmpty()) {
                    homeState.activeFavId = folders.first().id
                }
            }
        }
    }

    val cacheKey = homeState.buildCacheKey(settings.isLoggedIn)
    val currentKey = "$cacheKey|${homeState.refreshNonce}"

    fun supportsPaging(): Boolean = when (homeState.activeTab) {
        HomeTab.HOME -> homeState.activeHomeSub == HomeSubTab.RECOMMEND || homeState.activeHomeSub == HomeSubTab.POPULAR || homeState.activeHomeSub == HomeSubTab.DYNAMIC
        HomeTab.PARTITION, HomeTab.LIVE -> true
        HomeTab.PGC -> activePgcSeasonType != null
        HomeTab.MINE -> homeState.activeMineSub == MineSubTab.HISTORY || homeState.activeMineSub == MineSubTab.FAV || homeState.activeMineSub == MineSubTab.FOLLOW_BANGUMI || homeState.activeMineSub == MineSubTab.FOLLOW_CINEMA
    }

    fun fetchPage(page: Int, isLoadMore: Boolean) {
        val targetKey = currentKey
        val targetCacheKey = cacheKey
        scope.launch {
            if (isLoadMore) homeState.loadingMore = true
            else {
                homeState.loading = true
                homeState.errorMsg = null
            }
            try {
                if (isPosterGrid) {
                    val res: Result<List<BiliPgcSearchItem>> = when (homeState.activeTab) {
                        HomeTab.PGC -> when (homeState.activePgcSub) {
                            PgcSubTab.BANGUMI_RANK -> app.apiClient.fetchPgcRank(1)
                            PgcSubTab.GUOCHUANG_RANK -> app.apiClient.fetchPgcRank(4)
                            PgcSubTab.TIMELINE -> app.apiClient.fetchPgcTimeline()
                            else -> app.apiClient.fetchPgcIndex(homeState.activePgcSub.seasonType ?: 1, page, homeState.pgcFilters, homeState.pgcOrder)
                        }
                        HomeTab.MINE -> {
                            val t = if (homeState.activeMineSub == MineSubTab.FOLLOW_BANGUMI) 1 else 2
                            app.apiClient.fetchUserFollowPgc(t, page)
                        }
                        else -> Result.success(emptyList())
                    }
                    if (currentKey != targetKey) return@launch
                    res.onSuccess { list ->
                        val merged = if (isLoadMore) {
                            val seen = homeState.pgcItems.map { it.seasonId }.toHashSet()
                            homeState.pgcItems + list.filter { it.seasonId !in seen }
                        } else list
                        homeState.pgcItems = merged
                        homeState.pageNum = page
                        homeState.hasMore = supportsPaging() && list.size >= 16
                        homeState.loadedKey = targetKey
                        homeState.tabCache[targetCacheKey] = CachedFeed(pgcItems = merged, pageNum = page, hasMore = homeState.hasMore)
                        if (merged.isEmpty()) homeState.errorMsg = "暂无内容"
                    }.onFailure {
                        if (!isLoadMore) homeState.errorMsg = it.message ?: "加载失败"
                    }
                } else {
                    val res: Result<List<BiliVideoCard>> = when (homeState.activeTab) {
                        HomeTab.HOME -> when (homeState.activeHomeSub) {
                            HomeSubTab.RECOMMEND -> app.apiClient.fetchRecommend(page + homeState.recommendRefreshOffset * 4)
                            HomeSubTab.POPULAR -> app.apiClient.fetchPopular(page)
                            HomeSubTab.DYNAMIC -> {
                                val off = if (isLoadMore) homeState.dynamicOffset else ""
                                app.apiClient.fetchDynamicPaged(off).map { (itemsPage, nextOff, _) ->
                                    homeState.dynamicOffset = nextOff
                                    itemsPage
                                }
                            }
                        }
                        HomeTab.PARTITION -> app.apiClient.fetchPartition(homeState.activePartition.rid, page)
                        HomeTab.LIVE -> app.apiClient.fetchLiveList(homeState.activeLiveArea.parentAreaId, page)
                        HomeTab.MINE -> when (homeState.activeMineSub) {
                            MineSubTab.HISTORY -> {
                                val mMax = if (isLoadMore) homeState.historyCursorMax else 0L
                                val mView = if (isLoadMore) homeState.historyCursorViewAt else 0L
                                app.apiClient.fetchHistoryPaged(mMax, mView).map { (itemsPage, nMax, nView) ->
                                    homeState.historyCursorMax = nMax
                                    homeState.historyCursorViewAt = nView
                                    itemsPage
                                }
                            }
                            MineSubTab.WATCH_LATER -> app.apiClient.fetchWatchLater()
                            MineSubTab.FAV -> {
                                val fid = homeState.activeFavId
                                if (fid > 0L) app.apiClient.fetchFavFolderResources(fid, page)
                                else { val firstId = app.apiClient.fetchUserFavFolders().getOrNull()?.firstOrNull()?.id ?: 0L; if (firstId > 0L) app.apiClient.fetchFavFolderResources(firstId, page) else Result.success(emptyList()) }
                            }
                            else -> Result.success(emptyList())
                        }
                        else -> Result.success(emptyList())
                    }
                    if (currentKey != targetKey) return@launch
                    res.onSuccess { rawList ->
                        val shouldFilterDisliked = (homeState.activeTab == HomeTab.PARTITION) ||
                            (homeState.activeTab == HomeTab.HOME && (homeState.activeHomeSub == HomeSubTab.RECOMMEND || homeState.activeHomeSub == HomeSubTab.POPULAR))
                        val dislikedSet = if (shouldFilterDisliked) app.preferences.settings.value.dislikedBvids.toHashSet() else emptySet()
                        val list = if (dislikedSet.isNotEmpty()) rawList.filterNot { it.bvid in dislikedSet } else rawList
                        val merged = if (isLoadMore) {
                            val seen = homeState.items.map { it.bvid }.toHashSet()
                            homeState.items + list.filter { it.bvid !in seen }
                        } else list
                        homeState.items = merged
                        homeState.pageNum = page
                        homeState.hasMore = supportsPaging() && list.size >= 6
                        homeState.loadedKey = targetKey
                        val snap = CachedFeed(items = merged, pageNum = page, hasMore = homeState.hasMore)
                        homeState.tabCache[targetCacheKey] = snap
                        if (homeState.activeTab == HomeTab.HOME && homeState.activeHomeSub == HomeSubTab.RECOMMEND) {
                            homeState.pinnedRecommendFeed = snap
                        }
                        if (merged.isEmpty()) homeState.errorMsg = if (!settings.isLoggedIn && (homeState.activeTab == HomeTab.MINE || (homeState.activeTab == HomeTab.HOME && homeState.activeHomeSub == HomeSubTab.DYNAMIC))) "请先扫码登录查看此栏目" else "暂无内容"
                    }.onFailure {
                        if (!isLoadMore) homeState.errorMsg = it.message ?: "加载失败"
                    }
                }
            } finally {
                if (currentKey == targetKey) {
                    homeState.loading = false
                    homeState.loadingMore = false
                }
            }
        }
    }

    // Zero-flicker cache-first tab loading (Recommend pinned for entire session; History always fresh)
    LaunchedEffect(currentKey) {
        cardRequesters.clear()
        bvidFocusMap.clear()
        val isHistoryTab = (homeState.activeTab == HomeTab.MINE && homeState.activeMineSub == MineSubTab.HISTORY)
        if (!isHistoryTab && homeState.loadedKey == currentKey) return@LaunchedEffect
        val isRecommendTab = (homeState.activeTab == HomeTab.HOME && homeState.activeHomeSub == HomeSubTab.RECOMMEND)
        val cached = when {
            isHistoryTab -> null
            isRecommendTab -> homeState.pinnedRecommendFeed ?: homeState.tabCache[cacheKey]
            else -> homeState.tabCache[cacheKey]
        }
        if (cached != null && ((isPosterGrid && cached.pgcItems.isNotEmpty()) || (!isPosterGrid && cached.items.isNotEmpty()))) {
            homeState.items = cached.items
            homeState.pgcItems = cached.pgcItems
            homeState.pageNum = cached.pageNum
            homeState.hasMore = cached.hasMore
            homeState.loading = false
            homeState.errorMsg = null
            homeState.loadedKey = currentKey
            runCatching { homeState.gridState.scrollToItem(0) }
        } else {
            runCatching { homeState.gridState.scrollToItem(0) }
            fetchPage(1, isLoadMore = false)
        }
    }

    val nearBottom by remember {
        derivedStateOf {
            val last = homeState.gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = homeState.gridState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 12
        }
    }
    var lastPagedAtLastIdx by remember(currentKey) { mutableIntStateOf(-1) }
    val curLastVisibleIdx by remember {
        derivedStateOf { homeState.gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
    }
    LaunchedEffect(nearBottom, curLastVisibleIdx, homeState.loadingMore, homeState.loading, homeState.hasMore) {
        val curCount = if (isPosterGrid) homeState.pgcItems.size else homeState.items.size
        if (nearBottom && curLastVisibleIdx > lastPagedAtLastIdx && curCount < 300 && supportsPaging() && homeState.hasMore && !homeState.loading && !homeState.loadingMore) {
            lastPagedAtLastIdx = curLastVisibleIdx
            delay(250L)
            fetchPage(homeState.pageNum + 1, isLoadMore = true)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(p.background)
            .onPreviewKeyEvent { ev ->
                val kc = ev.nativeKeyEvent.keyCode
                if ((kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) && System.currentTimeMillis() < suppressOkUntilMs) {
                    return@onPreviewKeyEvent true
                }
                if (ev.type == KeyEventType.KeyDown && kc == KeyEvent.KEYCODE_MENU) {
                    jumpToTopNav(showHint = true)
                    return@onPreviewKeyEvent true
                }
                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    val now = System.currentTimeMillis()
                    val recent = (upPressTimes + now).filter { now - it < 700L }
                    upPressTimes = recent
                    if (recent.size >= 3 && homeState.gridState.firstVisibleItemIndex > 0) {
                        upPressTimes = emptyList()
                        jumpToTopNav(showHint = true)
                        return@onPreviewKeyEvent true
                    }
                }
                false
            }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ==================== TOP NAV BAR (Apple tvOS Frosted Glass Floating Capsule + Landing Micro-Motion) ====================
        val pulseVal = navLandingPulse.value
        Row(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val s = 1f + 0.018f * pulseVal
                    scaleX = s
                    scaleY = s
                }
                .tvOsGlassSurface(RoundedCornerShape(999.dp), dark = p.isDark, focused = pulseVal > 0.15f)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: User Avatar Profile Entry (newBV Style)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                var avFocused by remember { mutableStateOf(false) }
                val avScale by animateFloatAsState(if (avFocused) 1.08f else 1f, spring(0.75f, Spring.StiffnessMediumLow), label = "av_sc")
                Row(
                    Modifier
                        .focusRequester(avatarFocus)
                        .graphicsLayer { scaleX = avScale; scaleY = avScale }
                        .background(if (avFocused) p.pink else p.surfaceElevated, RoundedCornerShape(999.dp))
                        .border(if (avFocused) 2.dp else 1.dp, if (avFocused) Color.White else p.border, RoundedCornerShape(999.dp))
                        .onFocusChanged { avFocused = it.isFocused }
                        .focusable()
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                if (settings.isLoggedIn) {
                                    homeState.activeTab = HomeTab.MINE
                                } else {
                                    onOpenLogin()
                                }
                                true
                            } else false
                        }
                        .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(if (settings.isLoggedIn) p.surface else p.pink.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (settings.isLoggedIn && selfAvatarUrl.isNotBlank()) {
                            val req = remember(selfAvatarUrl) {
                                ImageRequest.Builder(ctx).data(selfAvatarUrl).size(80, 80).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
                            }
                            AsyncImage(model = req, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Text(if (settings.isLoggedIn) settings.nickname.take(1).ifBlank { "我" } else "登", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = if (settings.isLoggedIn) settings.nickname.take(8).ifBlank { "我的账号" } else "扫码登录",
                        color = if (avFocused) Color.White else p.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.width(4.dp))

                // Center-Left: 5 Clean Main Tabs
                HomeTab.values().forEachIndexed { idx, tab ->
                    OndaFocusPill(
                        label = tab.label,
                        active = (homeState.activeTab == tab),
                        modifier = Modifier.focusRequester(tabRequesters[idx])
                    ) {
                        if (homeState.activeTab == tab) {
                            homeState.refreshNonce++
                            onToast("正在刷新「${tab.label}」...")
                        } else {
                            homeState.activeTab = tab
                        }
                    }
                }
            }

            // Right: Search & Settings
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OndaFocusPill("搜索", modifier = Modifier.focusRequester(searchFocus)) { onOpenSearch() }
                OndaFocusPill(if (hasUpdate) "设置 · 新版本" else "设置", modifier = Modifier.focusRequester(settingsFocus)) { onOpenSettings() }
            }
        }

        // ==================== SUB-TAB BAR (Clean Horizontal LazyRow per Main Tab) ====================
        when (homeState.activeTab) {
            HomeTab.HOME -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    HomeSubTab.values().forEachIndexed { i, sub ->
                        OndaFocusPill(
                            label = sub.label,
                            active = (homeState.activeHomeSub == sub),
                            modifier = if (i == 0) Modifier.focusRequester(subBarFirstFocus) else Modifier
                        ) {
                            if (homeState.activeHomeSub == sub) {
                                homeState.tabCache.remove(cacheKey)
                                if (sub == HomeSubTab.RECOMMEND) { homeState.recommendRefreshOffset++; homeState.pinnedRecommendFeed = null }
                                homeState.refreshNonce++
                                onToast("正在刷新${sub.label}...")
                            } else {
                                homeState.activeHomeSub = sub
                            }
                        }
                    }
                }
            }
            HomeTab.PARTITION -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BiliPartition.values().size) { i ->
                        val part = BiliPartition.values()[i]
                        OndaFocusPill(
                            label = part.label,
                            active = (homeState.activePartition == part),
                            modifier = if (i == 0) Modifier.focusRequester(subBarFirstFocus) else Modifier
                        ) {
                            if (homeState.activePartition == part) {
                                homeState.tabCache.remove(cacheKey)
                                homeState.refreshNonce++
                                onToast("正在刷新${part.label}...")
                            } else {
                                homeState.activePartition = part
                            }
                        }
                    }
                }
            }
            HomeTab.PGC -> {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PgcSubTab.values().size) { i ->
                            val sub = PgcSubTab.values()[i]
                            OndaFocusPill(
                                label = sub.label,
                                active = (homeState.activePgcSub == sub),
                                modifier = if (i == 0) Modifier.focusRequester(subBarFirstFocus) else Modifier
                            ) {
                                if (homeState.activePgcSub != sub) {
                                    homeState.activePgcSub = sub
                                    homeState.pgcFilters = emptyMap()
                                    homeState.pgcOrder = "2"
                                    homeState.expandedFilterField = null
                                }
                            }
                        }
                    }
                    // Row 1: Sort options (追番人数 / 最近更新 / 最高评分 / 最多播放) + Filter Dimension toggles
                    if (activePgcSeasonType != null) {
                        val sortOpts = listOf("2" to "追番人数", "0" to "最近更新", "4" to "最高评分", "3" to "最多播放")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            items(sortOpts.size) { si ->
                                val (code, label) = sortOpts[si]
                                OndaFocusPill(label = label, active = (homeState.pgcOrder == code)) {
                                    if (homeState.pgcOrder != code) homeState.pgcOrder = code
                                }
                            }
                            if (homeState.pgcFilterGroups.isNotEmpty()) {
                                item { Box(Modifier.width(1.dp).height(18.dp).background(p.border).padding(horizontal = 2.dp)) }
                                items(homeState.pgcFilterGroups.size) { gIdx ->
                                    val grp = homeState.pgcFilterGroups[gIdx]
                                    val pickedKw = homeState.pgcFilters[grp.field]
                                    val pickedName = grp.options.firstOrNull { it.keyword == pickedKw }?.name
                                    val isExp = (homeState.expandedFilterField == grp.field)
                                    val lbl = when {
                                        pickedName != null && pickedKw != "-1" -> "${grp.name}:$pickedName ${if (isExp) "▲" else "▾"}"
                                        else -> "${grp.name} ${if (isExp) "▲" else "▾"}"
                                    }
                                    OndaFocusPill(label = lbl, active = isExp || (pickedKw != null && pickedKw != "-1")) {
                                        homeState.expandedFilterField = if (isExp) null else grp.field
                                    }
                                }
                            }
                        }
                        // Row 2: Dedicated horizontal options row for ONLY the expanded filter dimension!
                        val activeGrp = homeState.pgcFilterGroups.firstOrNull { it.field == homeState.expandedFilterField }
                        if (activeGrp != null) {
                            LazyRow(
                                Modifier.fillMaxWidth()
                                    .background(p.surface, RoundedCornerShape(10.dp))
                                    .border(1.dp, p.border, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    Text("${activeGrp.name}：", color = p.pink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                items(activeGrp.options.size) { oIdx ->
                                    val opt = activeGrp.options[oIdx]
                                    val isSel = (homeState.pgcFilters[activeGrp.field] ?: "-1") == opt.keyword
                                    OndaFocusPill(label = opt.name, active = isSel) {
                                        val next = homeState.pgcFilters.toMutableMap()
                                        if (opt.keyword == "-1") next.remove(activeGrp.field) else next[activeGrp.field] = opt.keyword
                                        homeState.pgcFilters = next
                                    }
                                }
                            }
                        }
                    }
                }
            }
            HomeTab.LIVE -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BiliLiveArea.values().size) { i ->
                        val area = BiliLiveArea.values()[i]
                        OndaFocusPill(
                            label = area.label,
                            active = (homeState.activeLiveArea == area),
                            modifier = if (i == 0) Modifier.focusRequester(subBarFirstFocus) else Modifier
                        ) {
                            if (homeState.activeLiveArea == area) homeState.refreshNonce++
                            else homeState.activeLiveArea = area
                        }
                    }
                }
            }
            HomeTab.MINE -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        MineSubTab.values().forEachIndexed { i, sub ->
                            OndaFocusPill(
                                label = sub.label,
                                active = (homeState.activeMineSub == sub),
                                modifier = if (i == 0) Modifier.focusRequester(subBarFirstFocus) else Modifier
                            ) {
                                if (homeState.activeMineSub == sub) homeState.refreshNonce++
                                else homeState.activeMineSub = sub
                            }
                        }
                    }
                    if (homeState.activeMineSub == MineSubTab.FAV && homeState.favFolders.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(homeState.favFolders.size) { i ->
                                val f = homeState.favFolders[i]
                                OndaFocusPill("${f.title} (${f.mediaCount})", active = (homeState.activeFavId == f.id)) {
                                    homeState.activeFavId = f.id
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==================== MAIN CONTENT GRID ====================
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                homeState.loading -> OndaSkeletonGrid()
                homeState.errorMsg != null && ((isPosterGrid && homeState.pgcItems.isEmpty()) || (!isPosterGrid && homeState.items.isEmpty())) -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(homeState.errorMsg!!, color = p.textSecondary, fontSize = 15.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OndaFocusPill("重试", active = true) { homeState.refreshNonce++ }
                                if (!settings.isLoggedIn) OndaFocusPill("去扫码登录") { onOpenLogin() }
                            }
                        }
                    }
                }
                isPosterGrid -> {
                    LazyVerticalGrid(
                        state = homeState.gridState,
                        columns = GridCells.Fixed(6),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (homeState.activeTab == HomeTab.PGC && homeState.pgcItems.size >= 3 && homeState.expandedFilterField == null) {
                            item(span = { GridItemSpan(6) }, key = "pgc_featured_carousel") {
                                PgcFeaturedCarouselBanner(
                                    items = homeState.pgcItems.take(5),
                                    onOpenPgc = onOpenPgc
                                )
                            }
                        }
                        itemsIndexed(homeState.pgcItems, key = { i, item -> "${item.seasonId}_$i" }, contentType = { _, _ -> "poster" }) { idx, item ->
                            val req = cardRequesters.getOrPut(idx) { FocusRequester() }
                            HomePgcPosterCard(item, Modifier.focusRequester(req)) {
                                homeState.lastClickedIndex = idx
                                homeState.lastClickedIndexByTab[cacheKey] = idx
                                onOpenPgc(item.seasonId)
                            }
                        }
                        if (homeState.loadingMore) {
                            item(span = { GridItemSpan(6) }) {
                                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                    Text("正在加载更多...", color = p.textSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        state = homeState.gridState,
                        columns = GridCells.Fixed(settings.homeGridColumns.coerceIn(3, 4)),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(homeState.items, key = { _, item -> item.bvid.ifBlank { "${item.liveRoomId}_${item.title.hashCode()}" } }, contentType = { _, _ -> "video" }) { idx, item ->
                            val req = cardRequesters.getOrPut(idx) { FocusRequester() }
                            val bvidKey = item.bvid.ifBlank { "${item.liveRoomId}_${item.title.hashCode()}" }
                            val bvidReq = bvidFocusMap.getOrPut(bvidKey) { FocusRequester() }
                            HomeVideoCard(
                                card = item,
                                modifier = Modifier.animateItem().focusRequester(req).focusRequester(bvidReq),
                                onLongClick = {
                                    val canDislikeHere = (homeState.activeTab == HomeTab.PARTITION) ||
                                        (homeState.activeTab == HomeTab.HOME && (homeState.activeHomeSub == HomeSubTab.RECOMMEND || homeState.activeHomeSub == HomeSubTab.POPULAR))
                                    val isWatchLaterTab = (homeState.activeTab == HomeTab.MINE && homeState.activeMineSub == MineSubTab.WATCH_LATER)
                                    if (!item.isLive && item.bvid.isNotBlank() && (canDislikeHere || isWatchLaterTab)) {
                                        suppressOkUntilMs = System.currentTimeMillis() + 650L
                                        val bvid = item.bvid
                                        val neighbor = homeState.items.getOrNull(idx + 1) ?: homeState.items.getOrNull(idx - 1)
                                        val neighborKey = neighbor?.let { it.bvid.ifBlank { "${it.liveRoomId}_${it.title.hashCode()}" } }
                                        if (neighborKey != null) {
                                            runCatching { bvidFocusMap[neighborKey]?.requestFocus() }
                                        }
                                        val nextItems = homeState.items.filterNot { it.bvid == bvid }
                                        homeState.items = nextItems
                                        homeState.tabCache[cacheKey]?.let { prev ->
                                            homeState.tabCache[cacheKey] = prev.copy(items = nextItems)
                                        }
                                        if (isWatchLaterTab) {
                                            if (item.aid > 0L) {
                                                scope.launch {
                                                    app.apiClient.removeFromWatchLater(item.aid)
                                                        .onSuccess { onToast(it) }
                                                        .onFailure { onToast(it.message ?: "移出稍后再看失败") }
                                                }
                                            } else {
                                                onToast("已从当前列表移除")
                                            }
                                        } else {
                                            app.preferences.update { st ->
                                                st.copy(dislikedBvids = (listOf(bvid) + st.dislikedBvids).distinct().take(120))
                                            }
                                            if (homeState.activeTab == HomeTab.HOME && homeState.activeHomeSub == HomeSubTab.RECOMMEND) {
                                                homeState.pinnedRecommendFeed = homeState.pinnedRecommendFeed?.copy(items = nextItems)
                                            }
                                            lastPagedAtLastIdx = (lastPagedAtLastIdx - 2).coerceAtLeast(-1)
                                            onToast("已标记不感兴趣，减少此类推荐")
                                            if (nextItems.size <= 12 && supportsPaging() && homeState.hasMore && !homeState.loadingMore) {
                                                fetchPage(homeState.pageNum + 1, isLoadMore = true)
                                            }
                                        }
                                        scope.launch {
                                            delay(50)
                                            if (neighborKey != null) {
                                                runCatching { bvidFocusMap[neighborKey]?.requestFocus() }
                                            }
                                        }
                                    }
                                },
                                onClick = {
                                    homeState.lastClickedIndex = idx
                                    homeState.lastClickedIndexByTab[cacheKey] = idx
                                    onOpenPlayer(homeState.items, idx)
                                }
                            )
                        }
                        if (homeState.loadingMore) {
                            item(span = { GridItemSpan(4) }) {
                                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                    Text("正在加载更多...", color = p.textSecondary, fontSize = 12.sp)
                                }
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
private fun HomeVideoCard(card: BiliVideoCard, modifier: Modifier = Modifier, onLongClick: () -> Unit = {}, onClick: () -> Unit) {
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    val lpScope = rememberCoroutineScope()
    var focused by remember { mutableStateOf(false) }
    var okDownTime by remember { mutableLongStateOf(0L) }
    var okLongFired by remember { mutableStateOf(false) }
    var longPressJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, spring(0.75f, Spring.StiffnessMediumLow), label = "hv_sc")
    val imgReq = remember(card.coverUrl) {
        ImageRequest.Builder(ctx).data(card.coverUrl).size(384, 216).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
    }
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(if (focused) p.surfaceElevated else p.surface, RoundedCornerShape(12.dp))
            .border(if (focused) 2.2.dp else 1.dp, if (focused) p.pink else p.border, RoundedCornerShape(12.dp))
            .onFocusChanged {
                focused = it.isFocused
                if (!it.isFocused) {
                    longPressJob?.cancel()
                    longPressJob = null
                    okDownTime = 0L
                    okLongFired = false
                }
            }
            .focusable()
            .onPreviewKeyEvent { ev ->
                val k = ev.nativeKeyEvent.keyCode
                if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) {
                    if (ev.type == KeyEventType.KeyDown) {
                        if (ev.nativeKeyEvent.repeatCount == 0) {
                            okDownTime = System.currentTimeMillis()
                            okLongFired = false
                            longPressJob?.cancel()
                            longPressJob = lpScope.launch {
                                delay(480L)
                                if (okDownTime > 0L && !okLongFired) {
                                    okLongFired = true
                                    onLongClick()
                                }
                            }
                        }
                        true
                    } else if (ev.type == KeyEventType.KeyUp) {
                        longPressJob?.cancel()
                        longPressJob = null
                        val downAt = okDownTime
                        val wasLong = okLongFired
                        okDownTime = 0L
                        okLongFired = false
                        if (downAt <= 0L) return@onPreviewKeyEvent true
                        val elapsed = System.currentTimeMillis() - downAt
                        if (!wasLong) {
                            if (elapsed >= 480L) onLongClick() else onClick()
                        }
                        true
                    } else false
                } else false
            }
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(p.surfaceElevated)) {
            AsyncImage(model = imgReq, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(36.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB000000)))))
            if (card.isLive) {
                Box(Modifier.align(Alignment.TopStart).padding(5.dp).background(Color(0xEEFB7299), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text("LIVE${if (card.liveAreaName.isNotBlank()) " · ${card.liveAreaName}" else ""}", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    if (card.viewCount >= 10000L) "%.1f万人气".format(card.viewCount / 10000f) else "${card.viewCount}人气",
                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 6.dp, vertical = 4.dp)
                )
            } else {
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (card.viewCount >= 10000L) "%.1f万".format(card.viewCount / 10000f) else if (card.viewCount > 0L) "${card.viewCount}" else "",
                        color = Color(0xEEFFFFFF), fontSize = 10.sp
                    )
                    if (card.durationSec > 0L) {
                        val m = card.durationSec / 60L
                        val s = card.durationSec % 60L
                        val isDone = card.progressSec > 0L && card.progressSec >= (card.durationSec * 0.95).toLong()
                        Text(
                            if (isDone) "已看完" else "%02d:%02d".format(m, s),
                            color = if (isDone) p.pink else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                if (card.progressSec > 0L && card.durationSec > 0L) {
                    val progRatio = (card.progressSec.toFloat() / card.durationSec.toFloat()).coerceIn(0.03f, 1f)
                    Box(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp)
                            .background(Color(0x55000000))
                    ) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(progRatio).background(p.pink))
                    }
                }
            }
        }
        Text(
            card.title,
            color = p.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 17.sp,
            modifier = Modifier.height(34.dp)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(card.authorName, color = p.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (!card.isLive && card.pubDate > 0L) {
                Text(formatPubDate(card.pubDate), color = p.textSecondary, fontSize = 10.sp)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HomePgcPosterCard(item: BiliPgcSearchItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, spring(0.75f, Spring.StiffnessMediumLow), label = "hp_sc")
    val imgReq = remember(item.coverUrl) {
        ImageRequest.Builder(ctx).data(item.coverUrl).size(240, 320).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
    }
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(if (focused) p.surfaceElevated else p.surface, RoundedCornerShape(10.dp))
            .border(if (focused) 2.2.dp else 1.dp, if (focused) p.pink else p.border, RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(7.dp)).background(p.surfaceElevated)) {
            AsyncImage(model = imgReq, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (item.badge.isNotBlank()) {
                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).background(p.pink, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)) {
                    Text(item.badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (item.score.isNotBlank()) {
                Box(Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color(0xCC000000), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)) {
                    Text(item.score, color = Color(0xFFFFC857), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(item.title, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (item.desc.isNotBlank()) Text(item.desc, color = p.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PgcFeaturedCarouselBanner(
    items: List<BiliPgcSearchItem>,
    onOpenPgc: (Long) -> Unit
) {
    if (items.isEmpty()) return
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    val stableKey = remember(items) { items.joinToString(",") { it.seasonId.toString() } }
    var idx by remember(stableKey) { mutableIntStateOf(0) }
    var slideDir by remember(stableKey) { mutableIntStateOf(1) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(stableKey, focused) {
        if (items.size <= 1 || focused) return@LaunchedEffect
        while (true) {
            delay(4_800L)
            slideDir = 1
            idx = (idx + 1) % items.size
        }
    }

    val cur = items[idx.coerceIn(0, items.lastIndex)]
    val scale by animateFloatAsState(if (focused) 1.016f else 1f, spring(0.76f, Spring.StiffnessMediumLow), label = "car_sc")

    Box(
        Modifier
            .fillMaxWidth()
            .height(210.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF151823))
            .border(if (focused) 2.4.dp else 1.dp, if (focused) p.pink else p.border, RoundedCornerShape(18.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    when (ev.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_RIGHT -> { slideDir = 1; idx = (idx + 1) % items.size; true }
                        KeyEvent.KEYCODE_DPAD_LEFT -> { slideDir = -1; idx = (idx - 1 + items.size) % items.size; true }
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { onOpenPgc(cur.seasonId); true }
                        else -> false
                    }
                } else false
            }
    ) {
        AnimatedContent(
            targetState = idx.coerceIn(0, items.lastIndex),
            transitionSpec = {
                (fadeIn(tween(380, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 320f)) { (it / 7) * slideDir }) togetherWith
                    (fadeOut(tween(240, easing = FastOutSlowInEasing)) +
                        slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -(it / 9) * slideDir })
            },
            label = "pgc_carousel_anim"
        ) { targetIdx ->
        val itemCur = items[targetIdx]
        val posterReq = remember(itemCur.coverUrl) {
            ImageRequest.Builder(ctx).data(itemCur.coverUrl).size(300, 400).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
        }
        val bgReq = remember(itemCur.coverUrl) {
            ImageRequest.Builder(ctx).data(itemCur.coverUrl).size(320, 180).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
        }
        Box(Modifier.fillMaxSize()) {
        // Soft atmospheric backdrop (never squishes the real poster!)
        AsyncImage(
            model = bgReq,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.26f }
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(listOf(Color(0xE6121520), Color(0xCC151926), Color(0x99151926)))
            )
        )
        Row(
            Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Left: Full un-cropped crisp 3:4 portrait poster!
            AsyncImage(
                model = posterReq,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(136.dp)
                    .height(182.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x22FFFFFF))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
            )
            // Right: Spacious Title, Badges, Score, Description & Carousel Dots
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.background(p.pink, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                            Text("精选轮播 ${idx + 1}/${items.size}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        if (itemCur.badge.isNotBlank()) {
                            Box(Modifier.background(Color(0x38FFFFFF), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                Text(itemCur.badge, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        if (itemCur.score.isNotBlank()) {
                            Box(Modifier.background(Color(0x33FFB84D), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                Text(itemCur.score, color = Color(0xFFFFC857), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(
                        itemCur.title,
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        itemCur.desc.ifBlank { "高分热门精选剧集，按确认键直达剧集详情" },
                        color = Color(0xCCFFFFFF),
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "按确认键进入详情 · 左右键切换精选",
                        color = if (focused) p.pink else Color(0x99FFFFFF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        items.indices.forEach { di ->
                            Box(
                                Modifier
                                    .width(if (di == idx) 22.dp else 7.dp)
                                    .height(7.dp)
                                    .background(if (di == idx) p.pink else Color(0x55FFFFFF), RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }
            }
        }
        }
        }
    }
}
