package com.poixtig.brio.ui.player

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.poixtig.brio.data.api.BiliCommentItem
import com.poixtig.brio.ui.components.BrioFocusPill
import com.poixtig.brio.ui.components.formatPubDate
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioCommentDrawer(
    app: BrioApp,
    aid: Long,
    onDismiss: () -> Unit
) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val firstFocus = remember { FocusRequester() }

    var comments by remember { mutableStateOf<List<BiliCommentItem>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }
    var expandedReplies by remember { mutableStateOf<Map<Long, List<BiliCommentItem>>>(emptyMap()) }
    var loadingReplyId by remember { mutableLongStateOf(0L) }

    LaunchedEffect(aid) {
        if (aid <= 0L) { loading = false; err = "暂无评论数据"; return@LaunchedEffect }
        loading = true; err = null; page = 1; hasMore = true
        app.apiClient.fetchVideoComments(aid, 1)
            .onSuccess { comments = it; if (it.size < 15) hasMore = false }
            .onFailure { err = it.message ?: "评论加载失败"; hasMore = false }
        loading = false
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    val nearBottom by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 4
        }
    }
    LaunchedEffect(nearBottom, comments.size) {
        if (nearBottom && hasMore && !loading && !loadingMore && aid > 0L) {
            loadingMore = true
            val next = page + 1
            try {
                app.apiClient.fetchVideoComments(aid, next).onSuccess { more ->
                    val seen = comments.map { it.rpid }.toHashSet()
                    val fresh = more.filter { it.rpid !in seen }
                    if (fresh.isNotEmpty()) { comments = comments + fresh; page = next } else hasMore = false
                }
            } finally { loadingMore = false }
        }
    }

    Box(
        Modifier.fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT)) {
                    onDismiss(); true
                } else false
            }
    ) {
        Column(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.42f)
                .background(Color(0xEE12141A)).border(1.dp, Color(0x24FFFFFF))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).background(p.pink, CircleShape))
                    Text("热门评论 (${comments.size})", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Text("左键 / 返回关闭", color = Color(0x99FFFFFF), fontSize = 11.sp)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x1EFFFFFF)))

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("正在加载评论...", color = Color(0xBBFFFFFF), fontSize = 14.sp) }
                !err.isNullOrBlank() && comments.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(err!!, color = Color(0xBBFFFFFF), fontSize = 14.sp) }
                comments.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("暂无评论", color = Color(0xBBFFFFFF), fontSize = 14.sp) }
                else -> {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                        itemsIndexed(comments, key = { i, c -> "${c.rpid}_$i" }) { idx, c ->
                            var focused by remember { mutableStateOf(false) }
                            val subList = expandedReplies[c.rpid]
                            Column(
                                Modifier.fillMaxWidth()
                                    .let { if (idx == 0) it.focusRequester(firstFocus) else it }
                                    .onFocusChanged { focused = it.isFocused }
                                    .focusable()
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                            if (c.replyCount > 0) {
                                                if (subList != null) {
                                                    expandedReplies = expandedReplies - c.rpid
                                                } else if (loadingReplyId != c.rpid) {
                                                    loadingReplyId = c.rpid
                                                    scope.launch {
                                                        val reps = app.apiClient.fetchCommentReplies(aid, c.rpid, 1).getOrDefault(emptyList())
                                                        expandedReplies = expandedReplies + (c.rpid to reps)
                                                        loadingReplyId = 0L
                                                    }
                                                }
                                                true
                                            } else false
                                        } else false
                                    }
                                    .background(if (focused) Color(0x28FFFFFF) else Color(0x12FFFFFF), RoundedCornerShape(12.dp))
                                    .border(if (focused) 1.5.dp else 1.dp, if (focused) p.pink else Color(0x18FFFFFF), RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(c.avatarUrl).size(56, 56).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build(),
                                        contentDescription = null, contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(0x22FFFFFF))
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(c.uname.ifBlank { "用户" }, color = Color(0xCCFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (c.isUpLiked) {
                                                Box(Modifier.background(p.pink.copy(alpha = 0.25f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)) {
                                                    Text("UP主觉得很赞", color = p.pink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        Text(c.content, color = Color.White, fontSize = 13.5.sp, lineHeight = 19.sp)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            val meta = buildString {
                                                append(formatPubDate(c.ctimeSec))
                                                if (c.location.isNotBlank()) append(" · ${c.location}")
                                            }
                                            Text(meta, color = Color(0x88FFFFFF), fontSize = 10.5.sp)
                                            Text("♡ ${c.likeCount}", color = Color(0xAAFFFFFF), fontSize = 10.5.sp)
                                        }
                                    }
                                }
                                if (c.replyCount > 0) {
                                    val hint = when {
                                        loadingReplyId == c.rpid -> "正在展开回复..."
                                        subList != null -> "收起回复 ▲"
                                        else -> "按确认键展开 ${c.replyCount} 条回复 ▾"
                                    }
                                    Text(hint, color = p.pink, fontSize = 11.sp, modifier = Modifier.padding(start = 38.dp))
                                }
                                if (!subList.isNullOrEmpty()) {
                                    Column(
                                        Modifier.fillMaxWidth().padding(start = 38.dp)
                                            .background(Color(0x16FFFFFF), RoundedCornerShape(8.dp)).padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        subList.forEach { rep ->
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(rep.uname, color = Color(0xBBFFFFFF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                Text(rep.content, color = Color(0xEEFFFFFF), fontSize = 12.sp, lineHeight = 17.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (loadingMore) {
                            item { Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) { Text("加载更多评论...", color = Color(0x99FFFFFF), fontSize = 12.sp) } }
                        }
                    }
                }
            }
        }
    }
}
