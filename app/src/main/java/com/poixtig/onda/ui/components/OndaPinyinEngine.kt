package com.poixtig.onda.ui.components

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader

object OndaPinyinEngine {
    @Volatile
    private var loaded = false

    private val exactMap = HashMap<String, List<String>>(20000)
    private val t9ExactMap = HashMap<String, MutableList<String>>(16000)
    private val sortedPinyins = ArrayList<String>(20000)

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            runCatching {
                context.assets.open("pinyin_dict.txt").use { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).useLines { lines ->
                        lines.forEach { line ->
                            val tab = line.indexOf('\t')
                            if (tab <= 0) return@forEach
                            val py = line.substring(0, tab)
                            val words = line.substring(tab + 1).split(',').filter { it.isNotBlank() }
                            if (words.isEmpty()) return@forEach
                            exactMap[py] = words
                            sortedPinyins.add(py)
                            val t9 = toT9Digits(py)
                            if (t9.isNotEmpty()) {
                                val bucket = t9ExactMap.getOrPut(t9) { ArrayList(6) }
                                for (w in words) {
                                    if (bucket.size >= 16) break
                                    if (w !in bucket) bucket.add(w)
                                }
                            }
                        }
                    }
                }
            }
            loaded = true
        }
    }

    private fun toT9Digits(py: String): String {
        val sb = StringBuilder(py.length)
        for (c in py) {
            val d = when (c.lowercaseChar()) {
                'a', 'b', 'c' -> '2'
                'd', 'e', 'f' -> '3'
                'g', 'h', 'i' -> '4'
                'j', 'k', 'l' -> '5'
                'm', 'n', 'o' -> '6'
                'p', 'q', 'r', 's' -> '7'
                't', 'u', 'v' -> '8'
                'w', 'x', 'y', 'z' -> '9'
                else -> return ""
            }
            sb.append(d)
        }
        return sb.toString()
    }

    /**
     * Returns ordered Chinese candidate words & characters for either QWERTY pinyin (e.g. "fanren")
     * or T9 digits (e.g. "326736"), combining exact phrase matches, prefix completions, and
     * single-syllable fallback so users can compose any Chinese query word-by-word.
     */
    fun lookupCandidates(context: Context, input: String, isT9: Boolean, limit: Int = 24): List<String> {
        val clean = input.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        ensureLoaded(context)

        val out = LinkedHashSet<String>(limit)

        if (isT9) {
            // 1. Exact T9 phrase/char matches
            t9ExactMap[clean]?.forEach { if (out.size < limit) out.add(it) }

            // 2. Decoded pinyin syllables from T9 digits -> exact & prefix matches
            val decodedPys = decodeT9PinyinCandidates(clean, limit = 6)
            for (py in decodedPys) {
                exactMap[py]?.forEach { if (out.size < limit) out.add(it) }
            }
            // 3. Prefix T9 matches (so partial typing like "32673" already suggests "凡人")
            if (out.size < limit && clean.length >= 2) {
                for (py in sortedPinyins) {
                    if (out.size >= limit) break
                    if (py.length > clean.length && toT9Digits(py.take(clean.length)) == clean) {
                        exactMap[py]?.take(2)?.forEach { if (out.size < limit) out.add(it) }
                    }
                }
            }
            // 4. Leading syllable fallback so user can pick the first character cleanly
            if (out.size < limit && clean.length >= 2) {
                for (len in minOf(5, clean.length - 1) downTo 1) {
                    t9ExactMap[clean.substring(0, len)]?.take(6)?.forEach {
                        if (out.size < limit) out.add(it)
                    }
                    if (out.size >= limit) break
                }
            }
            return out.toList()
        } else {
            // Full QWERTY Pinyin mode
            // 1. Exact matches (phrases & single chars)
            exactMap[clean]?.forEach { if (out.size < limit) out.add(it) }

            // 2. Binary-search prefix matches (e.g. "heishenhua" -> "黑神话悟空")
            if (out.size < limit) {
                var idx = sortedPinyins.binarySearch(clean)
                if (idx < 0) idx = -idx - 1
                var scanned = 0
                while (idx < sortedPinyins.size && scanned < 40 && out.size < limit) {
                    val py = sortedPinyins[idx]
                    if (!py.startsWith(clean)) break
                    if (py != clean) {
                        exactMap[py]?.take(3)?.forEach { if (out.size < limit) out.add(it) }
                    }
                    idx++
                    scanned++
                }
            }

            // 3. Longest leading-syllable fallback (e.g. "fanrenz" -> "凡" / "犯")
            if (out.size < limit && clean.length >= 2) {
                for (len in minOf(6, clean.length - 1) downTo 1) {
                    exactMap[clean.substring(0, len)]?.take(8)?.forEach {
                        if (out.size < limit) out.add(it)
                    }
                    if (out.size >= limit) break
                }
            }
            return out.toList()
        }
    }
}
