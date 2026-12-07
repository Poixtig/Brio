package com.poixtig.onda.ui.player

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
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.poixtig.onda.OndaApp
import com.poixtig.onda.data.api.BiliCommentEmote
import com.poixtig.onda.data.api.BiliCommentItem
import com.poixtig.onda.ui.components.formatPubDate
import com.poixtig.onda.ui.components.tvOsGlassSurface
import com.poixtig.onda.ui.theme.LocalOndaPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface CommentRow {
    val rowKey: String
    data class Root(
        val comment: BiliCommentItem,
        val isExpanded: Boolean,
        val isLoadingSub: Boolean
    ) : CommentRow {
        override val rowKey: String = "root_${comment.rpid}"
    }
    data class SubReply(
        val parentRpid: Long,
        val reply: BiliCommentItem,
        val indexInParent: Int
    ) : CommentRow {
        override val rowKey: String = "sub_${parentRpid}_${reply.rpid}_$indexInParent"
    }
    data class LoadMoreSub(
        val parentRpid: Long,
        val loadedCount: Int,
        val totalCount: Int,
        val isLoading: Boolean
    ) : CommentRow {
        override val rowKey: String = "more_$parentRpid"
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaCommentDrawer(
    app: OndaApp,
    aid: Long,
    onDismiss: () -> Unit
) {
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val firstFocus = remember { FocusRequester() }
    val subReplyFocusMap = remember { mutableMapOf<Long, FocusRequester>() }
    var pendingExpandParentRpid by remember { mutableLongStateOf(0L) }
    var pendingExpandPrevCount by remember { mutableIntStateOf(0) }

    var comments by remember { mutableStateOf<List<BiliCommentItem>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    // Expanded sub-replies map: parentRpid -> list of loaded replies
    var expandedReplies by remember { mutableStateOf<Map<Long, List<BiliCommentItem>>>(emptyMap()) }
    var replyPages by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var loadingReplyId by remember { mutableLongStateOf(0L) }

    LaunchedEffect(aid) {
        if (aid <= 0L) { loading = false; err = "暂无评论数据"; return@LaunchedEffect }
        loading = true; err = null; page = 1; hasMore = true
        expandedReplies = emptyMap()
        replyPages = emptyMap()
        app.apiClient.fetchVideoComments(aid, 1)
            .onSuccess { comments = it; if (it.size < 15) hasMore = false }
            .onFailure { err = it.message ?: "评论加载失败"; hasMore = false }
        loading = false
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    // Flatten root comments + expanded sub-replies into 1-by-1 focusable LazyColumn rows!
    val flatRows by remember(comments, expandedReplies, loadingReplyId) {
        derivedStateOf {
            val out = ArrayList<CommentRow>(comments.size + 16)
            for (c in comments) {
                val subs = expandedReplies[c.rpid]
                val isExp = subs != null
                out.add(CommentRow.Root(c, isExpanded = isExp, isLoadingSub = (loadingReplyId == c.rpid && !isExp)))
                if (!subs.isNullOrEmpty()) {
                    subs.forEachIndexed { si, rep ->
                        out.add(CommentRow.SubReply(c.rpid, rep, si))
                    }
                    if (c.replyCount > subs.size) {
                        out.add(CommentRow.LoadMoreSub(c.rpid, subs.size, c.replyCount, loadingReplyId == c.rpid))
                    }
                }
            }
            out
        }
    }

    LaunchedEffect(pendingExpandParentRpid, expandedReplies, loadingReplyId, flatRows.size) {
        val parentId = pendingExpandParentRpid
        if (parentId == 0L || loadingReplyId == parentId) return@LaunchedEffect
        val subs = expandedReplies[parentId].orEmpty()
        if (subs.size > pendingExpandPrevCount) {
            val targetReply = subs[pendingExpandPrevCount]
            val rowIdx = flatRows.indexOfFirst { it is CommentRow.SubReply && it.reply.rpid == targetReply.rpid }
            if (rowIdx >= 0) {
                val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == rowIdx }
                if (!visible) runCatching { listState.animateScrollToItem((rowIdx - 1).coerceAtLeast(0)) }
                delay(50)
                val ok = runCatching { subReplyFocusMap[targetReply.rpid]?.requestFocus() }.isSuccess && subReplyFocusMap[targetReply.rpid] != null
                if (!ok) {
                    delay(70)
                    runCatching { subReplyFocusMap[targetReply.rpid]?.requestFocus() }
                }
            }
        }
        pendingExpandParentRpid = 0L
    }

    val nearBottom by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 5
        }
    }
    LaunchedEffect(nearBottom, page, hasMore, loading) {
        if (nearBottom && hasMore && !loading && !loadingMore && aid > 0L) {
            loadingMore = true
            val next = page + 1
            try {
                delay(200L)
                app.apiClient.fetchVideoComments(aid, next).onSuccess { more ->
                    val seen = comments.map { it.rpid }.toHashSet()
                    val fresh = more.filter { it.rpid !in seen }
                    if (fresh.isNotEmpty()) {
                        comments = comments + fresh
                        page = next
                    } else {
                        hasMore = false
                    }
                }
            } finally {
                loadingMore = false
            }
        }
    }

    fun toggleSubReplies(c: BiliCommentItem) {
        if (c.replyCount <= 0) return
        if (expandedReplies.containsKey(c.rpid)) {
            expandedReplies = expandedReplies - c.rpid
            replyPages = replyPages - c.rpid
        } else if (loadingReplyId != c.rpid) {
            loadingReplyId = c.rpid
            scope.launch {
                val reps = app.apiClient.fetchCommentReplies(aid, c.rpid, 1).getOrDefault(emptyList())
                expandedReplies = expandedReplies + (c.rpid to reps)
                replyPages = replyPages + (c.rpid to 1)
                loadingReplyId = 0L
            }
        }
    }

    fun loadMoreSubReplies(parentRpid: Long) {
        if (loadingReplyId == parentRpid) return
        val curList = expandedReplies[parentRpid].orEmpty()
        val nextP = (replyPages[parentRpid] ?: 1) + 1
        loadingReplyId = parentRpid
        scope.launch {
            val more = app.apiClient.fetchCommentReplies(aid, parentRpid, nextP).getOrDefault(emptyList())
            val seen = curList.map { it.rpid }.toHashSet()
            val fresh = more.filter { it.rpid !in seen }
            if (fresh.isNotEmpty()) {
                expandedReplies = expandedReplies + (parentRpid to (curList + fresh))
                replyPages = replyPages + (parentRpid to nextP)
            }
            loadingReplyId = 0L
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
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.43f)
                .padding(top = 14.dp, bottom = 14.dp, end = 14.dp)
                .tvOsGlassSurface(RoundedCornerShape(24.dp), dark = true)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).background(p.pink, CircleShape))
                    Text("热门评论 (${comments.size})", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Text("上下逐条浏览 · 左键/返回关闭", color = Color(0x99FFFFFF), fontSize = 11.sp)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x1EFFFFFF)))

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("正在加载评论...", color = Color(0xBBFFFFFF), fontSize = 14.sp) }
                !err.isNullOrBlank() && comments.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(err!!, color = Color(0xBBFFFFFF), fontSize = 14.sp) }
                comments.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("暂无评论", color = Color(0xBBFFFFFF), fontSize = 14.sp) }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(
                            items = flatRows,
                            key = { _, row -> row.rowKey },
                            contentType = { _, row ->
                                when (row) {
                                    is CommentRow.Root -> "root"
                                    is CommentRow.SubReply -> "sub"
                                    is CommentRow.LoadMoreSub -> "more"
                                }
                            }
                        ) { idx, row ->
                            when (row) {
                                is CommentRow.Root -> {
                                    val c = row.comment
                                    var focused by remember { mutableStateOf(false) }
                                    val avatarReq = remember(c.avatarUrl) {
                                        ImageRequest.Builder(ctx).data(c.avatarUrl).size(56, 56).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
                                    }
                                    Column(
                                        Modifier.fillMaxWidth()
                                            .let { if (idx == 0) it.focusRequester(firstFocus) else it }
                                            .onFocusChanged { focused = it.isFocused }
                                            .focusable()
                                            .onPreviewKeyEvent { ev ->
                                                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                                    if (c.replyCount > 0) { toggleSubReplies(c); true } else false
                                                } else false
                                            }
                                            .background(if (focused) Color(0x28FFFFFF) else Color(0x12FFFFFF), RoundedCornerShape(12.dp))
                                            .border(if (focused) 1.5.dp else 1.dp, if (focused) p.pink else Color(0x18FFFFFF), RoundedCornerShape(12.dp))
                                            .padding(11.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                            AsyncImage(
                                                model = avatarReq,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(0x22FFFFFF))
                                            )
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(c.uname.ifBlank { "用户" }, color = Color(0xDDFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    if (c.isUpLiked) {
                                                        Box(Modifier.background(p.pink.copy(alpha = 0.25f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)) {
                                                            Text("UP主觉得很赞", color = p.pink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                                OndaEmoteText(text = c.content.trim(), emotes = c.emotes, color = Color.White, fontSize = 13.sp, lineHeight = 18.5.sp)
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                    val meta = remember(c.ctimeSec, c.location) {
                                                        buildString {
                                                            append(formatPubDate(c.ctimeSec))
                                                            if (c.location.isNotBlank()) append(" · ${c.location}")
                                                        }
                                                    }
                                                    Text(meta, color = Color(0x88FFFFFF), fontSize = 10.5.sp)
                                                    Text("♡ ${c.likeCount}", color = Color(0xAAFFFFFF), fontSize = 10.5.sp)
                                                }
                                            }
                                        }
                                        if (c.replyCount > 0) {
                                            val hint = when {
                                                row.isLoadingSub -> "正在展开回复..."
                                                row.isExpanded -> "按确认键收起回复 ▲"
                                                else -> "按确认键展开 ${c.replyCount} 条回复 ▾"
                                            }
                                            Text(hint, color = p.pink, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 38.dp))
                                        }
                                    }
                                }

                                is CommentRow.SubReply -> {
                                    val rep = row.reply
                                    var focused by remember { mutableStateOf(false) }
                                    val subAvatarReq = remember(rep.avatarUrl) {
                                        ImageRequest.Builder(ctx).data(rep.avatarUrl).size(44, 44).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build()
                                    }
                                    Row(
                                        Modifier.fillMaxWidth().padding(start = 24.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        // Subtle vertical thread guide line
                                        Box(
                                            Modifier.padding(top = 6.dp)
                                                .width(2.dp)
                                                .height(34.dp)
                                                .background(if (focused) p.pink else Color(0x2EFFFFFF), RoundedCornerShape(1.dp))
                                        )
                                        val subFocus = remember(rep.rpid) { subReplyFocusMap.getOrPut(rep.rpid) { FocusRequester() } }
                                        Row(
                                            Modifier.weight(1f)
                                                .focusRequester(subFocus)
                                                .onFocusChanged { focused = it.isFocused }
                                                .focusable()
                                                .background(if (focused) Color(0x2AFFFFFF) else Color(0x14FFFFFF), RoundedCornerShape(10.dp))
                                                .border(if (focused) 1.5.dp else 0.8.dp, if (focused) p.pink else Color(0x1CFFFFFF), RoundedCornerShape(10.dp))
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            AsyncImage(
                                                model = subAvatarReq,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(22.dp).clip(CircleShape).background(Color(0x22FFFFFF))
                                            )
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        rep.uname.ifBlank { "用户" },
                                                        color = Color(0xFFE8B4C6),
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    val subMeta = remember(rep.ctimeSec, rep.likeCount) {
                                                        val d = formatPubDate(rep.ctimeSec)
                                                        if (rep.likeCount > 0) "$d · ♡ ${rep.likeCount}" else d
                                                    }
                                                    if (subMeta.isNotBlank()) {
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(subMeta, color = Color(0x80FFFFFF), fontSize = 10.sp, maxLines = 1)
                                                    }
                                                }
                                                OndaEmoteText(
                                                    text = rep.content.trim(),
                                                    emotes = rep.emotes,
                                                    color = Color(0xF2FFFFFF),
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 17.5.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                is CommentRow.LoadMoreSub -> {
                                    var focused by remember { mutableStateOf(false) }
                                    Box(
                                        Modifier.fillMaxWidth().padding(start = 34.dp)
                                            .onFocusChanged { focused = it.isFocused }
                                            .focusable()
                                            .onPreviewKeyEvent { ev ->
                                                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                                    pendingExpandParentRpid = row.parentRpid
                                                    pendingExpandPrevCount = row.loadedCount
                                                    loadMoreSubReplies(row.parentRpid); true
                                                } else false
                                            }
                                            .background(if (focused) p.pink else Color(0x16FFFFFF), RoundedCornerShape(8.dp))
                                            .border(1.dp, if (focused) p.pink else Color(0x24FFFFFF), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val txt = if (row.isLoading) "正在加载更多回复..." else "展开更多回复 (${row.loadedCount}/${row.totalCount}) ▾"
                                        Text(txt, color = if (focused) Color.White else p.pink, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                        if (loadingMore) {
                            item(key = "loading_more_comments", contentType = "footer") {
                                Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                    Text("加载更多评论...", color = Color(0x99FFFFFF), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


private val EmoteTokenRegex = Regex("\\[[^\\[\\]]+\\]")

@Composable
private fun OndaEmoteText(
    text: String,
    emotes: Map<String, BiliCommentEmote>,
    color: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit
) {
    if (emotes.isEmpty() || !text.contains('[')) {
        androidx.compose.material3.Text(
            text = text,
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight
        )
        return
    }
    val ctx = LocalContext.current
    val annotated = remember(text, emotes) {
        buildAnnotatedString {
            var last = 0
            for (m in EmoteTokenRegex.findAll(text)) {
                val tok = m.value
                if (emotes.containsKey(tok)) {
                    if (m.range.first > last) append(text.substring(last, m.range.first))
                    appendInlineContent(tok, tok)
                    last = m.range.last + 1
                }
            }
            if (last < text.length) append(text.substring(last))
        }
    }
    val inlineMap = remember(emotes, ctx) {
        emotes.mapValues { (_, em) ->
            val isLarge = em.size >= 2
            val dimSp = if (isLarge) 38.sp else 19.sp
            val px = if (isLarge) 96 else 48
            InlineTextContent(
                placeholder = Placeholder(
                    width = dimSp,
                    height = dimSp,
                    placeholderVerticalAlign = if (isLarge) PlaceholderVerticalAlign.TextBottom else PlaceholderVerticalAlign.TextCenter
                )
            ) {
                val req = remember(em.url) {
                    ImageRequest.Builder(ctx)
                        .data(em.url)
                        .size(px, px)
                        .bitmapConfig(Bitmap.Config.RGB_565)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(1.dp)
                )
            }
        }
    }
    androidx.compose.material3.Text(
        text = annotated,
        inlineContent = inlineMap,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight
    )
}
