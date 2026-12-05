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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import com.poixtig.brio.ui.components.BrioFocusPill
import com.poixtig.brio.diag.BrioDiagnostics
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) {
    RECOMMEND("推荐"), POPULAR("热门"), DYNAMIC("动态"), PARTITION("分区"), MINE("我的")
}

enum class MineSubTab(val label: String) {
    HISTORY("观看历史"), WATCH_LATER("稍后再看"), FAV("默认收藏夹")
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioHomeScreen(
    app: BrioApp,
    settings: BrioSettings,
    hasUpdate: Boolean,
    onOpenPlayer: (List<BiliVideoCard>, Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalBrioPalette.current
    val scope = rememberCoroutineScope()
    val firstTabFocus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()

    var activeTab by remember { mutableStateOf(HomeTab.RECOMMEND) }
    var activePartition by remember { mutableStateOf(BiliPartition.ANIME) }
    var activeMineSub by remember { mutableStateOf(MineSubTab.HISTORY) }
    var refreshNonce by remember { mutableIntStateOf(1) }
    var pageNum by remember { mutableIntStateOf(1) }
    var items by remember { mutableStateOf<List<BiliVideoCard>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { delay(60); runCatching { firstTabFocus.requestFocus() } }

    LaunchedEffect(activeTab, activePartition, activeMineSub, refreshNonce, settings.isLoggedIn) {
        loading = true
        loadingMore = false
        errorMsg = null
        items = emptyList()
        pageNum = 1
        hasMore = (activeTab == HomeTab.RECOMMEND || activeTab == HomeTab.POPULAR || activeTab == HomeTab.PARTITION)
        val res = when (activeTab) {
            HomeTab.RECOMMEND -> app.apiClient.fetchRecommend(refreshNonce)
            HomeTab.POPULAR -> app.apiClient.fetchPopular(1)
            HomeTab.DYNAMIC -> app.apiClient.fetchDynamic()
            HomeTab.PARTITION -> app.apiClient.fetchPartition(activePartition.rid, 1)
            HomeTab.MINE -> when (activeMineSub) {
                MineSubTab.HISTORY -> app.apiClient.fetchHistory()
                MineSubTab.WATCH_LATER -> app.apiClient.fetchWatchLater()
                MineSubTab.FAV -> app.apiClient.fetchDefaultFavorites()
            }
        }
        res.onSuccess { list ->
            items = list
            if (list.isEmpty()) {
                errorMsg = "暂无内容"
                hasMore = false
            } else if (gridState.firstVisibleItemIndex > 0) {
                scope.launch { runCatching { gridState.scrollToItem(0) } }
            }
        }.onFailure { err ->
            BrioDiagnostics.log("Home", "Load ${activeTab.name} failed: ${err.message}")
            items = emptyList()
            errorMsg = err.message ?: "加载失败"
            hasMore = false
        }
        loading = false
    }

    // Infinite scroll trigger when user focuses near the bottom rows
    val shouldLoadMore by remember {
        derivedStateOf {
            val canPage = activeTab == HomeTab.RECOMMEND || activeTab == HomeTab.POPULAR || activeTab == HomeTab.PARTITION
            val lastIdx = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            canPage && hasMore && !loading && !loadingMore && total > 0 && lastIdx >= total - 8
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (!shouldLoadMore) return@LaunchedEffect
        loadingMore = true
        val nextPage = pageNum + 1
        val res = when (activeTab) {
            HomeTab.RECOMMEND -> app.apiClient.fetchRecommend(refreshNonce + nextPage)
            HomeTab.POPULAR -> app.apiClient.fetchPopular(nextPage)
            HomeTab.PARTITION -> app.apiClient.fetchPartition(activePartition.rid, nextPage)
            else -> Result.success(emptyList())
        }
        res.onSuccess { more ->
            if (more.isEmpty()) {
                hasMore = false
            } else {
                val seen = items.map { it.bvid }.toHashSet()
                val fresh = more.filter { it.bvid !in seen }
                if (fresh.isNotEmpty()) {
                    items = items + fresh
                    pageNum = nextPage
                } else {
                    hasMore = false
                }
            }
        }
        loadingMore = false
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
                        active = (activeTab == tab),
                        modifier = if (idx == 0) Modifier.focusRequester(firstTabFocus) else Modifier
                    ) {
                        if (activeTab == tab) refreshNonce++ else activeTab = tab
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
        if (activeTab == HomeTab.PARTITION) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BiliPartition.values().size) { i ->
                    val part = BiliPartition.values()[i]
                    BrioFocusPill(part.label, active = (activePartition == part)) {
                        if (activePartition == part) refreshNonce++ else activePartition = part
                    }
                }
            }
        } else if (activeTab == HomeTab.MINE) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MineSubTab.values().forEach { sub ->
                    BrioFocusPill(sub.label, active = (activeMineSub == sub)) {
                        if (activeMineSub == sub) refreshNonce++ else activeMineSub = sub
                    }
                }
            }
        }

        // Video Grid with Infinite Scroll
        when {
            loading && items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("正在加载 ${activeTab.label}...", color = p.textSecondary, fontSize = 15.sp)
                }
            }
            !errorMsg.isNullOrBlank() && items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(errorMsg!!, color = p.textSecondary, fontSize = 15.sp)
                        BrioFocusPill("重试", active = true) { refreshNonce++ }
                    }
                }
            }
            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(items, key = { i, v -> "${v.bvid}_$i" }, contentType = { _, _ -> "bcard" }) { idx, card ->
                        BrioVideoCardItem(card = card) { onOpenPlayer(items, idx) }
                    }
                    if (loadingMore) {
                        item(span = { GridItemSpan(4) }) {
                            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text("正在加载更多视频...", color = p.textSecondary, fontSize = 13.sp)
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
            // Bottom gradient scrim for crisp play/danmaku/duration badges
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
            )
            Row(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val stats = buildString {
                    if (card.viewCount > 0L) append("▶ ${formatCount(card.viewCount)}")
                    if (card.danmakuCount > 0L) {
                        if (isNotEmpty()) append("  ")
                        append("弹 ${formatCount(card.danmakuCount)}")
                    }
                }
                Text(stats, color = Color.White, fontSize = 10.sp, maxLines = 1)
                if (card.durationSec > 0L) {
                    Text(
                        "%02d:%02d".format(card.durationSec / 60L, card.durationSec % 60L),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        Text(
            card.title,
            color = p.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 17.sp,
            modifier = Modifier.height(34.dp).padding(horizontal = 2.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                Modifier.background(p.pink.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text("UP", color = p.pink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                card.authorName,
                color = p.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun formatCount(n: Long): String = when {
    n >= 100_000_000L -> String.format("%.1f亿", n / 100_000_000.0)
    n >= 10_000L -> String.format("%.1f万", n / 10_000.0)
    else -> n.toString()
}
