package com.poixtig.brio.ui.home

import android.graphics.Bitmap
import android.view.KeyEvent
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
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) {
    RECOMMEND("推荐"), POPULAR("热门"), DYNAMIC("动态"), PARTITION("分区"), MINE("我的")
}

enum class MineSubTab(val label: String) {
    HISTORY("观看历史"), WATCH_LATER("稍后再看"), FAV("默认收藏夹")
}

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
    val gridState = LazyGridState()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioHomeScreen(
    app: BrioApp,
    settings: BrioSettings,
    homeState: BrioHomeState,
    hasUpdate: Boolean,
    onOpenPlayer: (List<BiliVideoCard>, Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalBrioPalette.current
    val scope = rememberCoroutineScope()
    val firstTabFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(60)
        if (homeState.items.isEmpty()) runCatching { firstTabFocus.requestFocus() }
    }

    val currentKey = "${homeState.activeTab.name}|${homeState.activePartition.rid}|${homeState.activeMineSub.name}|${homeState.refreshNonce}|${settings.isLoggedIn}"

    LaunchedEffect(currentKey) {
        // Preserve already-loaded feed when returning from Player (no unwanted refresh!)
        if (homeState.loadedKey == currentKey && homeState.items.isNotEmpty()) {
            homeState.loading = false
            return@LaunchedEffect
        }
        homeState.loading = true
        homeState.loadingMore = false
        homeState.errorMsg = null
        homeState.items = emptyList()
        homeState.pageNum = 1
        homeState.hasMore = (homeState.activeTab == HomeTab.RECOMMEND || homeState.activeTab == HomeTab.POPULAR || homeState.activeTab == HomeTab.PARTITION)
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
            } else if (homeState.gridState.firstVisibleItemIndex > 0) {
                scope.launch { runCatching { homeState.gridState.scrollToItem(0) } }
            }
        }.onFailure { err ->
            BrioDiagnostics.log("Home", "Load ${homeState.activeTab.name} failed: ${err.message}")
            homeState.items = emptyList()
            homeState.errorMsg = err.message ?: "加载失败"
            homeState.hasMore = false
        }
        homeState.loading = false
    }

    fun triggerLoadMore() {
        val canPage = homeState.activeTab == HomeTab.RECOMMEND || homeState.activeTab == HomeTab.POPULAR || homeState.activeTab == HomeTab.PARTITION
        if (!canPage || !homeState.hasMore || homeState.loading || homeState.loadingMore) return
        homeState.loadingMore = true
        val targetTab = homeState.activeTab
        val targetRid = homeState.activePartition.rid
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
                            // Recommend can occasionally overlap; advance pageNum so next scroll gets fresh items
                            homeState.pageNum = nextPage
                        } else {
                            homeState.hasMore = false
                        }
                    }
                }.onFailure { err ->
                    BrioDiagnostics.log("Home", "LoadMore ${targetTab.name} p=$nextPage failed: ${err.message}")
                }
            } finally {
                homeState.loadingMore = false
            }
        }
    }

    // Near-bottom detector (never depends on loadingMore so LaunchedEffect never self-cancels!)
    val nearBottom by remember {
        derivedStateOf {
            val lastIdx = homeState.gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = homeState.gridState.layoutInfo.totalItemsCount
            total > 0 && lastIdx >= total - 6
        }
    }

    LaunchedEffect(nearBottom, homeState.items.size) {
        if (nearBottom) triggerLoadMore()
    }

    Column(
        Modifier.fillMaxSize().background(p.background).padding(horizontal = 28.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Polished Top Navigation Bar
        Row(
            Modifier.fillMaxWidth()
                .background(p.surface, RoundedCornerShape(16.dp))
                .border(1.dp, p.border, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(10.dp).background(p.pink, CircleShape))
                    Text("Brio", color = p.pink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.width(8.dp))
                HomeTab.values().forEachIndexed { idx, tab ->
                    BrioFocusPill(
                        label = tab.label,
                        active = (homeState.activeTab == tab),
                        modifier = if (idx == 0) Modifier.focusRequester(firstTabFocus) else Modifier
                    ) {
                        if (homeState.activeTab == tab) homeState.refreshNonce++ else homeState.activeTab = tab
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
                        if (homeState.activePartition == part) homeState.refreshNonce++ else homeState.activePartition = part
                    }
                }
            }
        } else if (homeState.activeTab == HomeTab.MINE) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MineSubTab.values().forEach { sub ->
                    BrioFocusPill(sub.label, active = (homeState.activeMineSub == sub)) {
                        if (homeState.activeMineSub == sub) homeState.refreshNonce++ else homeState.activeMineSub = sub
                    }
                }
            }
        }

        // Video Grid with working Infinite Scroll + Manual Load More button
        when {
            homeState.loading && homeState.items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("正在加载 ${homeState.activeTab.label}...", color = p.textSecondary, fontSize = 15.sp)
                }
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
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(homeState.items, key = { i, v -> "${v.bvid}_$i" }, contentType = { _, _ -> "bcard" }) { idx, card ->
                        BrioVideoCardItem(card = card) { onOpenPlayer(homeState.items, idx) }
                    }
                    if (homeState.hasMore) {
                        item(span = { GridItemSpan(4) }) {
                            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                if (homeState.loadingMore) {
                                    Text("正在加载更多视频...", color = p.textSecondary, fontSize = 13.sp)
                                } else {
                                    BrioFocusPill("加载更多视频", active = false) { triggerLoadMore() }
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
private fun BrioVideoCardItem(card: BiliVideoCard, onClick: () -> Unit) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val cardScale by animateFloatAsState(
        targetValue = if (focused) 1.045f else 1.0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "card_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .scale(cardScale)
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
                color = if (focused) p.pink else p.textPrimary,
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
