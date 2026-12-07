package com.poixtig.onda

import android.app.Application
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.poixtig.onda.data.api.BiliApiClient
import com.poixtig.onda.data.api.OndaDns
import com.poixtig.onda.data.prefs.OndaPreferences
import com.poixtig.onda.diag.OndaDiagnostics
import com.poixtig.onda.diag.OndaLanLogServer
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class OndaApp : Application(), ImageLoaderFactory {
    lateinit var preferences: OndaPreferences private set
    lateinit var httpClient: OkHttpClient private set
    private lateinit var coilHttpClient: OkHttpClient
    lateinit var apiClient: BiliApiClient private set
    val lanLogServer = OndaLanLogServer()

    override fun onCreate() {
        super.onCreate()
        Thread { runCatching { java.io.File(cacheDir, "updates/onda-update.apk").takeIf { it.exists() }?.delete() } }.start()
        OndaDiagnostics.installCrashHandler(this)
        preferences = OndaPreferences(this)
        val dns = OndaDns { preferences.settings.value.dnsMode }
        val sharedPool = ConnectionPool(8, 5, TimeUnit.MINUTES)
        httpClient = OkHttpClient.Builder()
            .connectionPool(sharedPool)
            .dns(dns)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
        val imageDispatcher = Dispatcher().apply {
            maxRequests = 6
            maxRequestsPerHost = 3
        }
        coilHttpClient = httpClient.newBuilder()
            .dispatcher(imageDispatcher)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
        apiClient = BiliApiClient(httpClient, preferences)
        OndaDiagnostics.log("App", "Onda v${BuildConfig.VERSION_NAME} started")
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient(coilHttpClient)
        .bitmapConfig(Bitmap.Config.RGB_565)
        .crossfade(false)
        .respectCacheHeaders(false)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.14)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("onda_img_cache"))
                .maxSizeBytes(48L * 1024L * 1024L)
                .build()
        }
        .build()
}
