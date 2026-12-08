package com.poixtig.onda.ui.player

import com.poixtig.onda.data.api.BiliVideoCard

internal fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

internal fun formatDate(sec: Long): String = runCatching {
    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA).format(java.util.Date(sec * 1000L))
}.getOrDefault("")

internal fun formatStat(v: Long): String = when {
    v >= 100_000_000L -> "%.1f亿".format(v / 100_000_000.0)
    v >= 10_000L -> "%.1f万".format(v / 10_000.0)
    else -> v.toString()
}

internal fun findNextNonDislikedIndex(
    queue: List<BiliVideoCard>,
    fromIdx: Int,
    disliked: Set<String>
): Int {
    for (i in (fromIdx + 1) until queue.size) {
        val bv = queue[i].bvid
        if (bv.isBlank() || bv !in disliked) return i
    }
    return -1
}

data class OndaExitTarget(
    val bvid: String = "",
    val liveRoomId: Long = 0L,
    val epId: Long = 0L
)
