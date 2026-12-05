package com.poixtig.brio.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.poixtig.brio.BuildConfig
import com.poixtig.brio.diag.BrioDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

data class BrioUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val sourceLabel: String
)

object BrioUpdater {
    private const val RAW_URL = "https://raw.githubusercontent.com/Poixtig/Brio/main/latest.json"
    private val MIRRORS = listOf(
        "ghfast 镜像" to "https://ghfast.top/$RAW_URL",
        "gh-proxy 镜像" to "https://gh-proxy.com/$RAW_URL",
        "GitHub 直连" to RAW_URL
    )

    suspend fun checkLatest(httpClient: OkHttpClient): Result<BrioUpdateInfo?> = withContext(Dispatchers.IO) {
        val quick = httpClient.newBuilder()
            .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        var lastErr: Throwable = IllegalStateException("所有更新源均超时")
        for ((label, url) in MIRRORS) {
            val res = runCatching {
                val req = Request.Builder().url(url).get().header("User-Agent", "Brio-TV/${BuildConfig.VERSION_NAME}").build()
                quick.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val code = obj.optInt("versionCode", 0)
                    val ver = obj.optString("versionName").orEmpty()
                    val notes = obj.optString("notes").ifBlank { "包含体验优化与问题修复" }
                    val apkUrl = obj.optString("apkUrl").orEmpty()
                    BrioDiagnostics.log("Update", "Checked via $label: remote=$ver($code) local=${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})")
                    if (code > BuildConfig.VERSION_CODE && apkUrl.isNotBlank()) {
                        BrioUpdateInfo(code, ver, notes, apkUrl, label)
                    } else null
                }
            }
            if (res.isSuccess) return@withContext res
            lastErr = res.exceptionOrNull() ?: lastErr
            BrioDiagnostics.log("Update", "Fail $label: ${lastErr.message?.take(50)}")
        }
        Result.failure(lastErr)
    }

    suspend fun downloadApk(
        context: Context,
        httpClient: OkHttpClient,
        info: BrioUpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val candidates = listOf(
            "https://ghfast.top/${info.apkUrl}",
            "https://gh-proxy.com/${info.apkUrl}",
            info.apkUrl
        )
        var lastErr: Throwable = IllegalStateException("下载失败")
        for (url in candidates) {
            val r = runCatching {
                val req = Request.Builder().url(url).get().header("User-Agent", "Brio-TV/${BuildConfig.VERSION_NAME}").build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("empty body")
                    val total = body.contentLength().coerceAtLeast(1L)
                    val out = File(context.cacheDir, "brio-update-${info.versionName}.apk")
                    body.byteStream().use { input ->
                        out.outputStream().use { output ->
                            val buf = ByteArray(16384)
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
                    out
                }
            }
            if (r.isSuccess) return@withContext r
            lastErr = r.exceptionOrNull() ?: lastErr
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
