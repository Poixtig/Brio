package com.poixtig.brio.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.SystemClock
import android.util.LruCache
import android.view.Choreographer
import android.view.View
import androidx.media3.exoplayer.ExoPlayer
import com.poixtig.brio.data.api.BiliApiClient
import com.poixtig.brio.diag.BrioDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream

data class BiliDanmakuElem(
    val id: Long,
    val progressMs: Long,
    val mode: Int,
    val colorInt: Int,
    val content: String,
    val weight: Int = 5
)

object BiliDanmakuRepo {
    private val segCache = LruCache<String, List<BiliDanmakuElem>>(16)

    suspend fun fetchSegment(client: OkHttpClient, cid: Long, segIdx: Int, cookie: String = ""): List<BiliDanmakuElem> = withContext(Dispatchers.IO) {
        if (cid <= 0L || segIdx <= 0) return@withContext emptyList()
        val key = "${cid}_$segIdx"
        segCache.get(key)?.let { return@withContext it }
        val url = "https://api.bilibili.com/x/v2/dm/web/seg.so?type=1&oid=$cid&segment_index=$segIdx"
        val reqB = Request.Builder()
            .url(url)
            .header("User-Agent", BiliApiClient.USER_AGENT)
            .header("Referer", BiliApiClient.REFERER)
        if (cookie.isNotBlank()) reqB.header("Cookie", cookie)
        val req = reqB.build()
        val parsed = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val bytes = resp.body?.bytes() ?: return@use emptyList()
                decodeDmSegReply(bytes)
            }
        }.getOrDefault(emptyList())
        if (parsed.isNotEmpty()) {
            segCache.put(key, parsed)
            BrioDiagnostics.log("Danmaku", "Loaded cid=$cid seg=$segIdx count=${parsed.size}")
        }
        parsed
    }

    /** Zero-dependency Protobuf wire decoder for DmSegMobileReply { repeated DanmakuElem elems = 1; } */
    private fun decodeDmSegReply(data: ByteArray): List<BiliDanmakuElem> {
        val out = ArrayList<BiliDanmakuElem>(128)
        var pos = 0
        val len = data.size
        while (pos < len) {
            val tagRes = readVarint(data, pos); if (tagRes.second < 0) break
            val tag = tagRes.first.toInt(); pos = tagRes.second
            val field = tag ushr 3
            val wire = tag and 7
            if (field == 1 && wire == 2) {
                val lRes = readVarint(data, pos); if (lRes.second < 0) break
                val msgLen = lRes.first.toInt(); pos = lRes.second
                if (msgLen > 0 && pos + msgLen <= len) {
                    decodeElem(data, pos, pos + msgLen)?.let { out.add(it) }
                }
                pos += msgLen
            } else {
                pos = skipField(data, pos, wire)
                if (pos < 0) break
            }
        }
        out.sortBy { it.progressMs }
        return out
    }

    private fun decodeElem(data: ByteArray, start: Int, end: Int): BiliDanmakuElem? {
        var id = 0L; var progress = 0L; var mode = 1; var color = 0xFFFFFF; var text = ""; var weight = 5
        var pos = start
        while (pos < end) {
            val tRes = readVarint(data, pos); if (tRes.second < 0) break
            val tag = tRes.first.toInt(); pos = tRes.second
            val field = tag ushr 3
            val wire = tag and 7
            when {
                field == 1 && wire == 0 -> { val r = readVarint(data, pos); id = r.first; pos = r.second }
                field == 2 && wire == 0 -> { val r = readVarint(data, pos); progress = r.first; pos = r.second }
                field == 3 && wire == 0 -> { val r = readVarint(data, pos); mode = r.first.toInt(); pos = r.second }
                field == 5 && wire == 0 -> { val r = readVarint(data, pos); color = r.first.toInt(); pos = r.second }
                field == 7 && wire == 2 -> {
                    val lRes = readVarint(data, pos); val sLen = lRes.first.toInt(); pos = lRes.second
                    if (sLen > 0 && pos + sLen <= end) text = String(data, pos, sLen, Charsets.UTF_8).trim()
                    pos += sLen
                }
                field == 9 && wire == 0 -> { val r = readVarint(data, pos); weight = r.first.toInt(); pos = r.second }
                else -> { pos = skipField(data, pos, wire); if (pos < 0) break }
            }
        }
        if (text.isBlank() || text.length > 64) return null
        return BiliDanmakuElem(id, progress, mode, color, text, weight)
    }

    private fun readVarint(data: ByteArray, start: Int): Pair<Long, Int> {
        var res = 0L; var shift = 0; var p = start
        while (p < data.size && shift < 64) {
            val b = data[p++].toInt() and 0xFF
            res = res or ((b and 0x7F).toLong() shl shift)
            if ((b and 0x80) == 0) return res to p
            shift += 7
        }
        return 0L to -1
    }

    private fun skipField(data: ByteArray, start: Int, wire: Int): Int = when (wire) {
        0 -> readVarint(data, start).second
        1 -> if (start + 8 <= data.size) start + 8 else -1
        2 -> { val r = readVarint(data, start); if (r.second < 0) -1 else r.second + r.first.toInt() }
        5 -> if (start + 4 <= data.size) start + 4 else -1
        else -> -1
    }

    fun applyFilters(raw: List<BiliDanmakuElem>, dedupMerge: Boolean, blockColor: Boolean, aiLevel: Int = 3): List<BiliDanmakuElem> {
        val aiFiltered = if (aiLevel > 0) raw.filter { it.weight >= aiLevel } else raw
        val filtered = if (blockColor) aiFiltered.filter { (it.colorInt and 0xFFFFFF) == 0xFFFFFF } else aiFiltered
        if (!dedupMerge) return filtered
        val buckets = LinkedHashMap<String, Pair<BiliDanmakuElem, Int>>(filtered.size)
        for (e in filtered) {
            val key = "${e.progressMs / 5_000L}_${e.content.lowercase()}"
            val prev = buckets[key]
            if (prev == null) buckets[key] = e to 1 else buckets[key] = prev.first to (prev.second + 1)
        }
        return buckets.values.map { (e, c) -> if (c >= 2) e.copy(content = "${e.content} ×$c") else e }.sortedBy { it.progressMs }
    }
}

