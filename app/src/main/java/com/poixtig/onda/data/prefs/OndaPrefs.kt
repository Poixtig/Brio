package com.poixtig.onda.data.prefs

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CacheLimitTier(val label: String, val limitMb: Int) {
    MB_64("64 MB", 64),
    MB_128("128 MB（推荐）", 128),
    MB_256("256 MB", 256);

    fun effectiveCapBytes(cacheDir: java.io.File): Long {
        val avail = runCatching { android.os.StatFs(cacheDir.absolutePath).availableBytes }.getOrDefault(1024L * 1024L * 1024L)
        val safeFreeFloor = 500L * 1024L * 1024L
        val maxByDisk = (avail - safeFreeFloor).coerceAtLeast(64L * 1024L * 1024L)
        return minOf(limitMb.toLong() * 1024L * 1024L, maxByDisk)
    }

    companion object {
        fun fromName(raw: String?): CacheLimitTier = when (raw) {
            "MB_512", "UNLIMITED" -> MB_256
            else -> entries.firstOrNull { it.name == raw } ?: MB_128
        }
    }
}

enum class OndaUpdateChannel(val label: String) {
    STABLE("正式版 (Stable)"),
    BETA("测试版 (Beta)")
}

enum class UpBingeMode(val label: String, val shortLabel: String) {
    ASCENDING("正序连播 (旧→新)", "正序连播"),
    DESCENDING("倒序连播 (新→旧)", "倒序连播"),
    OFF("关闭连播", "关闭连播")
}

enum class ThemeMode(val label: String) {
    LIGHT("浅色模式"), DARK("深色模式"), SYSTEM("跟随系统")
}

enum class DnsMode(val label: String) {
    IPV4_FIRST("IPv4 优先"), SYSTEM("系统自动"), IPV4_ONLY("仅 IPv4"), IPV6_FIRST("IPv6 优先")
}

enum class QualityPref(val label: String, val qn: Int) {
    AUTO("自动 (按网速)", 127),
    Q_8K("8K 超高清", 127),
    Q_DOLBY("杜比视界", 126),
    Q_HDR("HDR 真彩", 125),
    Q_4K("4K 超清", 120),
    Q_1080P60("1080P 60帧", 116),
    Q_1080P_PLUS("1080P 高码率", 112),
    Q_1080P("1080P 高清", 80),
    Q_720P("720P 高清", 64),
    Q_480P("480P 清晰", 32),
    Q_360P("360P 流畅", 16)
}

enum class AspectMode(val label: String) {
    FIT("自适应 (推荐)"),
    R16_9("16:9 画面"),
    R4_3("4:3 画面"),
    FILL("铺满屏幕")
}

enum class CodecPref(val label: String, val codecid: Int) {
    AUTO("自动 (硬件自适应)", 0),
    HEVC("HEVC / H.265 优先", 12),
    AV1("AV1 优先", 13),
    AVC("H.264 / AVC 优先", 7)
}

enum class LiquidGlassMode(
    val label: String,
    val alphaTopDark: Float,
    val alphaBottomDark: Float,
    val alphaTopLight: Float,
    val alphaBottomLight: Float,
    val rimAlpha: Float
) {
    CLEAR("通透", 0.76f, 0.85f, 0.84f, 0.90f, 0.48f),
    BALANCED("均衡", 0.82f, 0.90f, 0.88f, 0.93f, 0.44f),
    DEEP("深邃", 0.90f, 0.96f, 0.94f, 0.98f, 0.34f),
    SOLID("降低透明度（纯色）", 1.0f, 1.0f, 1.0f, 1.0f, 0.22f)
}

