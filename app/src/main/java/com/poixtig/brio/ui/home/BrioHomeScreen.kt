package com.poixtig.brio.ui.home

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import com.poixtig.brio.data.api.BiliFavFolder
import com.poixtig.brio.data.api.BiliPgcFilterGroup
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
    HISTORY("观看历史"), WATCH_LATER("稍后再看"), FAV("收藏夹")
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
    var lastClickedIndex by mutableIntStateOf(-1)
    var pgcFilters by mutableStateOf<Map<String, String>>(emptyMap())
    var pgcFilterGroups by mutableStateOf<List<BiliPgcFilterGroup>>(emptyList())
    var pgcOrder by mutableStateOf("2")
    var expandedFilterField by mutableStateOf<String?>(null)
    var favFolders by mutableStateOf<List<BiliFavFolder>>(emptyList())
    var activeFavId by mutableLongStateOf(0L)
    val tabCache: MutableMap<String, CachedFeed> = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, CachedFeed>(28, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedFeed>?): Boolean = size > 24
        }
    )
    val gridState = LazyGridState()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioHomeScreen(
    app: BrioApp,
    settings: BrioSettings,
    homeState: BrioHomeState,
    hasUpdate: Boolean,
    jumpToTopSignal: Int,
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
    val searchFocus = remember { FocusRequester() }
    val loginFocus = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }
    val subBarFocus = remember { FocusRequester() }
    val favFolderFirstFocus = remember { FocusRequester() }
    val pgcFilterFirstFocus = remember { FocusRequester() }
    val cardRequesters = remember { mutableMapOf<Int, FocusRequester>() }
    var upPressTimes by remember { mutableStateOf<List<Long>>(emptyList()) }

    val isPgcTab = (homeState.activeTab == HomeTab.ANIME || homeState.activeTab == HomeTab.CINEMA)
    BackHandler(enabled = homeState.expandedFilterField != null) {
        homeState.expandedFilterField = null
    }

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
        delay(80)
        val total = if (isPgcTab) homeState.pgcItems.size else homeState.items.size
        if (homeState.lastClickedIndex in 0 until total) {
            runCatching { cardRequesters[homeState.lastClickedIndex]?.requestFocus() }
        } else if (total == 0) {
            runCatching { tabRequesters[0].requestFocus() }
        }
    }

    LaunchedEffect(jumpToTopSignal) {
        if (jumpToTopSignal > 0) jumpToTopNav(showHint = true)
    }

    val activePgcSeasonType: Int? = when (homeState.activeTab) {
        HomeTab.CINEMA -> homeState.activeCinemaSub.seasonType
        HomeTab.ANIME -> when (homeState.activeAnimeSub) {
            AnimeSubTab.BANGUMI_INDEX -> 1
            AnimeSubTab.GUOCHUANG_INDEX -> 4
            else -> null
        }
        else -> null
    }

    // Proactively preload all Cinema (电影/电视剧/纪录片/综艺) & Anime first-page data into tabCache so clicking sub-tabs is instant!
    LaunchedEffect(homeState.activeTab, settings.isLoggedIn) {
        if (homeState.activeTab == HomeTab.CINEMA) {
            CinemaSubTab.values().forEach { sub ->
                val subKey = "CINEMA|${homeState.activeAnimeSub.name}|${sub.name}||o=2|fav=${homeState.activeFavId}|${homeState.activePartition.rid}|${homeState.activeMineSub.name}|${settings.isLoggedIn}"
                if (!homeState.tabCache.containsKey(subKey)) {
                    launch {
                        app.apiClient.fetchPgcIndex(sub.seasonType, 1, emptyMap(), "2").onSuccess { list ->
                            if (list.isNotEmpty()) homeState.tabCache[subKey] = CachedFeed(pgcItems = list, pageNum = 1, hasMore = true)
                        }
                    }
                }
            }
        } else if (homeState.activeTab == HomeTab.ANIME) {
            listOf(AnimeSubTab.BANGUMI_INDEX to 1, AnimeSubTab.GUOCHUANG_INDEX to 4).forEach { (sub, st) ->
                val subKey = "ANIME|${sub.name}|${homeState.activeCinemaSub.name}||o=2|fav=${homeState.activeFavId}|${homeState.activePartition.rid}|${homeState.activeMineSub.name}|${settings.isLoggedIn}"
                if (!homeState.tabCache.containsKey(subKey)) {
                    launch {
                        app.apiClient.fetchPgcIndex(st, 1, emptyMap(), "2").onSuccess { list ->
                            if (list.isNotEmpty()) homeState.tabCache[subKey] = CachedFeed(pgcItems = list, pageNum = 1, hasMore = true)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(activePgcSeasonType) {
        homeState.expandedFilterField = null
        if (activePgcSeasonType != null) {
            val cached = app.apiClient.getCachedPgcConditions(activePgcSeasonType)
            if (!cached.isNullOrEmpty()) {
                homeState.pgcFilterGroups = cached
            } else {
                homeState.pgcFilterGroups = app.apiClient.fetchPgcConditions(activePgcSeasonType).getOrDefault(emptyList())
            }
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

    val filterSig = homeState.pgcFilters.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" } + "|o=${homeState.pgcOrder}|fav=${homeState.activeFavId}"
    val cacheKey = "${homeState.activeTab.name}|${homeState.activeAnimeSub.name}|${homeState.activeCinemaSub.name}|$filterSig|${homeState.activePartition.rid}|${homeState.activeMineSub.name}|${settings.isLoggedIn}"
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
                    app.apiClient.fetchPgcIndex(st, nextPage, homeState.pgcFilters, homeState.pgcOrder).onSuccess { more ->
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
                    AnimeSubTab.BANGUMI_INDEX -> app.apiClient.fetchPgcIndex(1, 1, homeState.pgcFilters, homeState.pgcOrder)
                    AnimeSubTab.GUOCHUANG_INDEX -> app.apiClient.fetchPgcIndex(4, 1, homeState.pgcFilters, homeState.pgcOrder)
                    AnimeSubTab.TIMELINE -> app.apiClient.fetchPgcTimeline()
                }
                else -> app.apiClient.fetchPgcIndex(homeState.activeCinemaSub.seasonType, 1, homeState.pgcFilters, homeState.pgcOrder)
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
                    MineSubTab.FAV -> if (homeState.activeFavId > 0L) app.apiClient.fetchFavFolderResources(homeState.activeFavId, 1) else app.apiClient.fetchDefaultFavorites()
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
            total > 0 && lastIdx >= total - 8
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
            Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val hasSubBar = (homeState.activeTab == HomeTab.ANIME || homeState.activeTab == HomeTab.CINEMA || homeState.activeTab == HomeTab.PARTITION || homeState.activeTab == HomeTab.MINE)

            // Apple tvOS Floating Capsule Navigation Bar
            Row(
                Modifier.fillMaxWidth()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                            val target = if (hasSubBar) subBarFocus else cardRequesters[0]
                            if (target != null) {
                                runCatching { target.requestFocus() }
                                true
                            } else false
                        } else false
                    }
                    .shadow(10.dp, RoundedCornerShape(28.dp))
                    .background(p.glassNav, RoundedCornerShape(28.dp))
                    .border(1.dp, p.border, RoundedCornerShape(28.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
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
                            modifier = Modifier
                                .focusRequester(tabRequesters[idx])
                                .focusProperties {
                                    if (idx == 0) left = settingsFocus
                                    if (idx == HomeTab.values().lastIndex) right = searchFocus
                                }
                        ) {
                            if (homeState.activeTab == tab) {
                                homeState.tabCache.remove(cacheKey)
                                homeState.refreshNonce++
                                onToast("正在刷新 ${tab.label}...")
                            } else {
                                homeState.lastClickedIndex = -1
                                homeState.pgcFilters = emptyMap()
                                homeState.activeTab = tab
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BrioFocusPill(
                        "搜索",
                        modifier = Modifier.focusRequester(searchFocus).focusProperties {
                            left = tabRequesters.last()
                            right = if (settings.isLoggedIn) settingsFocus else loginFocus
                        },
                        onClick = onOpenSearch
                    )
                    if (!settings.isLoggedIn) {
                        BrioFocusPill(
                            label = "未登录",
                            active = false,
                            modifier = Modifier.focusRequester(loginFocus).focusProperties { left = searchFocus; right = settingsFocus },
                            onClick = onOpenLogin
                        )
                    }
                    Box {
                        BrioFocusPill(
                            "设置",
                            modifier = Modifier.focusRequester(settingsFocus).focusProperties {
                                left = if (settings.isLoggedIn) searchFocus else loginFocus
                                right = tabRequesters.first()
                            },
                            onClick = onOpenSettings
                        )
                        if (hasUpdate) {
                            Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(8.dp).background(p.pink, CircleShape))
                        }
                    }
                }
            }

            // Secondary Sub-Tabs (Tablet HD layout: 追番 / 影视 / 分区 / 我的) with guaranteed DPAD_DOWN entry
            when (homeState.activeTab) {
                HomeTab.ANIME -> {
                    Row(
                        Modifier.onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                val t = if (homeState.pgcFilterGroups.isNotEmpty()) pgcFilterFirstFocus else cardRequesters[0]
                                if (t != null) { runCatching { t.requestFocus() }; true } else false
                            } else false
                        },
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimeSubTab.values().forEachIndexed { i, sub ->
                            val mod = if (homeState.activeAnimeSub == sub || (i == 0 && AnimeSubTab.values().none { it == homeState.activeAnimeSub })) Modifier.focusRequester(subBarFocus) else Modifier
                            BrioFocusPill(sub.label, active = (homeState.activeAnimeSub == sub), modifier = mod) {
                                if (homeState.activeAnimeSub == sub) {
                                    homeState.tabCache.remove(cacheKey)
                                    homeState.refreshNonce++
                                } else { homeState.pgcFilters = emptyMap(); homeState.activeAnimeSub = sub }
                            }
                        }
                    }
                }
                HomeTab.CINEMA -> {
                    Row(
                        Modifier.onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                val t = if (homeState.pgcFilterGroups.isNotEmpty()) pgcFilterFirstFocus else cardRequesters[0]
                                if (t != null) { runCatching { t.requestFocus() }; true } else false
                            } else false
                        },
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CinemaSubTab.values().forEachIndexed { i, sub ->
                            val mod = if (homeState.activeCinemaSub == sub || (i == 0 && CinemaSubTab.values().none { it == homeState.activeCinemaSub })) Modifier.focusRequester(subBarFocus) else Modifier
                            BrioFocusPill(sub.label, active = (homeState.activeCinemaSub == sub), modifier = mod) {
                                if (homeState.activeCinemaSub == sub) {
                                    homeState.tabCache.remove(cacheKey)
                                    homeState.refreshNonce++
                                } else { homeState.pgcFilters = emptyMap(); homeState.activeCinemaSub = sub }
                            }
                        }
                    }
                }
                HomeTab.PARTITION -> {
                    LazyRow(
                        Modifier.onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                val t = cardRequesters[0]
                                if (t != null) { runCatching { t.requestFocus() }; true } else false
                            } else false
                        },
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(BiliPartition.values().size) { i ->
                            val part = BiliPartition.values()[i]
                            val mod = if (i == 0) Modifier.focusRequester(subBarFocus) else Modifier
                            BrioFocusPill(part.label, active = (homeState.activePartition == part), modifier = mod) {
                                if (homeState.activePartition == part) {
                                    homeState.tabCache.remove(cacheKey)
                                    homeState.refreshNonce++
                                } else homeState.activePartition = part
                            }
                        }
                    }
                }
                HomeTab.MINE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                    val t = if (homeState.activeMineSub == MineSubTab.FAV && homeState.favFolders.isNotEmpty()) favFolderFirstFocus else cardRequesters[0]
                                    if (t != null) { runCatching { t.requestFocus() }; true } else false
                                } else false
                            },
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MineSubTab.values().forEachIndexed { i, sub ->
                                val mod = if (homeState.activeMineSub == sub || (i == 0 && MineSubTab.values().none { it == homeState.activeMineSub })) Modifier.focusRequester(subBarFocus) else Modifier
                                BrioFocusPill(sub.label, active = (homeState.activeMineSub == sub), modifier = mod) {
                                    if (homeState.activeMineSub == sub) {
                                        homeState.tabCache.remove(cacheKey)
                                        homeState.refreshNonce++
                                    } else homeState.activeMineSub = sub
                                }
                            }
                        }
                        if (homeState.activeMineSub == MineSubTab.FAV && homeState.favFolders.isNotEmpty()) {
                            LazyRow(
                                Modifier.onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                        val t = cardRequesters[0]
                                        if (t != null) { runCatching { t.requestFocus() }; true } else false
                                    } else false
                                },
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(homeState.favFolders.size) { fi ->
                                    val folder = homeState.favFolders[fi]
                                    val mod = if (fi == 0) Modifier.focusRequester(favFolderFirstFocus) else Modifier
                                    BrioFocusPill("${folder.title} (${folder.mediaCount})", active = (homeState.activeFavId == folder.id), modifier = mod) {
                                        homeState.activeFavId = folder.id
                                    }
                                }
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
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Click-to-expand PGC Filter Bar (default COLLAPSED for clean 6x2 poster wall!)
                        if (homeState.pgcFilterGroups.isNotEmpty()) {
                            val pgcOrders = remember { listOf("2" to "最多播放", "0" to "最近更新", "4" to "最高评分", "3" to "最多追番") }
                            val curOrderLabel = pgcOrders.firstOrNull { it.first == homeState.pgcOrder }?.second ?: "最多播放"
                            val expandedField = homeState.expandedFilterField
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                LazyRow(
                                    Modifier.fillMaxWidth().onPreviewKeyEvent { ev ->
                                        if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && expandedField == null) {
                                            val t = cardRequesters[0]
                                            if (t != null) { runCatching { t.requestFocus() }; true } else false
                                        } else false
                                    },
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    item(key = "f_order") {
                                        val open = (expandedField == "_order")
                                        BrioCompactFilterChip(
                                            label = "排序：$curOrderLabel${if (open) " ▲" else " ▾"}",
                                            active = (homeState.pgcOrder != "2" || open),
                                            modifier = Modifier.focusRequester(pgcFilterFirstFocus)
                                        ) {
                                            homeState.expandedFilterField = if (open) null else "_order"
                                        }
                                    }
                                    items(homeState.pgcFilterGroups.size, key = { i -> "f_${homeState.pgcFilterGroups[i].field}" }) { i ->
                                        val grp = homeState.pgcFilterGroups[i]
                                        val selKw = homeState.pgcFilters[grp.field] ?: "-1"
                                        val selName = grp.options.firstOrNull { it.keyword == selKw }?.name ?: "全部"
                                        val open = (expandedField == grp.field)
                                        BrioCompactFilterChip(
                                            label = "${grp.name}：$selName${if (open) " ▲" else " ▾"}",
                                            active = (selKw != "-1" || open)
                                        ) {
                                            homeState.expandedFilterField = if (open) null else grp.field
                                        }
                                    }
                                    if (homeState.pgcFilters.isNotEmpty() || homeState.pgcOrder != "2") {
                                        item(key = "f_reset") {
                                            BrioCompactFilterChip("重置", active = false) {
                                                homeState.pgcFilters = emptyMap()
                                                homeState.pgcOrder = "2"
                                                homeState.expandedFilterField = null
                                            }
                                        }
                                    }
                                    if (homeState.loading) {
                                        item(key = "f_loading") {
                                            Text("正在加载...", color = p.pink, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
                                        }
                                    }
                                }

                                // Expanded options row ONLY for the clicked category
                                if (expandedField == "_order") {
                                    LazyRow(
                                        Modifier.fillMaxWidth()
                                            .background(p.surfaceElevated, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .onPreviewKeyEvent { ev ->
                                                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                                    val t = cardRequesters[0]
                                                    if (t != null) { runCatching { t.requestFocus() }; true } else false
                                                } else false
                                            },
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        items(pgcOrders.size) { oi ->
                                            val (ok, ol) = pgcOrders[oi]
                                            BrioCompactFilterChip(ol, active = (homeState.pgcOrder == ok)) {
                                                homeState.pgcOrder = ok
                                                homeState.expandedFilterField = null
                                            }
                                        }
                                    }
                                } else if (expandedField != null) {
                                    val openGrp = homeState.pgcFilterGroups.firstOrNull { it.field == expandedField }
                                    if (openGrp != null) {
                                        LazyRow(
                                            Modifier.fillMaxWidth()
                                                .background(p.surfaceElevated, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                .onPreviewKeyEvent { ev ->
                                                    if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                                        val t = cardRequesters[0]
                                                        if (t != null) { runCatching { t.requestFocus() }; true } else false
                                                    } else false
                                                },
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            items(openGrp.options.size) { j ->
                                                val opt = openGrp.options[j]
                                                val isCur = (homeState.pgcFilters[openGrp.field] ?: "-1") == opt.keyword
                                                BrioCompactFilterChip(opt.name, active = isCur) {
                                                    val next = homeState.pgcFilters.toMutableMap()
                                                    if (opt.keyword == "-1") next.remove(openGrp.field) else next[openGrp.field] = opt.keyword
                                                    homeState.pgcFilters = next
                                                    homeState.expandedFilterField = null
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (homeState.loading) {
                            Text("正在加载分类内容...", color = p.pink, fontSize = 11.sp)
                        }

                        // 6-column 3:4 Poster Grid for 追番 & 影视 (full 2 rows = 12 posters visible!)
                        LazyVerticalGrid(
                            state = homeState.gridState,
                            columns = GridCells.Fixed(6),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            itemsIndexed(homeState.pgcItems, key = { i, v -> "${v.seasonId}_$i" }, contentType = { _, _ -> "pgc" }) { idx, item ->
                            val req = remember(idx) { cardRequesters.getOrPut(idx) { FocusRequester() } }
                            BrioPgcPosterCard(item = item, modifier = Modifier.focusRequester(req)) {
                                homeState.lastClickedIndex = idx
                                onOpenPgc(item.seasonId)
                            }
                        }
                        if (homeState.hasMore) {
                            item(span = { GridItemSpan(6) }) {
                                Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    if (homeState.loadingMore) Text("正在加载更多剧集...", color = p.pink, fontSize = 13.sp)
                                    else BrioFocusPill("加载更多剧集") { triggerLoadMore() }
                                }
                            }
                        }
                    }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        state = homeState.gridState,
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(homeState.items, key = { i, v -> "${v.bvid}_$i" }, contentType = { _, _ -> "bcard" }) { idx, card ->
                            val req = remember(idx) { cardRequesters.getOrPut(idx) { FocusRequester() } }
                            BrioVideoCardItem(card = card, modifier = Modifier.focusRequester(req)) {
                                homeState.lastClickedIndex = idx
                                onOpenPlayer(homeState.items, idx)
                            }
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
private fun BrioPgcPosterCard(item: BiliPgcSearchItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (focused) 1.04f else 1f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow), label = "pgc_card")
    val imgReq = remember(item.coverUrl) { ImageRequest.Builder(ctx).data(item.coverUrl).size(270, 360).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build() }

    Column(
        modifier.fillMaxWidth()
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
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).graphicsLayer { scaleX = sc; scaleY = sc }.clip(RoundedCornerShape(10.dp)).background(p.surfaceElevated)) {
            AsyncImage(
                model = imgReq,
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
private fun BrioVideoCardItem(card: BiliVideoCard, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val cardScale by animateFloatAsState(
        targetValue = if (focused) 1.045f else 1.0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "card_scale"
    )
    val coverReq = remember(card.coverUrl) { ImageRequest.Builder(ctx).data(card.coverUrl).size(384, 216).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build() }
    val titleColor by animateColorAsState(targetValue = if (focused) p.pink else p.textPrimary, label = "card_title")
    val pubTxt = remember(card.pubDate) { formatPubDate(card.pubDate) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            },
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Apple tvOS borderless full-bleed floating artwork
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(16f / 9f)
                .graphicsLayer { scaleX = cardScale; scaleY = cardScale }
                .clip(RoundedCornerShape(14.dp))
                .background(p.surfaceElevated)
                .border(
                    width = 2.dp,
                    color = if (focused) (if (p.isDark) Color.White else p.pink) else Color.Transparent,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            AsyncImage(
                model = coverReq,
                contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(36.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
            )
            Row(
                Modifier.align(Alignment.BottomStart).padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (card.viewCount > 0) Text("▶ ${formatCount(card.viewCount)}", color = Color(0xF0FFFFFF), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                if (card.danmakuCount > 0) Text("弹 ${formatCount(card.danmakuCount)}", color = Color(0xDDFFFFFF), fontSize = 10.sp)
            }
            if (card.durationSec > 0) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        .background(Color(0xB8000000), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(formatDur(card.durationSec), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                card.title, color = titleColor, fontSize = 13.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.5.sp
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    card.authorName.ifBlank { "哔哩哔哩" },
                    color = p.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (pubTxt.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(pubTxt, color = p.textSecondary.copy(alpha = 0.85f), fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun BrioCompactFilterChip(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalBrioPalette.current
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> p.pink
        active -> p.pink.copy(alpha = 0.20f)
        else -> Color.Transparent
    }
    val fg = when {
        focused -> Color.White
        active -> p.pink
        else -> p.textSecondary
    }
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .background(bg, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(label, color = fg, fontSize = 11.sp, fontWeight = if (active || focused) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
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
