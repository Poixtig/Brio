package com.poixtig.brio.diag

import android.content.Context
import android.os.Build
import com.poixtig.brio.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

object BrioDiagnostics {
    private const val MAX_LINES = 400
    private val ring = CopyOnWriteArrayList<String>()
    @Volatile var lastCrash: String = ""
    private val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun installCrashHandler() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            lastCrash = "Thread=${t.name}\n${e.stackTraceToString().take(2500)}"
            log("Crash", "${e.javaClass.simpleName}: ${e.message}")
            prev?.uncaughtException(t, e)
        }
    }

    fun log(tag: String, msg: String) {
        val line = "${fmt.format(Date())} [$tag] $msg"
        ring.add(line)
        while (ring.size > MAX_LINES) {
            runCatching { ring.removeAt(0) }
        }
    }

    fun buildReport(): String = buildString {
        appendLine("### Brio TV 诊断日志")
        appendLine("- 应用版本: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
        appendLine("- 系统: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("- 堆上限: ${Runtime.getRuntime().maxMemory() / (1024 * 1024)} MB")
        appendLine("- 崩溃记录: ${if (lastCrash.isBlank()) "无" else lastCrash}")
        appendLine()
        appendLine("#### 最近运行日志 (${ring.size} 条)")
        ring.forEach { appendLine(it) }
    }

    fun exportToLocalFile(context: Context): Result<File> = runCatching {
        val dir = File(context.getExternalFilesDir(null) ?: context.cacheDir, "logs")
        if (!dir.exists()) dir.mkdirs()
        val name = "brio-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.log"
        val out = File(dir, name)
        out.writeText(buildReport(), Charsets.UTF_8)
        log("Diag", "Exported log to ${out.absolutePath}")
        out
    }
}
