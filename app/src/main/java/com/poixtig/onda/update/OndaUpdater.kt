package com.poixtig.onda.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.poixtig.onda.BuildConfig
import com.poixtig.onda.diag.OndaDiagnostics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class OndaUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val sourceLabel: String,
    val winnerPrefix: String = ""
)

object OndaUpdater {
    private const val RAW_URL = "https://raw.githubusercontent.com/Poixtig/Onda/main/latest.json"
    private val MIRROR_PREFIXES = listOf(
        "gh-proxy.com" to "https://gh-proxy.com/",
        "gh-proxy.net" to "https://gh-proxy.net/",
        "gh-proxy.org" to "https://gh-proxy.org/",
        "ghfast.top" to "https://ghfast.top/",
        "ghproxy.net" to "https://ghproxy.net/",
        "mirror.ghproxy" to "https://mirror.ghproxy.com/",
        "gh.llkk.cc" to "https://gh.llkk.cc/",
        "gh.ddlc.top" to "https://gh.ddlc.top/",
        "moeyy" to "https://github.moeyy.xyz/",
        "GitHub 直连" to ""
    )

    @Volatile
    private var lastFastPrefix: String = "https://gh-proxy.com/"

    /** True parallel race across all mirrors: first HTTP 200 wins immediately! */
    suspend fun checkLatest(httpClient: OkHttpClient): Result<OndaUpdateInfo?> = withContext(Dispatchers.IO) {
        val wonOnce = java.util.concurrent.atomic.AtomicBoolean(false)
        val quick = httpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
        val ch = Channel<Result<OndaUpdateInfo?>>(MIRROR_PREFIXES.size)
        coroutineScope {
            for ((label, prefix) in MIRROR_PREFIXES) {
                launch {
                    val busted = "$RAW_URL?t=${System.currentTimeMillis()}"
                    val url = if (prefix.isEmpty()) busted else "$prefix$busted"
                    val res = runCatching {
                        val req = Request.Builder().url(url).get().header("User-Agent", "Onda/${BuildConfig.VERSION_NAME}").header("Cache-Control", "no-cache").build()
                        quick.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) error("HTTP ${resp.code}")
                            val obj = JSONObject(resp.body?.string().orEmpty())
                            val code = obj.optInt("versionCode", 0)
                            val ver = obj.optString("versionName").ifBlank { obj.optString("version") }.trim()
                            if (code <= 0 || ver.isBlank()) error("invalid latest.json")
                            val notes = obj.optString("notes").ifBlank { "包含体验优化与问题修复" }
                            val apkUrl = obj.optString("apkUrl").ifBlank { obj.optString("downloadUrl") }.trim()
                            lastFastPrefix = prefix
                            if (wonOnce.compareAndSet(false, true)) OndaDiagnostics.log("Update", "Winner=$label remote=$ver($code) local=${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})")
                            if (code > BuildConfig.VERSION_CODE && apkUrl.isNotBlank()) {
                                OndaUpdateInfo(code, ver, notes, apkUrl, label, prefix)
                            } else null
                        }
                    }
                    ch.trySend(res)
                }
            }
            var lastErr: Throwable = IllegalStateException("所有更新镜像均不可用")
            repeat(MIRROR_PREFIXES.size) {
                val r = ch.receive()
                if (r.isSuccess) {
                    coroutineContext.cancelChildren()
                    return@coroutineScope r
                } else {
                    lastErr = r.exceptionOrNull() ?: lastErr
                }
            }
            Result.failure(lastErr)
        }
    }

    suspend fun downloadApk(
        context: Context,
        httpClient: OkHttpClient,
        info: OndaUpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val orderedPrefixes = buildList {
            if (info.winnerPrefix.isNotEmpty() || info.sourceLabel == "GitHub 直连") add(info.winnerPrefix)
            if (lastFastPrefix !in this) add(lastFastPrefix)
            for ((_, p) in MIRROR_PREFIXES) if (p !in this) add(p)
        }

        val dlClient = httpClient.newBuilder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        var lastErr: Throwable = IllegalStateException("下载失败")
        for (prefix in orderedPrefixes) {
            val url = if (prefix.isEmpty()) info.apkUrl else "$prefix${info.apkUrl}"
            val r = runCatching {
                OndaDiagnostics.log("Update", "Downloading via ${prefix.ifBlank { "direct" }}")
                val req = Request.Builder().url(url).get().header("User-Agent", "Onda/${BuildConfig.VERSION_NAME}").header("Cache-Control", "no-cache").build()
                dlClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("empty body")
                    val total = body.contentLength().coerceAtLeast(1L)
                    val out = File(context.cacheDir, "onda-update-${info.versionName}.apk")
                    body.byteStream().use { input ->
                        out.outputStream().use { output ->
                            val buf = ByteArray(32768)
                            var read = 0L
                            var lastPct = -1
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                output.write(buf, 0, n)
                                read += n
                                val pct = ((read * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) { lastPct = pct; onProgress(pct) }
                            }
                        }
                    }
                    if (out.length() < 500_000L) error("APK 文件不完整")
                    out
                }
            }
            if (r.isSuccess) return@withContext r
            if (r.exceptionOrNull() is CancellationException) throw r.exceptionOrNull()!!
            lastErr = r.exceptionOrNull() ?: lastErr
            OndaDiagnostics.log("Update", "Download fail ${prefix.ifBlank { "direct" }}: ${lastErr.message?.take(50)}")
        }
        Result.failure(lastErr)
    }

    fun launchInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
