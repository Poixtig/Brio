package com.poixtig.brio.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import androidx.media3.exoplayer.ExoPlayer
import com.poixtig.brio.diag.BrioDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.LinkedHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

data class BiliDanmakuElem(
    val id: Long,
    val progressMs: Long,
    val mode: Int,
    val colorInt: Int,
    val content: String,
    val weight: Int = 5
)

object BiliDanmakuRepo {
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    suspend fun fetchSegment(client: OkHttpClient, cid: Long, segIdx: Int = 1, cookie: String = ""): List<BiliDanmakuElem> = withContext(Dispatchers.IO) {
        if (cid <= 0L) return@withContext emptyList()
        runCatching {
            val url = "https://api.bilibili.com/x/v2/dm/web/seg.so?type=1&oid=$cid&segment_index=$segIdx"
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", UA)
                .header("Referer", "https://www.bilibili.com/")
            if (cookie.isNotBlank()) reqBuilder.header("Cookie", cookie)
            client.newCall(reqBuilder.get().build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val bytes = resp.body?.bytes() ?: return@use emptyList()
                val parsed = decodeDmSegReply(bytes)
                BrioDiagnostics.log("Danmaku", "Loaded cid=$cid seg=$segIdx count=${parsed.size}")
                parsed
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeDmSegReply(data: ByteArray): List<BiliDanmakuElem> {
        val out = ArrayList<BiliDanmakuElem>(512)
        var pos = 0
        val n = data.size
        while (pos < n) {
            val tagRes = readVarint(data, pos)
            val tag = tagRes.first.toInt()
            pos = tagRes.second
            if (pos < 0) break
            val field = tag ushr 3
            val wire = tag and 7
            if (field == 1 && wire == 2) {
                val lenRes = readVarint(data, pos)
                val len = lenRes.first.toInt()
                pos = lenRes.second
                if (pos < 0 || pos + len > n) break
                decodeElem(data, pos, pos + len)?.let { out.add(it) }
                pos += len
            } else {
                pos = skipField(data, pos, wire)
                if (pos < 0) break
            }
        }
        return out.sortedBy { it.progressMs }
    }

    private fun decodeElem(data: ByteArray, start: Int, end: Int): BiliDanmakuElem? {
        var pos = start
        var id = 0L; var progress = 0L; var mode = 1; var color = 0xFFFFFF; var text = ""; var weight = 5
        while (pos < end) {
            val tagRes = readVarint(data, pos)
            val tag = tagRes.first.toInt()
            pos = tagRes.second
            if (pos < 0) break
            val field = tag ushr 3
            val wire = tag and 7
            when {
                field == 1 && wire == 0 -> { val r = readVarint(data, pos); id = r.first; pos = r.second }
                field == 2 && wire == 0 -> { val r = readVarint(data, pos); progress = r.first; pos = r.second }
                field == 3 && wire == 0 -> { val r = readVarint(data, pos); mode = r.first.toInt(); pos = r.second }
                field == 5 && wire == 0 -> { val r = readVarint(data, pos); color = r.first.toInt(); pos = r.second }
                field == 7 && wire == 2 -> {
                    val r = readVarint(data, pos)
                    val len = r.first.toInt()
                    pos = r.second
                    if (pos < 0 || pos + len > end) break
                    text = String(data, pos, len, Charsets.UTF_8).replace('\n', ' ').trim()
                    pos += len
                }
                field == 9 && wire == 0 -> { val r = readVarint(data, pos); weight = r.first.toInt(); pos = r.second }
                else -> { pos = skipField(data, pos, wire); if (pos < 0) break }
            }
        }
        if (text.isBlank()) return null
        return BiliDanmakuElem(id, progress, mode, color, text, weight)
    }

    private fun readVarint(data: ByteArray, start: Int): Pair<Long, Int> {
        var res = 0L; var shift = 0; var pos = start
        while (pos < data.size && shift < 64) {
            val b = data[pos++].toInt() and 0xFF
            res = res or ((b and 0x7F).toLong() shl shift)
            if ((b and 0x80) == 0) return res to pos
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

/**
 * Dedicated Render-Thread 60fps Hardware-Accelerated Danmaku TextureView.
 * Completely decoupled from Jetpack Compose & Main UI Thread:
 * - Runs Choreographer VSync loop on a dedicated Process.THREAD_PRIORITY_DISPLAY HandlerThread
 * - Composites directly via Surface.lockHardwareCanvas() onto a transparent TextureView (zero SurfaceView Z-order conflict!)
 * - Uses bounded LRU Bitmap texture cache (keyed by color|text) + ActiveItem object pool for zero per-frame GC
 */
class BrioDanmakuView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private class ActiveItem {
        var cacheKey: String = ""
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
    private val topPadPx = 18f * resources.displayMetrics.density

    private val maskVideoRect = RectF()
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }

    // Dedicated high-priority render thread + Choreographer VSync callback
    private var renderThread: HandlerThread? = null
    private var renderHandler: Handler? = null
    private val pendingLock = Any()
    private val pendingActions = ArrayDeque<() -> Unit>(8)
    private var renderChoreographer: Choreographer? = null
    private var drawSurface: Surface? = null
    @Volatile private var surfaceW = 0
    @Volatile private var surfaceH = 0

    // Render-thread-only state (zero locks inside 60fps loop!)
    private val itemPool = ArrayDeque<ActiveItem>(48)
    private val active = ArrayList<ActiveItem>(48)
    private val trackFreeAt = LongArray(11)
    private val bitmapCache = LinkedHashMap<String, Bitmap>(128, 0.75f, true)
    private var timeline: List<BiliDanmakuElem> = emptyList()
    private var cursorIdx = 0
    private var playing = false
    private var enabledFlag = true
    private var opacity = 0.85f
    private var areaRatio = 0.50f
    private var antiBlockEnabled = true
    private var maskSession: BiliWebMaskSession? = null
    private var virtualPosMs = 0.0
    private var lastFrameNanos = 0L
    private var speed = 1.0f
    private var loopRunning = false
    private var canvasCleared = true

    private var exoPlayer: ExoPlayer? = null

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!loopRunning) return
            stepAndRender(frameTimeNanos)
            renderChoreographer?.postFrameCallback(this)
        }
    }

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    fun bindPlayer(player: ExoPlayer) { exoPlayer = player }

    private fun postRender(action: () -> Unit) {
        val h = synchronized(pendingLock) {
            val cur = renderHandler
            if (cur == null) {
                if (pendingActions.size < 32) pendingActions.addLast(action)
                null
            } else cur
        }
        h?.post(action)
    }

    fun setMaskSession(session: BiliWebMaskSession?) {
        postRender { maskSession = session }
    }

    fun setTimeline(items: List<BiliDanmakuElem>, currentPosMs: Long) {
        postRender {
            timeline = items
            clearActiveItems()
            trackFreeAt.fill(0L)
            cursorIdx = items.indexOfFirst { it.progressMs >= currentPosMs }.let { if (it < 0) items.size else it }
            virtualPosMs = currentPosMs.toDouble()
            lastFrameNanos = 0L
            canvasCleared = false
        }
    }

    fun appendTimeline(more: List<BiliDanmakuElem>) {
        if (more.isEmpty()) return
        postRender {
            val seen = HashSet<Long>(timeline.size + more.size)
            for (e in timeline) seen.add(e.id)
            val fresh = more.filter { it.id == 0L || it.id !in seen }
            if (fresh.isEmpty()) return@postRender
            val merged = (timeline + fresh).sortedBy { it.progressMs }
            val nowMs = virtualPosMs.toLong()
            timeline = merged
            cursorIdx = merged.indexOfFirst { it.progressMs >= nowMs }.let { if (it < 0) merged.size else it }
        }
    }

    fun updateConfig(enabled: Boolean, isPlaying: Boolean, alpha: Float, playbackSpeed: Float, area: Float = 0.50f, antiBlock: Boolean = true) {
        val pos = exoPlayer?.currentPosition ?: -1L
        postRender {
            enabledFlag = enabled
            opacity = alpha.coerceIn(0.2f, 1.0f)
            areaRatio = area.coerceIn(0.25f, 1.0f)
            antiBlockEnabled = antiBlock
            if (pos >= 0L) virtualPosMs = pos.toDouble()
            playing = isPlaying
            speed = playbackSpeed
            lastFrameNanos = 0L
            if (!enabled) {
                clearActiveItems()
                clearSurfaceOnce()
                stopLoopOnRenderThread()
            } else if (isPlaying && drawSurface != null) {
                startLoopOnRenderThread()
            } else {
                stopLoopOnRenderThread()
            }
        }
    }

    fun syncClock(posMs: Long, isPlaying: Boolean, playbackSpeed: Float) {
        postRender {
            virtualPosMs = posMs.toDouble()
            lastFrameNanos = 0L
            playing = isPlaying
            speed = playbackSpeed
            if (enabledFlag && isPlaying && drawSurface != null) startLoopOnRenderThread()
            else if (!isPlaying) stopLoopOnRenderThread()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (renderThread == null) {
            val ht = HandlerThread("BrioDanmakuRender", Process.THREAD_PRIORITY_DISPLAY)
            ht.start()
            renderThread = ht
            val h = Handler(ht.looper)
            val queued = synchronized(pendingLock) {
                renderHandler = h
                val copy = pendingActions.toList()
                pendingActions.clear()
                copy
            }
            h.post {
                renderChoreographer = Choreographer.getInstance()
                queued.forEach { it.invoke() }
            }
        }
    }

    override fun onDetachedFromWindow() {
        val ht = renderThread
        val h = synchronized(pendingLock) {
            val cur = renderHandler
            renderHandler = null
            pendingActions.clear()
            cur
        }
        renderThread = null
        h?.post {
            stopLoopOnRenderThread()
            clearActiveItems()
            clearBitmapCache()
            drawSurface?.release()
            drawSurface = null
            renderChoreographer = null
            ht?.quitSafely()
        }
        super.onDetachedFromWindow()
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
        surfaceW = width
        surfaceH = height
        val s = Surface(st)
        postRender {
            drawSurface?.release()
            drawSurface = s
            canvasCleared = false
            clearSurfaceOnce()
            if (enabledFlag && playing) startLoopOnRenderThread()
        }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
        surfaceW = width
        surfaceH = height
    }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        val h = synchronized(pendingLock) { renderHandler }
        if (h != null) {
            val latch = CountDownLatch(1)
            h.post {
                stopLoopOnRenderThread()
                drawSurface?.release()
                drawSurface = null
                latch.countDown()
            }
            runCatching { latch.await(50L, TimeUnit.MILLISECONDS) }
        }
        return true
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit

    private fun startLoopOnRenderThread() {
        if (!loopRunning && drawSurface != null) {
            loopRunning = true
            lastFrameNanos = 0L
            renderChoreographer?.postFrameCallback(frameCallback)
        }
    }

    private fun stopLoopOnRenderThread() {
        if (loopRunning) {
            loopRunning = false
            lastFrameNanos = 0L
            renderChoreographer?.removeFrameCallback(frameCallback)
        }
    }

    private fun getOrRenderBitmap(key: String, text: String, color: Int, textWidth: Float): Bitmap? {
        bitmapCache[key]?.let { if (!it.isRecycled) return it }
        val bw = (textWidth + 10f).toInt().coerceIn(8, 1280)
        val bh = rowBitmapHeight
        val bmp = runCatching {
            val b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            textPaint.color = color
            c.drawText(text, 4f, textBaseline, strokePaint)
            c.drawText(text, 4f, textBaseline, textPaint)
            b
        }.getOrNull() ?: return null
        bitmapCache[key] = bmp
        // Keep cache bounded to 96 textures; never recycle a bitmap still referenced by an active item
        while (bitmapCache.size > 96) {
            val iter = bitmapCache.entries.iterator()
            var evicted = false
            while (iter.hasNext()) {
                val entry = iter.next()
                var inUse = false
                for (i in 0 until active.size) {
                    if (active[i].bitmap === entry.value) { inUse = true; break }
                }
                if (!inUse) {
                    entry.value.recycle()
                    iter.remove()
                    evicted = true
                    break
                }
            }
            if (!evicted) break
        }
        return bmp
    }

    private fun clearActiveItems() {
        for (i in active.lastIndex downTo 0) {
            val a = active.removeAt(i)
            a.bitmap = null
            if (itemPool.size < 48) itemPool.addLast(a)
        }
    }

    private fun clearBitmapCache() {
        for (b in bitmapCache.values) {
            if (!b.isRecycled) b.recycle()
        }
        bitmapCache.clear()
    }

    private fun clearSurfaceOnce() {
        if (canvasCleared) return
        val s = drawSurface ?: return
        if (!s.isValid) return
        runCatching {
            val c = s.lockHardwareCanvas()
            try {
                c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            } finally {
                s.unlockCanvasAndPost(c)
            }
            canvasCleared = true
        }
    }

    private fun stepAndRender(frameTimeNanos: Long) {
        val dtMs = if (lastFrameNanos == 0L) 16.67f else ((frameTimeNanos - lastFrameNanos) / 1_000_000f).coerceIn(0f, 40f)
        lastFrameNanos = frameTimeNanos
        val scaledDt = dtMs * speed
        virtualPosMs += scaledDt.toDouble()
        val nowMs = virtualPosMs.toLong()

        val w = surfaceW.toFloat().coerceAtLeast(1f)
        val h = surfaceH.toFloat().coerceAtLeast(1f)

        // Spawn newly due danmaku (capped at 45 active)
        if (enabledFlag && active.size < 45 && timeline.isNotEmpty()) {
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
                val key = "$col|${e.content}"
                val bmp = getOrRenderBitmap(key, e.content, col, tw) ?: continue
                val item = if (itemPool.isNotEmpty()) itemPool.removeFirst() else ActiveItem()
                item.cacheKey = key
                item.track = pickedTrack
                item.widthPx = tw
                item.speedPxPerMs = spd
                item.x = w
                item.bitmap = bmp
                active.add(item)
            }
        }

        // Advance positions & recycle exited items (reverse loop = zero Iterator GC)
        for (i in active.lastIndex downTo 0) {
            val a = active[i]
            a.x -= a.speedPxPerMs * scaledDt
            if (a.x + a.widthPx < -24f) {
                active.removeAt(i)
                a.bitmap = null
                if (itemPool.size < 48) itemPool.addLast(a)
            }
        }

        if (!enabledFlag || active.isEmpty()) {
            clearSurfaceOnce()
            return
        }

        val s = drawSurface ?: return
        if (!s.isValid) return
        runCatching {
            val canvas = s.lockHardwareCanvas()
            try {
                canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                val maskPath = if (antiBlockEnabled) maskSession?.getMaskForTime(nowMs, w, h, maskVideoRect) else null
                val savedLayer = if (maskPath != null) canvas.saveLayer(0f, 0f, w, h, null) else -1

                bmpPaint.alpha = (opacity * 255).toInt().coerceIn(40, 255)
                val lineH = rowBitmapHeight * 1.15f
                for (i in 0 until active.size) {
                    val a = active[i]
                    val bmp = a.bitmap ?: continue
                    if (bmp.isRecycled) continue
                    canvas.drawBitmap(bmp, a.x, topPadPx + a.track * lineH, bmpPaint)
                }

                if (maskPath != null && savedLayer >= 0) {
                    canvas.save()
                    canvas.clipRect(maskVideoRect)
                    canvas.drawPath(maskPath, maskPaint)
                    canvas.restore()
                    canvas.restoreToCount(savedLayer)
                }
                canvasCleared = false
            } finally {
                s.unlockCanvasAndPost(canvas)
            }
        }
    }
}
