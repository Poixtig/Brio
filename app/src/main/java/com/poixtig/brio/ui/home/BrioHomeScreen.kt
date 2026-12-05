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
import com.poixtig.brio.data.api.BiliVideoCard
import com.poixtig.brio.data.prefs.BrioSettings
import com.poixtig.brio.diag.BrioDiagnostics
import com.poixtig.brio.ui.components.BrioFocusPill
import com.poixtig.brio.ui.components.BrioLittleTvLogo
import com.poixtig.brio.ui.components.BrioSkeletonGrid
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) {
    RECOMMEND("推荐"), POPULAR("热门"), DYNAMIC("动态"), PARTITION("分区"), MINE("我的")
}

enum class MineSubTab(val label: String) {
    HISTORY("观看历史"), WATCH_LATER("稍后再看"), FAV("默认收藏夹")
}

data class CachedFeed(val items: List<BiliVideoCard>, val pageNum: Int, val hasMore: Boolean)

@Stable
class BrioHomeState {
    var activeTab by mutableStateOf(HomeTab.RECOMMEND)
    var activePartition by mutableStateOf(BiliPartition.ANIME)
    var activeMineSub by mutableStateOf(MineSubTab.HISTORY)
    var refreshNonce by mutableIntStateOf(1)
    var pageNum by mutableIntStateOf(1)
    var items by mutableStateOf<List<BiliVideoCard>>(emptyList())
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
    onOpenSearch: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalBrioPalette.current
    val scope = rememberCoroutineScope()
    val tabRequesters = remember { HomeTab.values().map { FocusRequester() } }
    var upPressTimes by remember { mutableStateOf<List<Long>>(emptyList()) }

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
        if (homeState.items.isEmpty()) runCatching { tabRequesters[0].requestFocus() }
    }

    val cacheKey = "${homeState.activeTab.name}|${homeState.activePartition.rid}|${homeState.activeMineSub.name}|${settings.isLoggedIn}"
    val currentKey = "$cacheKey|${homeState.refreshNonce}"

    fun triggerLoadMore(silent: Boolean = false) {
        val canPage = homeState.activeTab == HomeTab.RECOMMEND || homeState.activeTab == HomeTab.POPULAR || homeState.activeTab == HomeTab.PARTITION
        if (!canPage || !homeState.hasMore || homeState.loading || homeState.loadingMore) return
        homeState.loadingMore = true
        val targetTab = homeState.activeTab
        val targetRid = homeState.activePartition.rid
        val targetCacheKey = cacheKey
        val nextPage = homeState.pageNum + 1
        val nonce = homeState.refreshNonce
        scope.launch {
            try {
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
                        homeState.tabCache[targetCacheKey] = CachedFeed(homeState.items, homeState.pageNum, homeState.hasMore)
                    }
                }.onFailure { err ->
                    if (!silent) BrioDiagnostics.log("Home", "LoadMore ${targetTab.name} p=$nextPage failed: ${err.message}")
                }
            } finally {
                homeState.loadingMore = false
            }
        }
    }

    LaunchedEffect(currentKey) {
        if (homeState.loadedKey == currentKey && homeState.items.isNotEmpty()) {
            homeState.loading = false
            return@LaunchedEffect
        }
        // Instant restore from per-tab memory cache when switching tabs (unless explicit refresh)
        val cached = homeState.tabCache[cacheKey]
        if (cached != null && homeState.loadedKey.startsWith(cacheKey).not() && cached.items.isNotEmpty()) {
            homeState.items = cached.items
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
        homeState.pageNum = 1
        val canPage = (homeState.activeTab == HomeTab.RECOMMEND || homeState.activeTab == HomeTab.POPULAR || homeState.activeTab == HomeTab.PARTITION)
        homeState.hasMore = canPage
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
        }
        res.onSuccess { list ->
            homeState.items = list
            homeState.loadedKey = currentKey
            if (list.isEmpty()) {
                homeState.errorMsg = "暂无内容"
                homeState.hasMore = false
            } else {
                homeState.tabCache[cacheKey] = CachedFeed(list, 1, homeState.hasMore)
                if (homeState.gridState.firstVisibleItemIndex > 0) {
                    scope.launch { runCatching { homeState.gridState.scrollToItem(0) } }
                }
            }
        }.onFailure { err ->
            BrioDiagnostics.log("Home", "Load ${homeState.activeTab.name} failed: ${err.message}")
            homeState.items = emptyList()
            homeState.errorMsg = err.message ?: "加载失败"
            homeState.hasMore = false
        }
        homeState.loading = false

        // Proactive page-2 preload right after first paint so users have 8~10 rows ready immediately!
        if (canPage && homeState.items.isNotEmpty() && homeState.hasMore) {
            delay(180)
            triggerLoadMore(silent = true)
        }
    }

    // Proactive 4-row-ahead (16 items) preloader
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

    LaunchedEffect(nearBottom, homeState.items.size) {
        if (nearBottom) triggerLoadMore()
    }

    Box(
        Modifier.fillMaxSize()
            .background(p.background)
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = ev.nativeKeyEvent.keyCode
                // MENU key jumps straight back to top channel bar from anywhere
                if (code == KeyEvent.KEYCODE_MENU) {
                    jumpToTopNav(showHint = true)
                    return@onPreviewKeyEvent true
                }
                // Rapid 3x DPAD_UP within 900ms when scrolled down jumps straight to top channel bar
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
            Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bilibili-style Top Navigation Bar
            Row(
                Modifier.fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(16.dp))
                    .background(p.surface, RoundedCornerShape(16.dp))
                    .border(1.dp, p.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        BrioLittleTvLogo(size = 24.dp, tint = p.pink)
                        Text("Brio", color = p.pink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.width(6.dp))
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    BrioFocusPill("搜索", onClick = onOpenSearch)
                    BrioFocusPill(
                        label = if (settings.isLoggedIn) settings.nickname.ifBlank { "已登录" } else "扫码登录",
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

            // Secondary sub-tabs for Partition or Mine
            if (homeState.activeTab == HomeTab.PARTITION) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BiliPartition.values().size) { i ->
                        val part = BiliPartition.values()[i]
                        BrioFocusPill(part.label, active = (homeState.activePartition == part)) {
                            if (homeState.activePartition == part) {
                                homeState.tabCache.remove(cacheKey)
                                homeState.refreshNonce++
                            } else {
                                homeState.activePartition = part
                            }
                        }
                    }
                }
            } else if (homeState.activeTab == HomeTab.MINE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MineSubTab.values().forEach { sub ->
                        BrioFocusPill(sub.label, active = (homeState.activeMineSub == sub)) {
                            if (homeState.activeMineSub == sub) {
                                homeState.tabCache.remove(cacheKey)
                                homeState.refreshNonce++
                            } else {
                                homeState.activeMineSub = sub
                            }
                        }
                    }
                }
            }

            // Video Grid / Animated Skeleton / Retry
            when {
                homeState.loading && homeState.items.isEmpty() -> {
                    BrioSkeletonGrid()
                }
                !homeState.errorMsg.isNullOrBlank() && homeState.items.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(homeState.errorMsg!!, color = p.textSecondary, fontSize = 15.sp)
                            BrioFocusPill("重试", active = true) { homeState.refreshNonce++ }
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
                                    if (homeState.loadingMore) {
                                        Text("正在预加载更多精彩视频...", color = p.pink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    } else {
                                        BrioFocusPill("加载更多视频") { triggerLoadMore() }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle floating quick-return hint when scrolled deep into feed
        AnimatedVisibility(
            visible = scrolledDown,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 18.dp)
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
private fun BrioVideoCardItem(card: BiliVideoCard, onClick: () -> Unit) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val cardScale by animateFloatAsState(
        targetValue = if (focused) 1.048f else 1.0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "card_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) p.pink else p.border,
        label = "card_border"
    )
    val titleColor by animateColorAsState(
        targetValue = if (focused) p.pink else p.textPrimary,
        label = "card_title"
    )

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
                model = ImageRequest.Builder(ctx)
                    .data(card.coverUrl)
                    .size(384, 240)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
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
                if (card.viewCount > 0) {
                    Text("▶ ${formatCount(card.viewCount)}", color = Color(0xF0FFFFFF), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
                if (card.danmakuCount > 0) {
                    Text("弹 ${formatCount(card.danmakuCount)}", color = Color(0xDDFFFFFF), fontSize = 10.sp)
                }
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
                card.title,
                color = titleColor,
                fontSize = 13.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 17.sp,
                modifier = Modifier.height(34.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier.background(p.pink.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text("UP", color = p.pink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    card.authorName.ifBlank { "哔哩哔哩" },
                    color = p.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
