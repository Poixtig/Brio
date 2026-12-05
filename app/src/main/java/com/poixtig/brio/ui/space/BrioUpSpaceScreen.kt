package com.poixtig.brio.ui.space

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
import com.poixtig.brio.data.api.BiliUpProfile
import com.poixtig.brio.data.api.BiliVideoCard
import com.poixtig.brio.ui.components.BrioFocusPill
import com.poixtig.brio.ui.components.BrioSkeletonGrid
import com.poixtig.brio.ui.components.formatPubDate
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioUpSpaceScreen(
    app: BrioApp,
    mid: Long,
    initialName: String,
    onOpenPlayer: (List<BiliVideoCard>, Int) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val backFocus = remember { FocusRequester() }
    val firstCardFocus = remember { FocusRequester() }

    var profile by remember { mutableStateOf<BiliUpProfile?>(null) }
    var videos by remember { mutableStateOf<List<BiliVideoCard>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) { onBack() }

    LaunchedEffect(mid) {
        loading = true; err = null; page = 1; hasMore = true
        launch { profile = app.apiClient.fetchUpProfile(mid).getOrNull() }
        app.apiClient.fetchUpVideos(mid, 1)
            .onSuccess {
                videos = it
                if (it.size < 20) hasMore = false
                if (it.isEmpty()) err = "该 UP 主暂无公开投稿"
            }
            .onFailure { err = it.message ?: "加载投稿失败"; hasMore = false }
        loading = false
        delay(80)
        if (videos.isNotEmpty()) runCatching { firstCardFocus.requestFocus() } else runCatching { backFocus.requestFocus() }
    }

    fun loadMore() {
        if (loading || loadingMore || !hasMore) return
        loadingMore = true
        val next = page + 1
        scope.launch {
            try {
                app.apiClient.fetchUpVideos(mid, next).onSuccess { more ->
                    val seen = videos.map { it.bvid }.toHashSet()
                    val fresh = more.filter { it.bvid !in seen }
                    if (fresh.isNotEmpty()) { videos = videos + fresh; page = next } else hasMore = false
                }
            } finally {
                loadingMore = false
            }
        }
    }

    val nearBottom by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 8
        }
    }
    LaunchedEffect(nearBottom, videos.size) { if (nearBottom) loadMore() }

    Column(
        Modifier.fillMaxSize().background(p.background).padding(horizontal = 28.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // UP Header Card
        Row(
            Modifier.fillMaxWidth()
                .background(p.surface, RoundedCornerShape(16.dp))
                .border(1.dp, p.border, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(profile?.faceUrl.orEmpty()).size(128, 128).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp).clip(CircleShape).background(p.surfaceElevated).border(2.dp, p.pink, CircleShape)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(profile?.name ?: initialName.ifBlank { "UP 主空间" }, color = p.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    profile?.let {
                        Text("粉丝 ${formatUpStat(it.fansCount)}", color = p.pink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("投稿 ${it.archiveCount}", color = p.textSecondary, fontSize = 12.sp)
                    }
                }
                Text(
                    profile?.sign?.ifBlank { "这个 UP 主还没有填写签名" } ?: "正在加载 UP 主简介...",
                    color = p.textSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            BrioFocusPill("返回", modifier = Modifier.focusRequester(backFocus)) { onBack() }
        }

        when {
            loading && videos.isEmpty() -> BrioSkeletonGrid()
            !err.isNullOrBlank() && videos.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(err!!, color = p.textSecondary, fontSize = 15.sp) }
            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(videos, key = { i, v -> "${v.bvid}_$i" }) { idx, card ->
                        var f by remember { mutableStateOf(false) }
                        val sc by animateFloatAsState(if (f) 1.045f else 1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium), label = "up_sc")
                        Column(
                            Modifier.fillMaxWidth()
                                .scale(sc)
                                .shadow(if (f) 12.dp else 2.dp, RoundedCornerShape(12.dp))
                                .let { if (idx == 0) it.focusRequester(firstCardFocus) else it }
                                .onFocusChanged { f = it.isFocused }
                                .focusable()
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                        onOpenPlayer(videos, idx); true
                                    } else false
                                }
                                .background(p.surface, RoundedCornerShape(12.dp))
                                .border(if (f) 2.5.dp else 1.dp, if (f) p.pink else p.border, RoundedCornerShape(12.dp))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(card.coverUrl).size(360, 225).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build(),
                                contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(8.dp))
                            )
                            Text(card.title, color = if (f) p.pink else p.textPrimary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp, modifier = Modifier.height(32.dp))
                            val pt = formatPubDate(card.pubDate)
                            Text("▶ ${formatUpStat(card.viewCount)}${if (pt.isNotBlank()) " · $pt" else ""}", color = p.textSecondary, fontSize = 10.sp)
                        }
                    }
                    if (hasMore) {
                        item(span = { GridItemSpan(4) }) {
                            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                if (loadingMore) Text("正在加载更多投稿...", color = p.pink, fontSize = 13.sp)
                                else BrioFocusPill("加载更多投稿") { loadMore() }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatUpStat(v: Long): String = when {
    v >= 100_000_000L -> "%.1f亿".format(v / 100_000_000.0)
    v >= 10_000L -> "%.1f万".format(v / 10_000.0)
    else -> v.toString()
}
