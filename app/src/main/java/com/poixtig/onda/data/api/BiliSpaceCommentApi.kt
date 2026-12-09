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


suspend fun BiliApiClient.fetchUpProfile(mid: Long): Result<BiliUpProfile> = withContext(Dispatchers.IO) {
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


suspend fun BiliApiClient.fetchUpVideos(mid: Long, page: Int = 1, order: String = "pubdate", totalHint: Int = 0): Result<Pair<List<BiliVideoCard>, Int>> = withContext(Dispatchers.IO) {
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


private fun BiliApiClient.parseCommentEmotes(contentObj: JSONObject?): Map<String, BiliCommentEmote> {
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


suspend fun BiliApiClient.fetchVideoComments(aid: Long, page: Int = 1): Result<Pair<List<BiliCommentItem>, Int>> = withContext(Dispatchers.IO) {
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


suspend fun BiliApiClient.fetchCommentRepliesPaged(aid: Long, rootRpid: Long, page: Int = 1): Result<Pair<List<BiliCommentItem>, Int>> = withContext(Dispatchers.IO) {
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


suspend fun BiliApiClient.fetchCommentReplies(aid: Long, rootRpid: Long, page: Int = 1): Result<List<BiliCommentItem>> = withContext(Dispatchers.IO) {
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

