package com.soratoon.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Serializable
data class SoratoonRemoteConfig(
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0.0",
    val apkUrl: String = "",
    val changelog: String = "",
    val forceUpdate: Boolean = false,
    val maintenanceMode: Boolean = false,
    val announcement: String = "",
    val everythingRepoUrl: String = "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/CNC.json",
    val everythingPluginUrl: String = "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/CastleTvProvider.cs3",
    val everythingPluginVersion: Int = 48,
    val animeRepoUrl: String = "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/repo.json",
    val animePluginUrl: String = "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/Toonstream.cs3",
    val animePluginVersion: Int = 16,
    val liveRepoUrl: String = "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/CNC.json",
    val livePluginUrl: String = "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/JioTVPlusProvider.cs3",
    val livePluginVersion: Int = 2,
    val liveM3uUrl: String = "https://premiumplugx.live/stb/playlist.php"
)

object RemoteConfigManager {
    private const val PREFS = "soratoon_remote_config"
    private const val KEY_CONFIG_URL = "config_url"

    // Published soratoon-config.json URL (auto-synced for all users)
    const val DEFAULT_CONFIG_URL = "https://rentry.co/o5uzn2br"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = OkHttpClient.Builder()
        .dns(CloudflareDns)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val _config = MutableStateFlow(SoratoonRemoteConfig())
    val config: StateFlow<SoratoonRemoteConfig> = _config.asStateFlow()

    fun getConfigUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_CONFIG_URL, DEFAULT_CONFIG_URL).orEmpty()
        if (saved.isBlank() || saved.contains("npoint.io") || saved.contains("jsonblob.com")) {
            prefs.edit().putString(KEY_CONFIG_URL, DEFAULT_CONFIG_URL).apply()
            return DEFAULT_CONFIG_URL
        }
        return saved
    }

    fun setConfigUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_CONFIG_URL, url.trim()).apply()
    }

    suspend fun fetchRemoteConfig(context: Context): SoratoonRemoteConfig = withContext(Dispatchers.IO) {
        val url = getConfigUrl(context)
        if (url.isBlank()) return@withContext _config.value
        runCatching {
            val req = Request.Builder().url(url).build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val rawBody = resp.body.string().trim()
                    val jsonText = if (rawBody.startsWith("<")) {
                        val article = Regex("<article[^>]*>(.*?)</article>", RegexOption.DOT_MATCHES_ALL)
                            .find(rawBody)?.groupValues?.getOrNull(1) ?: rawBody
                        val plain = android.text.Html.fromHtml(article, android.text.Html.FROM_HTML_MODE_LEGACY).toString()
                        val start = plain.indexOf('{')
                        val end = plain.lastIndexOf('}')
                        if (start >= 0 && end > start) plain.substring(start, end + 1) else ""
                    } else {
                        rawBody
                    }
                    if (jsonText.isNotBlank()) {
                        val parsed = json.decodeFromString<SoratoonRemoteConfig>(jsonText)
                        _config.value = parsed
                    }
                }
            }
        }
        _config.value
    }
}