data class OndaSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val dnsMode: DnsMode = DnsMode.IPV4_FIRST,
    val qualityPref: QualityPref = QualityPref.AUTO,
    val codecPref: CodecPref = CodecPref.AUTO,
    val aspectMode: AspectMode = AspectMode.FIT,
    val forceH264: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val autoPlayNext: Boolean = true,
    val skipOpEd: Boolean = true,
    val danmakuEnabled: Boolean = true,
    val danmakuOpacity: Float = 0.85f,
    val danmakuDedupMerge: Boolean = true,
    val danmakuBlockColor: Boolean = false,
    val danmakuAiLevel: Int = 3,
    val danmakuAreaRatio: Float = 0.50f,
    val danmakuAntiBlock: Boolean = true,
    val sessdata: String = "",
    val biliJct: String = "",
    val dedeUserId: String = "",
    val buvid3: String = "",
    val buvid4: String = "",
    val nickname: String = "",
    val searchHistory: List<String> = emptyList(),
    val dislikedBvids: List<String> = emptyList(),
    val dlnaCastEnabled: Boolean = true,
    val subtitleEnabled: Boolean = true,
    val sponsorBlockEnabled: Boolean = true,
    val liveDanmakuWaterfall: Boolean = true,
    val startupAutoPlayRecommend: Boolean = true,
    val showPlayerStats: Boolean = false,
    val subtitleSizeScale: Float = 1.0f,
    val sleepTimerMinutes: Int = 0,
    val liquidGlassMode: LiquidGlassMode = LiquidGlassMode.BALANCED,
    val homeGridColumns: Int = 4,
    val showClockCapsule: Boolean = true,
    val cacheLimitTier: CacheLimitTier = CacheLimitTier.MB_128,
    val upBingeMode: UpBingeMode = UpBingeMode.ASCENDING, val updateChannel: OndaUpdateChannel = OndaUpdateChannel.STABLE, val reduceMotion: Boolean = false
) {
    val isLoggedIn: Boolean get() = sessdata.isNotBlank() && dedeUserId.isNotBlank()
    val effectiveCodecPref: CodecPref get() = if (forceH264) CodecPref.AVC else codecPref

    fun buildCookieHeader(): String = buildList {
        if (buvid3.isNotBlank()) add("buvid3=$buvid3")
        if (buvid4.isNotBlank()) add("buvid4=$buvid4")
        if (sessdata.isNotBlank()) add("SESSDATA=$sessdata")
        if (biliJct.isNotBlank()) add("bili_jct=$biliJct")
        if (dedeUserId.isNotBlank()) add("DedeUserID=$dedeUserId")
    }.joinToString("; ")
}

data class PgcWatchProgress(val epId: Long, val epIdx: Int, val progressRatio: Float)

