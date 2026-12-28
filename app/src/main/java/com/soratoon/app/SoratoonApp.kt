package com.soratoon.app

import android.app.Application
import com.soratoon.app.runtime.CloudStreamRuntime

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
                .okHttpClient {
                    okhttp3.OkHttpClient.Builder()
                        .dns(com.soratoon.app.data.CloudflareDns)
                        .build()
                }
                .build()
        }
        runtime = CloudStreamRuntime(this)
        runtime.loadAllInstalledPlugins()
    }
}
