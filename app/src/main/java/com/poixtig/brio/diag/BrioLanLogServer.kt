package com.poixtig.brio.diag

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket

class BrioLanLogServer {
    private var serverSocket: ServerSocket? = null
    private var job: Job? = null

    fun start(scope: CoroutineScope): String? {
        stop()
        val ip = findLanIpv4() ?: return null
        val ss = runCatching { ServerSocket(0) }.getOrNull() ?: return null
        serverSocket = ss
        val port = ss.localPort
        job = scope.launch(Dispatchers.IO) {
            while (isActive && !ss.isClosed) {
                val client = runCatching { ss.accept() }.getOrNull() ?: break
                launch(Dispatchers.IO) {
                    runCatching {
                        client.use { sock ->
                            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                            val reqLine = reader.readLine().orEmpty()
                            val isDownload = reqLine.contains("/download")
                            val report = BrioDiagnostics.buildReport()
                            val bodyBytes = if (isDownload) {
                                report.toByteArray(Charsets.UTF_8)
                            } else {
                                val escaped = report.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                                "<!DOCTYPE html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>Brio TV 诊断报告</title><style>body{font-family:monospace;background:#121418;color:#e6edf3;padding:16px}a{display:inline-block;padding:8px 14px;background:#fb7299;color:#fff;text-decoration:none;border-radius:8px;margin-bottom:12px}pre{white-space:pre-wrap;word-break:break-all;font-size:12px;line-height:1.5}</style></head><body><a href='/download'>下载 .txt 诊断报告</a><pre>$escaped</pre></body></html>".toByteArray(Charsets.UTF_8)
                            }
                            val hdr = buildString {
                                append("HTTP/1.1 200 OK\r\n")
                                if (isDownload) {
                                    append("Content-Type: text/plain; charset=utf-8\r\n")
                                    append("Content-Disposition: attachment; filename=\"brio-tv-report.txt\"\r\n")
                                } else {
                                    append("Content-Type: text/html; charset=utf-8\r\n")
                                }
                                append("Content-Length: ${bodyBytes.size}\r\n")
                                append("Connection: close\r\n\r\n")
                            }
                            val out = sock.getOutputStream()
                            out.write(hdr.toByteArray(Charsets.UTF_8))
                            out.write(bodyBytes)
                            out.flush()
                        }
                    }
                }
            }
        }
        val url = "http://$ip:$port/"
        BrioDiagnostics.log("Diag", "LAN log server started at $url")
        return url
    }

    fun stop() {
        job?.cancel(); job = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun findLanIpv4(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()
}
