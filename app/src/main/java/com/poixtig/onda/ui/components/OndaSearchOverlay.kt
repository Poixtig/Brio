package com.poixtig.onda.ui.components

import com.poixtig.onda.data.api.*

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.poixtig.onda.OndaApp
import com.poixtig.onda.BuildConfig
import androidx.compose.ui.focus.focusProperties
import com.poixtig.onda.data.api.BiliPgcSearchItem
import com.poixtig.onda.data.api.BiliUserSearchItem
import com.poixtig.onda.data.api.BiliVideoCard
import com.poixtig.onda.data.prefs.AspectMode
import com.poixtig.onda.data.api.QrPollStatus
import com.poixtig.onda.data.prefs.OndaSettings
import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import com.poixtig.onda.data.prefs.CodecPref
import com.poixtig.onda.data.prefs.DnsMode
import com.poixtig.onda.data.prefs.QualityPref
import com.poixtig.onda.data.prefs.ThemeMode
import com.poixtig.onda.diag.OndaDiagnostics
import com.poixtig.onda.ui.theme.LocalOndaPalette
import com.poixtig.onda.update.OndaUpdateInfo
import com.poixtig.onda.update.OndaUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class SearchFilterTab(val label: String) {
    VIDEO("综合"),
    BANGUMI("番剧"),
    CINEMA("影视"),
    USER("用户"),
    LIVE("直播")
}

enum class SearchSortOrder(val label: String, val apiOrder: String) {
    DEFAULT("综合排序", "totalrank"),
    PUBDATE("新发布", "pubdate"),
    CLICK("播放多", "click"),
    DM("弹幕多", "dm")
}


private val T9_PINYIN_SYLLABLES = listOf(
    "a","ai","an","ang","ao","ba","bai","ban","bang","bao","bei","ben","beng","bi","bian","biao","bie","bin","bing","bo","bu",
    "ca","cai","can","cang","cao","ce","cen","ceng","cha","chai","chan","chang","chao","che","chen","cheng","chi","chong","chou","chu","chua","chuai","chuan","chuang","chui","chun","chuo","ci","cong","cou","cu","cuan","cui","cun","cuo",
    "da","dai","dan","dang","dao","de","dei","den","deng","di","dia","dian","diao","die","ding","diu","dong","dou","du","duan","dui","dun","duo",
    "e","ei","en","eng","er","fa","fan","fang","fei","fen","feng","fo","fou","fu",
    "ga","gai","gan","gang","gao","ge","gei","gen","geng","gong","gou","gu","gua","guai","guan","guang","gui","gun","guo",
    "ha","hai","han","hang","hao","he","hei","hen","heng","hong","hou","hu","hua","huai","huan","huang","hui","hun","huo",
    "ji","jia","jian","jiang","jiao","jie","jin","jing","jiong","jiu","ju","juan","jue","jun",
    "ka","kai","kan","kang","kao","ke","ken","keng","kong","kou","ku","kua","kuai","kuan","kuang","kui","kun","kuo",
    "la","lai","lan","lang","lao","le","lei","leng","li","lia","lian","liang","liao","lie","lin","ling","liu","lo","long","lou","lu","luan","lun","luo","lv","lve",
    "ma","mai","man","mang","mao","me","mei","men","meng","mi","mian","miao","mie","min","ming","miu","mo","mou","mu",
    "na","nai","nan","nang","nao","ne","nei","nen","neng","ni","nian","niang","niao","nie","nin","ning","niu","nong","nou","nu","nuan","nuo","nv","nve",
    "o","ou","pa","pai","pan","pang","pao","pei","pen","peng","pi","pian","piao","pie","pin","ping","po","pou","pu",
    "qi","qia","qian","qiang","qiao","qie","qin","qing","qiong","qiu","qu","quan","que","qun",
    "ran","rang","rao","re","ren","reng","ri","rong","rou","ru","rua","ruan","rui","run","ruo",
    "sa","sai","san","sang","sao","se","sen","seng","sha","shai","shan","shang","shao","she","shei","shen","sheng","shi","shou","shu","shua","shuai","shuan","shuang","shui","shun","shuo","si","song","sou","su","suan","sui","sun","suo",
    "ta","tai","tan","tang","tao","te","tei","teng","ti","tian","tiao","tie","ting","tong","tou","tu","tuan","tui","tun","tuo",
    "wa","wai","wan","wang","wei","wen","weng","wo","wu",
    "xi","xia","xian","xiang","xiao","xie","xin","xing","xiong","xiu","xu","xuan","xue","xun",
    "ya","yan","yang","yao","ye","yi","yin","ying","yo","yong","you","yu","yuan","yue","yun",
    "za","zai","zan","zang","zao","ze","zei","zen","zeng","zha","zhai","zhan","zhang","zhao","zhe","zhei","zhen","zheng","zhi","zhong","zhou","zhu","zhua","zhuai","zhuan","zhuang","zhui","zhun","zhuo","zi","zong","zou","zu","zuan","zui","zun","zuo"
)

