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
import com.poixtig.onda.ui.components.OndaFocusPill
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
        val currentPage: Int,
        val totalPages: Int,
        val totalCount: Int,
        val isLoading: Boolean
    ) : CommentRow {
        override val rowKey: String = "pager_$parentRpid"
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
    var replyTotals by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var loadingReplyId by remember { mutableLongStateOf(0L) }
    var pagePickerRpid by remember { mutableLongStateOf(0L) }
    val pagePickerActiveFocus = remember { FocusRequester() }
    val pageTriggerFocusMap = remember { mutableMapOf<Long, FocusRequester>() }

    LaunchedEffect(aid) {
        if (aid <= 0L) { loading = false; err = "暂无评论数据"; return@LaunchedEffect }
        loading = true; err = null; page = 1; hasMore = true
        expandedReplies = emptyMap()
        replyPages = emptyMap()
        replyTotals = emptyMap()
        pagePickerRpid = 0L
        app.apiClient.fetchVideoComments(aid, 1)
            .onSuccess { comments = it; if (it.size < 15) hasMore = false }
            .onFailure { err = it.message ?: "评论加载失败"; hasMore = false }
        loading = false
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }

    // Flatten root comments + expanded sub-replies into 1-by-1 focusable LazyColumn rows!
    val flatRows by remember(comments, expandedReplies, replyPages, replyTotals, loadingReplyId) {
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
                    val total = maxOf(c.replyCount, replyTotals[c.rpid] ?: subs.size)
                    val totalPages = ((total + 9) / 10).coerceAtLeast(1)
                    val curPage = (replyPages[c.rpid] ?: 1).coerceIn(1, totalPages)
                    out.add(CommentRow.LoadMoreSub(c.rpid, curPage, totalPages, total, loadingReplyId == c.rpid))
                }
            }
            out
        }
    }

    LaunchedEffect(pendingExpandParentRpid, expandedReplies, loadingReplyId, flatRows.size) {
        val parentId = pendingExpandParentRpid
        if (parentId == 0L || loadingReplyId == parentId) return@LaunchedEffect
        val subs = expandedReplies[parentId].orEmpty()
        if (subs.isNotEmpty()) {
            val targetReply = subs.first()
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

    fun loadSubReplyPage(parentRpid: Long, targetPage: Int, focusFirst: Boolean = true) {
        if (loadingReplyId == parentRpid) return
        val safePage = targetPage.coerceAtLeast(1)
        loadingReplyId = parentRpid
        if (focusFirst) {
            pendingExpandParentRpid = parentRpid
            pendingExpandPrevCount = 0
        }
        scope.launch {
            app.apiClient.fetchCommentRepliesPaged(aid, parentRpid, safePage).onSuccess { (reps, totalCnt) ->
                if (reps.isEmpty() && safePage > 1) {
                    // Bilibili ghost last page (deleted/folded replies counted in total): clamp max pages without blanking current view!
                    replyTotals = replyTotals + (parentRpid to ((safePage - 1) * 10))
                } else {
                    expandedReplies = expandedReplies + (parentRpid to reps)
                    replyPages = replyPages + (parentRpid to safePage)
                    if (totalCnt > 0) replyTotals = replyTotals + (parentRpid to totalCnt)
                }
            }
            loadingReplyId = 0L
        }
    }

    fun collapseSubReplies(parentRpid: Long) {
        expandedReplies = expandedReplies - parentRpid
        replyPages = replyPages - parentRpid
        replyTotals = replyTotals - parentRpid
        if (pagePickerRpid == parentRpid) pagePickerRpid = 0L
    }

    fun toggleSubReplies(c: BiliCommentItem) {
        if (c.replyCount <= 0) return
        if (expandedReplies.containsKey(c.rpid)) {
            collapseSubReplies(c.rpid)
        } else {
            loadSubReplyPage(c.rpid, 1, focusFirst = true)
        }
    }

    Box(
        Modifier.fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (pagePickerRpid != 0L) {
                        val backRpid = pagePickerRpid
                        pagePickerRpid = 0L
                        scope.launch { delay(50); runCatching { pageTriggerFocusMap[backRpid]?.requestFocus() } }
                        true
                    } else {
                        onDismiss(); true
                    }
                } else if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT && pagePickerRpid == 0L) {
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
                                    val triggerReq = remember(row.parentRpid) { pageTriggerFocusMap.getOrPut(row.parentRpid) { FocusRequester() } }
                                    Row(
                                        Modifier.fillMaxWidth().padding(start = 34.dp, top = 2.dp, bottom = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (row.isLoading) {
                                            Text("正在翻页加载...", color = p.pink, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                        } else {
                                            if (row.currentPage > 1) {
                                                OndaFocusPill("‹ 上页") {
                                                    loadSubReplyPage(row.parentRpid, row.currentPage - 1, focusFirst = true)
                                                }
                                            }
                                            if (row.totalPages >= 3) {
                                                OndaFocusPill(
                                                    "${row.currentPage}/${row.totalPages} ▾",
                                                    active = true,
                                                    modifier = Modifier.focusRequester(triggerReq)
                                                ) {
                                                    pagePickerRpid = row.parentRpid
                                                }
                                            } else if (row.totalPages == 2) {
                                                Text(
                                                    "第 ${row.currentPage}/2 页",
                                                    color = Color(0xAAFFFFFF),
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(horizontal = 4.dp)
                                                )
                                            }
                                            if (row.currentPage < row.totalPages) {
                                                OndaFocusPill("下页 ›") {
                                                    loadSubReplyPage(row.parentRpid, row.currentPage + 1, focusFirst = true)
                                                }
                                            }
                                            OndaFocusPill("收起") {
                                                collapseSubReplies(row.parentRpid)
                                            }
                                        }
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

        // Progressive-disclosure Apple tvOS Frosted-Glass Sub-Reply Page Picker Modal
        if (pagePickerRpid != 0L) {
            val targetRpid = pagePickerRpid
            val total = maxOf(
                comments.firstOrNull { it.rpid == targetRpid }?.replyCount ?: 0,
                replyTotals[targetRpid] ?: 10
            )
            val totalPages = ((total + 9) / 10).coerceAtLeast(1)
            val curPage = (replyPages[targetRpid] ?: 1).coerceIn(1, totalPages)
            LaunchedEffect(targetRpid) {
                delay(60)
                runCatching { pagePickerActiveFocus.requestFocus() }
            }
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.43f)
                    .padding(14.dp)
                    .background(Color(0x88000000), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier
                        .fillMaxWidth(0.88f)
                        .heightIn(max = 420.dp)
                        .tvOsGlassSurface(RoundedCornerShape(22.dp), dark = true)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("选择二级评论页码 (共 $totalPages 页)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("返回取消", color = Color(0x99FFFFFF), fontSize = 11.sp)
                    }
                    var windowAnchor by remember(targetRpid, curPage) { mutableIntStateOf(curPage) }
                    val winStart = (windowAnchor - 4).coerceIn(1, (totalPages - 9).coerceAtLeast(1))
                    val winEnd = (winStart + 9).coerceAtMost(totalPages)
                    val pageRows = remember(winStart, winEnd) { (winStart..winEnd).chunked(5) }
                    if (totalPages > 10) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OndaFocusPill("首页", modifier = Modifier.weight(1f)) {
                                pagePickerRpid = 0L; loadSubReplyPage(targetRpid, 1, focusFirst = true)
                            }
                            OndaFocusPill("-5页", modifier = Modifier.weight(1f)) {
                                windowAnchor = (windowAnchor - 5).coerceAtLeast(1)
                            }
                            OndaFocusPill("+5页", modifier = Modifier.weight(1f)) {
                                windowAnchor = (windowAnchor + 5).coerceAtMost(totalPages)
                            }
                            OndaFocusPill("末页", modifier = Modifier.weight(1f)) {
                                pagePickerRpid = 0L; loadSubReplyPage(targetRpid, totalPages, focusFirst = true)
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pageRows.forEach { rowPages ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowPages.forEach { pg ->
                                    val isCur = (pg == curPage)
                                    val isFocusTarget = isCur || (curPage !in winStart..winEnd && pg == winStart)
                                    OndaFocusPill(
                                        "$pg",
                                        active = isCur,
                                        modifier = Modifier.weight(1f).then(if (isFocusTarget) Modifier.focusRequester(pagePickerActiveFocus) else Modifier)
                                    ) {
                                        pagePickerRpid = 0L
                                        loadSubReplyPage(targetRpid, pg, focusFirst = true)
                                    }
                                }
                                repeat(5 - rowPages.size) {
                                    Spacer(Modifier.weight(1f))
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
