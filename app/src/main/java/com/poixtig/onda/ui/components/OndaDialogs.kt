package com.poixtig.onda.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.KeyEvent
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

fun generateQrBitmap(content: String, sizePx: Int = 360): ImageBitmap? = runCatching {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
    for (x in 0 until sizePx) {
        for (y in 0 until sizePx) {
            bmp.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
        }
    }
    bmp.asImageBitmap()
}.getOrNull()

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaFocusPill(
    label: String,
    active: Boolean = false,
    badgeText: String = "",
    badgeColor: Color = Color(0xFFFB7299),
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalOndaPalette.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1.0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "pill_scale"
    )
    val bg by animateColorAsState(
        targetValue = when {
            focused -> p.focusFill
            active -> p.pink.copy(alpha = if (p.isDark) 0.22f else 0.14f)
            else -> p.surfaceElevated.copy(alpha = if (p.isDark) 0.72f else 0.85f)
        },
        label = "pill_bg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            focused -> p.focusText
            active -> p.pink
            else -> p.textPrimary
        },
        label = "pill_fg"
    )
    Box(
        modifier = modifier
            .scale(scale)
            .shadow(if (focused) 12.dp else 0.dp, RoundedCornerShape(999.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .background(bg, RoundedCornerShape(999.dp))
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = when {
                    focused -> if (p.isDark) Color.White else p.pink
                    active -> p.pink.copy(alpha = 0.35f)
                    else -> p.border
                },
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(label, color = fg, fontSize = 13.sp, fontWeight = if (focused || active) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (badgeText.isNotBlank()) {
                Box(
                    Modifier
                        .background(badgeColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(badgeText, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaQrLoginDialog(
    app: OndaApp,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalOndaPalette.current
    val closeFocus = remember { FocusRequester() }
    var qrImg by remember { mutableStateOf<ImageBitmap?>(null) }
    var status by remember { mutableStateOf("正在获取哔哩哔哩登录二维码...") }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { delay(60); runCatching { closeFocus.requestFocus() } }

    LaunchedEffect(refreshKey) {
        status = "正在获取哔哩哔哩登录二维码..."
        qrImg = null
        val sess = app.apiClient.generateQrLogin().getOrNull()
        if (sess == null) {
            status = "获取二维码失败，请检查网络后重试"
            return@LaunchedEffect
        }
        qrImg = generateQrBitmap(sess.qrUrl)
        status = "请打开手机「哔哩哔哩」扫码登录"
        while (isActive) {
            delay(2_200L)
            val res = app.apiClient.pollQrLogin(sess.qrcodeKey)
            status = res.message
            if (res.status == QrPollStatus.SUCCESS) {
                onSuccess()
                break
            } else if (res.status == QrPollStatus.EXPIRED) {
                break
            }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color(0xBB000000))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK) { onDismiss(); true } else false
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.width(380.dp).background(p.surface, RoundedCornerShape(18.dp))
                .border(1.dp, p.border, RoundedCornerShape(18.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("哔哩哔哩扫码登录", color = p.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Box(Modifier.size(210.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                qrImg?.let { Image(it, contentDescription = null, modifier = Modifier.size(196.dp)) }
                    ?: Text("加载中...", color = Color.DarkGray, fontSize = 13.sp)
            }
            Text(status, color = p.textSecondary, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OndaFocusPill("刷新二维码", onClick = { refreshKey++ })
                OndaFocusPill("关闭", modifier = Modifier.focusRequester(closeFocus), onClick = onDismiss)
            }
        }
    }
}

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

    LaunchedEffect(showResultScreen, searchState.lastClickedIndex, videoResults.size, liveResults.size) {
        if (showResultScreen && searchState.lastClickedIndex >= 0 && !loading) {
            val maxIdx = when (filterTab) {
                SearchFilterTab.LIVE -> liveResults.lastIndex
                else -> videoResults.lastIndex
            }
            if (maxIdx >= 0) {
                val tIdx = searchState.lastClickedIndex.coerceIn(0, maxIdx)
                val vis = searchGridState.layoutInfo.visibleItemsInfo.any { it.index == tIdx }
                if (!vis) {
                    runCatching { searchGridState.scrollToItem((tIdx - 4).coerceAtLeast(0)) }
                    delay(65)
                } else {
                    delay(55)
                }
                val ok = runCatching { resultCardFocusMap[tIdx]?.requestFocus(); true }.getOrDefault(false) && resultCardFocusMap[tIdx] != null
                if (!ok) {
                    delay(80)
                    runCatching { resultCardFocusMap[tIdx]?.requestFocus() ?: firstResultFocus.requestFocus() }
                }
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
            else runCatching { resultTabRequesters[SearchFilterTab.values().indexOf(tab)].requestFocus() }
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
            lanSearchQr = generateQrBitmap(sUrl, 280)
        }
        onDispose { app.lanLogServer.stop() }
    }

    LaunchedEffect(crossWheelKey) {
        if (crossWheelKey != null) {
            delay(40)
            runCatching { crossWheelFocus.requestFocus() }
        } else if (lastWheelDigit.isNotEmpty()) {
            delay(40)
            runCatching { nineKeyFocusMap[lastWheelDigit]?.requestFocus() }
            lastWheelDigit = ""
        }
    }

    Box(
        Modifier.fillMaxSize().background(p.background)
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK) {
                    when {
                        crossWheelKey != null -> { crossWheelKey = null; true }
                        imeMode -> { exitImeMode(); true }
                        showResultScreen -> {
                            showResultScreen = false
                            scope.launch { delay(60); runCatching { searchBtnFocus.requestFocus() } }
                            true
                        }
                        else -> { onDismiss(); true }
                    }
                } else false
            }
            .padding(24.dp)
    ) {
        if (!showResultScreen) {
            // ================= STAGE 1: 3-Column Zero-Roundtrip TV Search (Cross-Wheel 9-Key | Instant Initialism/Online Suggest | Phone WeChat QR) =================
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(0.37f)
                        .tvOsGlassSurface(RoundedCornerShape(22.dp), dark = p.isDark)
                        .padding(14.dp)
                ) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OndaLittleTvLogo(size = 20.dp, tint = p.pink)
                            Text("搜索 B 站内容", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }

                        if (imeMode) {
                            val isDarkTheme = p.isDark
                            Box(
                                Modifier.fillMaxWidth()
                                    .background(p.surfaceElevated, RoundedCornerShape(10.dp))
                                    .border(2.dp, p.pink, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                AndroidView(
                                    factory = { c ->
                                        android.widget.EditText(c).apply {
                                            setText(query)
                                            setSelection(text?.length ?: 0)
                                            hint = "输入关键词，按搜索/回车开始"
                                            setSingleLine(true)
                                            textSize = 14f
                                            setTextColor(if (isDarkTheme) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#141518"))
                                            setHintTextColor(android.graphics.Color.parseColor("#8892A4"))
                                            background = null
                                            includeFontPadding = false
                                            setPadding(4, 0, 4, 0)
                                            gravity = android.view.Gravity.CENTER_VERTICAL
                                            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                                            addTextChangedListener(object : android.text.TextWatcher {
                                                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                                                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                                                    val v = s?.toString().orEmpty().take(32)
                                                    if (v != query) query = v
                                                }
                                                override fun afterTextChanged(s: android.text.Editable?) {}
                                            })
                                            setOnEditorActionListener { _, actionId, event ->
                                                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH ||
                                                    actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE ||
                                                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                                                ) {
                                                    doSearch(text?.toString()); true
                                                } else false
                                            }
                                            setOnKeyListener { _, keyCode, event ->
                                                if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                                                    exitImeMode(); true
                                                } else false
                                            }
                                            post {
                                                requestFocus()
                                                val imm = c.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                                imm?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
                                            }
                                        }
                                    },
                                    update = { et ->
                                        if (et.text?.toString() != query) {
                                            et.setText(query); et.setSelection(query.length)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(40.dp)
                                )
                            }
                        } else {
                            var boxFocused by remember { mutableStateOf(false) }
                            Box(
                                Modifier.fillMaxWidth()
                                    .background(if (boxFocused) p.pink.copy(alpha = 0.14f) else p.surfaceElevated, RoundedCornerShape(10.dp))
                                    .border(if (boxFocused) 2.dp else 1.dp, if (boxFocused) p.pink else p.border, RoundedCornerShape(10.dp))
                                    .onFocusChanged { boxFocused = it.isFocused }
                                    .focusable()
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                            enterImeMode(); true
                                        } else false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = if (query.isBlank()) "输首字母如 FRXXZ 或右侧扫码" else query,
                                    color = if (query.isBlank()) p.textSecondary else p.textPrimary,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OndaFocusPill("搜索", active = true, modifier = Modifier.weight(1f).focusRequester(searchBtnFocus)) {
                                if (query.isBlank()) enterImeMode() else doSearch(query)
                            }
                            OndaFocusPill(if (useNineKey) "全键" else "九宫格", modifier = Modifier.weight(0.95f)) {
                                useNineKey = !useNineKey
                                crossWheelKey = null
                            }
                            OndaFocusPill("退格", modifier = Modifier.weight(0.75f)) {
                                if (query.isNotEmpty()) query = query.dropLast(1)
                            }
                            OndaFocusPill("清空", modifier = Modifier.weight(0.75f)) {
                                query = ""
                            }
                        }

                        if (useNineKey) {
                            val wheelRows = remember {
                                listOf(
                                    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
                                    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
                                    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
                                    listOf("0" to "", "退格" to "DEL", "清空" to "CLR")
                                )
                            }
                            Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                wheelRows.forEach { rKeys ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        rKeys.forEach { (digit, letters) ->
                                            val req = remember(digit) { nineKeyFocusMap.getOrPut(digit) { FocusRequester() } }
                                            Surface(
                                                onClick = {
                                                    when (digit) {
                                                        "退格" -> if (query.isNotEmpty()) query = query.dropLast(1)
                                                        "清空" -> query = ""
                                                        "1", "0" -> if (query.length < 32) query += digit
                                                        else -> {
                                                            lastWheelDigit = digit
                                                            crossWheelKey = digit to letters
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).height(50.dp).focusRequester(req),
                                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                                colors = ClickableSurfaceDefaults.colors(
                                                    containerColor = p.surfaceElevated,
                                                    focusedContainerColor = p.pink,
                                                    pressedContainerColor = p.pink,
                                                    contentColor = p.textPrimary,
                                                    focusedContentColor = Color.White
                                                ),
                                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f)
                                            ) {
                                                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                                    Text(digit, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                                    if (letters.isNotBlank()) Text(letters, fontSize = 10.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val qwertyRows = remember {
                                listOf(
                                    listOf("A", "B", "C", "D", "E", "F"),
                                    listOf("G", "H", "I", "J", "K", "L"),
                                    listOf("M", "N", "O", "P", "Q", "R"),
                                    listOf("S", "T", "U", "V", "W", "X"),
                                    listOf("Y", "Z", "1", "2", "3", "4"),
                                    listOf("5", "6", "7", "8", "9", "0")
                                )
                            }
                            Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                qwertyRows.forEach { rKeys ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        rKeys.forEach { k ->
                                            Surface(
                                                onClick = { if (query.length < 32) query += k },
                                                modifier = Modifier.weight(1f).height(34.dp),
                                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(7.dp)),
                                                colors = ClickableSurfaceDefaults.colors(
                                                    containerColor = p.surfaceElevated,
                                                    focusedContainerColor = p.pink,
                                                    pressedContainerColor = p.pink,
                                                    contentColor = p.textPrimary,
                                                    focusedContentColor = Color.White
                                                ),
                                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
                                            ) {
                                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                    Text(k, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        OndaFocusPill("返回首页", modifier = Modifier.fillMaxWidth()) { onDismiss() }
                    }

                    val cw = crossWheelKey
                    if (cw != null) {
                        val (digit, letters) = cw
                        val lUp = letters.getOrNull(0)?.toString().orEmpty()
                        val lLeft = letters.getOrNull(1)?.toString().orEmpty()
                        val lRight = letters.getOrNull(2)?.toString().orEmpty()
                        val lDown = letters.getOrNull(3)?.toString().orEmpty()
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color(0x99080A10), RoundedCornerShape(18.dp))
                                .focusRequester(crossWheelFocus)
                                .focusable()
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown) {
                                        val picked = when (ev.nativeKeyEvent.keyCode) {
                                            KeyEvent.KEYCODE_DPAD_UP -> lUp
                                            KeyEvent.KEYCODE_DPAD_LEFT -> lLeft
                                            KeyEvent.KEYCODE_DPAD_RIGHT -> lRight
                                            KeyEvent.KEYCODE_DPAD_DOWN -> lDown
                                            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> digit
                                            KeyEvent.KEYCODE_BACK -> { crossWheelKey = null; return@onPreviewKeyEvent true }
                                            else -> ""
                                        }
                                        if (picked.isNotBlank()) {
                                            if (query.length < 32) query += picked
                                            crossWheelKey = null
                                        }
                                        true
                                    } else false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                Modifier
                                    .tvOsGlassSurface(RoundedCornerShape(22.dp), dark = true, focused = true)
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("方向键选字母 · 确认输 $digit", color = Color(0xBBFFFFFF), fontSize = 11.sp)
                                Box(Modifier.size(44.dp).background(p.pink, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                    Text(lUp, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(44.dp).background(p.pink, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                        Text(lLeft, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(Modifier.size(44.dp).background(Color(0x33FFFFFF), RoundedCornerShape(10.dp)).border(1.dp, Color.White, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                        Text(digit, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(Modifier.size(44.dp).background(p.pink, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                        Text(lRight, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (lDown.isNotBlank()) {
                                    Box(Modifier.size(44.dp).background(p.pink, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                        Text(lDown, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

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
                                    Text("搜索 ›", color = if (f) Color.White else p.textSecondary, fontSize = 11.sp)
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
                    Text("微信扫一扫，直接用手机输入法/语音发到电视", color = p.textSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                    Spacer(Modifier.height(12.dp))
                    val qr = lanSearchQr
                    if (qr != null) {
                        Box(Modifier.size(164.dp).background(Color.White, RoundedCornerShape(14.dp)).padding(8.dp)) {
                            Image(bitmap = qr, contentDescription = "扫码搜索", modifier = Modifier.fillMaxSize())
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(lanSearchUrl.orEmpty().removePrefix("http://"), color = p.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Text("需连接局域网 Wi-Fi", color = p.textSecondary, fontSize = 11.sp)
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
                        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { OndaTvLoadingIndicator("正在搜索「$activeSearchKw」...") }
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
                                    SearchVideoResultCard(card, if (idx == 0) Modifier.focusRequester(firstResultFocus) else Modifier) {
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
                                    SearchPgcResultCard(item, if (idx == 0) Modifier.focusRequester(firstResultFocus) else Modifier) {
                                        onOpenPgc(item.seasonId)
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
                                    SearchUserResultCard(user, if (idx == 0) Modifier.focusRequester(firstResultFocus) else Modifier) {
                                        onOpenUpSpace(user.mid, user.uname)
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
                                    SearchVideoResultCard(card, if (idx == 0) Modifier.focusRequester(firstResultFocus) else Modifier) {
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
                    Text("LIVE${if (card.liveAreaName.isNotBlank()) " · ${card.liveAreaName}" else ""}", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    if (card.viewCount >= 10000L) "%.1f万人气".format(card.viewCount / 10000f) else "${card.viewCount}人气",
                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 6.dp, vertical = 4.dp)
                )
            } else {
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (card.viewCount >= 10000L) "%.1f万".format(card.viewCount / 10000f) else if (card.viewCount > 0L) "${card.viewCount}" else "",
                        color = Color(0xEEFFFFFF), fontSize = 10.sp
                    )
                    if (card.durationSec > 0L) {
                        val m = card.durationSec / 60L
                        val s = card.durationSec % 60L
                        Text("%02d:%02d".format(m, s), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Text(card.title, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.5.sp, modifier = Modifier.height(34.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(card.authorName, color = p.textSecondary, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (!card.isLive && card.pubDate > 0L) {
                Text(formatPubDate(card.pubDate), color = p.textSecondary, fontSize = 10.sp)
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
                    Text(item.badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(item.title, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (item.desc.isNotBlank()) Text(item.desc, color = p.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            Text("$fansStr · ${user.videos}稿件", color = p.pink, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            if (user.usign.isNotBlank()) {
                Text(user.usign, color = p.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaSettingsDialog(
    app: OndaApp,
    settings: OndaSettings,
    availableUpdate: OndaUpdateInfo?,
    onUpdateFound: (OndaUpdateInfo?) -> Unit,
    dlnaStatusText: String = "",
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalOndaPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val firstFocus = remember { FocusRequester() }
    var lanLogUrl by remember { mutableStateOf<String?>(null) }
    var lanQr by remember { mutableStateOf<ImageBitmap?>(null) }
    var downloadPct by remember { mutableIntStateOf(-1) }
    var checkingUpdate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { delay(60); runCatching { firstFocus.requestFocus() } }
    DisposableEffect(Unit) { onDispose { app.lanLogServer.stop() } }

    Box(
        Modifier.fillMaxSize().background(Color(0x48000000))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK) { onDismiss(); true } else false
            },
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(
            LocalOndaPalette provides p.copy(
                isDark = true,
                surface = Color(0x40252A36),
                surfaceElevated = Color(0x5532394A),
                textPrimary = Color(0xFFF6F7FA),
                textSecondary = Color(0xFFA9B2C3),
                border = Color(0x2EFFFFFF)
            )
        ) {
        Row(
            Modifier.fillMaxWidth(0.78f).fillMaxHeight(0.84f)
                .tvOsGlassSurface(RoundedCornerShape(24.dp), dark = true)
                .padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text("Onda 设置 · v${BuildConfig.VERSION_NAME}", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                item {
                    SettingRow("外观主题", settings.themeMode.label, Modifier.focusRequester(firstFocus)) {
                        val all = ThemeMode.values()
                        val next = all[(all.indexOf(settings.themeMode) + 1) % all.size]
                        app.preferences.update { it.copy(themeMode = next) }
                    }
                }
                item {
                    SettingRow("液态玻璃质感", settings.liquidGlassMode.label) {
                        val all = com.poixtig.onda.data.prefs.LiquidGlassMode.values()
                        val next = all[(all.indexOf(settings.liquidGlassMode) + 1) % all.size]
                        app.preferences.update { it.copy(liquidGlassMode = next) }
                        onToast("液态玻璃质感：${next.label}")
                    }
                }
                item {
                    SettingRow("网络 DNS 策略", settings.dnsMode.label) {
                        val all = DnsMode.values()
                        val next = all[(all.indexOf(settings.dnsMode) + 1) % all.size]
                        app.preferences.update { it.copy(dnsMode = next) }
                    }
                }
                item {
                    SettingRow("默认清晰度", settings.qualityPref.label) {
                        val all = QualityPref.values()
                        val next = all[(all.indexOf(settings.qualityPref) + 1) % all.size]
                        app.preferences.update { it.copy(qualityPref = next) }
                    }
                }
                item {
                    SettingRow("默认画面比例", settings.aspectMode.label) {
                        val all = AspectMode.values()
                        val next = all[(all.indexOf(settings.aspectMode) + 1) % all.size]
                        app.preferences.update { it.copy(aspectMode = next) }
                    }
                }
                item {
                    SettingRow("视频编码偏好", settings.effectiveCodecPref.label) {
                        val all = CodecPref.values()
                        val next = all[(all.indexOf(settings.effectiveCodecPref) + 1) % all.size]
                        app.preferences.update { it.copy(codecPref = next, forceH264 = (next == CodecPref.AVC)) }
                    }
                }
                item {
                    SettingRow("5 秒重复弹幕合并 (×N)", if (settings.danmakuDedupMerge) "已开启" else "已关闭") {
                        app.preferences.update { it.copy(danmakuDedupMerge = !it.danmakuDedupMerge) }
                    }
                }
                item {
                    SettingRow("人像防挡弹幕 (官方蒙版)", if (settings.danmakuAntiBlock) "开启" else "关闭") {
                        app.preferences.update { it.copy(danmakuAntiBlock = !it.danmakuAntiBlock) }
                    }
                }
                item {
                    SettingRow("自动跳过片头片尾 (OP/ED)", if (settings.skipOpEd) "已开启" else "已关闭") {
                        app.preferences.update { it.copy(skipOpEd = !it.skipOpEd) }
                    }
                }
                item {
                    SettingRow("极客播放信息浮窗", if (settings.showPlayerStats) "已开启" else "已关闭") {
                        app.preferences.update { it.copy(showPlayerStats = !it.showPlayerStats) }
                    }
                    SettingRow("官方字幕字号", when { settings.subtitleSizeScale >= 1.35f -> "超大"; settings.subtitleSizeScale >= 1.15f -> "偏大"; else -> "标准" }) {
                        val next = when { settings.subtitleSizeScale < 1.1f -> 1.2f; settings.subtitleSizeScale < 1.3f -> 1.4f; else -> 1.0f }
                        app.preferences.update { it.copy(subtitleSizeScale = next) }
                    }
                    SettingRow("开屏直接播放推荐流", if (settings.startupAutoPlayRecommend) "已开启" else "已关闭") {
                        app.preferences.update { it.copy(startupAutoPlayRecommend = !it.startupAutoPlayRecommend) }
                    }
                    SettingRow("首页每行列数", "${settings.homeGridColumns} 列") {
                        val next = if (settings.homeGridColumns == 4) 3 else 4
                        app.preferences.update { it.copy(homeGridColumns = next) }
                    }
                    SettingRow("播放页右上角时钟", if (settings.showClockCapsule) "已开启" else "已关闭") {
                        app.preferences.update { it.copy(showClockCapsule = !it.showClockCapsule) }
                    }
                    var cacheSizeText by remember { mutableStateOf("计算中...") }
                    var isClearingCache by remember { mutableStateOf(false) }
                    LaunchedEffect(settings.cacheLimitTier) {
                        cacheSizeText = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            val bytes = app.getCacheSizeBytes()
                            String.format("%.1f MB", bytes / (1024.0 * 1024.0))
                        }
                    }
                    SettingRow("缓存上限（自动清理）", settings.cacheLimitTier.label) {
                        val tiers = com.poixtig.onda.data.prefs.CacheLimitTier.entries
                        val next = tiers[(tiers.indexOf(settings.cacheLimitTier) + 1) % tiers.size]
                        app.preferences.update { it.copy(cacheLimitTier = next) }
                        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            val rem = app.enforceCacheQuota()
                            cacheSizeText = String.format("%.1f MB", rem / (1024.0 * 1024.0))
                        }
                    }
                    val limitSuffix = if (settings.cacheLimitTier.limitMb > 0) " / ${settings.cacheLimitTier.limitMb} MB" else " / 无限制"
                    SettingRow("当前缓存占用", if (isClearingCache) "清理中..." else "$cacheSizeText$limitSuffix · 点击清理") {
                        if (!isClearingCache) {
                            isClearingCache = true
                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                runCatching {
                                    coil.Coil.imageLoader(app).memoryCache?.clear()
                                    coil.Coil.imageLoader(app).diskCache?.clear()
                                    app.cacheDir.listFiles()?.forEach { f ->
                                        if (f.name != "onda-update.apk" && f.name != "updates") runCatching { f.deleteRecursively() }
                                    }
                                }
                                val rem = app.getCacheSizeBytes()
                                cacheSizeText = String.format("%.1f MB", rem / (1024.0 * 1024.0))
                                isClearingCache = false
                            }
                        }
                    }
                    SettingRow("空降助手 (自动跳过恰饭)", if (settings.sponsorBlockEnabled) "已开启" else "已关闭") {
                        app.preferences.update { it.copy(sponsorBlockEnabled = !it.sponsorBlockEnabled) }
                    }
                }
                item {
                    SettingRow("官方 CC / AI 中文字幕", if (settings.subtitleEnabled) "已开启" else "已关闭") {
                        app.preferences.update { it.copy(subtitleEnabled = !it.subtitleEnabled) }
                    }
                }
                item {
                    val aiLbl = if (settings.danmakuAiLevel == 0) "关闭" else "${settings.danmakuAiLevel} 级"
                    SettingRow("弹幕智能云屏蔽", aiLbl) {
                        val next = (settings.danmakuAiLevel + 1) % 11
                        app.preferences.update { it.copy(danmakuAiLevel = next) }
                    }
                }
                item {
                    val aLbl = when {
                        settings.danmakuAreaRatio <= 0.30f -> "1/4 屏 (25%)"
                        settings.danmakuAreaRatio <= 0.55f -> "半屏 (50%)"
                        settings.danmakuAreaRatio <= 0.80f -> "3/4 屏 (75%)"
                        else -> "全屏 (100%)"
                    }
                    SettingRow("弹幕占屏比", aLbl) {
                        val areas = listOf(0.25f, 0.50f, 0.75f, 1.0f)
                        val idx = areas.indexOfFirst { kotlin.math.abs(it - settings.danmakuAreaRatio) < 0.08f }.coerceAtLeast(0)
                        app.preferences.update { it.copy(danmakuAreaRatio = areas[(idx + 1) % areas.size]) }
                    }
                }
                item {
                    SettingRow("屏蔽彩色弹幕", if (settings.danmakuBlockColor) "已开启" else "已关闭") {
                        app.preferences.update { it.copy(danmakuBlockColor = !it.danmakuBlockColor) }
                    }
                }
                item {
                    val castLabel = if (settings.dlnaCastEnabled) dlnaStatusText.ifBlank { "已开启 (Onda)" } else "已关闭"
                    SettingRow("原生投屏接收 (DLNA)", castLabel) {
                        val next = !settings.dlnaCastEnabled
                        app.preferences.update { it.copy(dlnaCastEnabled = next) }
                        onToast(if (next) "已开启原生投屏接收（设备名：Onda）" else "已关闭原生投屏接收")
                    }
                }
                item {
                    val updStatus = when {
                        downloadPct >= 0 -> "正在加速下载 $downloadPct%"
                        checkingUpdate -> "正在 6 镜像并发测速..."
                        availableUpdate != null -> "发现新版本 v${availableUpdate.versionName}（点击下载）"
                        else -> "点击立即检查"
                    }
                    SettingRow("检查应用更新", updStatus) {
                        if (checkingUpdate || downloadPct >= 0) return@SettingRow
                        if (availableUpdate != null) {
                            downloadPct = 0
                            onToast("正在通过最快镜像下载 v${availableUpdate.versionName}...")
                            scope.launch {
                                OndaUpdater.downloadApk(ctx, app.httpClient, availableUpdate) { downloadPct = it }
                                    .onSuccess { f -> downloadPct = -1; OndaUpdater.launchInstaller(ctx, f) }
                                    .onFailure { downloadPct = -1; onToast("下载失败：${it.message}") }
                            }
                        } else {
                            checkingUpdate = true
                            onToast("正在 6 镜像并发检测更新...")
                            scope.launch {
                                OndaUpdater.checkLatest(app.httpClient)
                                    .onSuccess { info ->
                                        checkingUpdate = false
                                        onUpdateFound(info)
                                        onToast(if (info != null) "发现新版本 v${info.versionName}（${info.sourceLabel}），再按确认下载" else "当前已是最新版本")
                                    }
                                    .onFailure {
                                        checkingUpdate = false
                                        onToast("检查更新失败：${it.message}")
                                    }
                            }
                        }
                    }
                }
                if (downloadPct >= 0) {
                    item { Text("正在下载安装包... $downloadPct%", color = p.pink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }
                item {
                    SettingRow("局域网扫码查看日志", if (lanLogUrl != null) "服务运行中" else "一键开启") {
                        val u = app.lanLogServer.start(scope)
                        if (u != null) { lanLogUrl = u; lanQr = generateQrBitmap(u, 280) }
                        else onToast("未获取到局域网 IP")
                    }
                }
                item {
                    SettingRow("导出诊断报告到本地", "点击导出 .txt") {
                        OndaDiagnostics.exportToLocalFile(ctx)
                            .onSuccess { onToast("已导出：${it.name}") }
                            .onFailure { onToast("导出失败：${it.message}") }
                    }
                }
                if (settings.isLoggedIn) {
                    item {
                        SettingRow("退出登录 (${settings.nickname.ifBlank { settings.dedeUserId }})", "清除会话") {
                            app.preferences.update { it.copy(sessdata = "", biliJct = "", dedeUserId = "", nickname = "") }
                            onToast("已退出登录")
                        }
                    }
                }
            }

            if (lanQr != null && lanLogUrl != null) {
                Column(
                    Modifier.width(220.dp).fillMaxHeight().background(p.surfaceElevated, RoundedCornerShape(14.dp)).padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("手机扫码看日志", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Image(lanQr!!, contentDescription = null, modifier = Modifier.size(170.dp).clip(RoundedCornerShape(8.dp)))
                    Spacer(Modifier.height(8.dp))
                    Text(lanLogUrl!!, color = p.textSecondary, fontSize = 11.sp)
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingRow(title: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalOndaPalette.current
    var f by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth()
            .onFocusChanged { f = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick(); true
                } else false
            }
            .background(if (f) p.pink else p.surfaceElevated, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = if (f) Color.White else p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(value, color = if (f) Color.White else p.textSecondary, fontSize = 13.sp)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OndaExitConfirmDialog(
    onConfirmExit: () -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalOndaPalette.current
    val noFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(50); runCatching { noFocus.requestFocus() } }

    Box(
        Modifier.fillMaxSize().background(Color(0x55000000))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK) { onDismiss(); true } else false
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.width(360.dp)
                .shadow(24.dp, RoundedCornerShape(22.dp))
                .background(p.surface, RoundedCornerShape(22.dp))
                .border(1.dp, p.border, RoundedCornerShape(22.dp))
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            OndaLittleTvLogo(size = 42.dp, tint = p.pink)
            Text("确认退出 Onda 吗？", color = p.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                OndaFocusPill("否", active = false, modifier = Modifier.weight(1f).focusRequester(noFocus), onClick = onDismiss)
                OndaFocusPill("是", active = true, modifier = Modifier.weight(1f), onClick = onConfirmExit)
            }
        }
    }
}