private fun charToT9Digit(c: Char): Char = when (c.lowercaseChar()) {
    'a','b','c' -> '2'
    'd','e','f' -> '3'
    'g','h','i' -> '4'
    'j','k','l' -> '5'
    'm','n','o' -> '6'
    'p','q','r','s' -> '7'
    't','u','v' -> '8'
    'w','x','y','z' -> '9'
    else -> c
}

private val T9_SYLLABLE_CODES: Map<String, List<String>> by lazy {
    T9_PINYIN_SYLLABLES.groupBy { syl -> syl.map(::charToT9Digit).joinToString("") }
}

internal fun decodeT9PinyinCandidates(digits: String, limit: Int = 5): List<String> {
    if (digits.isBlank() || digits.any { it !in '2'..'9' }) return emptyList()
    val results = LinkedHashSet<String>()
    fun dfs(pos: Int, acc: String) {
        if (results.size >= limit * 3) return
        if (pos == digits.length) {
            results.add(acc)
            return
        }
        val maxLen = minOf(6, digits.length - pos)
        for (len in maxLen downTo 1) {
            val sub = digits.substring(pos, pos + len)
            val exact = T9_SYLLABLE_CODES[sub]
            if (exact != null) {
                for (syl in exact.take(2)) {
                    dfs(pos + len, acc + syl)
                }
            }
        }
        // Prefix match at the tail so partial typing (e.g. "fa" -> "32") still yields live suggestions
        if (results.isEmpty() && pos < digits.length) {
            val rem = digits.substring(pos)
            val prefMatches = T9_PINYIN_SYLLABLES.filter { syl ->
                val code = syl.map(::charToT9Digit).joinToString("")
                code.startsWith(rem)
            }.take(3)
            if (prefMatches.isNotEmpty()) {
                for (m in prefMatches) results.add(acc + m.take(rem.length))
            } else if (acc.isNotEmpty()) {
                val fallback = digits.substring(pos).map { d ->
                    when (d) { '2'->'a';'3'->'d';'4'->'g';'5'->'j';'6'->'m';'7'->'p';'8'->'t';else->'w' }
                }.joinToString("")
                results.add(acc + fallback)
            }
        }
    }
    dfs(0, "")
    return results.take(limit)
}

