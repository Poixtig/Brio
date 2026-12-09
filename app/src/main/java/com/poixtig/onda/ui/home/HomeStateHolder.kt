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