class BrioDanmakuView(context: Context) : View(context), Choreographer.FrameCallback {
    private class ActiveItem {
        var text: String = ""
        var color: Int = Color.WHITE
        var track: Int = 0
        var widthPx: Float = 0f
        var speedPxPerMs: Float = 0.25f
        var x: Float = 0f
        var bitmap: Bitmap? = null
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 21f * resources.displayMetrics.scaledDensity
        isFakeBoldText = true
    }
    private val strokePaint = Paint(textPaint).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.0f
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(200, 0, 0, 0)
    }
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val textMetrics = textPaint.fontMetrics
    private val rowBitmapHeight = (textMetrics.descent - textMetrics.ascent + 8f).toInt().coerceAtLeast(24)
    private val textBaseline = -textMetrics.ascent + 3f

    // Reusable object pool (zero per-frame GC allocation!)
    private val itemPool = ArrayDeque<ActiveItem>(48)
    private val active = ArrayList<ActiveItem>(48)
    private val trackFreeAt = LongArray(11)

    private var timeline: List<BiliDanmakuElem> = emptyList()
    private var cursorIdx = 0
    private var playing = false
    private var enabledFlag = true
    private var opacity = 0.85f
    private var areaRatio = 0.50f
    private var antiBlockEnabled = true
    private var maskSession: BiliWebMaskSession? = null
    private val maskVideoRect = RectF()
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }

    private var virtualPosMs = 0.0
    private var lastFrameNanos = 0L
    private var speed = 1.0f
    private var exoPlayer: ExoPlayer? = null
    private var running = false

    init {
        // Dedicated hardware layer for silky 60fps bitmap compositing without conflicting with SurfaceView video decoding
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    fun bindPlayer(player: ExoPlayer) { exoPlayer = player }

    fun setMaskSession(session: BiliWebMaskSession?) {
        maskSession = session
        invalidate()
    }

    private fun renderDanmakuBitmap(text: String, color: Int, textWidth: Float): Bitmap? {
        val bw = (textWidth + 10f).toInt().coerceIn(8, 1280)
        val bh = rowBitmapHeight
        return runCatching {
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            textPaint.color = color
            c.drawText(text, 4f, textBaseline, strokePaint)
            c.drawText(text, 4f, textBaseline, textPaint)
            bmp
        }.getOrNull()
    }

    private fun recycleItem(a: ActiveItem) {
        a.bitmap?.recycle()
        a.bitmap = null
        if (itemPool.size < 48) itemPool.addLast(a)
    }

    private fun clearAllActive() {
        for (i in active.lastIndex downTo 0) {
            recycleItem(active.removeAt(i))
        }
    }

    fun setTimeline(items: List<BiliDanmakuElem>, currentPosMs: Long) {
        timeline = items
        clearAllActive()
        trackFreeAt.fill(0L)
        cursorIdx = items.indexOfFirst { it.progressMs >= currentPosMs }.let { if (it < 0) items.size else it }
        syncClock(currentPosMs, playing, speed)
    }

    fun appendTimeline(more: List<BiliDanmakuElem>) {
        if (more.isEmpty()) return
        val seen = timeline.map { it.id }.toHashSet()
        val fresh = more.filter { it.id == 0L || it.id !in seen }
        if (fresh.isEmpty()) return
        val merged = (timeline + fresh).sortedBy { it.progressMs }
        val nowMs = virtualPosMs.toLong()
        timeline = merged
        cursorIdx = merged.indexOfFirst { it.progressMs >= nowMs }.let { if (it < 0) merged.size else it }
    }

    fun updateConfig(enabled: Boolean, isPlaying: Boolean, alpha: Float, playbackSpeed: Float, area: Float = 0.50f, antiBlock: Boolean = true) {
        enabledFlag = enabled
        opacity = alpha.coerceIn(0.2f, 1.0f)
        areaRatio = area.coerceIn(0.25f, 1.0f)
        antiBlockEnabled = antiBlock
        val pos = exoPlayer?.currentPosition ?: virtualPosMs.toLong()
        syncClock(pos, isPlaying, playbackSpeed)
        if (enabled && isPlaying) startLoop() else stopLoop()
        if (!enabled) { clearAllActive(); invalidate() }
    }

    fun syncClock(posMs: Long, isPlaying: Boolean, playbackSpeed: Float) {
        virtualPosMs = posMs.toDouble()
        lastFrameNanos = 0L
        playing = isPlaying
        speed = playbackSpeed
    }

    private fun startLoop() {
        if (!running && isAttachedToWindow) {
            running = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun stopLoop() {
        if (running) {
            running = false
            lastFrameNanos = 0L
            Choreographer.getInstance().removeFrameCallback(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (enabledFlag && playing) startLoop()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        clearAllActive()
        itemPool.clear()
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        // Exact VSync delta-time integration (clamped to [0, 50]ms to eliminate frame jitter spikes!)
        val dtMs = if (lastFrameNanos == 0L) 16.67f else ((frameTimeNanos - lastFrameNanos) / 1_000_000f).coerceIn(0f, 50f)
        lastFrameNanos = frameTimeNanos
        val scaledDt = dtMs * speed
        virtualPosMs += scaledDt.toDouble()
        val nowMs = virtualPosMs.toLong()

        val w = width.toFloat().coerceAtLeast(1f)
        if (active.size < 45 && timeline.isNotEmpty()) {
            val maxTracks = ((trackFreeAt.size * areaRatio).toInt()).coerceIn(2, trackFreeAt.size)
            while (cursorIdx < timeline.size && timeline[cursorIdx].progressMs <= nowMs) {
                val e = timeline[cursorIdx++]
                if (nowMs - e.progressMs > 1500L) continue
                val tw = textPaint.measureText(e.content)
                val spd = (w + tw) / 7600f
                var pickedTrack = -1
                for (t in 0 until maxTracks) {
                    if (trackFreeAt[t] <= nowMs) { pickedTrack = t; break }
                }
                if (pickedTrack < 0) continue
                trackFreeAt[pickedTrack] = nowMs + ((tw + 56f) / spd).toLong()
                val col = (0xFF000000.toInt()) or (e.colorInt and 0x00FFFFFF)
                val bmp = renderDanmakuBitmap(e.content, col, tw) ?: continue
                val item = if (itemPool.isNotEmpty()) itemPool.removeFirst() else ActiveItem()
                item.text = e.content
                item.color = col
                item.track = pickedTrack
                item.widthPx = tw
                item.speedPxPerMs = spd
                item.x = w
                item.bitmap = bmp
                active.add(item)
            }
        }

        // Reverse-index update & recycle (zero Iterator allocation!)
        for (i in active.lastIndex downTo 0) {
            val a = active[i]
            a.x -= a.speedPxPerMs * scaledDt
            if (a.x + a.widthPx < -24f) {
                recycleItem(active.removeAt(i))
            }
        }

        invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDraw(canvas: Canvas) {
        if (!enabledFlag || active.isEmpty()) return
        val w = width.toFloat()
        val h = height.toFloat()
        val nowMs = virtualPosMs.toLong()
        val maskPath = if (antiBlockEnabled) maskSession?.getMaskForTime(nowMs, w, h, maskVideoRect) else null
        val savedLayer = if (maskPath != null) canvas.saveLayer(0f, 0f, w, h, null) else -1

        bmpPaint.alpha = (opacity * 255).toInt().coerceIn(40, 255)
        val lineH = rowBitmapHeight * 1.15f
        val topPad = 18f * resources.displayMetrics.density
        for (i in 0 until active.size) {
            val a = active[i]
            val bmp = a.bitmap ?: continue
            val y = topPad + a.track * lineH
            canvas.drawBitmap(bmp, a.x, y, bmpPaint)
        }

        if (maskPath != null && savedLayer >= 0) {
            canvas.save()
            canvas.clipRect(maskVideoRect)
            canvas.drawPath(maskPath, maskPaint)
            canvas.restore()
            canvas.restoreToCount(savedLayer)
        }
    }
}
