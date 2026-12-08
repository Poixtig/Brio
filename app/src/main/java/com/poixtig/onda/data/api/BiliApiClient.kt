package com.poixtig.onda.data.api

import com.poixtig.onda.data.prefs.OndaPreferences
import com.poixtig.onda.data.prefs.CodecPref
import com.poixtig.onda.data.prefs.QualityPref
import java.net.URLEncoder
import com.poixtig.onda.diag.OndaDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class BiliVideoCard(
    val bvid: String,
    val aid: Long = 0L,
    val cid: Long = 0L,
    val title: String,
    val coverUrl: String,
    val authorName: String,
    val authorMid: Long = 0L,
    val durationSec: Long = 0L,
    val viewCount: Long = 0L,
    val danmakuCount: Long = 0L,
    val epId: Long = 0L,
    val seasonId: Long = 0L,
    val isPgc: Boolean = false,
    val pubDate: Long = 0L,
    val isLive: Boolean = false,
    val liveRoomId: Long = 0L,
    val liveAreaName: String = ""
)

data class BiliPageEpisode(
    val cid: Long,
    val page: Int,
    val partTitle: String,
    val durationSec: Long
)

data class BiliVideoDetail(
    val bvid: String,
    val aid: Long,
    val cid: Long,
    val title: String,
    val desc: String,
    val authorName: String,
    val authorMid: Long,
    val likeCount: Long,
    val pages: List<BiliPageEpisode>,
    val pubDate: Long = 0L,
    val viewCount: Long = 0L,
    val danmakuCount: Long = 0L,
    val coinCount: Long = 0L,
    val favCount: Long = 0L,
    val shareCount: Long = 0L,
    val replyCount: Long = 0L,
    val tname: String = "",
    val dimWidth: Int = 0,
    val dimHeight: Int = 0,
    val dimRotate: Int = 0,
    val ugcSeasonTitle: String = "",
    val ugcSeasonEpisodes: List<BiliVideoCard> = emptyList()
)

data class BiliStreamOption(
    val qn: Int,
    val label: String,
    val videoUrl: String,
    val backupVideoUrls: List<String>,
    val audioUrl: String,
    val backupAudioUrls: List<String>,
    val codecId: Int,
    val isDurlFallback: Boolean = false,
    val bandwidth: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: String = "",
    val altVideoUrl: String = "",
    val altCodecId: Int = 0,
    val isLocked: Boolean = false,
    val lockTag: String = ""
) {
    val codecTag: String get() = when (codecId) {
        13 -> "AV1"
        12 -> "HEVC"
        else -> "AVC"
    }
    val displayLabel: String get() = if (isDurlFallback) label else "$label · $codecTag"
}

data class BiliPlayBundle(
    val streams: List<BiliStreamOption>,
    val resumeMs: Long = 0L,
    val opStartMs: Long = 0L,
    val opEndMs: Long = 0L,
    val edStartMs: Long = 0L,
    val edEndMs: Long = 0L
)

data class BiliQrSession(val qrcodeKey: String, val qrUrl: String)

enum class QrPollStatus { WAITING, SCANNED, SUCCESS, EXPIRED, ERROR }
data class BiliQrPollResult(val status: QrPollStatus, val message: String = "")

data class BiliUpProfile(
    val mid: Long,
    val name: String,
    val faceUrl: String,
    val sign: String,
    val fansCount: Long,
    val archiveCount: Long,
    val followingCount: Long = 0L,
    val level: Int = 0,
    val officialTitle: String = ""
)

data class BiliPgcFilterOption(val name: String, val keyword: String)
data class BiliVideoRelation(
    val liked: Boolean = false,
    val coinCount: Int = 0,
    val favoured: Boolean = false
)

data class BiliFavFolderWithState(
    val id: Long,
    val title: String,
    val mediaCount: Int,
    val isFavoured: Boolean
)

data class BiliFavFolder(
    val id: Long,
    val title: String,
    val mediaCount: Int
)

data class BiliCommentEmote(
    val url: String,
    val size: Int = 1
)

data class BiliCommentItem(
    val rpid: Long,
    val uname: String,
    val avatarUrl: String,
    val content: String,
    val likeCount: Long,
    val replyCount: Int,
    val ctimeSec: Long,
    val location: String,
    val isUpLiked: Boolean,
    val emotes: Map<String, BiliCommentEmote> = emptyMap()
)

data class BiliPgcFilterGroup(val field: String, val name: String, val options: List<BiliPgcFilterOption>)

data class BiliPgcSearchItem(
    val seasonId: Long,
    val title: String,
    val coverUrl: String,
    val badge: String,
    val score: String,
    val desc: String,
    val seasonTypeName: String
)

data class BiliPgcEpisode(
    val epId: Long,
    val aid: Long,
    val cid: Long,
    val bvid: String,
    val title: String,
    val longTitle: String,
    val badge: String,
    val coverUrl: String
)

data class BiliPgcSection(
    val id: Long,
    val title: String,
    val episodes: List<BiliPgcEpisode>
)

data class BiliPgcRelatedSeason(
    val seasonId: Long,
    val title: String,
    val badge: String = ""
)

data class BiliPgcSeasonDetail(
    val seasonId: Long,
    val title: String,
    val coverUrl: String,
    val evaluate: String,
    val score: String,
    val statusText: String,
    val episodes: List<BiliPgcEpisode>,
    val sections: List<BiliPgcSection> = emptyList(),
    val seasons: List<BiliPgcRelatedSeason> = emptyList(),
    val isOngoing: Boolean = false,
    val nextTrailer: BiliPgcEpisode? = null
)

data class BiliUserSearchItem(
    val mid: Long,
    val uname: String,
    val faceUrl: String,
    val fans: Long,
    val videos: Int,
    val usign: String
)

enum class BiliLiveArea(val label: String, val parentAreaId: Int) {
    RECOMMEND("推荐直播", 0),
    FOLLOW("关注直播", -1),
    ONLINE_GAME("网游", 2),
    MOBILE_GAME("手游", 3),
    SINGLE_GAME("单机游戏", 6),
    ENTERTAINMENT("娱乐", 1),
    VIRTUAL("虚拟主播", 9),
    RADIO("电台", 5),
    LIFE("生活", 10),
    KNOWLEDGE("知识", 11),
    MATCH("赛事", 13)
}

enum class BiliPartition(val label: String, val rid: Int) {
    ANIME("动画", 1),
    BANGUMI("番剧", 13),
    GUOCHUANG("国创", 167),
    MUSIC("音乐", 3),
    DANCE("舞蹈", 129),
    GAME("游戏", 4),
    KNOWLEDGE("知识", 36),
    TECH("科技", 188),
    SPORTS("运动", 234),
    CAR("汽车", 223),
    LIFE("生活", 160),
    FOOD("美食", 211),
    ANIMAL("动物圈", 217),
    KICHIKU("鬼畜", 119),
    FASHION("时尚", 155),
    ENT("娱乐", 5),
    MOVIE("影视", 181),
    DOC("纪录片", 177)
}