@Stable
class OndaSearchState {
    var query by mutableStateOf("")
    var showResultScreen by mutableStateOf(false)
    var filterTab by mutableStateOf(SearchFilterTab.VIDEO)
    var sortOrder by mutableStateOf(SearchSortOrder.DEFAULT)
    var activeSearchKw by mutableStateOf("")
    var videoResults by mutableStateOf<List<BiliVideoCard>>(emptyList())
    var pgcResults by mutableStateOf<List<BiliPgcSearchItem>>(emptyList())
    var userResults by mutableStateOf<List<BiliUserSearchItem>>(emptyList())
    var liveResults by mutableStateOf<List<BiliVideoCard>>(emptyList())
    var searchPage by mutableIntStateOf(1)
    var searchHasMore by mutableStateOf(true)
    var lastClickedIndex by mutableIntStateOf(-1)
    val gridState = androidx.compose.foundation.lazy.grid.LazyGridState()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaSearchOverlay(
    app: OndaApp,
    searchState: OndaSearchState = remember { OndaSearchState() },
    onPlayQueue: (List<BiliVideoCard>, Int) -> Unit,
    onOpenPgc: (Long) -> Unit,
    onOpenUpSpace: (Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    val view = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val settings by app.preferences.settings.collectAsState()

    val searchBtnFocus = remember { FocusRequester() }
    val imeFieldFocus = remember { FocusRequester() }
    val firstResultFocus = remember { FocusRequester() }
    val firstSuggestFocus = remember { FocusRequester() }
    val firstHotFocus = remember { FocusRequester() }
    val resultTabRequesters = remember { SearchFilterTab.values().map { FocusRequester() } }
    val searchGridState = searchState.gridState
    val resultCardFocusMap = remember { mutableMapOf<Int, FocusRequester>() }

    var query by remember(searchState) { mutableStateOf(searchState.query) }
    var showResultScreen by remember(searchState) { mutableStateOf(searchState.showResultScreen) }
    var filterTab by remember(searchState) { mutableStateOf(searchState.filterTab) }
    var sortOrder by remember(searchState) { mutableStateOf(searchState.sortOrder) }
    var imeMode by remember { mutableStateOf(false) }
    var useNineKey by remember { mutableStateOf(true) }
    var t9Digits by remember { mutableStateOf("") }
    var pinyinBuffer by remember { mutableStateOf("") }
    var hotWords by remember { mutableStateOf<List<String>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    var videoResults by remember(searchState) { mutableStateOf(searchState.videoResults) }
    var pgcResults by remember(searchState) { mutableStateOf(searchState.pgcResults) }
    var userResults by remember(searchState) { mutableStateOf(searchState.userResults) }
    var liveResults by remember(searchState) { mutableStateOf(searchState.liveResults) }

    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var searchPage by remember(searchState) { mutableIntStateOf(searchState.searchPage) }
    var searchHasMore by remember(searchState) { mutableStateOf(searchState.searchHasMore) }
    var activeSearchKw by remember(searchState) { mutableStateOf(searchState.activeSearchKw) }

    LaunchedEffect(query, showResultScreen, filterTab, sortOrder, activeSearchKw, videoResults, pgcResults, userResults, liveResults, searchPage, searchHasMore) {
        searchState.query = query
        searchState.showResultScreen = showResultScreen
        searchState.filterTab = filterTab
        searchState.sortOrder = sortOrder
        searchState.activeSearchKw = activeSearchKw
        searchState.videoResults = videoResults
        searchState.pgcResults = pgcResults
        searchState.userResults = userResults
        searchState.liveResults = liveResults
        searchState.searchPage = searchPage
        searchState.searchHasMore = searchHasMore
    }

    LaunchedEffect(activeSearchKw, filterTab) {
        resultCardFocusMap.clear()
    }

    LaunchedEffect(showResultScreen, searchState.lastClickedIndex, filterTab, videoResults.size, pgcResults.size, userResults.size, liveResults.size) {
        if (showResultScreen && !loading) {
            val maxIdx = when (filterTab) {
                SearchFilterTab.VIDEO -> videoResults.lastIndex
                SearchFilterTab.BANGUMI, SearchFilterTab.CINEMA -> pgcResults.lastIndex
                SearchFilterTab.USER -> userResults.lastIndex
                SearchFilterTab.LIVE -> liveResults.lastIndex
            }
            if (maxIdx >= 0 && searchState.lastClickedIndex >= 0) {
                val tIdx = searchState.lastClickedIndex.coerceIn(0, maxIdx)
                val vis = searchGridState.layoutInfo.visibleItemsInfo.any { it.index == tIdx }
                if (!vis) {
                    runCatching { searchGridState.scrollToItem((tIdx - 4).coerceAtLeast(0)) }
                }
                repeat(16) {
                    delay(35)
                    val req = resultCardFocusMap[tIdx]
                    if (req != null) {
                        val ok = runCatching { req.requestFocus(); true }.getOrDefault(false)
                        if (ok) return@LaunchedEffect
                    }
                }
                runCatching { resultCardFocusMap[0]?.requestFocus() ?: resultTabRequesters[0].requestFocus() }
            }
        }
    }
    var err by remember { mutableStateOf<String?>(null) }

    val keys = remember {
        listOf("A","B","C","D","E","F","G","H","I","J","K","L","M","N","O","P","Q","R","S","T","U","V","W","X","Y","Z","1","2","3","4","5","6","7","8","9","0")
    }

    fun enterImeMode() {
        imeMode = true
        scope.launch {
            delay(40)
            runCatching { imeFieldFocus.requestFocus() }
            keyboard?.show()
            runCatching {
                val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }

    fun exitImeMode() {
        imeMode = false
        keyboard?.hide()
        scope.launch { delay(40); runCatching { searchBtnFocus.requestFocus() } }
    }

    fun doSearch(keywordOverride: String? = null, tabOverride: SearchFilterTab? = null, sortOverride: SearchSortOrder? = null) {
        val kw = (keywordOverride ?: query).trim()
        val tab = tabOverride ?: filterTab
        val sort = sortOverride ?: sortOrder
        if (sortOverride != null) sortOrder = sortOverride
        if (kw.isBlank()) return
        if (keywordOverride != null) query = kw
        if (tabOverride != null) filterTab = tabOverride
        imeMode = false
        keyboard?.hide()
        showResultScreen = true
        app.preferences.update { st -> st.copy(searchHistory = (listOf(kw) + st.searchHistory.filter { it != kw }).take(10)) }
        loading = true; loadingMore = false; err = null; searchPage = 1; searchHasMore = true; activeSearchKw = kw
        scope.launch {
            when (tab) {
                SearchFilterTab.VIDEO -> {
                    app.apiClient.searchVideos(kw, 1, sortOrder.apiOrder)
                        .onSuccess { firstPage ->
                            videoResults = firstPage
                            if (firstPage.isEmpty()) {
                                err = "未找到相关视频"
                                searchHasMore = false
                            } else { searchHasMore = firstPage.size >= 18 }
                        }
                        .onFailure { err = it.message ?: "搜索失败"; searchHasMore = false }
                }
                SearchFilterTab.BANGUMI, SearchFilterTab.CINEMA -> {
                    val st = if (tab == SearchFilterTab.BANGUMI) "media_bangumi" else "media_ft"
                    app.apiClient.searchPgc(kw, st)
                        .onSuccess {
                            pgcResults = it
                            searchHasMore = false
                            if (it.isEmpty()) err = "未找到相关${tab.label}"
                        }
                        .onFailure { err = it.message ?: "搜索失败"; searchHasMore = false }
                }
                SearchFilterTab.USER -> {
                    app.apiClient.searchUsers(kw, 1)
                        .onSuccess {
                            userResults = it
                            searchHasMore = it.size >= 18
                            if (it.isEmpty()) err = "未找到相关 UP 主"
                        }
                        .onFailure { err = it.message ?: "搜索用户失败"; searchHasMore = false }
                }
                SearchFilterTab.LIVE -> {
                    app.apiClient.searchLiveRooms(kw, 1)
                        .onSuccess {
                            liveResults = it
                            searchHasMore = it.size >= 18
                            if (it.isEmpty()) err = "未找到相关直播间"
                        }
                        .onFailure { err = it.message ?: "搜索直播失败"; searchHasMore = false }
                }
            }
            loading = false
            val got = when (tab) {
                SearchFilterTab.VIDEO -> videoResults.isNotEmpty()
                SearchFilterTab.BANGUMI, SearchFilterTab.CINEMA -> pgcResults.isNotEmpty()
                SearchFilterTab.USER -> userResults.isNotEmpty()
                SearchFilterTab.LIVE -> liveResults.isNotEmpty()
            }
            delay(80)
            if (got) runCatching { firstResultFocus.requestFocus() }
            else {
                val tIdx = SearchFilterTab.values().indexOf(tab)
                if (tIdx in resultTabRequesters.indices) runCatching { resultTabRequesters[tIdx].requestFocus() }
            }
        }
    }

    fun loadMoreSearch() {
        if (loading || loadingMore || !searchHasMore || activeSearchKw.isBlank()) return
        loadingMore = true
        val targetKw = activeSearchKw
        val targetTab = filterTab
        val nextPage = searchPage + 1
        scope.launch {
            try {
                when (targetTab) {
                    SearchFilterTab.VIDEO -> {
                        app.apiClient.searchVideos(targetKw, nextPage, sortOrder.apiOrder).onSuccess { more ->
                            if (activeSearchKw != targetKw || filterTab != targetTab) return@onSuccess
                            val seen = videoResults.map { it.bvid }.toHashSet()
                            val fresh = more.filter { it.bvid !in seen }
                            if (fresh.isNotEmpty()) { videoResults = videoResults + fresh; searchPage = nextPage } else searchHasMore = false
                        }
                    }
                    SearchFilterTab.USER -> {
                        app.apiClient.searchUsers(targetKw, nextPage).onSuccess { more ->
                            if (activeSearchKw != targetKw || filterTab != targetTab) return@onSuccess
                            val seen = userResults.map { it.mid }.toHashSet()
                            val fresh = more.filter { it.mid !in seen }
                            if (fresh.isNotEmpty()) { userResults = userResults + fresh; searchPage = nextPage } else searchHasMore = false
                        }
                    }
                    SearchFilterTab.LIVE -> {
                        app.apiClient.searchLiveRooms(targetKw, nextPage).onSuccess { more ->
                            if (activeSearchKw != targetKw || filterTab != targetTab) return@onSuccess
                            val seen = liveResults.map { it.liveRoomId }.toHashSet()
                            val fresh = more.filter { it.liveRoomId !in seen }
                            if (fresh.isNotEmpty()) { liveResults = liveResults + fresh; searchPage = nextPage } else searchHasMore = false
                        }
                    }
                    else -> searchHasMore = false
                }
            } finally { loadingMore = false }
        }
    }

    val searchNearBottom by remember {
        derivedStateOf {
            val last = searchGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = searchGridState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 6
        }
    }
    LaunchedEffect(searchNearBottom, videoResults.size, userResults.size, liveResults.size) {
        if (showResultScreen && searchNearBottom) loadMoreSearch()
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { OndaPinyinEngine.ensureLoaded(ctx) }
        delay(60)
        runCatching { searchBtnFocus.requestFocus() }
        hotWords = app.apiClient.fetchHotSearch().getOrDefault(emptyList())
    }

    var localMatches by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(query) {
        val clean = query.trim()
        if (clean.isBlank()) {
            localMatches = emptyList()
            suggestions = emptyList()
            return@LaunchedEffect
        }
        val local = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            OndaPinyinEngine.lookupCandidates(ctx, clean, isT9 = false, limit = 10)
        }
        localMatches = local
        delay(150L)
        val online = app.apiClient.fetchSearchSuggest(clean).getOrDefault(emptyList())
        suggestions = (online + local).distinct().take(12)
    }

    var lanSearchUrl by remember { mutableStateOf<String?>(null) }
    var lanSearchQr by remember { mutableStateOf<ImageBitmap?>(null) }
    var crossWheelKey by remember { mutableStateOf<Pair<String, String>?>(null) }
    val crossWheelFocus = remember { FocusRequester() }
    val nineKeyFocusMap = remember { mutableMapOf<String, FocusRequester>() }
    var lastWheelDigit by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val base = app.lanLogServer.start(scope) { remoteKw ->
            scope.launch(kotlinx.coroutines.Dispatchers.Main) {
                if (remoteKw.isNotBlank()) doSearch(remoteKw, SearchFilterTab.VIDEO)
            }
        }
        if (base != null) {
            val sUrl = "${base.trimEnd('/')}/search"
            lanSearchUrl = sUrl
            lanSearchQr = runCatching { generateQrBitmap(sUrl, 280) }.getOrNull()
        }
        onDispose { app.lanLogServer.stop() }
    }

    LaunchedEffect(crossWheelKey) {
        if (crossWheelKey != null) {
            withFrameNanos {}
            runCatching { crossWheelFocus.requestFocus() }
        } else if (lastWheelDigit.isNotEmpty()) {
            val restoreDigit = lastWheelDigit
            lastWheelDigit = ""
            runCatching { nineKeyFocusMap[restoreDigit]?.requestFocus() }
        }
    }

    fun handleSearchBack() {
        when {
            crossWheelKey != null -> crossWheelKey = null
            imeMode -> exitImeMode()
            showResultScreen -> {
                showResultScreen = false
                searchState.lastClickedIndex = -1
                scope.launch { delay(60); runCatching { searchBtnFocus.requestFocus() } }
            }
            else -> onDismiss()
        }
    }

    BackHandler(enabled = true) { handleSearchBack() }

    Box(
        Modifier.fillMaxSize().background(p.background)
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK) {
                    handleSearchBack()
                    true
                } else false
            }
            .padding(24.dp)
    ) {
        if (!showResultScreen) {
            // ================= STAGE 1: 3-Column Zero-Roundtrip TV Search (Cross-Wheel 9-Key | Instant Initialism/Online Suggest | Phone WeChat QR) =================
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OndaTvKeyboardPanel(
                    query = query,
                    pinyinCandidates = localMatches,
                    imeMode = imeMode,
                    useNineKey = useNineKey,
                    crossWheelKey = crossWheelKey,
                    lastWheelDigit = lastWheelDigit,
                    searchBtnFocus = searchBtnFocus,
                    crossWheelFocus = crossWheelFocus,
                    nineKeyFocusMap = nineKeyFocusMap,
                    onQueryChange = { query = it },
                    onToggleNineKey = { useNineKey = !useNineKey; crossWheelKey = null },
                    onEnterIme = { enterImeMode() },
                    onExitIme = { exitImeMode() },
                    onDoSearch = { kw -> doSearch(kw) },
                    onOpenCrossWheel = { d, l -> lastWheelDigit = d; crossWheelKey = d to l },
                    onCloseCrossWheel = { crossWheelKey = null },
                    onCommitCandidate = { word -> query = applyOndaPinyinCandidate(query, word) },
                    onDismiss = onDismiss
                )

                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .tvOsGlassSurface(RoundedCornerShape(22.dp), dark = p.isDark)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val liveList = if (suggestions.isNotEmpty()) suggestions else localMatches
                    if (query.isNotBlank() && liveList.isNotEmpty()) {
                        Text("首字母 / 实时联想（点选直接搜索）", color = p.pink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.weight(1f)) {
                            items(liveList.size) { i ->
                                val sg = liveList[i]
                                var f by remember { mutableStateOf(false) }
                                Row(
                                    Modifier.fillMaxWidth()
                                        .let { if (i == 0) it.focusRequester(firstSuggestFocus) else it }
                                        .background(if (f) p.pink else p.surfaceElevated, RoundedCornerShape(10.dp))
                                        .border(1.dp, if (f) Color.White else p.border, RoundedCornerShape(10.dp))
                                        .onFocusChanged { f = it.isFocused }
                                        .focusable()
                                        .onPreviewKeyEvent { ev ->
                                            if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                                doSearch(sg, SearchFilterTab.VIDEO); true
                                            } else false
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(sg, color = if (f) Color.White else p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text("搜索 ›", color = if (f) Color.White else p.textSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    } else {
                        if (settings.searchHistory.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("搜索历史", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    OndaFocusPill("清空") { app.preferences.update { it.copy(searchHistory = emptyList()) } }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(settings.searchHistory.size) { i ->
                                        val h = settings.searchHistory[i]
                                        OndaFocusPill(h) { doSearch(h, SearchFilterTab.VIDEO) }
                                    }
                                }
                            }
                        }
                        Text("B 站热搜榜", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            items(hotWords.size) { i ->
                                val hw = hotWords[i]
                                var f by remember { mutableStateOf(false) }
                                Row(
                                    Modifier.fillMaxWidth()
                                        .let { if (i == 0) it.focusRequester(firstHotFocus) else it }
                                        .background(if (f) p.pink else p.surfaceElevated, RoundedCornerShape(10.dp))
                                        .border(1.dp, if (f) Color.White else p.border, RoundedCornerShape(10.dp))
                                        .onFocusChanged { f = it.isFocused }
                                        .focusable()
                                        .onPreviewKeyEvent { ev ->
                                            if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                                doSearch(hw, SearchFilterTab.VIDEO); true
                                            } else false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("${i + 1}", color = if (f) Color.White else if (i < 3) p.pink else p.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                    Text(hw, color = if (f) Color.White else p.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                Column(
                    Modifier.width(214.dp).fillMaxHeight()
                        .tvOsGlassSurface(RoundedCornerShape(22.dp), dark = p.isDark)
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("手机扫码秒输", color = p.pink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("微信扫一扫，直接用手机输入法/语音发到电视", color = p.textSecondary, fontSize = 12.sp, lineHeight = 15.sp)
                    Spacer(Modifier.height(12.dp))
                    val qr = lanSearchQr
                    if (qr != null) {
                        Box(Modifier.size(164.dp).background(Color.White, RoundedCornerShape(14.dp)).padding(8.dp)) {
                            Image(bitmap = qr, contentDescription = "扫码搜索", modifier = Modifier.fillMaxSize())
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(lanSearchUrl.orEmpty().removePrefix("http://"), color = p.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Text("需连接局域网 Wi-Fi", color = p.textSecondary, fontSize = 12.sp)
                    }
                }
            }
        } else {
            // ================= STAGE 2: Dedicated Full-Screen 5-Tab Search Results Page (newBV Style) =================
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(p.surface, RoundedCornerShape(14.dp))
                        .border(1.dp, p.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OndaFocusPill("← 修改搜索") {
                        showResultScreen = false
                        scope.launch { delay(60); runCatching { searchBtnFocus.requestFocus() } }
                    }
                    Text(
                        "「$activeSearchKw」",
                        color = p.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                    SearchFilterTab.values().forEachIndexed { idx, tab ->
                        OndaFocusPill(
                            label = tab.label,
                            active = (filterTab == tab),
                            modifier = Modifier.focusRequester(resultTabRequesters[idx])
                        ) {
                            if (filterTab != tab) doSearch(activeSearchKw, tab)
                        }
                    }
                }

                if (filterTab == SearchFilterTab.VIDEO) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("排序：", color = p.textSecondary, fontSize = 12.sp)
                        SearchSortOrder.values().forEach { s ->
                            OndaFocusPill(s.label, active = (sortOrder == s)) {
                                if (sortOrder != s) doSearch(activeSearchKw, SearchFilterTab.VIDEO, s)
                            }
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { OndaSearchRadarLoader("正在搜索「$activeSearchKw」") }
                        err != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(err!!, color = p.textSecondary, fontSize = 15.sp) }
                        filterTab == SearchFilterTab.VIDEO -> {
                            LazyVerticalGrid(
                                state = searchGridState,
                                columns = GridCells.Fixed(4),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(videoResults, key = { i, v -> "${v.bvid}_$i" }) { idx, card ->
                                    val cReq = remember(filterTab, activeSearchKw, idx) { resultCardFocusMap.getOrPut(idx) { FocusRequester() } }
                                    val mod = if (idx == 0) Modifier.focusRequester(firstResultFocus).focusRequester(cReq) else Modifier.focusRequester(cReq)
                                    SearchVideoResultCard(card, mod) {
                                        searchState.lastClickedIndex = idx; onPlayQueue(videoResults, idx)
                                    }
                                }
                            }
                        }
                        filterTab == SearchFilterTab.BANGUMI || filterTab == SearchFilterTab.CINEMA -> {
                            LazyVerticalGrid(
                                state = searchGridState,
                                columns = GridCells.Fixed(6),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(pgcResults, key = { i, v -> "${v.seasonId}_$i" }) { idx, item ->
                                    val cReq = remember(filterTab, activeSearchKw, idx) { resultCardFocusMap.getOrPut(idx) { FocusRequester() } }
                                    val mod = if (idx == 0) Modifier.focusRequester(firstResultFocus).focusRequester(cReq) else Modifier.focusRequester(cReq)
                                    SearchPgcResultCard(item, mod) {
                                        searchState.lastClickedIndex = idx; onOpenPgc(item.seasonId)
                                    }
                                }
                            }
                        }
                        filterTab == SearchFilterTab.USER -> {
                            LazyVerticalGrid(
                                state = searchGridState,
                                columns = GridCells.Fixed(3),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(userResults, key = { i, u -> "${u.mid}_$i" }) { idx, user ->
                                    val cReq = remember(filterTab, activeSearchKw, idx) { resultCardFocusMap.getOrPut(idx) { FocusRequester() } }
                                    val mod = if (idx == 0) Modifier.focusRequester(firstResultFocus).focusRequester(cReq) else Modifier.focusRequester(cReq)
                                    SearchUserResultCard(user, mod) {
                                        searchState.lastClickedIndex = idx; onOpenUpSpace(user.mid, user.uname)
                                    }
                                }
                            }
                        }
                        filterTab == SearchFilterTab.LIVE -> {
                            LazyVerticalGrid(
                                state = searchGridState,
                                columns = GridCells.Fixed(4),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(liveResults, key = { i, v -> "${v.liveRoomId}_$i" }) { idx, card ->
                                    val cReq = remember(filterTab, activeSearchKw, idx) { resultCardFocusMap.getOrPut(idx) { FocusRequester() } }
                                    val mod = if (idx == 0) Modifier.focusRequester(firstResultFocus).focusRequester(cReq) else Modifier.focusRequester(cReq)
                                    SearchVideoResultCard(card, mod) {
                                        searchState.lastClickedIndex = idx; onPlayQueue(liveResults, idx)
                                    }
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
private fun SearchVideoResultCard(card: BiliVideoCard, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    var f by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (f) 1.04f else 1f, spring(0.75f, Spring.StiffnessMediumLow), label = "sv_sc")
    val imgReq = remember(card.coverUrl) {
        ImageRequest.Builder(ctx).data(card.coverUrl).size(360, 202).bitmapConfig(android.graphics.Bitmap.Config.RGB_565).crossfade(false).build()
    }
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(if (f) p.surfaceElevated else p.surface, RoundedCornerShape(12.dp))
            .border(if (f) 2.2.dp else 1.dp, if (f) p.pink else p.border, RoundedCornerShape(12.dp))
            .onFocusChanged { f = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(p.surfaceElevated)) {
            AsyncImage(model = imgReq, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB000000)))))
            if (card.isLive) {
                Box(Modifier.align(Alignment.TopStart).padding(5.dp).background(Color(0xEEFB7299), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text("LIVE${if (card.liveAreaName.isNotBlank()) " · ${card.liveAreaName}" else ""}", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                if (card.viewCount > 0L) {
                    Box(Modifier.align(Alignment.TopEnd).padding(5.dp).background(Color(0xB8000000), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Text("${formatOndaStatCount(card.viewCount)}人气", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                OndaLiveStatBar(
                    watchedCount = card.watchedCount,
                    viewCount = card.viewCount,
                    likeCount = card.likeCount,
                    modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 6.dp, vertical = 4.dp)
                )
            } else {
                OndaVideoStatBar(
                    viewCount = card.viewCount,
                    danmakuCount = card.danmakuCount,
                    durationSec = card.durationSec,
                    progressSec = card.progressSec,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
        Text(card.title, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.5.sp, modifier = Modifier.height(34.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(card.authorName, color = p.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (!card.isLive && card.pubDate > 0L) {
                Text(formatPubDate(card.pubDate), color = p.textSecondary, fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SearchPgcResultCard(item: BiliPgcSearchItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    var f by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (f) 1.05f else 1f, spring(0.75f, Spring.StiffnessMediumLow), label = "sp_sc")
    val imgReq = remember(item.coverUrl) {
        ImageRequest.Builder(ctx).data(item.coverUrl).size(240, 320).bitmapConfig(android.graphics.Bitmap.Config.RGB_565).crossfade(false).build()
    }
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(if (f) p.surfaceElevated else p.surface, RoundedCornerShape(10.dp))
            .border(if (f) 2.2.dp else 1.dp, if (f) p.pink else p.border, RoundedCornerShape(10.dp))
            .onFocusChanged { f = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(7.dp)).background(p.surfaceElevated)) {
            AsyncImage(model = imgReq, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (item.badge.isNotBlank()) {
                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).background(p.pink, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp)) {
                    Text(item.badge, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(item.title, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (item.desc.isNotBlank()) Text(item.desc, color = p.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SearchUserResultCard(user: BiliUserSearchItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    var f by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (f) 1.03f else 1f, spring(0.75f, Spring.StiffnessMediumLow), label = "su_sc")
    val imgReq = remember(user.faceUrl) {
        ImageRequest.Builder(ctx).data(user.faceUrl).size(120, 120).bitmapConfig(android.graphics.Bitmap.Config.RGB_565).crossfade(false).build()
    }
    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(if (f) p.surfaceElevated else p.surface, RoundedCornerShape(14.dp))
            .border(if (f) 2.2.dp else 1.dp, if (f) p.pink else p.border, RoundedCornerShape(14.dp))
            .onFocusChanged { f = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = imgReq,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(androidx.compose.foundation.shape.CircleShape).background(p.surfaceElevated)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(user.uname, color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val fansStr = if (user.fans >= 10000L) "%.1f万粉丝".format(user.fans / 10000f) else "${user.fans}粉丝"
            Text("$fansStr · ${user.videos}稿件", color = p.pink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            if (user.usign.isNotBlank()) {
                Text(user.usign, color = p.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

