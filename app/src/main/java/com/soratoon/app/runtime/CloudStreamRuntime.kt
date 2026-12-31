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
import kotlinx.coroutines.launch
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
        const val PHISHER_MOVIEBOX_NAME = "MovieBoxProvider"
        const val PHISHER_MOVIEBOX_VERSION = 56
        private const val PHISHER_MOVIEBOX_FALLBACK_URL =
            "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/MovieBoxProvider.cs3"
        const val MOVIEBOX_API_HOST = "https://api5.aoneroom.com"

        const val CINETV_NAME = "CineTvProvider"
        const val CASTLE_NAME = "CastleTvProvider"
        const val CASTLE_BACKEND_NAME = CASTLE_NAME
        const val MOVIEBOX_BACKEND_NAME = PHISHER_MOVIEBOX_NAME
        const val MOVIEBOX_NAME = PHISHER_MOVIEBOX_NAME
        const val TARGET_PLUGIN_NAME = PHISHER_MOVIEBOX_NAME

        private const val PHISHER_REPO_URL =
            "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/repo.json"
        private const val PHISHER_PLUGINS_URL =
            "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/plugins.json"
        private const val TOONSTREAM_FALLBACK_URL =
            "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/Toonstream.cs3"
        const val TOONSTREAM_PLUGIN_NAME = "Toonstream"

        private const val JIOTV_FALLBACK_URL =
            "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/JioTVPlusProvider.cs3"
        const val LIVE_PLUGIN_NAME = "JioTVPlusProvider"

        private const val PLAYFY_FALLBACK_URL =
            "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/PlayFyProvider.cs3"
        const val SONY_PLUGIN_NAME = "PlayFyProvider"

        val ALLOWED_PLUGINS = setOf(
            PHISHER_MOVIEBOX_NAME.lowercase(),
            TOONSTREAM_PLUGIN_NAME.lowercase(),
            LIVE_PLUGIN_NAME.lowercase()
        )
    }

    private fun configureMovieBoxHost() {
        val contexts = listOfNotNull(context, runCatching { context.applicationContext }.getOrNull()).distinct()
        val prefNames = listOf(
            "MovieBoxProvider",
            "rebuild_preference",
            "Cloudstream3",
            "${context.packageName}_preferences"
        )
        for (ctx in contexts) {
            for (name in prefNames) {
                runCatching {
                    ctx.getSharedPreferences(name, Context.MODE_PRIVATE)
                        .edit()
                        .putString("moviebox_host", MOVIEBOX_API_HOST)
                        .commit()
                }
            }
        }
    }

    private fun isValidHttpLink(link: ExtractorLink): Boolean {
        val u = link.url.trim().lowercase()
        return u.isNotBlank() && (u.startsWith("http://") || u.startsWith("https://"))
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
            // 1. Uninstall ALL old backends (Eclipsia, CastleTV, CineTV)
            val oldBackends = _installedPlugins.value.filter {
                val n = it.internalName.lowercase()
                n.contains("eclipsia") || n.contains("castle") || n.contains("cinetv")
            }
            for (old in oldBackends) {
                runCatching { uninstallPlugin(old) }
            }

            // 2. Pre-configure Phisher MovieBoxProvider API Host to apig.inmoviebox.com
            configureMovieBoxHost()

            // 3. Load Phisher MovieBoxProvider (v56) FIRST as the sole EVERYTHING backend
            val movieBoxInstalled = runCatching {
                ensureDirectPlugin(
                    targetName = PHISHER_MOVIEBOX_NAME,
                    cs3Url = PHISHER_MOVIEBOX_FALLBACK_URL,
                    repoUrl = PHISHER_REPO_URL,
                    defaultVersion = PHISHER_MOVIEBOX_VERSION
                )
            }.onFailure { t ->
                Log.e(TAG, "Failed ensuring Phisher MovieBoxProvider", t)
                _loadErrors.value = _loadErrors.value + (PHISHER_MOVIEBOX_NAME to (t.message ?: t::class.java.simpleName))
            }.getOrNull()

            // 4. Load Toonstream for ANIME mode
            val toonInstalled = runCatching {
                ensureDirectPlugin(
                    targetName = TOONSTREAM_PLUGIN_NAME,
                    cs3Url = remoteCfg.animePluginUrl.ifBlank { TOONSTREAM_FALLBACK_URL },
                    repoUrl = remoteCfg.animeRepoUrl.ifBlank { PHISHER_REPO_URL },
                    defaultVersion = remoteCfg.animePluginVersion
                )
            }.getOrNull()

            listOfNotNull(movieBoxInstalled, toonInstalled)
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

    suspend fun ensureSonyLivProvider(): MainAPI? = withContext(Dispatchers.IO) {
        runCatching {
            val existingProvider = _providers.value.firstOrNull {
                it.name.equals("PlayFy", ignoreCase = true) ||
                    (it.name.contains("PlayFy", ignoreCase = true) && !it.name.contains("Event", ignoreCase = true))
            }
            if (existingProvider != null) return@runCatching existingProvider

            val installed = ensureDirectPlugin(
                targetName = SONY_PLUGIN_NAME,
                cs3Url = PLAYFY_FALLBACK_URL,
                repoUrl = CNC_REPO_URL,
                defaultVersion = 21
            )
            // PlayFyPlugin$load$1 registers PlayFy asynchronously after remote config fetch
            repeat(24) {
                val found = APIHolder.allProviders.firstOrNull {
                    it.sourcePlugin == installed.filePath &&
                        (it.name.equals("PlayFy", ignoreCase = true) ||
                            (it.name.contains("PlayFy", ignoreCase = true) && !it.name.contains("Event", ignoreCase = true)))
                } ?: APIHolder.allProviders.firstOrNull {
                    it.name.equals("PlayFy", ignoreCase = true)
                }
                if (found != null) {
                    refreshProviders()
                    return@runCatching found
                }
                kotlinx.coroutines.delay(250)
            }
            refreshProviders()
            _providers.value.firstOrNull {
                it.sourcePlugin == installed.filePath || it.name.equals("PlayFy", ignoreCase = true)
            }
        }.getOrNull()
    }

    suspend fun fetchPlayFySonyChannels(): Pair<MainAPI, List<SearchResponse>>? = withContext(Dispatchers.IO) {
        runCatching {
            val playFy = ensureSonyLivProvider() ?: return@runCatching null

            // 1. Check existing mainPage entries first
            val existingPages = playFy.mainPage
            val sonyPage = existingPages.firstOrNull {
                it.name.contains("SONY (IND)", ignoreCase = true)
            } ?: existingPages.firstOrNull {
                it.name.contains("SONYLIV", ignoreCase = true)
            } ?: existingPages.firstOrNull {
                it.name.contains("sony", ignoreCase = true)
            }
            if (sonyPage != null) {
                val resp = playFy.getMainPage(1, MainPageRequest(sonyPage.name, sonyPage.data, sonyPage.horizontalImages))
                val items = resp?.items?.flatMap { it.list }.orEmpty().distinctBy { it.url.ifBlank { it.name } }
                if (items.isNotEmpty()) return@runCatching playFy to items
            }

            fun extractSonyCandidate(elem: Any?): Pair<String, String>? {
                if (elem == null) return null
                val raw = elem.toString()
                if (!raw.contains("sony", ignoreCase = true)) return null
                val cls = elem.javaClass
                val nameVal = listOf("title", "name", "cat", "category", "providerName").firstNotNullOfOrNull { fieldName ->
                    runCatching {
                        cls.getDeclaredField(fieldName).apply { isAccessible = true }.get(elem) as? String
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                } ?: listOf("getTitle", "getName", "getCat", "getCategory").firstNotNullOfOrNull { methodName ->
                    runCatching {
                        cls.getMethod(methodName).invoke(elem) as? String
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                } ?: "Sony"
                val idVal = listOf("id", "catLink", "url", "link").firstNotNullOfOrNull { fieldName ->
                    runCatching {
                        cls.getDeclaredField(fieldName).apply { isAccessible = true }.get(elem)?.toString()
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                } ?: listOf("getId", "getCatLink", "getUrl", "getLink").firstNotNullOfOrNull { methodName ->
                    runCatching {
                        cls.getMethod(methodName).invoke(elem)?.toString()
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                }
                return if (!idVal.isNullOrBlank()) nameVal to idVal else null
            }

            val candidates = mutableListOf<Pair<String, String>>()

            // 2. Inspect PlayFy's internal provider list fields
            for (field in playFy.javaClass.declaredFields) {
                field.isAccessible = true
                val value = field.get(playFy) as? List<*> ?: continue
                for (elem in value) {
                    extractSonyCandidate(elem)?.let { candidates.add(it) }
                }
            }

            // 3. Fallback: call PlayFyProviderManager.INSTANCE.fetchProviders(cont) directly
            if (candidates.isEmpty()) {
                runCatching {
                    val pmClass = playFy.javaClass.classLoader?.loadClass("com.cncverse.PlayFyProviderManager")
                    val pmInstance = pmClass?.getField("INSTANCE")?.get(null)
                    val fetchMethod = pmClass?.methods?.firstOrNull {
                        it.name == "fetchProviders" && it.parameterCount == 1
                    }
                    if (pmInstance != null && fetchMethod != null) {
                        val listObj = kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn<Any?> { cont ->
                            fetchMethod.invoke(pmInstance, cont)
                        } as? List<*>
                        listObj?.forEach { elem ->
                            extractSonyCandidate(elem)?.let { candidates.add(it) }
                        }
                    }
                }
            }

            val picked = candidates.firstOrNull { it.first.contains("SONY (IND)", ignoreCase = true) }
                ?: candidates.firstOrNull { it.first.contains("SONYLIV", ignoreCase = true) }
                ?: candidates.firstOrNull()

            if (picked != null) {
                val resp = playFy.getMainPage(1, MainPageRequest(picked.first, picked.second, false))
                val items = resp?.items?.flatMap { it.list }.orEmpty().distinctBy { it.url.ifBlank { it.name } }
                if (items.isNotEmpty()) return@runCatching playFy to items
            }

            null
        }.getOrNull()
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

        if (pluginData.internalName.contains("moviebox", ignoreCase = true)) {
            configureMovieBoxHost()
        }
        if (instance is Plugin) {
            if (manifest.requiresResources) {
                var loadedRes: android.content.res.Resources? = null
                runCatching {
                    val pkgInfo = context.packageManager.getPackageArchiveInfo(
                        file.absolutePath,
                        PackageManager.GET_META_DATA
                    )
                    pkgInfo?.applicationInfo?.let { appInfo ->
                        appInfo.sourceDir = file.absolutePath
                        appInfo.publicSourceDir = file.absolutePath
                        loadedRes = context.packageManager.getResourcesForApplication(appInfo)
                    }
                }
                if (loadedRes == null) {
                    runCatching {
                        val am = android.content.res.AssetManager::class.java.getDeclaredConstructor().newInstance()
                        val addAssetPath = am.javaClass.getMethod("addAssetPath", String::class.java)
                        addAssetPath.invoke(am, file.absolutePath)
                        @Suppress("DEPRECATION")
                        loadedRes = android.content.res.Resources(
                            am,
                            context.resources.displayMetrics,
                            context.resources.configuration
                        )
                    }.onFailure { t ->
                        Log.e(TAG, "AssetManager fallback failed for ${file.name}", t)
                    }
                }
                instance.resources = loadedRes
                Log.i(TAG, "Plugin ${pluginData.name} resources attached=${loadedRes != null}")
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
                    val results = coroutineScope {
                        pages.map { mp ->
                            async {
                                val req = MainPageRequest(
                                    name = mp.name,
                                    data = mp.data,
                                    horizontalImages = mp.horizontalImages
                                )
                                runCatching {
                                    provider.getMainPage(page, req)?.items.orEmpty()
                                }
                            }
                        }.map { it.await() }
                    }
                    val allLists = mutableListOf<HomePageList>()
                    var lastError: Throwable? = null
                    for (r in results) {
                        r.onSuccess { allLists.addAll(it) }
                        r.onFailure { lastError = it }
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
                val direct = runCatching { provider.search(query)?.toList() }.getOrNull().orEmpty()
                if (direct.isNotEmpty()) {
                    direct
                } else {
                    runCatching { provider.search(query, 1)?.items?.toList() }.getOrNull().orEmpty()
                }
            }
        }

    suspend fun loadDetails(provider: MainAPI, url: String): Result<LoadResponse?> =
        withContext(Dispatchers.IO) {
            runCatching {
                provider.load(url)
            }
        }

    suspend fun extractLinks(
        provider: MainAPI,
        data: String,
        maxWaitMs: Long = 8_000L,
        earlyGraceMs: Long = 1_200L
    ): Result<ExtractedMedia> =
        withContext(Dispatchers.IO) {
            runCatching {
                val links = java.util.Collections.synchronizedList(mutableListOf<ExtractorLink>())
                val subs = java.util.Collections.synchronizedList(mutableListOf<SubtitleFile>())
                val firstFound = kotlinx.coroutines.CompletableDeferred<Unit>()
                val hindiFound = kotlinx.coroutines.CompletableDeferred<Unit>()
                var err: Throwable? = null

                val worker = launch {
                    runCatching {
                        provider.loadLinks(
                            data = data,
                            isCasting = false,
                            subtitleCallback = { sub -> subs.add(sub) },
                            callback = { link ->
                                if (isValidHttpLink(link)) {
                                    links.add(link)
                                    firstFound.complete(Unit)
                                    val meta = "${link.name} ${link.source}".lowercase()
                                    if (meta.contains("hindi") || meta.contains("hin")) {
                                        hindiFound.complete(Unit)
                                    }
                                }
                            }
                        )
                    }.onFailure { err = it }
                    firstFound.complete(Unit)
                    hindiFound.complete(Unit)
                }

                // Wait for first valid link (capped at maxWaitMs)
                kotlinx.coroutines.withTimeoutOrNull(maxWaitMs) {
                    firstFound.await()
                }
                // Wait briefly for a Hindi link if not received yet
                if (links.isNotEmpty() && !hindiFound.isCompleted && worker.isActive && earlyGraceMs > 0L) {
                    kotlinx.coroutines.withTimeoutOrNull(earlyGraceMs) {
                        hindiFound.await()
                    }
                }
                worker.cancel()

                val snapLinks = synchronized(links) { links.toList() }
                val snapSubs = synchronized(subs) { subs.toList() }
                if (snapLinks.isEmpty() && err != null) throw err!!
                ExtractedMedia(links = snapLinks, subtitles = snapSubs)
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
