package com.soratoon.app.runtime

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.soratoon.app.data.InstalledPlugin
import com.soratoon.app.data.PluginManifest
import com.soratoon.app.data.RemotePlugin
import com.soratoon.app.data.RepoJson
import com.soratoon.app.data.SavedRepo
import dalvik.system.DexClassLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

data class ExtractedMedia(
    val links: List<ExtractorLink>,
    val subtitles: List<SubtitleFile>
)

class CloudStreamRuntime(private val context: Context) {

    companion object {
        private const val TAG = "CloudStreamRuntime"
        private const val PREFS_NAME = "soratoon_store"
        private const val KEY_REPOS = "saved_repos"
        private const val KEY_PLUGINS = "installed_plugins"

        private const val CNC_REPO_URL =
            "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/CNC.json"
        private const val CNC_PLUGINS_URL =
            "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/plugins.json"
        private const val CASTLE_FALLBACK_URL =
            "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/CastleTvProvider.cs3"
        const val TARGET_PLUGIN_NAME = "CastleTvProvider"

        private const val PHISHER_REPO_URL =
            "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/repo.json"
        private const val PHISHER_PLUGINS_URL =
            "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/plugins.json"
        private const val TOONSTREAM_FALLBACK_URL =
            "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/Toonstream.cs3"
        const val TOONSTREAM_PLUGIN_NAME = "Toonstream"

        val ALLOWED_PLUGINS = setOf(TARGET_PLUGIN_NAME.lowercase(), TOONSTREAM_PLUGIN_NAME.lowercase())
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val http = OkHttpClient.Builder()
        .dns(com.soratoon.app.data.CloudflareDns)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val pluginsDir = File(context.filesDir, "plugins").apply { mkdirs() }
    private val dexCacheDir = File(context.codeCacheDir, "cs3_dex").apply { mkdirs() }

    private val loadedPluginInstances = mutableMapOf<String, BasePlugin>()

    private val _repos = MutableStateFlow<List<SavedRepo>>(emptyList())
    val repos: StateFlow<List<SavedRepo>> = _repos.asStateFlow()

    private val _installedPlugins = MutableStateFlow<List<InstalledPlugin>>(emptyList())
    val installedPlugins: StateFlow<List<InstalledPlugin>> = _installedPlugins.asStateFlow()

    private val _providers = MutableStateFlow<List<MainAPI>>(emptyList())
    val providers: StateFlow<List<MainAPI>> = _providers.asStateFlow()

    private val _loadErrors = MutableStateFlow<Map<String, String>>(emptyMap())
    val loadErrors: StateFlow<Map<String, String>> = _loadErrors.asStateFlow()

    init {
        _repos.value = readSavedRepos()
        _installedPlugins.value = readInstalledPlugins()
    }

    fun normalizeRepoUrl(rawInput: String): String {
        val trimmed = rawInput.trim()
        return when {
            trimmed.startsWith("cloudstreamrepo://", ignoreCase = true) -> {
                val rest = trimmed.removePrefix("cloudstreamrepo://")
                if (rest.startsWith("http://") || rest.startsWith("https://")) rest else "https://$rest"
            }
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            else -> "https://$trimmed"
        }
    }

    suspend fun addRepository(rawUrl: String): Result<SavedRepo> = withContext(Dispatchers.IO) {
        runCatching {
            val url = normalizeRepoUrl(rawUrl)
            val body = httpGetText(url)
            val repoJson = json.decodeFromString<RepoJson>(body)
            val resolvedLists = repoJson.pluginLists.map { resolveRelativeUrl(url, it) }
            val saved = SavedRepo(
                url = url,
                name = repoJson.name.ifBlank { url },
                description = repoJson.description,
                pluginLists = resolvedLists
            )
            val updated = _repos.value.filterNot { it.url == saved.url } + saved
            _repos.value = updated
            saveRepos(updated)
            saved
        }
    }

    suspend fun removeRepository(repoUrl: String) = withContext(Dispatchers.IO) {
        val updated = _repos.value.filterNot { it.url == repoUrl }
        _repos.value = updated
        saveRepos(updated)
    }

    suspend fun fetchRepoPlugins(repo: SavedRepo): Result<List<RemotePlugin>> = withContext(Dispatchers.IO) {
        runCatching {
            val allPlugins = mutableListOf<RemotePlugin>()
            for (listUrl in repo.pluginLists) {
                val text = httpGetText(listUrl)
                val items = json.decodeFromString<List<RemotePlugin>>(text)
                for (item in items) {
                    val resolvedUrl = resolveRelativeUrl(listUrl, item.url)
                    allPlugins += item.copy(
                        url = resolvedUrl,
                        repositoryUrl = repo.url
                    )
                }
            }
            allPlugins
        }
    }

    suspend fun installPlugin(remote: RemotePlugin): Result<InstalledPlugin> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = (remote.internalName.ifBlank { remote.name })
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(pluginsDir, "$safeName.cs3")

            if (targetFile.exists()) {
                targetFile.setWritable(true)
                targetFile.delete()
            }

            val bytes = httpGetBytes(remote.url)
            targetFile.writeBytes(bytes)
            // Android 14+ requires dynamically loaded DEX/APK files to be read-only
            targetFile.setReadOnly()

            val installed = InstalledPlugin(
                internalName = remote.internalName.ifBlank { remote.name },
                name = remote.name.ifBlank { remote.internalName },
                version = remote.version,
                filePath = targetFile.absolutePath,
                sourceUrl = remote.url,
                repoUrl = remote.repositoryUrl,
                iconUrl = remote.iconUrl,
                enabled = true
            )

            val updated = _installedPlugins.value.filterNot { it.internalName == installed.internalName } + installed
            _installedPlugins.value = updated
            saveInstalledPlugins(updated)

            loadSinglePlugin(installed)
            refreshProviders()
            installed
        }
    }

    suspend fun uninstallPlugin(plugin: InstalledPlugin) = withContext(Dispatchers.IO) {
        unloadPlugin(plugin.filePath)
        val file = File(plugin.filePath)
        if (file.exists()) {
            file.setWritable(true)
            file.delete()
        }
        val updated = _installedPlugins.value.filterNot { it.internalName == plugin.internalName }
        _installedPlugins.value = updated
        saveInstalledPlugins(updated)
        refreshProviders()
    }

    fun loadAllInstalledPlugins() {
        val errors = mutableMapOf<String, String>()
        for (plugin in _installedPlugins.value) {
            if (!plugin.enabled) continue
            if (plugin.internalName.lowercase() !in ALLOWED_PLUGINS) continue
            try {
                loadSinglePlugin(plugin)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed loading ${plugin.name}", t)
                errors[plugin.internalName] = t.message ?: t::class.java.simpleName
            }
        }
        _loadErrors.value = errors
        refreshProviders()
    }

    suspend fun ensureDefaultPlugins(): Result<List<InstalledPlugin>> = withContext(Dispatchers.IO) {
        runCatching {
            val remoteCfg = com.soratoon.app.data.RemoteConfigManager.fetchRemoteConfig(context)
            coroutineScope {
                val castleDeferred = this.async {
                    ensureDirectPlugin(
                        targetName = TARGET_PLUGIN_NAME,
                        cs3Url = remoteCfg.everythingPluginUrl.ifBlank { CASTLE_FALLBACK_URL },
                        repoUrl = remoteCfg.everythingRepoUrl.ifBlank { CNC_REPO_URL },
                        defaultVersion = remoteCfg.everythingPluginVersion
                    )
                }
                val toonDeferred = this.async {
                    ensureDirectPlugin(
                        targetName = TOONSTREAM_PLUGIN_NAME,
                        cs3Url = remoteCfg.animePluginUrl.ifBlank { TOONSTREAM_FALLBACK_URL },
                        repoUrl = remoteCfg.animeRepoUrl.ifBlank { PHISHER_REPO_URL },
                        defaultVersion = remoteCfg.animePluginVersion
                    )
                }
                listOf(castleDeferred.await(), toonDeferred.await())
            }
        }
    }

    private suspend fun ensureDirectPlugin(
        targetName: String,
        cs3Url: String,
        repoUrl: String,
        defaultVersion: Int
    ): InstalledPlugin {
        val existing = _installedPlugins.value.firstOrNull {
            it.internalName.equals(targetName, ignoreCase = true)
        }
        val fileExists = existing != null && File(existing.filePath).exists()
        val needsUpdate = existing != null && (existing.version < defaultVersion || existing.sourceUrl != cs3Url)
        if (existing != null && fileExists && !needsUpdate) {
            if (_providers.value.none { it.sourcePlugin == existing.filePath }) {
                loadSinglePlugin(existing)
                refreshProviders()
            }
            return existing
        }
        val remote = RemotePlugin(
            internalName = targetName,
            name = targetName,
            url = cs3Url,
            version = defaultVersion,
            repositoryUrl = repoUrl
        )
        return installPlugin(remote).getOrThrow()
    }

    private fun loadSinglePlugin(pluginData: InstalledPlugin) {
        val file = File(pluginData.filePath)
        if (!file.exists()) {
            throw IllegalStateException("Plugin file missing: ${file.name}")
        }
        // Ensure read-only for Android 14+
        if (file.canWrite()) {
            file.setReadOnly()
        }

        unloadPlugin(pluginData.filePath)

        val manifest = ZipFile(file).use { zip ->
            val entry = zip.getEntry("manifest.json")
                ?: throw IllegalStateException("manifest.json not found in ${file.name}")
            val text = zip.getInputStream(entry).bufferedReader().readText()
            json.decodeFromString<PluginManifest>(text)
        }

        val className = manifest.pluginClassName
            ?: throw IllegalStateException("pluginClassName missing in manifest.json")

        val loader = DexClassLoader(
            file.absolutePath,
            dexCacheDir.absolutePath,
            null,
            context.classLoader
        )

        val clazz = loader.loadClass(className)
        val instance = clazz.getDeclaredConstructor().newInstance() as BasePlugin
        instance.filename = file.absolutePath

        if (instance is Plugin) {
            if (manifest.requiresResources) {
                runCatching {
                    val pkgInfo = context.packageManager.getPackageArchiveInfo(
                        file.absolutePath,
                        PackageManager.GET_META_DATA
                    )
                    pkgInfo?.applicationInfo?.let { appInfo ->
                        appInfo.sourceDir = file.absolutePath
                        appInfo.publicSourceDir = file.absolutePath
                        instance.resources = context.packageManager.getResourcesForApplication(appInfo)
                    }
                }
            }
            instance.load(context)
        } else {
            instance.load()
        }

        loadedPluginInstances[file.absolutePath] = instance
        _loadErrors.value = _loadErrors.value - pluginData.internalName
        Log.i(TAG, "Loaded plugin ${pluginData.name} ($className)")
    }

    private fun unloadPlugin(filePath: String) {
        val existing = loadedPluginInstances.remove(filePath)
        if (existing != null) {
            runCatching { existing.beforeUnload() }
        }
        APIHolder.allProviders.removeAll { it.sourcePlugin == filePath }
    }

    private fun refreshProviders() {
        _providers.value = APIHolder.allProviders.toList()
    }

    suspend fun fetchHomePage(provider: MainAPI, page: Int = 1): Result<List<HomePageList>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pages = provider.mainPage
                if (pages.isEmpty()) {
                    emptyList()
                } else {
                    val allLists = mutableListOf<HomePageList>()
                    var lastError: Throwable? = null
                    for (mp in pages.take(6)) {
                        val req = MainPageRequest(
                            name = mp.name,
                            data = mp.data,
                            horizontalImages = mp.horizontalImages
                        )
                        try {
                            val resp = provider.getMainPage(page, req)
                            if (resp != null) {
                                allLists.addAll(resp.items)
                            }
                        } catch (t: Throwable) {
                            Log.w(TAG, "getMainPage failed for ${mp.name}", t)
                            lastError = t
                        }
                    }
                    if (allLists.isEmpty() && lastError != null) {
                        throw lastError
                    }
                    allLists
                }
            }
        }

    suspend fun searchProvider(provider: MainAPI, query: String): Result<List<SearchResponse>> =
        withContext(Dispatchers.IO) {
            runCatching {
                provider.search(query)?.toList() ?: emptyList()
            }
        }

    suspend fun loadDetails(provider: MainAPI, url: String): Result<LoadResponse?> =
        withContext(Dispatchers.IO) {
            runCatching {
                provider.load(url)
            }
        }

    suspend fun extractLinks(provider: MainAPI, data: String): Result<ExtractedMedia> =
        withContext(Dispatchers.IO) {
            runCatching {
                val links = mutableListOf<ExtractorLink>()
                val subs = mutableListOf<SubtitleFile>()
                provider.loadLinks(
                    data = data,
                    isCasting = false,
                    subtitleCallback = { sub -> synchronized(subs) { subs.add(sub) } },
                    callback = { link -> synchronized(links) { links.add(link) } }
                )
                ExtractedMedia(links = links.toList(), subtitles = subs.toList())
            }
        }

    private fun httpGetText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} for $url")
            return resp.body?.string() ?: error("Empty response body from $url")
        }
    }

    private fun httpGetBytes(url: String): ByteArray {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} downloading $url")
            return resp.body?.bytes() ?: error("Empty binary body from $url")
        }
    }

    private fun resolveRelativeUrl(baseUrl: String, target: String): String {
        return try {
            if (target.startsWith("http://") || target.startsWith("https://")) {
                target
            } else {
                URI(baseUrl).resolve(target).toString()
            }
        } catch (_: Exception) {
            target
        }
    }

    private fun readSavedRepos(): List<SavedRepo> {
        val raw = prefs.getString(KEY_REPOS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedRepo>>(raw) }.getOrDefault(emptyList())
    }

    private fun saveRepos(repos: List<SavedRepo>) {
        prefs.edit().putString(KEY_REPOS, json.encodeToString(repos)).apply()
    }

    private fun readInstalledPlugins(): List<InstalledPlugin> {
        val raw = prefs.getString(KEY_PLUGINS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<InstalledPlugin>>(raw) }.getOrDefault(emptyList())
    }

    private fun saveInstalledPlugins(plugins: List<InstalledPlugin>) {
        prefs.edit().putString(KEY_PLUGINS, json.encodeToString(plugins)).apply()
    }
}
