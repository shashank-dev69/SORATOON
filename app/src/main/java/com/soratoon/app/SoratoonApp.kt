package com.soratoon.app

import android.app.Application
import com.soratoon.app.runtime.CloudStreamRuntime
import kotlinx.coroutines.launch

class SoratoonApp : Application() {
    lateinit var runtime: CloudStreamRuntime
        private set

    override fun onCreate() {
        super.onCreate()
        com.lagradost.cloudstream3.CloudStreamApp.context = this
        com.soratoon.app.data.AppSettings.init(this)
        com.soratoon.app.data.WatchHistoryStore.init(this)
        com.soratoon.app.data.SoratoonDownloadManager.init(this)
        runCatching {
            val mainKt = Class.forName("com.lagradost.cloudstream3.MainActivityKt")
            val csApp = mainKt.getDeclaredMethod("getApp").invoke(null)
            if (csApp != null) {
                val getClient = csApp.javaClass.getMethod("getBaseClient")
                val setClient = csApp.javaClass.getMethod("setBaseClient", okhttp3.OkHttpClient::class.java)
                val current = getClient.invoke(csApp) as? okhttp3.OkHttpClient
                if (current != null) {
                    setClient.invoke(
                        csApp,
                        current.newBuilder().dns(com.soratoon.app.data.CloudflareDns).build()
                    )
                }
            }
        }
        coil.Coil.setImageLoader {
            coil.ImageLoader.Builder(this)
                .crossfade(false)
                .allowRgb565(true)
                .respectCacheHeaders(false)
                .memoryCache {
                    coil.memory.MemoryCache.Builder(this)
                        .maxSizePercent(0.30)
                        .build()
                }
                .diskCache {
                    coil.disk.DiskCache.Builder()
                        .directory(cacheDir.resolve("image_cache"))
                        .maxSizeBytes(160L * 1024 * 1024)
                        .build()
                }
                .okHttpClient {
                    val dispatcher = okhttp3.Dispatcher().apply {
                        maxRequests = 32
                        maxRequestsPerHost = 12
                    }
                    okhttp3.OkHttpClient.Builder()
                        .dispatcher(dispatcher)
                        .dns(com.soratoon.app.data.CloudflareDns)
                        .connectionPool(okhttp3.ConnectionPool(12, 5, java.util.concurrent.TimeUnit.MINUTES))
                        .build()
                }
                .build()
        }
        runtime = CloudStreamRuntime(this)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runtime.loadAllInstalledPlugins()
        }
    }
}