class BiliApiClient(
    val httpClient: OkHttpClient,
    private val prefs: OndaPreferences
) {
    companion object {
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
        const val REFERER = "https://www.bilibili.com/"
    }

    private fun baseReq(url: String): Request.Builder {
        val ck = prefs.settings.value.buildCookieHeader()
        val b = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", REFERER)
            .header("Origin", "https://www.bilibili.com")
            .header("Accept", "application/json, text/plain, */*")
        if (ck.isNotBlank()) b.header("Cookie", ck)
        return b
    }

    suspend fun ensureBootstrap() = withContext(Dispatchers.IO) {
        val st = prefs.settings.value
        if (st.buvid3.isBlank() || st.buvid4.isBlank()) {
            runCatching {
                val req = baseReq("https://api.bilibili.com/x/frontend/finger/spi").get().build()
                httpClient.newCall(req).execute().use { resp ->
                    val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                    val b3 = data?.optString("b_3").orEmpty()
                    val b4 = data?.optString("b_4").orEmpty()
                    if (b3.isNotBlank()) {
                        prefs.update { it.copy(buvid3 = b3, buvid4 = b4) }
                        OndaDiagnostics.log("BiliApi", "SPI buvid initialized")
                    }
                }
            }
        }
        if (!BiliWbiSigner.hasValidKey()) {
            runCatching {
                val req = baseReq("https://api.bilibili.com/x/web-interface/nav").get().build()
                httpClient.newCall(req).execute().use { resp ->
                    val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                    val wbi = data?.optJSONObject("wbi_img")
                    if (wbi != null) {
                        BiliWbiSigner.updateKeys(wbi.optString("img_url"), wbi.optString("sub_url"))
                        OndaDiagnostics.log("BiliApi", "WBI keys refreshed")
                    }
                    val uname = data?.optString("uname").orEmpty()
                    if (uname.isNotBlank()) prefs.update { it.copy(nickname = uname) }
                }
            }
        }
    }

    suspend fun fetchRecommend(freshIdx: Int = 1): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val q = BiliWbiSigner.signQuery(mapOf("ps" to "16", "fresh_type" to "4", "fresh_idx" to freshIdx.toString(), "version" to "1"))
            val url = "https://api.bilibili.com/x/web-interface/wbi/index/top/feed/rcmd?$q"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("item") ?: return@use emptyList()
                val out = ArrayList<BiliVideoCard>(items.length())
                for (i in 0 until items.length()) {
                    val o = items.optJSONObject(i) ?: continue
                    val bvid = o.optString("bvid")
                    if (bvid.isBlank()) continue
                    val owner = o.optJSONObject("owner")
                    val stat = o.optJSONObject("stat")
                    out.add(BiliVideoCard(
                        bvid = bvid,
                        aid = o.optLong("id", 0L),
                        cid = o.optLong("cid", 0L),
                        title = o.optString("title").cleanHtml(),
                        coverUrl = o.optString("pic").fixHttps(),
                        authorName = owner?.optString("name").orEmpty(),
                        authorMid = owner?.optLong("mid", 0L) ?: 0L,
                        durationSec = o.optLong("duration", 0L),
                        viewCount = stat?.optLong("view", 0L) ?: 0L,
                        danmakuCount = stat?.optLong("danmaku", 0L) ?: 0L,
                        pubDate = o.optLong("pubdate", 0L)
                    ))
                }
                OndaDiagnostics.log("Feed", "Recommend idx=$freshIdx count=${out.size}")
                out
            }
        }
    }

    suspend fun fetchPopular(page: Int = 1): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/x/web-interface/popular?pn=$page&ps=30"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val list = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("list") ?: return@use emptyList()
                parseStandardVideoArray(list)
            }
        }
    }

    suspend fun fetchPartition(rid: Int, page: Int = 1): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/x/web-interface/newlist?rid=$rid&pn=$page&ps=30"
            val primary = runCatching {
                httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val list = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("archives") ?: return@use emptyList()
                    parseStandardVideoArray(list)
                }
            }.getOrDefault(emptyList())
            if (primary.size >= 10) {
                OndaDiagnostics.log("Feed", "Partition rid=$rid pn=$page count=${primary.size} via=newlist")
                return@runCatching primary
            }
            val fbUrl = "https://api.bilibili.com/x/web-interface/dynamic/region?rid=$rid&pn=$page&ps=30"
            val fb = httpClient.newCall(baseReq(fbUrl).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val list = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("archives") ?: return@use emptyList()
                parseStandardVideoArray(list)
            }
            OndaDiagnostics.log("Feed", "Partition rid=$rid pn=$page count=${fb.size} via=dynamic_region")
            if (fb.isNotEmpty()) fb else primary
        }
    }

    suspend fun fetchDynamic(): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        if (!prefs.settings.value.isLoggedIn) return@withContext Result.failure(IllegalStateException("请先扫码登录查看关注动态"))
        runCatching {
            val url = "https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/all?type=video"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val items = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("items") ?: return@use emptyList()
                val out = ArrayList<BiliVideoCard>(items.length())
                for (i in 0 until items.length()) {
                    val mods = items.optJSONObject(i)?.optJSONObject("modules") ?: continue
                    val author = mods.optJSONObject("module_author")
                    val archive = mods.optJSONObject("module_dynamic")?.optJSONObject("major")?.optJSONObject("archive") ?: continue
                    val bvid = archive.optString("bvid")
                    if (bvid.isBlank()) continue
                    out.add(BiliVideoCard(
                        bvid = bvid,
                        aid = archive.optString("aid").toLongOrNull() ?: 0L,
                        title = archive.optString("title").cleanHtml(),
                        coverUrl = archive.optString("cover").fixHttps(),
                        authorName = author?.optString("name").orEmpty(),
                        authorMid = author?.optLong("mid", 0L) ?: 0L,
                        durationSec = parseDurationText(archive.optString("duration_text"))
                    ))
                }
                out
            }
        }
    }

    suspend fun fetchHistoryPaged(maxOid: Long = 0L, viewAt: Long = 0L): Result<Triple<List<BiliVideoCard>, Long, Long>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        if (!prefs.settings.value.isLoggedIn) return@withContext Result.failure(IllegalStateException("请先扫码登录查看观看历史"))
        runCatching {
            val cursorParams = if (maxOid > 0L && viewAt > 0L) "&max=$maxOid&view_at=$viewAt" else ""
            val url = "https://api.bilibili.com/x/web-interface/history/cursor?ps=24&type=archive$cursorParams"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                val cursor = data?.optJSONObject("cursor")
                val nextMax = cursor?.optLong("max", 0L) ?: 0L
                val nextViewAt = cursor?.optLong("view_at", 0L) ?: 0L
                val list = data?.optJSONArray("list") ?: return@use Triple(emptyList<BiliVideoCard>(), 0L, 0L)
                val out = ArrayList<BiliVideoCard>(list.length())
                for (i in 0 until list.length()) {
                    val o = list.optJSONObject(i) ?: continue
                    val h = o.optJSONObject("history")
                    val bvid = h?.optString("bvid").orEmpty()
                    if (bvid.isBlank()) continue
                    out.add(BiliVideoCard(
                        bvid = bvid,
                        aid = h?.optLong("oid", 0L) ?: 0L,
                        cid = h?.optLong("cid", 0L) ?: 0L,
                        title = o.optString("title").cleanHtml(),
                        coverUrl = o.optString("cover").fixHttps(),
                        authorName = o.optString("author_name").orEmpty(),
                        authorMid = o.optLong("author_mid", 0L),
                        durationSec = o.optLong("duration", 0L),
                        pubDate = o.optLong("pubdate", 0L).let { if (it > 0L) it else o.optLong("view_at", 0L) }
                    ))
                }
                Triple(out, nextMax, nextViewAt)
            }
        }
    }

    suspend fun fetchHistory(): Result<List<BiliVideoCard>> = fetchHistoryPaged(0L, 0L).map { it.first }

    suspend fun fetchWatchLater(): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        if (!prefs.settings.value.isLoggedIn) return@withContext Result.failure(IllegalStateException("请先扫码登录查看稍后再看"))
        runCatching {
            val url = "https://api.bilibili.com/x/v2/history/toview/web"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val list = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("list") ?: return@use emptyList()
                parseStandardVideoArray(list)
            }
        }
    }

    suspend fun fetchDefaultFavorites(): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        val mid = prefs.settings.value.dedeUserId
        if (!prefs.settings.value.isLoggedIn || mid.isBlank()) return@withContext Result.failure(IllegalStateException("请先扫码登录查看收藏夹"))
        runCatching {
            val fUrl = "https://api.bilibili.com/x/v3/fav/folder/created/list-all?up_mid=$mid"
            val mediaId = httpClient.newCall(baseReq(fUrl).get().build()).execute().use { resp ->
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("list")
                arr?.optJSONObject(0)?.optLong("id", 0L) ?: 0L
            }
            if (mediaId <= 0L) return@runCatching emptyList()
            val rUrl = "https://api.bilibili.com/x/v3/fav/resource/list?media_id=$mediaId&pn=1&ps=20&platform=web"
            httpClient.newCall(baseReq(rUrl).get().build()).execute().use { resp ->
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("medias") ?: return@use emptyList()
                val out = ArrayList<BiliVideoCard>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val bvid = o.optString("bvid")
                    if (bvid.isBlank()) continue
                    val upper = o.optJSONObject("upper")
                    val cnt = o.optJSONObject("cnt_info")
                    out.add(BiliVideoCard(
                        bvid = bvid,
                        aid = o.optLong("id", 0L),
                        title = o.optString("title").cleanHtml(),
                        coverUrl = o.optString("cover").fixHttps(),
                        authorName = upper?.optString("name").orEmpty(),
                        authorMid = upper?.optLong("mid", 0L) ?: 0L,
                        durationSec = o.optLong("duration", 0L),
                        viewCount = cnt?.optLong("play", 0L) ?: 0L,
                        danmakuCount = cnt?.optLong("danmaku", 0L) ?: 0L
                    ))
                }
                out
            }
        }
    }

    private fun avToBv(aid: Long): String {
        if (aid <= 0L) return ""
        val table = "FcwAPNKTMug3GV5Lj7EJnHpWsx4tb8haYeviqBz6rkCy12mUSDQX9RdoZf"
        val xorCode = 23442827791579L
        val maxAid = 1L shl 51
        val chars = charArrayOf('B', 'V', '1', '0', '0', '0', '0', '0', '0', '0', '0', '0')
        var tmp = (maxAid or aid) xor xorCode
        var idx = 11
        while (tmp > 0L && idx >= 3) {
            chars[idx] = table[(tmp % 58L).toInt()]
            tmp /= 58L
            idx--
        }
        val t1 = chars[3]; chars[3] = chars[9]; chars[9] = t1
        val t2 = chars[4]; chars[4] = chars[7]; chars[7] = t2
        return String(chars)
    }

    suspend fun searchVideos(keyword: String, page: Int = 1, order: String = "totalrank"): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val encKw = URLEncoder.encode(keyword, "UTF-8")
            val searchRef = "https://search.bilibili.com/all?keyword=$encKw"
            val q = BiliWbiSigner.signQuery(mapOf("search_type" to "video", "keyword" to keyword, "order" to order, "page" to page.toString(), "page_size" to "24"))
            val url = "https://api.bilibili.com/x/web-interface/wbi/search/type?$q"
            val primary = runCatching {
                httpClient.newCall(
                    baseReq(url)
                        .header("Referer", searchRef)
                        .header("Origin", "https://search.bilibili.com")
                        .get().build()
                ).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val root = JSONObject(resp.body?.string().orEmpty())
                    if (root.optInt("code", -1) != 0) error("code=${root.optInt("code")}")
                    val arr = root.optJSONObject("data")?.optJSONArray("result") ?: return@use emptyList<BiliVideoCard>()
                    parseSearchVideoArray(arr)
                }
            }.onFailure { OndaDiagnostics.log("Search", "wbi_type err=${it.message?.take(40)}") }.getOrNull()
            if (!primary.isNullOrEmpty()) {
                OndaDiagnostics.log("Search", "Video kw=${keyword.take(10)} p=$page count=${primary.size} via=wbi_type")
                return@runCatching primary
            }
            // Tier 2: Bilibili Android App v2 search (immune to Web 412 risk control)
            val appRes = runCatching {
                val appOrder = when (order) { "pubdate" -> "pubdate"; "click" -> "view"; "dm" -> "danmaku"; else -> "default" }
                val appUrl = "https://app.bilibili.com/x/v2/search?keyword=$encKw&order=$appOrder&pn=$page&ps=24&build=7800300&mobi_app=android&platform=android&highlight=0"
                val appReq = okhttp3.Request.Builder()
                    .url(appUrl)
                    .header("User-Agent", "Mozilla/5.0 BiliDroid/7.80.0 (bbcallen@gmail.com) os/android model/TV mobi_app/android build/7800300 channel/bili innerVer/7800310 osVer/11 network/2")
                    .get().build()
                httpClient.newCall(appReq).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val items = root.optJSONObject("data")?.optJSONArray("item") ?: return@use emptyList<BiliVideoCard>()
                    val out = ArrayList<BiliVideoCard>(items.length())
                    for (i in 0 until items.length()) {
                        val o = items.optJSONObject(i) ?: continue
                        if (o.optString("goto") != "av") continue
                        val aid = o.optString("param").toLongOrNull() ?: o.optLong("id", 0L)
                        val rawBv = o.optString("bvid").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                        val bvid = rawBv.ifBlank { avToBv(aid) }
                        if (bvid.isBlank()) continue
                        out.add(BiliVideoCard(
                            bvid = bvid,
                            aid = aid,
                            title = o.optString("title").cleanHtml(),
                            coverUrl = o.optString("cover").fixHttps(),
                            authorName = o.optString("author").cleanHtml(),
                            authorMid = o.optLong("mid", 0L),
                            durationSec = parseDurationStr(o.optString("duration")),
                            viewCount = o.optLong("play", 0L),
                            danmakuCount = o.optLong("danmaku", 0L),
                            pubDate = o.optLong("ptime", 0L)
                        ))
                    }
                    out
                }
            }.onFailure { OndaDiagnostics.log("Search", "app_v2 err=${it.message?.take(40)}") }.getOrNull()
            if (!appRes.isNullOrEmpty()) {
                OndaDiagnostics.log("Search", "Video kw=${keyword.take(10)} p=$page count=${appRes.size} via=app_v2")
                return@runCatching appRes
            }
            // Tier 3: /x/web-interface/search/all/v2
            val fbUrl = "https://api.bilibili.com/x/web-interface/search/all/v2?keyword=$encKw&order=$order&page=$page"
            httpClient.newCall(
                baseReq(fbUrl)
                    .header("Referer", searchRef)
                    .header("Origin", "https://search.bilibili.com")
                    .get().build()
            ).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val resArr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("result") ?: return@use emptyList()
                for (i in 0 until resArr.length()) {
                    val block = resArr.optJSONObject(i) ?: continue
                    if (block.optString("result_type") == "video") {
                        val list = parseSearchVideoArray(block.optJSONArray("data") ?: org.json.JSONArray())
                        OndaDiagnostics.log("Search", "Video kw=${keyword.take(10)} p=$page count=${list.size} via=all_v2")
                        return@use list
                    }
                }
                emptyList()
            }
        }
    }

    private fun parseSearchVideoArray(arr: org.json.JSONArray): List<BiliVideoCard> {
        val out = ArrayList<BiliVideoCard>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val bvid = o.optString("bvid")
            if (bvid.isBlank()) continue
            out.add(BiliVideoCard(
                bvid = bvid,
                aid = o.optLong("aid", o.optLong("id", 0L)),
                title = o.optString("title").cleanHtml(),
                coverUrl = o.optString("pic").fixHttps(),
                authorName = o.optString("author").cleanHtml(),
                authorMid = o.optLong("mid", 0L),
                durationSec = parseDurationStr(o.optString("duration")),
                viewCount = o.optLong("play", 0L),
                danmakuCount = o.optLong("video_review", 0L),
                pubDate = o.optLong("pubdate", 0L)
            ))
        }
        return out
    }

    private fun parseDurationStr(s: String): Long {
        val parts = s.trim().split(":")
        return when (parts.size) {
            2 -> (parts[0].toLongOrNull() ?: 0L) * 60L + (parts[1].toLongOrNull() ?: 0L)
            3 -> (parts[0].toLongOrNull() ?: 0L) * 3600L + (parts[1].toLongOrNull() ?: 0L) * 60L + (parts[2].toLongOrNull() ?: 0L)
            else -> s.toLongOrNull() ?: 0L
        }
    }

    suspend fun fetchVideoDetail(bvid: String): Result<BiliVideoDetail> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val q = BiliWbiSigner.signQuery(mapOf("bvid" to bvid))
            val url = "https://api.bilibili.com/x/web-interface/wbi/view?$q"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data") ?: error("视频详情为空")
                val owner = data.optJSONObject("owner")
                val stat = data.optJSONObject("stat")
                val pagesArr = data.optJSONArray("pages")
                val eps = ArrayList<BiliPageEpisode>()
                if (pagesArr != null) {
                    for (i in 0 until pagesArr.length()) {
                        val p = pagesArr.optJSONObject(i) ?: continue
                        eps.add(BiliPageEpisode(
                            cid = p.optLong("cid", 0L),
                            page = p.optInt("page", i + 1),
                            partTitle = p.optString("part").ifBlank { "P${i + 1}" },
                            durationSec = p.optLong("duration", 0L)
                        ))
                    }
                }
                BiliVideoDetail(
                    bvid = data.optString("bvid", bvid),
                    aid = data.optLong("aid", 0L),
                    cid = data.optLong("cid", eps.firstOrNull()?.cid ?: 0L),
                    title = data.optString("title").cleanHtml(),
                    desc = data.optString("desc"),
                    authorName = owner?.optString("name").orEmpty(),
                    authorMid = owner?.optLong("mid", 0L) ?: 0L,
                    likeCount = stat?.optLong("like", 0L) ?: 0L,
                    pages = eps,
                    pubDate = data.optLong("pubdate", 0L),
                    viewCount = stat?.optLong("view", 0L) ?: 0L,
                    danmakuCount = stat?.optLong("danmaku", 0L) ?: 0L,
                    coinCount = stat?.optLong("coin", 0L) ?: 0L,
                    favCount = stat?.optLong("favorite", 0L) ?: 0L,
                    shareCount = stat?.optLong("share", 0L) ?: 0L,
                    replyCount = stat?.optLong("reply", 0L) ?: 0L,
                    tname = data.optString("tname"),
                    dimWidth = data.optJSONObject("dimension")?.optInt("width", 0) ?: 0,
                    dimHeight = data.optJSONObject("dimension")?.optInt("height", 0) ?: 0,
                    dimRotate = data.optJSONObject("dimension")?.optInt("rotate", 0) ?: 0,
                    ugcSeasonTitle = data.optJSONObject("ugc_season")?.optString("title").orEmpty(),
                    ugcSeasonEpisodes = run {
                        val ugc = data.optJSONObject("ugc_season") ?: return@run emptyList<BiliVideoCard>()
                        val secs = ugc.optJSONArray("sections") ?: return@run emptyList<BiliVideoCard>()
                        val list = ArrayList<BiliVideoCard>()
                        val ownerName = owner?.optString("name").orEmpty()
                        val ownerMid = owner?.optLong("mid", 0L) ?: 0L
                        for (si in 0 until secs.length()) {
                            val eps = secs.optJSONObject(si)?.optJSONArray("episodes") ?: continue
                            for (ei in 0 until eps.length()) {
                                val ep = eps.optJSONObject(ei) ?: continue
                                val ebvid = ep.optString("bvid")
                                if (ebvid.isBlank()) continue
                                val arc = ep.optJSONObject("arc")
                                list.add(BiliVideoCard(
                                    bvid = ebvid,
                                    aid = ep.optLong("aid", 0L),
                                    cid = ep.optLong("cid", 0L),
                                    title = ep.optString("title").ifBlank { arc?.optString("title").orEmpty() },
                                    coverUrl = (arc?.optString("pic").orEmpty()).fixHttps(),
                                    authorName = ownerName,
                                    authorMid = ownerMid,
                                    durationSec = arc?.optLong("duration", 0L) ?: 0L,
                                    viewCount = arc?.optJSONObject("stat")?.optLong("view", 0L) ?: 0L
                                ))
                            }
                        }
                        list
                    }
                )
            }
        }
    }

    suspend fun fetchRelatedVideos(bvid: String): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/x/web-interface/archive/related?bvid=$bvid"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: return@use emptyList()
                parseStandardVideoArray(arr).take(16)
            }
        }
    }

    suspend fun fetchHotSearch(): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://s.search.bilibili.com/main/hotword"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("list") ?: return@use emptyList()
                val out = ArrayList<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val kw = o.optString("keyword").ifBlank { o.optString("show_name") }
                    if (kw.isNotBlank()) out.add(kw)
                }
                out
            }
        }
    }

    suspend fun fetchSearchSuggest(term: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val clean = term.trim()
        if (clean.isBlank()) return@withContext Result.success(emptyList())
        runCatching {
            val enc = URLEncoder.encode(clean, "UTF-8")
            val url = "https://s.search.bilibili.com/main/suggest?term=$enc&main_ver=v1"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val tags = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("result")?.optJSONArray("tag") ?: return@use emptyList()
                val out = ArrayList<String>(tags.length())
                for (i in 0 until tags.length()) {
                    val v = tags.optJSONObject(i)?.optString("value").orEmpty()
                    if (v.isNotBlank()) out.add(v)
                }
                out.take(8)
            }
        }
    }

    suspend fun fetchPlayBundle(bvid: String, cid: Long, pref: QualityPref, codecPref: CodecPref): Result<BiliPlayBundle> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val resumeMs = runCatching {
                val q2 = BiliWbiSigner.signQuery(mapOf("bvid" to bvid, "cid" to cid.toString()))
                httpClient.newCall(baseReq("https://api.bilibili.com/x/player/wbi/v2?$q2").get().build()).execute().use { r2 ->
                    val d2 = JSONObject(r2.body?.string().orEmpty()).optJSONObject("data")
                    d2?.optLong("last_play_time", 0L) ?: 0L
                }
            }.getOrDefault(0L)

            val q = BiliWbiSigner.signQuery(mapOf(
                "bvid" to bvid,
                "cid" to cid.toString(),
                "qn" to pref.qn.toString(),
                "fnval" to "4048",
                "fourk" to "1"
            ))
            val url = "https://api.bilibili.com/x/player/wbi/playurl?$q"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data") ?: error("无法获取播放地址")
                val dash = data.optJSONObject("dash")
                val out = ArrayList<BiliStreamOption>()
                if (dash != null) {
                    val audios = dash.optJSONArray("audio")
                    var bestAudioUrl = ""
                    var bestAudioBackups = emptyList<String>()
                    var bestAudioBw = -1L
                    if (audios != null) {
                        for (i in 0 until audios.length()) {
                            val a = audios.optJSONObject(i) ?: continue
                            val bw = a.optLong("bandwidth", 0L)
                            val u = a.optString("baseUrl").ifBlank { a.optString("base_url") }
                            if (u.isNotBlank() && bw > bestAudioBw) {
                                bestAudioBw = bw
                                val ranked = rankCdnUrls(u, jsonStrList(a.optJSONArray("backupUrl") ?: a.optJSONArray("backup_url")))
                                bestAudioUrl = ranked.first()
                                bestAudioBackups = ranked.drop(1)
                            }
                        }
                    }
                    // Prefer Dolby Atmos / Hi-Res FLAC audio tracks when available (with standard AAC as backup!)
                    val dolbyArr = dash.optJSONObject("dolby")?.optJSONArray("audio")
                    val flacObj = dash.optJSONObject("flac")?.optJSONObject("audio")
                    val hiAudioObj = dolbyArr?.optJSONObject(0) ?: flacObj
                    if (hiAudioObj != null) {
                        val hiUrl = hiAudioObj.optString("baseUrl").ifBlank { hiAudioObj.optString("base_url") }
                        if (hiUrl.isNotBlank()) {
                            val rankedHi = rankCdnUrls(hiUrl, jsonStrList(hiAudioObj.optJSONArray("backupUrl") ?: hiAudioObj.optJSONArray("backup_url")))
                            val prevBest = bestAudioUrl
                            bestAudioUrl = rankedHi.first()
                            bestAudioBackups = rankedHi.drop(1) + listOfNotNull(prevBest.takeIf { it.isNotBlank() }) + bestAudioBackups
                        }
                    }
                    val videos = dash.optJSONArray("video")
                    val grouped = LinkedHashMap<Int, MutableList<JSONObject>>()
                    if (videos != null) {
                        for (i in 0 until videos.length()) {
                            val v = videos.optJSONObject(i) ?: continue
                            val id = v.optInt("id", 0)
                            grouped.getOrPut(id) { mutableListOf() }.add(v)
                        }
                    }
                    for ((qn, list) in grouped.entries.sortedByDescending { it.key }) {
                        val avc = list.firstOrNull { it.optInt("codecid") == 7 }
                        val hevc = list.firstOrNull { it.optInt("codecid") == 12 }
                        val av1 = list.firstOrNull { it.optInt("codecid") == 13 }
                        val chosen = when (codecPref) {
                            CodecPref.AVC -> avc ?: hevc ?: av1 ?: list.first()
                            CodecPref.HEVC -> hevc ?: avc ?: av1 ?: list.first()
                            CodecPref.AV1 -> av1 ?: hevc ?: avc ?: list.first()
                            CodecPref.AUTO -> hevc ?: avc ?: av1 ?: list.first()
                        }
                        val alt = when (chosen.optInt("codecid")) {
                            12 -> avc ?: av1
                            13 -> hevc ?: avc
                            else -> hevc ?: av1
                        }
                        val rawV = chosen.optString("baseUrl").ifBlank { chosen.optString("base_url") }
                        if (rawV.isBlank()) continue
                        val rankedV = rankCdnUrls(rawV, jsonStrList(chosen.optJSONArray("backupUrl") ?: chosen.optJSONArray("backup_url")))
                        val altRaw = alt?.let { it.optString("baseUrl").ifBlank { it.optString("base_url") } }.orEmpty()
                        val altBest = if (altRaw.isNotBlank()) rankCdnUrls(altRaw, jsonStrList(alt?.optJSONArray("backupUrl") ?: alt?.optJSONArray("backup_url"))).first() else ""
                        out.add(BiliStreamOption(
                            qn = qn,
                            label = qnLabel(qn),
                            videoUrl = rankedV.first(),
                            backupVideoUrls = rankedV.drop(1),
                            audioUrl = bestAudioUrl,
                            backupAudioUrls = bestAudioBackups,
                            codecId = chosen.optInt("codecid", 7),
                            bandwidth = chosen.optLong("bandwidth", 0L),
                            width = chosen.optInt("width", 0),
                            height = chosen.optInt("height", 0),
                            frameRate = chosen.optString("frameRate").ifBlank { chosen.optString("frame_rate") },
                            altVideoUrl = altBest,
                            altCodecId = alt?.optInt("codecid", 0) ?: 0
                        ))
                    }
                }
                if (out.isEmpty()) {
                    val durl = data.optJSONArray("durl")?.optJSONObject(0)
                    val u = durl?.optString("url").orEmpty()
                    if (u.isNotBlank()) {
                        out.add(BiliStreamOption(80, "标清 MP4", u, emptyList(), "", emptyList(), 7, isDurlFallback = true))
                    }
                }
                if (out.isEmpty()) error("未解析到可用音视频流")
                OndaDiagnostics.log("Player", "PlayUrl ok bvid=$bvid streams=${out.size} resumeMs=$resumeMs")
                if (out.isNotEmpty()) appendLockedQualities(data, out)
                BiliPlayBundle(out, resumeMs)
            }
        }
    }

    suspend fun reportHeartbeat(aid: Long, cid: Long, playedSec: Long) = withContext(Dispatchers.IO) {
        val st = prefs.settings.value
        if (!st.isLoggedIn || aid <= 0L || cid <= 0L) return@withContext
        runCatching {
            val form = FormBody.Builder()
                .add("aid", aid.toString())
                .add("cid", cid.toString())
                .add("played_time", playedSec.toString())
                .add("csrf", st.biliJct)
                .build()
            val req = baseReq("https://api.bilibili.com/x/click-interface/web/heartbeat").post(form).build()
            httpClient.newCall(req).execute().close()
        }
    }

    suspend fun addToWatchLater(bvid: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val s = prefs.settings.value
            if (!s.isLoggedIn || s.biliJct.isBlank()) throw IllegalStateException("请先扫码登录 B 站账号")
            val form = okhttp3.FormBody.Builder()
                .add("bvid", bvid)
                .add("csrf", s.biliJct)
                .build()
            val req = baseReq("https://api.bilibili.com/x/v2/history/toview/add").post(form).build()
            httpClient.newCall(req).execute().use { resp ->
                val root = org.json.JSONObject(resp.body?.string().orEmpty())
                val code = root.optInt("code", -1)
                if (code == 0) "已加入「稍后再看」"
                else throw IllegalStateException(root.optString("message").ifBlank { "加入失败 ($code)" })
            }
        }
    }

    suspend fun likeVideo(bvid: String, like: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        val st = prefs.settings.value
        if (!st.isLoggedIn || st.biliJct.isBlank()) return@withContext Result.failure(IllegalStateException("请先扫码登录后再点赞"))
        runCatching {
            val form = FormBody.Builder()
                .add("bvid", bvid)
                .add("like", if (like) "1" else "2")
                .add("csrf", st.biliJct)
                .build()
            val req = baseReq("https://api.bilibili.com/x/web-interface/archive/like").post(form).build()
            httpClient.newCall(req).execute().use { resp ->
                val obj = JSONObject(resp.body?.string().orEmpty())
                val code = obj.optInt("code", -1)
                if (code == 0 || code == 65006) true
                else error(obj.optString("message").ifBlank { "点赞失败 (code=$code)" })
            }
        }
    }

    suspend fun dislikeVideo(bvid: String, dislike: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        val st = prefs.settings.value
        if (!st.isLoggedIn || st.biliJct.isBlank()) return@withContext Result.failure(IllegalStateException("请先扫码登录后再点踩"))
        runCatching {
            val form = FormBody.Builder()
                .add("bvid", bvid)
                .add("like", if (dislike) "3" else "4")
                .add("csrf", st.biliJct)
                .build()
            val req = baseReq("https://api.bilibili.com/x/web-interface/archive/like").post(form).build()
            httpClient.newCall(req).execute().use { resp ->
                val obj = JSONObject(resp.body?.string().orEmpty())
                val code = obj.optInt("code", -1)
                if (code == 0 || code == 65006) true
                else error(obj.optString("message").ifBlank { "点踩失败 (code=$code)" })
            }
        }
    }

    suspend fun generateQrLogin(): Result<BiliQrSession> = withContext(Dispatchers.IO) {
        runCatching {
            val req = baseReq("https://passport.bilibili.com/x/passport-login/web/qrcode/generate").get().build()
            httpClient.newCall(req).execute().use { resp ->
                val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data") ?: error("获取二维码失败")
                BiliQrSession(data.getString("qrcode_key"), data.getString("url"))
            }
        }
    }

    suspend fun pollQrLogin(qrcodeKey: String): BiliQrPollResult = withContext(Dispatchers.IO) {
        runCatching {
            val req = baseReq("https://passport.bilibili.com/x/passport-login/web/qrcode/poll?qrcode_key=$qrcodeKey").get().build()
            httpClient.newCall(req).execute().use { resp ->
                val setCookies = resp.headers("Set-Cookie")
                val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                val code = data?.optInt("code", -1) ?: -1
                when (code) {
                    86101 -> BiliQrPollResult(QrPollStatus.WAITING, "请使用手机哔哩哔哩 App 扫码")
                    86090 -> BiliQrPollResult(QrPollStatus.SCANNED, "已扫码，请在手机上确认登录")
                    86038 -> BiliQrPollResult(QrPollStatus.EXPIRED, "二维码已过期，请刷新")
                    0 -> {
                        var sess = ""
                        var jct = ""
                        var uid = ""
                        for (c in setCookies) {
                            val kv = c.substringBefore(";").trim()
                            when {
                                kv.startsWith("SESSDATA=") -> sess = kv.substringAfter("SESSDATA=")
                                kv.startsWith("bili_jct=") -> jct = kv.substringAfter("bili_jct=")
                                kv.startsWith("DedeUserID=") -> uid = kv.substringAfter("DedeUserID=")
                            }
                        }
                        if (sess.isNotBlank()) {
                            prefs.update { it.copy(sessdata = sess, biliJct = jct, dedeUserId = uid) }
                            OndaDiagnostics.log("Auth", "QR login success uid=$uid")
                            ensureBootstrap()
                            BiliQrPollResult(QrPollStatus.SUCCESS, "登录成功")
                        } else {
                            BiliQrPollResult(QrPollStatus.ERROR, "未获取到会话 Cookie")
                        }
                    }
                    else -> BiliQrPollResult(QrPollStatus.ERROR, data?.optString("message").orEmpty())
                }
            }
        }.getOrElse { BiliQrPollResult(QrPollStatus.ERROR, it.message ?: "轮询异常") }
    }

    private fun parseStandardVideoArray(arr: org.json.JSONArray): List<BiliVideoCard> {
        val out = ArrayList<BiliVideoCard>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val bvid = o.optString("bvid")
            if (bvid.isBlank()) continue
            val owner = o.optJSONObject("owner")
            val stat = o.optJSONObject("stat")
            out.add(BiliVideoCard(
                bvid = bvid,
                aid = o.optLong("aid", 0L),
                cid = o.optLong("cid", 0L),
                title = o.optString("title").cleanHtml(),
                coverUrl = o.optString("pic").fixHttps(),
                authorName = owner?.optString("name").orEmpty(),
                authorMid = owner?.optLong("mid", 0L) ?: 0L,
                durationSec = o.optLong("duration", 0L),
                viewCount = stat?.optLong("view", 0L) ?: 0L,
                danmakuCount = stat?.optLong("danmaku", 0L) ?: 0L,
                pubDate = o.optLong("pubdate", 0L)
            ))
        }
        return out
    }

    private fun jsonStrList(arr: org.json.JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.startsWith("http")) out.add(s)
        }
        return out
    }


    private fun appendLockedQualities(data: JSONObject, out: MutableList<BiliStreamOption>) {
        val existingQns = out.map { it.qn }.toHashSet()
        val labelMap = HashMap<Int, String>()
        val sf = data.optJSONArray("support_formats")
        if (sf != null) {
            for (i in 0 until sf.length()) {
                val obj = sf.optJSONObject(i) ?: continue
                val q = obj.optInt("quality", 0)
                val desc = obj.optString("new_description").ifBlank { obj.optString("display_desc") }
                if (q > 0 && desc.isNotBlank()) labelMap[q] = desc
            }
        }
        val aq = data.optJSONArray("accept_quality")
        val ad = data.optJSONArray("accept_description")
        if (aq != null) {
            for (i in 0 until aq.length()) {
                val q = aq.optInt(i, 0)
                if (q <= 0 || q in existingQns) continue
                val desc = labelMap[q] ?: ad?.optString(i)?.takeIf { it.isNotBlank() } ?: qnLabel(q)
                val tag = if (q >= 112) "大会员" else if (q == 80) "需登录" else ""
                if (tag.isNotBlank()) {
                    existingQns.add(q)
                    out.add(BiliStreamOption(
                        qn = q,
                        label = desc,
                        videoUrl = "",
                        backupVideoUrls = emptyList(),
                        audioUrl = "",
                        backupAudioUrls = emptyList(),
                        codecId = 0,
                        isLocked = true,
                        lockTag = tag
                    ))
                }
            }
        }
        out.sortByDescending { it.qn }
    }

    private fun qnLabel(qn: Int): String = when (qn) {
        127 -> "8K 超高清"
        126 -> "杜比视界"
        125 -> "HDR 真彩"
        120 -> "4K 超清"
        116 -> "1080P 60帧"
        112 -> "1080P 高码率"
        80 -> "1080P 高清"
        64 -> "720P 高清"
        32 -> "480P 清晰"
        16 -> "360P 流畅"
        else -> "${qn}P"
    }

    private fun parseDurationText(txt: String): Long {
        val parts = txt.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0L
        }
    }

    private fun String.cleanHtml(): String = this.replace(Regex("<[^>]+>"), "").replace("&amp;", "&").replace("&quot;", "\u0022").replace("&lt;", "<").replace("&gt;", ">").trim()

    /** 个人追番 (type=1) / 追剧 (type=2) 列表 */
    suspend fun fetchUserFollowPgc(type: Int = 1, page: Int = 1): Result<List<BiliPgcSearchItem>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val mid = prefs.settings.value.dedeUserId.toLongOrNull() ?: 0L
            if (mid <= 0L) error("请先扫码登录查看追番/追剧")
            val url = "https://api.bilibili.com/x/space/bangumi/follow/list?type=$type&follow_status=0&pn=$page&ps=24&vmid=$mid"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val root = JSONObject(resp.body?.string().orEmpty())
                if (root.optInt("code", -1) != 0) error(root.optString("message").ifBlank { "获取追番列表失败" })
                val arr = root.optJSONObject("data")?.optJSONArray("list") ?: return@use emptyList()
                val out = ArrayList<BiliPgcSearchItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val sid = o.optLong("season_id", 0L)
                    if (sid <= 0L) continue
                    val prog = o.optString("progress").ifBlank { o.optJSONObject("new_ep")?.optString("index_show").orEmpty() }
                    out.add(BiliPgcSearchItem(
                        seasonId = sid,
                        title = o.optString("title"),
                        coverUrl = o.optString("cover").fixHttps(),
                        badge = o.optString("badge").ifBlank { o.optString("season_type_name") },
                        score = "",
                        desc = prog,
                        seasonTypeName = o.optString("season_type_name")
                    ))
                }
                out
            }
        }
    }

    /** 直播列表：0=推荐直播(getMoreRecList), -1=关注直播(GetWebList), >0=分区直播(/room/v1/Area/getRoomList，均无需 WBI!) */
    suspend fun fetchLiveList(parentAreaId: Int = 0, page: Int = 1): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val liveHeaders = { u: String ->
                baseReq(u).header("Referer", "https://live.bilibili.com/").header("Origin", "https://live.bilibili.com").get().build()
            }
            when {
                parentAreaId == -1 -> {
                    if (!prefs.settings.value.isLoggedIn) error("请先扫码登录查看关注直播")
                    val url = "https://api.live.bilibili.com/xlive/web-ucenter/v1/xfetter/GetWebList?hit_ab=false&page=$page&page_size=20"
                    httpClient.newCall(liveHeaders(url)).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("list") ?: return@use emptyList()
                        val out = ArrayList<BiliVideoCard>(arr.length())
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val rid = o.optLong("roomid", o.optLong("room_id", 0L))
                            if (rid <= 0L) continue
                            out.add(BiliVideoCard(
                                bvid = "live_$rid",
                                title = o.optString("title"),
                                coverUrl = o.optString("cover_from_user").ifBlank { o.optString("keyframe") }.ifBlank { o.optString("face") }.fixHttps(),
                                authorName = o.optString("uname"),
                                authorMid = o.optLong("uid", 0L),
                                viewCount = o.optLong("online", 0L),
                                isLive = true,
                                liveRoomId = rid,
                                liveAreaName = o.optString("area_name_v2").ifBlank { o.optString("area_name") }
                            ))
                        }
                        OndaDiagnostics.log("Live", "Follow p=$page count=${out.size}")
                        out
                    }
                }
                parentAreaId == 0 -> {
                    val out = ArrayList<BiliVideoCard>(28)
                    val seen = HashSet<Long>()
                    if (page == 1) {
                        runCatching {
                            val recUrl = "https://api.live.bilibili.com/xlive/web-interface/v1/webMain/getMoreRecList?platform=web"
                            httpClient.newCall(liveHeaders(recUrl)).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("recommend_room_list")
                                    if (arr != null) {
                                        for (i in 0 until arr.length()) {
                                            val o = arr.optJSONObject(i) ?: continue
                                            val rid = o.optLong("roomid", 0L)
                                            if (rid <= 0L || !seen.add(rid)) continue
                                            out.add(BiliVideoCard(
                                                bvid = "live_$rid",
                                                title = o.optString("title"),
                                                coverUrl = o.optString("cover").ifBlank { o.optString("keyframe") }.fixHttps(),
                                                authorName = o.optString("uname"),
                                                authorMid = o.optLong("uid", 0L),
                                                viewCount = o.optLong("online", 0L),
                                                isLive = true,
                                                liveRoomId = rid,
                                                liveAreaName = o.optString("area_v2_name").ifBlank { o.optString("area_v2_parent_name") }
                                            ))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // Always top up with global hot live rooms (parent_area_id=0) so 推荐直播 is always full & supports paging!
                    val hotUrl = "https://api.live.bilibili.com/room/v1/Area/getRoomList?parent_area_id=0&area_id=0&page=$page&page_size=24&sort_type=online"
                    httpClient.newCall(liveHeaders(hotUrl)).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data")
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    val o = arr.optJSONObject(i) ?: continue
                                    val rid = o.optLong("roomid", 0L)
                                    if (rid <= 0L || !seen.add(rid)) continue
                                    out.add(BiliVideoCard(
                                        bvid = "live_$rid",
                                        title = o.optString("title"),
                                        coverUrl = o.optString("user_cover").ifBlank { o.optString("system_cover") }.ifBlank { o.optString("cover") }.fixHttps(),
                                        authorName = o.optString("uname"),
                                        authorMid = o.optLong("uid", 0L),
                                        viewCount = o.optLong("online", 0L),
                                        isLive = true,
                                        liveRoomId = rid,
                                        liveAreaName = o.optString("area_name").ifBlank { o.optString("parent_name") }
                                    ))
                                }
                            }
                        }
                    }
                    OndaDiagnostics.log("Live", "Recommend p=$page count=${out.size}")
                    out
                }
                else -> {
                    val url = "https://api.live.bilibili.com/room/v1/Area/getRoomList?parent_area_id=$parentAreaId&area_id=0&page=$page&page_size=24&sort_type=online"
                    httpClient.newCall(liveHeaders(url)).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: return@use emptyList()
                        val out = ArrayList<BiliVideoCard>(arr.length())
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val rid = o.optLong("roomid", 0L)
                            if (rid <= 0L) continue
                            out.add(BiliVideoCard(
                                bvid = "live_$rid",
                                title = o.optString("title"),
                                coverUrl = o.optString("user_cover").ifBlank { o.optString("system_cover") }.ifBlank { o.optString("cover") }.fixHttps(),
                                authorName = o.optString("uname"),
                                authorMid = o.optLong("uid", 0L),
                                viewCount = o.optLong("online", 0L),
                                isLive = true,
                                liveRoomId = rid,
                                liveAreaName = o.optString("area_name").ifBlank { o.optString("parent_name") }
                            ))
                        }
                        OndaDiagnostics.log("Live", "Area=$parentAreaId p=$page count=${out.size}")
                        out
                    }
                }
            }
        }
    }

    /** 解析 B 站直播间实时播放流（优先 HLS fmp4/ts，其次 FLV 兜底） */
    suspend fun fetchLivePlayBundle(roomId: Long, pref: QualityPref = QualityPref.AUTO): Result<List<BiliStreamOption>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val qn = when (pref) {
                QualityPref.Q_8K, QualityPref.Q_DOLBY, QualityPref.Q_HDR, QualityPref.Q_4K, QualityPref.Q_1080P60, QualityPref.Q_1080P_PLUS -> 10000
                QualityPref.Q_1080P -> 400
                QualityPref.Q_720P -> 250
                else -> 10000
            }
            val url = "https://api.live.bilibili.com/xlive/web-room/v2/index/getRoomPlayInfo?room_id=$roomId&protocol=0,1&format=0,1,2&codec=0,1&qn=$qn&platform=web&ptype=8"
            val req = baseReq(url).header("Referer", "https://live.bilibili.com/$roomId").get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val root = JSONObject(resp.body?.string().orEmpty())
                if (root.optInt("code", -1) != 0) error(root.optString("message").ifBlank { "获取直播流失败" })
                val data = root.optJSONObject("data") ?: error("直播间数据为空")
                if (data.optInt("live_status", 1) != 1) error("当前主播未开播")
                val streams = data.optJSONObject("playurl_info")?.optJSONObject("playurl")?.optJSONArray("stream")
                    ?: error("暂无可用直播流")
                val out = ArrayList<BiliStreamOption>()
                // Prefer http_hls (protocol_name == "http_hls") first, then http_stream (flv)
                val protoOrder = listOf("http_stream", "http_hls")
                for (targetProto in protoOrder) {
                    for (si in 0 until streams.length()) {
                        val sObj = streams.optJSONObject(si) ?: continue
                        if (sObj.optString("protocol_name") != targetProto) continue
                        val formats = sObj.optJSONArray("format") ?: continue
                        for (fi in 0 until formats.length()) {
                            val fObj = formats.optJSONObject(fi) ?: continue
                            val fmtName = fObj.optString("format_name")
                            val codecs = fObj.optJSONArray("codec") ?: continue
                            for (ci in 0 until codecs.length()) {
                                val cObj = codecs.optJSONObject(ci) ?: continue
                                val baseUrl = cObj.optString("base_url")
                                val urlInfos = cObj.optJSONArray("url_info") ?: continue
                                val urls = ArrayList<String>(urlInfos.length())
                                for (ui in 0 until urlInfos.length()) {
                                    val uo = urlInfos.optJSONObject(ui) ?: continue
                                    val host = uo.optString("host")
                                    val extra = uo.optString("extra")
                                    if (host.isNotBlank() && baseUrl.isNotBlank()) urls.add(host + baseUrl + extra)
                                }
                                if (urls.isNotEmpty()) {
                                    val curQn = cObj.optInt("current_qn", 10000)
                                    val lbl = when {
                                        curQn >= 10000 -> "原画 (${fmtName.uppercase()})"
                                        curQn >= 400 -> "蓝光 (${fmtName.uppercase()})"
                                        curQn >= 250 -> "超清 (${fmtName.uppercase()})"
                                        else -> "高清 (${fmtName.uppercase()})"
                                    }
                                    out.add(BiliStreamOption(
                                        qn = curQn,
                                        label = lbl,
                                        videoUrl = urls.first(),
                                        backupVideoUrls = urls.drop(1),
                                        audioUrl = "",
                                        backupAudioUrls = emptyList(),
                                        codecId = if (cObj.optString("codec_name").contains("hevc", true)) 12 else 7,
                                        isDurlFallback = true
                                    ))
                                }
                            }
                        }
                    }
                }
                if (out.isEmpty()) error("未解析到可用直播播放地址")
                OndaDiagnostics.log("Live", "PlayUrl ok room=$roomId streams=${out.size}")
                out
            }
        }
    }

    /** 搜索 UP 主 / 用户 */
    suspend fun searchUsers(keyword: String, page: Int = 1): Result<List<BiliUserSearchItem>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val signed = BiliWbiSigner.signQuery(mapOf("search_type" to "bili_user", "keyword" to keyword, "page" to page.toString(), "page_size" to "20"))
            val url = "https://api.bilibili.com/x/web-interface/wbi/search/type?$signed"
            httpClient.newCall(baseReq(url).header("Referer", "https://search.bilibili.com/").get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("result") ?: return@use emptyList()
                val out = ArrayList<BiliUserSearchItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mid = o.optLong("mid", 0L)
                    if (mid <= 0L) continue
                    out.add(BiliUserSearchItem(
                        mid = mid,
                        uname = o.optString("uname").cleanHtml(),
                        faceUrl = o.optString("upic").fixHttps(),
                        fans = o.optLong("fans", 0L),
                        videos = o.optInt("videos", 0),
                        usign = o.optString("usign").cleanHtml()
                    ))
                }
                out
            }
        }
    }

    /** 搜索直播间 */
    suspend fun searchLiveRooms(keyword: String, page: Int = 1): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val signed = BiliWbiSigner.signQuery(mapOf("search_type" to "live_room", "keyword" to keyword, "page" to page.toString(), "page_size" to "20"))
            val url = "https://api.bilibili.com/x/web-interface/wbi/search/type?$signed"
            httpClient.newCall(baseReq(url).header("Referer", "https://search.bilibili.com/").get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("result") ?: return@use emptyList()
                val out = ArrayList<BiliVideoCard>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val rid = o.optLong("roomid", 0L)
                    if (rid <= 0L) continue
                    out.add(BiliVideoCard(
                        bvid = "live_$rid",
                        title = o.optString("title").cleanHtml(),
                        coverUrl = o.optString("user_cover").ifBlank { o.optString("cover") }.fixHttps(),
                        authorName = o.optString("uname").cleanHtml(),
                        authorMid = o.optLong("uid", 0L),
                        viewCount = o.optLong("online", 0L),
                        isLive = true,
                        liveRoomId = rid,
                        liveAreaName = o.optString("cate_name").cleanHtml()
                    ))
                }
                out
            }
        }
    }

    private fun String.fixHttps(): String = when {
        startsWith("//") -> "https:$this"
        startsWith("http://") -> replaceFirst("http://", "https://")
        else -> this
    }

    suspend fun fetchPlayDurlFallback(bvid: String, cid: Long): BiliStreamOption? = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val q = BiliWbiSigner.signQuery(mapOf("bvid" to bvid, "cid" to cid.toString(), "qn" to "64", "fnval" to "1", "platform" to "html5"))
            val url = "https://api.bilibili.com/x/player/wbi/playurl?$q"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                val durl = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("durl")?.optJSONObject(0)
                val u = durl?.optString("url").orEmpty()
                if (u.startsWith("http")) {
                    OndaDiagnostics.log("Player", "Durl MP4 fallback ready bvid=$bvid")
                    BiliStreamOption(64, "兼容 MP4", u, emptyList(), "", emptyList(), 7, isDurlFallback = true)
                } else null
            }
        }.getOrNull()
    }

    private fun rankCdnUrls(primary: String, backups: List<String>): List<String> {
        val all = (listOf(primary) + backups).filter { it.startsWith("http") }.distinct()
        if (all.size <= 1) return all
        fun score(u: String): Int {
            val h = u.lowercase()
            return when {
                h.contains("mcdn.bilivideo") || h.contains("szbdyd.com") || h.contains("pcdn") -> 3
                h.contains("upos-sz-mirror") || h.contains("upos-hz-mirror") -> 0
                h.contains("bilivideo.com") -> 1
                else -> 2
            }
        }
        return all.sortedBy { score(it) }
    }

    suspend fun tripleVideo(bvid: String): Result<String> = withContext(Dispatchers.IO) {
        val jct = prefs.settings.value.biliJct
        if (!prefs.settings.value.isLoggedIn || jct.isBlank()) {
            return@withContext Result.failure(IllegalStateException("请先扫码登录以使用一键三连"))
        }
        runCatching {
            val body = FormBody.Builder()
                .add("bvid", bvid)
                .add("csrf", jct)
                .build()
            val req = baseReq("https://api.bilibili.com/x/web-interface/archive/like/triple").post(body).build()
            httpClient.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty())
                val code = json.optInt("code", -1)
                if (code == 0) {
                    val d = json.optJSONObject("data")
                    val like = d?.optBoolean("like", true) ?: true
                    val coin = d?.optBoolean("coin", true) ?: true
                    val fav = d?.optBoolean("fav", true) ?: true
                    OndaDiagnostics.log("Action", "Triple ok bvid=$bvid like=$like coin=$coin fav=$fav")
                    "一键三连成功！感谢支持~"
                } else {
                    error(json.optString("message").ifBlank { "三连失败 ($code)" })
                }
            }
        }
    }

    suspend fun fetchUpProfile(mid: Long): Result<BiliUpProfile> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/x/web-interface/card?mid=$mid"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data") ?: error("UP 主信息为空")
                val card = data.optJSONObject("card") ?: error("UP 主资料为空")
                BiliUpProfile(
                    mid = mid,
                    name = card.optString("name").ifBlank { "UP主" },
                    faceUrl = card.optString("face").fixHttps(),
                    sign = card.optString("sign"),
                    fansCount = card.optLong("fans", 0L),
                    archiveCount = data.optLong("archive_count", 0L),
                    followingCount = card.optLong("friend", 0L),
                    level = card.optJSONObject("level_info")?.optInt("current_level", 0) ?: 0,
                    officialTitle = card.optJSONObject("Official")?.optString("title").orEmpty()
                )
            }
        }
    }

    suspend fun fetchUpVideos(mid: Long, page: Int = 1, order: String = "pubdate", totalHint: Int = 0): Result<Pair<List<BiliVideoCard>, Int>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val isOldest = (order == "oldest")
            val apiOrder = if (isOldest) "pubdate" else order
            var knownTotal = totalHint
            if (isOldest && knownTotal <= 0) {
                val probeQ = BiliWbiSigner.signQuery(mapOf("mid" to mid.toString(), "pn" to "1", "ps" to "1", "order" to "pubdate"))
                httpClient.newCall(baseReq("https://api.bilibili.com/x/space/wbi/arc/search?$probeQ").get().build()).execute().use { r ->
                    knownTotal = JSONObject(r.body?.string().orEmpty()).optJSONObject("data")?.optJSONObject("page")?.optInt("count", 0) ?: 0
                }
            }
            val totalPages = if (knownTotal > 0) ((knownTotal + 19) / 20).coerceAtLeast(1) else 1
            val targetPn = if (isOldest) (totalPages - page + 1) else page
            if (targetPn < 1) return@runCatching (emptyList<BiliVideoCard>() to knownTotal)

            val q = BiliWbiSigner.signQuery(mapOf("mid" to mid.toString(), "pn" to targetPn.toString(), "ps" to "20", "order" to apiOrder))
            val url = "https://api.bilibili.com/x/space/wbi/arc/search?$q"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                val totalCnt = data?.optJSONObject("page")?.optInt("count", knownTotal) ?: knownTotal
                val vlist = data?.optJSONObject("list")?.optJSONArray("vlist") ?: return@use (emptyList<BiliVideoCard>() to totalCnt)
                val out = ArrayList<BiliVideoCard>(vlist.length())
                for (i in 0 until vlist.length()) {
                    val o = vlist.optJSONObject(i) ?: continue
                    val bvid = o.optString("bvid")
                    if (bvid.isBlank()) continue
                    out.add(BiliVideoCard(
                        bvid = bvid,
                        aid = o.optLong("aid", 0L),
                        title = o.optString("title").cleanHtml(),
                        coverUrl = o.optString("pic").fixHttps(),
                        authorName = o.optString("author").orEmpty(),
                        authorMid = mid,
                        durationSec = parseDurationText(o.optString("length")),
                        viewCount = o.optLong("play", 0L),
                        danmakuCount = o.optLong("video_review", 0L),
                        pubDate = o.optLong("created", 0L)
                    ))
                }
                if (isOldest) out.reverse()
                OndaDiagnostics.log("UpSpace", "mid=$mid order=$order pn=$page/$totalPages count=${out.size} total=$totalCnt")
                out to totalCnt
            }
        }
    }

    suspend fun searchPgc(keyword: String, searchType: String): Result<List<BiliPgcSearchItem>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val q = BiliWbiSigner.signQuery(mapOf("search_type" to searchType, "keyword" to keyword, "page" to "1"))
            val url = "https://api.bilibili.com/x/web-interface/wbi/search/type?$q"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("result") ?: return@use emptyList()
                val out = ArrayList<BiliPgcSearchItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val sid = o.optLong("season_id", 0L)
                    if (sid <= 0L) continue
                    val mediaScore = o.optJSONObject("media_score")
                    val scoreNum = mediaScore?.optDouble("score", 0.0) ?: 0.0
                    val badges = o.optJSONArray("badges")
                    val badgeTxt = badges?.optJSONObject(0)?.optString("text").orEmpty()
                    out.add(BiliPgcSearchItem(
                        seasonId = sid,
                        title = o.optString("title").cleanHtml(),
                        coverUrl = o.optString("cover").fixHttps(),
                        badge = badgeTxt,
                        score = if (scoreNum > 0.1) "%.1f分".format(scoreNum) else "",
                        desc = o.optString("desc").cleanHtml(),
                        seasonTypeName = o.optString("season_type_name")
                    ))
                }
                OndaDiagnostics.log("Search", "type=$searchType q=$keyword count=${out.size}")
                out
            }
        }
    }

    private fun parsePgcEpArray(arr: org.json.JSONArray?, excludeTrailers: Boolean = false): List<BiliPgcEpisode> {
        if (arr == null) return emptyList()
        val out = ArrayList<BiliPgcEpisode>(arr.length())
        for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            val epId = e.optLong("id", 0L)
            if (epId <= 0L) continue
            val badge = e.optString("badge").trim()
            val title = e.optString("title").trim().ifBlank { "${i + 1}" }
            val secType = e.optInt("section_type", 0)
            if (excludeTrailers) {
                val isTrailerOrExtra = secType != 0 ||
                    badge.contains("预告") ||
                    badge.contains("花絮") ||
                    badge.contains("彩蛋") ||
                    badge.contains("PV", ignoreCase = true) ||
                    badge.contains("SP", ignoreCase = true) ||
                    title.contains("预告") ||
                    title.contains("番外") ||
                    title.contains("总集篇") ||
                    title.startsWith("PV", ignoreCase = true) ||
                    title.startsWith("SP", ignoreCase = true)
                if (isTrailerOrExtra) continue
            }
            out.add(BiliPgcEpisode(
                epId = epId,
                aid = e.optLong("aid", 0L),
                cid = e.optLong("cid", 0L),
                bvid = e.optString("bvid"),
                title = title,
                longTitle = e.optString("long_title"),
                badge = badge,
                coverUrl = e.optString("cover").fixHttps()
            ))
        }
        return out
    }

    suspend fun fetchPgcSeason(seasonId: Long): Result<BiliPgcSeasonDetail> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/pgc/view/web/season?season_id=$seasonId"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val res = JSONObject(resp.body?.string().orEmpty()).optJSONObject("result") ?: error("未获取到番剧/影视详情")
                val epArr = res.optJSONArray("episodes")
                val allInMainArr = parsePgcEpArray(epArr, excludeTrailers = false)
                val pureMain = parsePgcEpArray(epArr, excludeTrailers = true)
                val mainEps = if (pureMain.isNotEmpty()) pureMain else allInMainArr
                val mainIds = mainEps.map { it.epId }.toHashSet()
                val trailersFromMain = allInMainArr.filter { it.epId !in mainIds && (it.badge.contains("预告") || it.title.contains("预告")) }

                val isFinish = res.optJSONObject("publish")?.optInt("is_finish", 1) ?: 1
                val newEpDesc = res.optJSONObject("new_ep")?.optString("desc").orEmpty()
                val isOngoing = (isFinish == 0) && !newEpDesc.contains("全")

                val sections = ArrayList<BiliPgcSection>()
                if (mainEps.isNotEmpty()) {
                    sections.add(BiliPgcSection(0L, "正片", mainEps))
                }
                val secArr = res.optJSONArray("section")
                var mergedTrailersInSec = false
                if (secArr != null) {
                    for (i in 0 until secArr.length()) {
                        val sObj = secArr.optJSONObject(i) ?: continue
                        val sTitle = sObj.optString("title").trim()
                        val sEps = parsePgcEpArray(sObj.optJSONArray("episodes"))
                        val finalEps = if ((sTitle == "预告" || sObj.optInt("type", 0) == 1) && trailersFromMain.isNotEmpty()) {
                            mergedTrailersInSec = true
                            val seen = HashSet<Long>()
                            (trailersFromMain.reversed() + sEps).filter { seen.add(it.epId) }
                        } else sEps
                        if (sTitle.isNotBlank() && finalEps.isNotEmpty()) {
                            sections.add(BiliPgcSection(sObj.optLong("id", (i + 1).toLong()), sTitle, finalEps))
                        }
                    }
                }
                if (!mergedTrailersInSec && trailersFromMain.isNotEmpty()) {
                    sections.add(BiliPgcSection(-101L, "预告", trailersFromMain.reversed()))
                }
                val nextTrailer = if (isOngoing) {
                    trailersFromMain.lastOrNull()
                        ?: sections.firstOrNull { it.title == "预告" }?.episodes?.firstOrNull()
                } else null

                val relatedSeasons = ArrayList<BiliPgcRelatedSeason>()
                val seasonsArr = res.optJSONArray("seasons")
                if (seasonsArr != null) {
                    for (i in 0 until seasonsArr.length()) {
                        val so = seasonsArr.optJSONObject(i) ?: continue
                        val sid = so.optLong("season_id", 0L)
                        val st = so.optString("season_title").ifBlank { so.optString("title") }.trim()
                        if (sid > 0L && st.isNotBlank()) {
                            relatedSeasons.add(BiliPgcRelatedSeason(sid, st, so.optString("badge")))
                        }
                    }
                }
                val rating = res.optJSONObject("rating")?.optDouble("score", 0.0) ?: 0.0
                BiliPgcSeasonDetail(
                    seasonId = seasonId,
                    title = res.optString("title"),
                    coverUrl = res.optString("cover").fixHttps(),
                    evaluate = res.optString("evaluate"),
                    score = if (rating > 0.1) "%.1f分".format(rating) else "",
                    statusText = newEpDesc,
                    episodes = mainEps.ifEmpty { sections.firstOrNull()?.episodes.orEmpty() },
                    sections = sections,
                    seasons = relatedSeasons,
                    isOngoing = isOngoing,
                    nextTrailer = nextTrailer
                )
            }
        }
    }

    suspend fun fetchPgcPlayBundle(epId: Long, cid: Long, pref: QualityPref, codecPref: CodecPref): Result<BiliPlayBundle> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val qn = if (pref == QualityPref.AUTO) 127 else pref.qn
            val url = "https://api.bilibili.com/pgc/player/web/playurl?ep_id=$epId&cid=$cid&qn=$qn&fnval=4048&fourk=1"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val root = JSONObject(resp.body?.string().orEmpty())
                val code = root.optInt("code", -1)
                if (code != 0) {
                    val msg = root.optString("message")
                    error(if (code == -10403) "该番剧/影视需要大会员或受地区版权限制" else msg.ifBlank { "PGC 取流失败 ($code)" })
                }
                val data = root.optJSONObject("result") ?: error("PGC 播放数据为空")
                val dash = data.optJSONObject("dash")
                val out = ArrayList<BiliStreamOption>()
                if (dash != null) {
                    val audios = dash.optJSONArray("audio")
                    var bestAudioUrl = ""
                    var bestAudioBackups = emptyList<String>()
                    var bestAudioBw = -1L
                    if (audios != null) {
                        for (i in 0 until audios.length()) {
                            val a = audios.optJSONObject(i) ?: continue
                            val bw = a.optLong("bandwidth", 0L)
                            val u = a.optString("baseUrl").ifBlank { a.optString("base_url") }
                            if (u.isNotBlank() && bw > bestAudioBw) {
                                bestAudioBw = bw
                                val ranked = rankCdnUrls(u, jsonStrList(a.optJSONArray("backupUrl") ?: a.optJSONArray("backup_url")))
                                bestAudioUrl = ranked.first()
                                bestAudioBackups = ranked.drop(1)
                            }
                        }
                    }
                    val videos = dash.optJSONArray("video")
                    val grouped = LinkedHashMap<Int, MutableList<JSONObject>>()
                    if (videos != null) {
                        for (i in 0 until videos.length()) {
                            val v = videos.optJSONObject(i) ?: continue
                            grouped.getOrPut(v.optInt("id", 0)) { mutableListOf() }.add(v)
                        }
                    }
                    for ((qId, list) in grouped.entries.sortedByDescending { it.key }) {
                        val avc = list.firstOrNull { it.optInt("codecid") == 7 }
                        val hevc = list.firstOrNull { it.optInt("codecid") == 12 }
                        val av1 = list.firstOrNull { it.optInt("codecid") == 13 }
                        val chosen = when (codecPref) {
                            CodecPref.AVC -> avc ?: hevc ?: av1 ?: list.first()
                            CodecPref.HEVC -> hevc ?: avc ?: av1 ?: list.first()
                            CodecPref.AV1 -> av1 ?: hevc ?: avc ?: list.first()
                            CodecPref.AUTO -> hevc ?: avc ?: av1 ?: list.first()
                        }
                        val alt = when (chosen.optInt("codecid")) {
                            12 -> avc ?: av1
                            13 -> hevc ?: avc
                            else -> hevc ?: av1
                        }
                        val rawV = chosen.optString("baseUrl").ifBlank { chosen.optString("base_url") }
                        if (rawV.isBlank()) continue
                        val rankedV = rankCdnUrls(rawV, jsonStrList(chosen.optJSONArray("backupUrl") ?: chosen.optJSONArray("backup_url")))
                        val altRaw = alt?.let { it.optString("baseUrl").ifBlank { it.optString("base_url") } }.orEmpty()
                        val altBest = if (altRaw.isNotBlank()) rankCdnUrls(altRaw, jsonStrList(alt?.optJSONArray("backupUrl") ?: alt?.optJSONArray("backup_url"))).first() else ""
                        out.add(BiliStreamOption(
                            qn = qId,
                            label = qnLabel(qId),
                            videoUrl = rankedV.first(),
                            backupVideoUrls = rankedV.drop(1),
                            audioUrl = bestAudioUrl,
                            backupAudioUrls = bestAudioBackups,
                            codecId = chosen.optInt("codecid", 7),
                            bandwidth = chosen.optLong("bandwidth", 0L),
                            width = chosen.optInt("width", 0),
                            height = chosen.optInt("height", 0),
                            frameRate = chosen.optString("frameRate").ifBlank { chosen.optString("frame_rate") },
                            altVideoUrl = altBest,
                            altCodecId = alt?.optInt("codecid", 0) ?: 0
                        ))
                    }
                }
                if (out.isEmpty()) {
                    val durl = data.optJSONArray("durl")?.optJSONObject(0)
                    val u = durl?.optString("url").orEmpty()
                    if (u.isNotBlank()) {
                        out.add(BiliStreamOption(80, "PGC MP4", u, emptyList(), "", emptyList(), 7, isDurlFallback = true))
                    }
                }
                if (out.isEmpty()) error("未解析到可用 PGC 播放流")
                var opS = 0L; var opE = 0L; var edS = 0L; var edE = 0L
                val clips = data.optJSONArray("clip_info_list")
                if (clips != null) {
                    for (ci in 0 until clips.length()) {
                        val c = clips.optJSONObject(ci) ?: continue
                        val ct = c.optString("clipType").uppercase()
                        val stMs = c.optLong("start", 0L) * 1000L
                        val enMs = c.optLong("end", 0L) * 1000L
                        if (enMs > stMs) {
                            if (ct.contains("OP")) { opS = stMs; opE = enMs }
                            else if (ct.contains("ED")) { edS = stMs; edE = enMs }
                        }
                    }
                }
                OndaDiagnostics.log("Player", "PGC PlayUrl ok epId=$epId streams=${out.size} op=${opS/1000}-${opE/1000}s ed=${edS/1000}-${edE/1000}s")
                if (out.isNotEmpty()) appendLockedQualities(data, out)
                BiliPlayBundle(out, 0L, opS, opE, edS, edE)
            }
        }
    }

    private val pgcConditionsCache = java.util.concurrent.ConcurrentHashMap<Int, List<BiliPgcFilterGroup>>()

    fun getCachedPgcConditions(seasonType: Int): List<BiliPgcFilterGroup>? = pgcConditionsCache[seasonType]

    suspend fun fetchPgcConditions(seasonType: Int): Result<List<BiliPgcFilterGroup>> = withContext(Dispatchers.IO) {
        pgcConditionsCache[seasonType]?.let { if (it.isNotEmpty()) return@withContext Result.success(it) }
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/pgc/season/index/condition?season_type=$seasonType&type=1"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("filter") ?: return@use emptyList()
                val preferred = setOf("style_id", "area", "year", "release_date", "season_status", "is_finish", "producer_id")
                val out = ArrayList<BiliPgcFilterGroup>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val field = o.optString("field")
                    if (field !in preferred) continue
                    val vals = o.optJSONArray("values") ?: continue
                    val opts = ArrayList<BiliPgcFilterOption>()
                    for (j in 0 until vals.length().coerceAtMost(18)) {
                        val v = vals.optJSONObject(j) ?: continue
                        val nm = v.optString("name")
                        val kw = v.optString("keyword")
                        if (nm.isNotBlank() && kw.isNotBlank()) opts.add(BiliPgcFilterOption(nm, kw))
                    }
                    if (opts.size > 1) out.add(BiliPgcFilterGroup(field, o.optString("name"), opts))
                }
                out.take(4)
            }
        }
    }

    suspend fun fetchPgcIndex(seasonType: Int, page: Int = 1, filters: Map<String, String> = emptyMap(), order: String = "2"): Result<List<BiliPgcSearchItem>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val extra = filters.entries
                .filter { it.value.isNotBlank() && it.value != "-1" }
                .joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
            val extraPart = if (extra.isNotBlank()) "&$extra" else ""
            val url = "https://api.bilibili.com/pgc/season/index/result?st=$seasonType&season_type=$seasonType&type=1&order=$order&page=$page&pagesize=20$extraPart"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("list") ?: return@use emptyList()
                val out = ArrayList<BiliPgcSearchItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val sid = o.optLong("season_id", 0L)
                    if (sid <= 0L) continue
                    val sc = o.optString("score")
                    out.add(BiliPgcSearchItem(
                        seasonId = sid,
                        title = o.optString("title"),
                        coverUrl = o.optString("cover").fixHttps(),
                        badge = o.optString("badge"),
                        score = if (sc.isNotBlank() && sc != "0") "${sc}分" else "",
                        desc = o.optString("index_show").ifBlank { o.optString("subTitle") },
                        seasonTypeName = ""
                    ))
                }
                OndaDiagnostics.log("PGC", "Index st=$seasonType p=$page count=${out.size}")
                out
            }
        }
    }

    suspend fun fetchPgcRank(seasonType: Int): Result<List<BiliPgcSearchItem>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/pgc/web/rank/list?day=3&season_type=$seasonType"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("result")?.optJSONArray("list") ?: return@use emptyList()
                val out = ArrayList<BiliPgcSearchItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val sid = o.optLong("season_id", 0L)
                    if (sid <= 0L) continue
                    val idxShow = o.optJSONObject("new_ep")?.optString("index_show").orEmpty()
                    out.add(BiliPgcSearchItem(
                        seasonId = sid,
                        title = o.optString("title"),
                        coverUrl = o.optString("cover").fixHttps(),
                        badge = o.optString("badge").ifBlank { "TOP ${i + 1}" },
                        score = o.optString("rating"),
                        desc = idxShow,
                        seasonTypeName = ""
                    ))
                }
                OndaDiagnostics.log("PGC", "Rank st=$seasonType count=${out.size}")
                out
            }
        }
    }

    suspend fun fetchPgcTimeline(): Result<List<BiliPgcSearchItem>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/pgc/web/timeline?types=1&before=3&after=3"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val days = JSONObject(resp.body?.string().orEmpty()).optJSONArray("result") ?: return@use emptyList()
                val out = ArrayList<BiliPgcSearchItem>()
                for (d in 0 until days.length()) {
                    val dayObj = days.optJSONObject(d) ?: continue
                    val dateLabel = if (dayObj.optInt("is_today") == 1) "今天" else dayObj.optString("date")
                    val eps = dayObj.optJSONArray("episodes") ?: continue
                    for (i in 0 until eps.length()) {
                        val e = eps.optJSONObject(i) ?: continue
                        val sid = e.optLong("season_id", 0L)
                        if (sid <= 0L) continue
                        val pubTime = e.optString("pub_time")
                        val pubIdx = e.optString("pub_index")
                        out.add(BiliPgcSearchItem(
                            seasonId = sid,
                            title = e.optString("title"),
                            coverUrl = e.optString("square_cover").ifBlank { e.optString("cover") }.fixHttps(),
                            badge = "$dateLabel $pubTime".trim(),
                            score = "",
                            desc = pubIdx,
                            seasonTypeName = ""
                        ))
                    }
                }
                OndaDiagnostics.log("PGC", "Timeline count=${out.size}")
                out
            }
        }
    }

    suspend fun fetchUserFavFolders(): Result<List<BiliFavFolder>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        val mid = prefs.settings.value.dedeUserId
        if (!prefs.settings.value.isLoggedIn || mid.isBlank()) {
            return@withContext Result.failure(IllegalStateException("请先扫码登录查看收藏夹"))
        }
        runCatching {
            val url = "https://api.bilibili.com/x/v3/fav/folder/created/list-all?up_mid=$mid"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("list") ?: return@use emptyList()
                val out = ArrayList<BiliFavFolder>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optLong("id", 0L)
                    if (id > 0L) {
                        out.add(BiliFavFolder(id, o.optString("title").ifBlank { "收藏夹" }, o.optInt("media_count", 0)))
                    }
                }
                out
            }
        }
    }

    suspend fun fetchFavFolderResources(mediaId: Long, page: Int = 1): Result<List<BiliVideoCard>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/x/v3/fav/resource/list?media_id=$mediaId&pn=$page&ps=20&platform=web"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("medias") ?: return@use emptyList()
                val out = ArrayList<BiliVideoCard>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val bvid = o.optString("bvid")
                    if (bvid.isBlank()) continue
                    val upper = o.optJSONObject("upper")
                    val cnt = o.optJSONObject("cnt_info")
                    out.add(BiliVideoCard(
                        bvid = bvid,
                        aid = o.optLong("id", 0L),
                        title = o.optString("title").cleanHtml(),
                        coverUrl = o.optString("cover").fixHttps(),
                        authorName = upper?.optString("name").orEmpty(),
                        authorMid = upper?.optLong("mid", 0L) ?: 0L,
                        durationSec = o.optLong("duration", 0L),
                        viewCount = cnt?.optLong("play", 0L) ?: 0L,
                        danmakuCount = cnt?.optLong("danmaku", 0L) ?: 0L,
                        pubDate = o.optLong("pubtime", 0L)
                    ))
                }
                out
            }
        }
    }

    private fun parseCommentEmotes(contentObj: JSONObject?): Map<String, BiliCommentEmote> {
        val emoteObj = contentObj?.optJSONObject("emote") ?: return emptyMap()
        val out = LinkedHashMap<String, BiliCommentEmote>()
        val keys = emoteObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val item = emoteObj.optJSONObject(k) ?: continue
            val u = item.optString("url").trim().fixHttps()
            if (u.isNotBlank()) {
                val sz = item.optJSONObject("meta")?.optInt("size", 1) ?: 1
                out[k] = BiliCommentEmote(url = u, size = sz)
            }
        }
        return out
    }

    suspend fun fetchVideoComments(aid: Long, page: Int = 1): Result<Pair<List<BiliCommentItem>, Int>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/x/v2/reply?type=1&oid=$aid&sort=2&pn=$page&ps=20"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val dataObj = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                val pageObj = dataObj?.optJSONObject("page")
                val totalCnt = pageObj?.optInt("acount", 0)?.takeIf { it > 0 } ?: pageObj?.optInt("count", 0) ?: 0
                val arr = dataObj?.optJSONArray("replies") ?: return@use (emptyList<BiliCommentItem>() to totalCnt)
                val out = ArrayList<BiliCommentItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mem = o.optJSONObject("member")
                    val c = o.optJSONObject("content")
                    val loc = o.optJSONObject("reply_control")?.optString("location").orEmpty().removePrefix("IP属地：")
                    out.add(BiliCommentItem(
                        rpid = o.optLong("rpid", 0L),
                        uname = mem?.optString("uname").orEmpty(),
                        avatarUrl = mem?.optString("avatar").orEmpty().fixHttps(),
                        content = c?.optString("message").orEmpty(),
                        likeCount = o.optLong("like", 0L),
                        replyCount = o.optInt("rcount", 0),
                        ctimeSec = o.optLong("ctime", 0L),
                        location = loc,
                        isUpLiked = o.optJSONObject("up_action")?.optBoolean("like", false) ?: false,
                        emotes = parseCommentEmotes(c)
                    ))
                }
                OndaDiagnostics.log("Comment", "aid=$aid pn=$page count=${out.size} total=$totalCnt")
                out to totalCnt
            }
        }
    }

    suspend fun fetchCommentRepliesPaged(aid: Long, rootRpid: Long, page: Int = 1): Result<Pair<List<BiliCommentItem>, Int>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/x/v2/reply/reply?type=1&oid=$aid&root=$rootRpid&pn=$page&ps=10"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val dataObj = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                val totalCnt = dataObj?.optJSONObject("page")?.optInt("count", 0) ?: 0
                val arr = dataObj?.optJSONArray("replies") ?: return@use (emptyList<BiliCommentItem>() to totalCnt)
                val out = ArrayList<BiliCommentItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mem = o.optJSONObject("member")
                    val contentObj = o.optJSONObject("content")
                    val msg = contentObj?.optString("message").orEmpty().trim()
                    if (msg.isBlank()) continue
                    out.add(BiliCommentItem(
                        rpid = o.optLong("rpid", 0L),
                        uname = mem?.optString("uname").orEmpty(),
                        avatarUrl = mem?.optString("avatar").orEmpty().fixHttps(),
                        content = msg,
                        likeCount = o.optLong("like", 0L),
                        replyCount = 0,
                        ctimeSec = o.optLong("ctime", 0L),
                        location = o.optJSONObject("reply_control")?.optString("location").orEmpty().removePrefix("IP属地："),
                        isUpLiked = o.optJSONObject("up_action")?.optBoolean("like", false) ?: false,
                        emotes = parseCommentEmotes(contentObj)
                    ))
                }
                out to maxOf(totalCnt, out.size)
            }
        }
    }

    suspend fun fetchCommentReplies(aid: Long, rootRpid: Long, page: Int = 1): Result<List<BiliCommentItem>> = withContext(Dispatchers.IO) {
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/x/v2/reply/reply?type=1&oid=$aid&root=$rootRpid&pn=$page&ps=10"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("replies") ?: return@use emptyList()
                val out = ArrayList<BiliCommentItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mem = o.optJSONObject("member")
                    val c = o.optJSONObject("content")
                    out.add(BiliCommentItem(
                        rpid = o.optLong("rpid", 0L),
                        uname = mem?.optString("uname").orEmpty(),
                        avatarUrl = mem?.optString("avatar").orEmpty().fixHttps(),
                        content = c?.optString("message").orEmpty(),
                        likeCount = o.optLong("like", 0L),
                        replyCount = 0,
                        ctimeSec = o.optLong("ctime", 0L),
                        location = "",
                        isUpLiked = false,
                        emotes = parseCommentEmotes(c)
                    ))
                }
                out
            }
        }
    }

    suspend fun fetchVideoRelation(bvid: String, aid: Long): BiliVideoRelation = withContext(Dispatchers.IO) {
        if (!prefs.settings.value.isLoggedIn || bvid.isBlank()) return@withContext BiliVideoRelation()
        ensureBootstrap()
        val liked = runCatching {
            val u = "https://api.bilibili.com/x/web-interface/archive/has/like?bvid=$bvid"
            httpClient.newCall(baseReq(u).get().build()).execute().use { r ->
                JSONObject(r.body?.string().orEmpty()).optInt("data", 0) == 1
            }
        }.getOrDefault(false)
        val coins = runCatching {
            val u = "https://api.bilibili.com/x/web-interface/archive/coins?bvid=$bvid"
            httpClient.newCall(baseReq(u).get().build()).execute().use { r ->
                JSONObject(r.body?.string().orEmpty()).optJSONObject("data")?.optInt("multiply", 0) ?: 0
            }
        }.getOrDefault(0)
        val fav = if (aid > 0L) runCatching {
            val u = "https://api.bilibili.com/x/v2/fav/video/favoured?aid=$aid"
            httpClient.newCall(baseReq(u).get().build()).execute().use { r ->
                JSONObject(r.body?.string().orEmpty()).optJSONObject("data")?.optBoolean("favoured", false) ?: false
            }
        }.getOrDefault(false) else false
        BiliVideoRelation(liked = liked, coinCount = coins, favoured = fav)
    }

    suspend fun coinVideo(aid: Long, multiply: Int, selectLike: Boolean): Result<String> = withContext(Dispatchers.IO) {
        val st = prefs.settings.value
        if (!st.isLoggedIn || st.biliJct.isBlank()) return@withContext Result.failure(IllegalStateException("请先扫码登录再投币"))
        ensureBootstrap()
        runCatching {
            val body = FormBody.Builder()
                .add("aid", aid.toString())
                .add("multiply", multiply.coerceIn(1, 2).toString())
                .add("select_like", if (selectLike) "1" else "0")
                .add("csrf", st.biliJct)
                .build()
            httpClient.newCall(baseReq("https://api.bilibili.com/x/web-interface/coin/add").post(body).build()).execute().use { resp ->
                val obj = JSONObject(resp.body?.string().orEmpty())
                val code = obj.optInt("code", -1)
                when (code) {
                    0 -> if (selectLike) "已投 $multiply 枚硬币并点赞" else "已投 $multiply 枚硬币"
                    -104 -> error("硬币余额不足")
                    34005 -> error("该视频投币已达上限（最多 2 枚）")
                    -101 -> error("请先扫码登录")
                    else -> error(obj.optString("message").ifBlank { "投币失败 ($code)" })
                }
            }
        }
    }

    suspend fun fetchFavFoldersForVideo(aid: Long): Result<List<BiliFavFolderWithState>> = withContext(Dispatchers.IO) {
        val st = prefs.settings.value
        if (!st.isLoggedIn || st.dedeUserId.isBlank()) return@withContext Result.failure(IllegalStateException("请先扫码登录查看收藏夹"))
        ensureBootstrap()
        runCatching {
            val url = "https://api.bilibili.com/x/v3/fav/folder/created/list-all?up_mid=${st.dedeUserId}&type=2&rid=$aid"
            httpClient.newCall(baseReq(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")?.optJSONArray("list") ?: return@use emptyList()
                val out = ArrayList<BiliFavFolderWithState>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optLong("id", 0L)
                    if (id > 0L) {
                        out.add(BiliFavFolderWithState(
                            id = id,
                            title = o.optString("title").ifBlank { "收藏夹" },
                            mediaCount = o.optInt("media_count", 0),
                            isFavoured = o.optInt("fav_state", 0) == 1
                        ))
                    }
                }
                out
            }
        }
    }

    suspend fun updateVideoFavorites(aid: Long, addIds: List<Long>, delIds: List<Long>): Result<Boolean> = withContext(Dispatchers.IO) {
        val st = prefs.settings.value
        if (!st.isLoggedIn || st.biliJct.isBlank()) return@withContext Result.failure(IllegalStateException("请先扫码登录"))
        ensureBootstrap()
        runCatching {
            val fb = FormBody.Builder()
                .add("rid", aid.toString())
                .add("type", "2")
                .add("csrf", st.biliJct)
            if (addIds.isNotEmpty()) fb.add("add_media_ids", addIds.joinToString(","))
            if (delIds.isNotEmpty()) fb.add("del_media_ids", delIds.joinToString(","))
            httpClient.newCall(baseReq("https://api.bilibili.com/x/v3/fav/resource/deal").post(fb.build()).build()).execute().use { resp ->
                val obj = JSONObject(resp.body?.string().orEmpty())
                val code = obj.optInt("code", -1)
                if (code != 0) error(obj.optString("message").ifBlank { "收藏操作失败 ($code)" })
                true
            }
        }
    }
}