class OndaPreferences(context: Context) {
    private val sp = context.getSharedPreferences("onda_prefs_v1", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<OndaSettings> = _settings.asStateFlow()

    private fun load(): OndaSettings = OndaSettings(
        themeMode = runCatching { ThemeMode.valueOf(sp.getString("themeMode", ThemeMode.LIGHT.name)!!) }.getOrDefault(ThemeMode.LIGHT),
        liquidGlassMode = runCatching { LiquidGlassMode.valueOf(sp.getString("liquidGlassMode", LiquidGlassMode.BALANCED.name)!!) }.getOrDefault(LiquidGlassMode.BALANCED),
        dnsMode = runCatching { DnsMode.valueOf(sp.getString("dnsMode", DnsMode.IPV4_FIRST.name)!!) }.getOrDefault(DnsMode.IPV4_FIRST),
        qualityPref = runCatching { QualityPref.valueOf(sp.getString("qualityPref", QualityPref.AUTO.name)!!) }.getOrDefault(QualityPref.AUTO),
        codecPref = runCatching { CodecPref.valueOf(sp.getString("codecPref", CodecPref.AUTO.name)!!) }.getOrDefault(CodecPref.AUTO),
        aspectMode = runCatching { AspectMode.valueOf(sp.getString("aspectMode", AspectMode.FIT.name)!!) }.getOrDefault(AspectMode.FIT),
        forceH264 = sp.getBoolean("forceH264", false),
        playbackSpeed = sp.getFloat("playbackSpeed", 1.0f),
        autoPlayNext = sp.getBoolean("autoPlayNext", true),
        skipOpEd = sp.getBoolean("skipOpEd", true),
        danmakuEnabled = sp.getBoolean("danmakuEnabled", true),
        danmakuOpacity = sp.getFloat("danmakuOpacity", 0.85f),
        danmakuDedupMerge = sp.getBoolean("danmakuDedupMerge", true),
        danmakuBlockColor = sp.getBoolean("danmakuBlockColor", false),
        danmakuAiLevel = sp.getInt("danmakuAiLevel", 3).coerceIn(0, 10),
        danmakuAreaRatio = sp.getFloat("danmakuAreaRatio", 0.50f).coerceIn(0.25f, 1.0f),
        danmakuAntiBlock = sp.getBoolean("danmakuAntiBlock", true),
        sessdata = sp.getString("sessdata", "").orEmpty(),
        biliJct = sp.getString("biliJct", "").orEmpty(),
        dedeUserId = sp.getString("dedeUserId", "").orEmpty(),
        buvid3 = sp.getString("buvid3", "").orEmpty(),
        buvid4 = sp.getString("buvid4", "").orEmpty(),
        nickname = sp.getString("nickname", "").orEmpty(),
        searchHistory = sp.getString("searchHistory", "").orEmpty().split("|").filter { it.isNotBlank() }.take(8),
        dislikedBvids = sp.getString("dislikedBvids", "").orEmpty().split("|").filter { it.isNotBlank() }.take(120),
        dlnaCastEnabled = sp.getBoolean("dlnaCastEnabled", true),
        subtitleEnabled = sp.getBoolean("subtitleEnabled", true),
        sponsorBlockEnabled = sp.getBoolean("sponsorBlockEnabled", true),
        liveDanmakuWaterfall = sp.getBoolean("liveDanmakuWaterfall", true),
        startupAutoPlayRecommend = sp.getBoolean("startupAutoPlayRecommend", true),
        showPlayerStats = sp.getBoolean("showPlayerStats", false),
        reduceMotion = sp.getBoolean("reduceMotion", false),
        subtitleSizeScale = sp.getFloat("subtitleSizeScale", 1.0f).coerceIn(0.9f, 1.6f),
        sleepTimerMinutes = sp.getInt("sleepTimerMinutes", 0),
        homeGridColumns = sp.getInt("homeGridColumns", 4).coerceIn(3, 4),
        showClockCapsule = sp.getBoolean("showClockCapsule", true),
        cacheLimitTier = CacheLimitTier.fromName(sp.getString("cacheLimitTier", CacheLimitTier.MB_128.name)),
        upBingeMode = runCatching { UpBingeMode.valueOf(sp.getString("upBingeMode", UpBingeMode.ASCENDING.name)!!) }.getOrDefault(UpBingeMode.ASCENDING), updateChannel = runCatching { OndaUpdateChannel.valueOf(sp.getString("updateChannel", "STABLE")!!) }.getOrDefault(OndaUpdateChannel.STABLE)
    )

    fun update(transform: (OndaSettings) -> OndaSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        sp.edit()
            .putString("themeMode", next.themeMode.name)
            .putString("dnsMode", next.dnsMode.name)
            .putString("qualityPref", next.qualityPref.name)
            .putString("codecPref", next.codecPref.name)
            .putString("aspectMode", next.aspectMode.name)
            .putBoolean("forceH264", next.forceH264)
            .putFloat("playbackSpeed", next.playbackSpeed)
            .putBoolean("autoPlayNext", next.autoPlayNext)
            .putBoolean("skipOpEd", next.skipOpEd)
            .putBoolean("danmakuEnabled", next.danmakuEnabled)
            .putFloat("danmakuOpacity", next.danmakuOpacity)
            .putBoolean("danmakuDedupMerge", next.danmakuDedupMerge)
            .putBoolean("danmakuBlockColor", next.danmakuBlockColor)
            .putInt("danmakuAiLevel", next.danmakuAiLevel)
            .putFloat("danmakuAreaRatio", next.danmakuAreaRatio)
            .putBoolean("danmakuAntiBlock", next.danmakuAntiBlock)
            .putString("sessdata", next.sessdata)
            .putString("biliJct", next.biliJct)
            .putString("dedeUserId", next.dedeUserId)
            .putString("buvid3", next.buvid3)
            .putString("buvid4", next.buvid4)
            .putString("nickname", next.nickname)
            .putString("searchHistory", next.searchHistory.distinct().take(8).joinToString("|"))
            .putString("dislikedBvids", next.dislikedBvids.distinct().take(120).joinToString("|"))
            .putBoolean("dlnaCastEnabled", next.dlnaCastEnabled)
            .putBoolean("subtitleEnabled", next.subtitleEnabled)
            .putBoolean("sponsorBlockEnabled", next.sponsorBlockEnabled)
            .putBoolean("liveDanmakuWaterfall", next.liveDanmakuWaterfall)
            .putBoolean("startupAutoPlayRecommend", next.startupAutoPlayRecommend)
            .putBoolean("showPlayerStats", next.showPlayerStats)
            .putBoolean("reduceMotion", next.reduceMotion)
            .putFloat("subtitleSizeScale", next.subtitleSizeScale)
            .putInt("sleepTimerMinutes", next.sleepTimerMinutes)
            .putString("liquidGlassMode", next.liquidGlassMode.name)
            .putInt("homeGridColumns", next.homeGridColumns)
            .putBoolean("showClockCapsule", next.showClockCapsule)
            .putString("cacheLimitTier", next.cacheLimitTier.name)
            .putString("upBingeMode", next.upBingeMode.name)
            .putString("updateChannel", next.updateChannel.name)
            .apply()
    }

    fun savePgcProgress(seasonId: Long, epId: Long, epIdx: Int, ratio: Float) {
        if (seasonId <= 0L) return
        val r = ratio.coerceIn(0f, 1f)
        sp.edit().putString("pgc_prog_$seasonId", "$epId|$epIdx|$r").apply()
    }

    fun getPgcProgress(seasonId: Long): PgcWatchProgress? {
        if (seasonId <= 0L) return null
        val raw = sp.getString("pgc_prog_$seasonId", null) ?: return null
        val parts = raw.split("|")
        if (parts.size < 3) return null
        val eid = parts[0].toLongOrNull() ?: return null
        val idx = parts[1].toIntOrNull() ?: return null
        val ratio = parts[2].toFloatOrNull() ?: 0f
        return PgcWatchProgress(eid, idx, ratio)
    }
}
