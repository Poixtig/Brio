package com.poixtig.brio.ui.pgc

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.poixtig.brio.data.api.BiliPgcSeasonDetail
import com.poixtig.brio.data.api.BiliVideoCard
import com.poixtig.brio.ui.components.BrioFocusPill
import com.poixtig.brio.ui.components.BrioTvLoadingIndicator
import com.poixtig.brio.ui.theme.LocalBrioPalette
import kotlinx.coroutines.delay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BrioPgcDetailScreen(
    app: BrioApp,
    seasonId: Long,
    onPlayQueue: (List<BiliVideoCard>, Int) -> Unit,
    onBack: () -> Unit
) {
    val p = LocalBrioPalette.current
    val ctx = LocalContext.current
    val firstEpFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }

    var detail by remember { mutableStateOf<BiliPgcSeasonDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) { onBack() }

    LaunchedEffect(seasonId) {
        loading = true; err = null
        app.apiClient.fetchPgcSeason(seasonId)
            .onSuccess { detail = it }
            .onFailure { err = it.message ?: "加载番剧/影视详情失败" }
        loading = false
        delay(80)
        if (detail?.episodes?.isNotEmpty() == true) runCatching { firstEpFocus.requestFocus() }
        else runCatching { backFocus.requestFocus() }
    }

    Box(Modifier.fillMaxSize().background(p.background).padding(28.dp)) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { BrioTvLoadingIndicator("正在加载剧集信息...") }
            detail == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(err ?: "未找到剧集信息", color = p.textSecondary, fontSize = 15.sp)
                    BrioFocusPill("返回", active = true, modifier = Modifier.focusRequester(backFocus)) { onBack() }
                }
            }
            else -> {
                val d = detail!!
                val playCards = remember(d) {
                    d.episodes.map { ep ->
                        BiliVideoCard(
                            bvid = ep.bvid.ifBlank { "ep${ep.epId}" },
                            aid = ep.aid,
                            cid = ep.cid,
                            title = "${d.title} 第${ep.title}话 ${ep.longTitle}".trim(),
                            coverUrl = ep.coverUrl.ifBlank { d.coverUrl },
                            authorName = d.title,
                            epId = ep.epId,
                            isPgc = true
                        )
                    }
                }
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(p.surface, RoundedCornerShape(16.dp))
                            .border(1.dp, p.border, RoundedCornerShape(16.dp))
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(ctx).data(d.coverUrl).size(240, 320).bitmapConfig(Bitmap.Config.RGB_565).crossfade(false).build(),
                            contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.width(120.dp).height(160.dp).clip(RoundedCornerShape(10.dp)).background(p.surfaceElevated)
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(d.title, color = p.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                BrioFocusPill("返回", modifier = Modifier.focusRequester(backFocus)) { onBack() }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (d.score.isNotBlank()) Text(d.score, color = p.pink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                if (d.statusText.isNotBlank()) Text(d.statusText, color = p.textSecondary, fontSize = 13.sp)
                                Text("共 ${d.episodes.size} 集", color = p.textSecondary, fontSize = 13.sp)
                            }
                            Text(
                                d.evaluate.ifBlank { "暂无简介" },
                                color = p.textSecondary, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 4, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text("选集播放（点击立即全屏起播）", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(d.episodes) { idx, ep ->
                            val badge = if (ep.badge.isNotBlank()) " [${ep.badge}]" else ""
                            val epLabel = if (ep.longTitle.isNotBlank()) "第${ep.title}话 ${ep.longTitle}$badge" else "第${ep.title}话$badge"
                            BrioFocusPill(
                                label = epLabel,
                                active = (idx == 0),
                                modifier = Modifier.fillMaxWidth().let { if (idx == 0) it.focusRequester(firstEpFocus) else it }
                            ) {
                                onPlayQueue(playCards, idx)
                            }
                        }
                    }
                }
            }
        }
    }
}
