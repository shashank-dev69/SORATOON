package com.soratoon.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.soratoon.app.SoratoonApp
import com.soratoon.app.data.AppSettings
import com.soratoon.app.data.InstalledPlugin
import com.soratoon.app.data.RemotePlugin
import com.soratoon.app.data.SavedRepo
import com.soratoon.app.runtime.ExtractedMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DetailState(
    val provider: MainAPI,
    val title: String,
    val loading: Boolean = true,
    val response: LoadResponse? = null,
    val error: String? = null
)

data class ExtractState(
    val title: String,
    val loading: Boolean = true,
    val media: ExtractedMedia? = null,
    val error: String? = null
)

data class DownloadPickerState(
    val title: String,
    val posterUrl: String? = null,
    val loading: Boolean = true,
    val options: List<StreamOption> = emptyList(),
    val error: String? = null
)

data class DirectPlayPayload(
    val title: String,
    val streams: List<StreamOption>,
    val subtitles: List<SubtitleOption>,
    val initialIndex: Int,
    val watchId: String,
    val posterUrl: String?,
    val data: String,
    val pageUrl: String,
    val mode: String,
    val startPositionMs: Long
)

enum class ContentMode(val label: String) {
    EVERYTHING("EVERYTHING"),
    ANIME("ANIME")
}

class SoratoonViewModel(application: Application) : AndroidViewModel(application) {

    private val runtime = (application as SoratoonApp).runtime

    val repos: StateFlow<List<SavedRepo>> = runtime.repos
    val installedPlugins: StateFlow<List<InstalledPlugin>> = runtime.installedPlugins
    val providers: StateFlow<List<MainAPI>> = runtime.providers
    val loadErrors: StateFlow<Map<String, String>> = runtime.loadErrors
    val continueWatching = com.soratoon.app.data.WatchHistoryStore.continueWatching
    val myList = com.soratoon.app.data.WatchHistoryStore.myList
    val downloads = com.soratoon.app.data.SoratoonDownloadManager.downloads

    private val _contentMode = MutableStateFlow(ContentMode.EVERYTHING)
    val contentMode: StateFlow<ContentMode> = _contentMode.asStateFlow()

    private val _selectedProvider = MutableStateFlow<MainAPI?>(null)
    val selectedProvider: StateFlow<MainAPI?> = _selectedProvider.asStateFlow()

    private val _homeLists = MutableStateFlow<List<HomePageList>>(emptyList())
    val homeLists: StateFlow<List<HomePageList>> = _homeLists.asStateFlow()

    private val _homeLoading = MutableStateFlow(false)
    val homeLoading: StateFlow<Boolean> = _homeLoading.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Pair<MainAPI, SearchResponse>>>(emptyList())
    val searchResults: StateFlow<List<Pair<MainAPI, SearchResponse>>> = _searchResults.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _selectedRepo = MutableStateFlow<SavedRepo?>(null)
    val selectedRepo: StateFlow<SavedRepo?> = _selectedRepo.asStateFlow()

    private val _repoPlugins = MutableStateFlow<List<RemotePlugin>>(emptyList())
    val repoPlugins: StateFlow<List<RemotePlugin>> = _repoPlugins.asStateFlow()

    private val _repoLoading = MutableStateFlow(false)
    val repoLoading: StateFlow<Boolean> = _repoLoading.asStateFlow()

    private val _detailState = MutableStateFlow<DetailState?>(null)
    val detailState: StateFlow<DetailState?> = _detailState.asStateFlow()

    private val _extractState = MutableStateFlow<ExtractState?>(null)
    val extractState: StateFlow<ExtractState?> = _extractState.asStateFlow()

    private val _downloadPickerState = MutableStateFlow<DownloadPickerState?>(null)
    val downloadPickerState: StateFlow<DownloadPickerState?> = _downloadPickerState.asStateFlow()

    private val _directPlayEvent = MutableStateFlow<DirectPlayPayload?>(null)
    val directPlayEvent: StateFlow<DirectPlayPayload?> = _directPlayEvent.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _bootstrapping = MutableStateFlow(false)
    val bootstrapping: StateFlow<Boolean> = _bootstrapping.asStateFlow()

    private val _bootstrapError = MutableStateFlow<String?>(null)
    val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

    init {
        viewModelScope.launch {
            providers.collect { list ->
                if (list.isNotEmpty()) {
                    val target = pickProviderForMode(_contentMode.value, list)
                    if (target != null && target.name != _selectedProvider.value?.name) {
                        selectProvider(target)
                    }
                } else {
                    _selectedProvider.value = null
                    _homeLists.value = emptyList()
                }
            }
        }
        retryBootstrap()
    }

    private var homeJob: kotlinx.coroutines.Job? = null

    private fun pickProviderForMode(mode: ContentMode, list: List<MainAPI>): MainAPI? {
        return when (mode) {
            ContentMode.ANIME -> list.firstOrNull {
                val fileName = it.sourcePlugin?.substringAfterLast('/') ?: ""
                it.name.contains("toonstream", ignoreCase = true) ||
                    fileName.contains("toonstream", ignoreCase = true)
            }
            ContentMode.EVERYTHING -> list.firstOrNull {
                val fileName = it.sourcePlugin?.substringAfterLast('/') ?: ""
                it.name.contains("castle", ignoreCase = true) ||
                    fileName.contains("castle", ignoreCase = true)
            }
        }
    }

    fun setContentMode(mode: ContentMode) {
        if (_contentMode.value == mode) return
        homeJob?.cancel()
        _homeLoading.value = false
        _contentMode.value = mode
        _homeLists.value = emptyList()
        _searchResults.value = emptyList()
        val target = pickProviderForMode(mode, providers.value)
        if (target != null) {
            selectProvider(target)
        } else {
            _selectedProvider.value = null
            retryBootstrap()
        }
    }

    fun retryBootstrap() {
        viewModelScope.launch {
            _bootstrapping.value = true
            _bootstrapError.value = null
            runtime.ensureDefaultPlugins()
                .onFailure { err ->
                    if (providers.value.isEmpty() || _selectedProvider.value == null) {
                        _bootstrapError.value = err.message ?: "Failed to load providers"
                    }
                }
            _bootstrapping.value = false
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun consumeDirectPlay() {
        _directPlayEvent.value = null
    }

    fun selectProvider(provider: MainAPI) {
        _selectedProvider.value = provider
        loadHome(provider)
    }

    fun loadHome(provider: MainAPI? = _selectedProvider.value) {
        val target = provider ?: return
        val expectedMode = _contentMode.value
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            _homeLoading.value = true
            runtime.fetchHomePage(target)
                .onSuccess { list ->
                    if (_contentMode.value == expectedMode && _selectedProvider.value?.name == target.name) {
                        _homeLists.value = list
                    }
                }
                .onFailure { err ->
                    if (_contentMode.value == expectedMode) {
                        _statusMessage.value = "Error loading ${expectedMode.label}: ${err.message}"
                    }
                }
            if (_contentMode.value == expectedMode) {
                _homeLoading.value = false
            }
        }
    }

    fun search(query: String) {
        val q = query.trim()
        if (q.isBlank()) return
        val targets = _selectedProvider.value?.let { listOf(it) } ?: providers.value
        if (targets.isEmpty()) {
            _statusMessage.value = "Provider is still loading"
            return
        }
        viewModelScope.launch {
            _searching.value = true
            val aggregated = mutableListOf<Pair<MainAPI, SearchResponse>>()
            for (provider in targets) {
                runtime.searchProvider(provider, q)
                    .onSuccess { list -> list.forEach { aggregated.add(provider to it) } }
            }
            _searchResults.value = aggregated
            _searching.value = false
        }
    }

    fun openDetail(provider: MainAPI, item: SearchResponse, forceInfo: Boolean = false) {
        viewModelScope.launch {
            _detailState.value = DetailState(provider = provider, title = item.name, loading = true)
            runtime.loadDetails(provider, item.url)
                .onSuccess { resp ->
                    val isMovieOnly = resp is MovieLoadResponse
                    if (!forceInfo && AppSettings.directPlay.value && isMovieOnly) {
                        _detailState.value = null
                        val movie = resp as MovieLoadResponse
                        extractStreams(
                            provider = provider,
                            data = movie.dataUrl,
                            title = movie.name,
                            posterUrl = movie.posterUrl ?: item.posterUrl,
                            pageUrl = movie.url
                        )
                    } else {
                        _detailState.value = DetailState(
                            provider = provider,
                            title = resp?.name ?: item.name,
                            loading = false,
                            response = resp
                        )
                    }
                }
                .onFailure { err ->
                    _detailState.value = DetailState(
                        provider = provider,
                        title = item.name,
                        loading = false,
                        error = err.message ?: "Failed to load details"
                    )
                }
        }
    }

    fun resumeContinueItem(item: com.soratoon.app.data.ContinueWatchingItem) {
        val targetMode = runCatching { ContentMode.valueOf(item.mode) }.getOrDefault(ContentMode.EVERYTHING)
        val provider = pickProviderForMode(targetMode, providers.value) ?: _selectedProvider.value ?: return
        extractStreams(
            provider = provider,
            data = item.data,
            title = item.title,
            posterUrl = item.posterUrl,
            pageUrl = item.pageUrl,
            explicitMode = item.mode
        )
    }

    fun closeDetail() {
        _detailState.value = null
    }

    fun extractStreams(
        provider: MainAPI,
        data: String,
        title: String,
        posterUrl: String? = null,
        pageUrl: String = "",
        explicitMode: String? = null
    ) {
        viewModelScope.launch {
            _extractState.value = ExtractState(title = title, loading = true)
            runtime.extractLinks(provider, data)
                .onSuccess { media ->
                    if (media.links.isEmpty()) {
                        _extractState.value = ExtractState(
                            title = title,
                            loading = false,
                            error = "No playable streams found."
                        )
                    } else {
                        val options = media.links.map { link ->
                            StreamOption(
                                url = link.url,
                                label = "${link.name} (${link.quality}p)",
                                quality = link.quality,
                                referer = link.referer,
                                headers = link.headers
                            )
                        }
                        val subs = media.subtitles.map { SubtitleOption(it.url, it.lang) }
                        val preferred = AppSettings.defaultQuality.value.toIntOrNull()
                        val initialIdx = if (preferred != null) {
                            options.indexOfFirst { it.quality == preferred }.takeIf { it >= 0 }
                                ?: options.indices.maxByOrNull { options[it].quality } ?: 0
                        } else {
                            options.indices.maxByOrNull { options[it].quality } ?: 0
                        }
                        val watchId = data.ifBlank { title }
                        val savedPos = com.soratoon.app.data.WatchHistoryStore.getSavedPosition(watchId)
                        _extractState.value = null
                        _directPlayEvent.value = DirectPlayPayload(
                            title = title,
                            streams = options,
                            subtitles = subs,
                            initialIndex = initialIdx,
                            watchId = watchId,
                            posterUrl = posterUrl,
                            data = data,
                            pageUrl = pageUrl,
                            mode = explicitMode ?: _contentMode.value.name,
                            startPositionMs = savedPos
                        )
                    }
                }
                .onFailure { err ->
                    _extractState.value = ExtractState(
                        title = title,
                        loading = false,
                        error = err.message ?: "Stream extraction failed"
                    )
                }
        }
    }

    fun closeExtract() {
        _extractState.value = null
    }

    fun prepareDownload(
        provider: MainAPI,
        data: String,
        title: String,
        posterUrl: String? = null
    ) {
        viewModelScope.launch {
            _downloadPickerState.value = DownloadPickerState(title = title, posterUrl = posterUrl, loading = true)
            runtime.extractLinks(provider, data)
                .onSuccess { media ->
                    if (media.links.isEmpty()) {
                        _downloadPickerState.value = DownloadPickerState(
                            title = title,
                            posterUrl = posterUrl,
                            loading = false,
                            error = "No downloadable streams found."
                        )
                    } else {
                        val baseOptions = media.links
                            .sortedByDescending { it.quality }
                            .map { link ->
                                val tag = if (link.url.contains("m3u8", ignoreCase = true)) "HLS" else "MP4"
                                StreamOption(
                                    url = link.url,
                                    label = "${link.name} (${link.quality}p • $tag)",
                                    quality = link.quality,
                                    referer = link.referer,
                                    headers = link.headers
                                )
                            }
                        val sizedOptions = coroutineScope {
                            baseOptions.map { opt ->
                                async(Dispatchers.IO) {
                                    val sizeBytes = com.soratoon.app.data.SoratoonDownloadManager.probeFileSizeBytes(opt)
                                    if (sizeBytes > 0L) {
                                        val sizeStr = com.soratoon.app.data.SoratoonDownloadManager.formatBytes(sizeBytes)
                                        opt.copy(label = "${opt.label} • $sizeStr")
                                    } else {
                                        opt
                                    }
                                }
                            }.awaitAll()
                        }
                        _downloadPickerState.value = DownloadPickerState(
                            title = title,
                            posterUrl = posterUrl,
                            loading = false,
                            options = sizedOptions
                        )
                    }
                }
                .onFailure { err ->
                    _downloadPickerState.value = DownloadPickerState(
                        title = title,
                        posterUrl = posterUrl,
                        loading = false,
                        error = err.message ?: "Failed to extract download links"
                    )
                }
        }
    }

    fun startDownload(title: String, stream: StreamOption, posterUrl: String? = null) {
        _downloadPickerState.value = null
        com.soratoon.app.data.SoratoonDownloadManager.enqueueDownload(
            title = title,
            stream = stream,
            posterUrl = posterUrl
        )
        _statusMessage.value = "High-speed download started: $title (${stream.quality}p)"
    }

    fun closeDownloadPicker() {
        _downloadPickerState.value = null
    }

    fun cancelDownload(id: String) {
        com.soratoon.app.data.SoratoonDownloadManager.cancelDownload(id)
    }

    fun deleteDownload(id: String) {
        com.soratoon.app.data.SoratoonDownloadManager.deleteDownload(id)
    }

    fun playOfflineDownload(item: com.soratoon.app.data.DownloadItem) {
        val uri = if (item.filePath.startsWith("content://")) {
            item.filePath
        } else {
            val file = java.io.File(item.filePath)
            if (!file.exists()) {
                _statusMessage.value = "Downloaded file not found"
                return
            }
            android.net.Uri.fromFile(file).toString()
        }
        _directPlayEvent.value = DirectPlayPayload(
            title = item.title,
            streams = listOf(StreamOption(url = uri, label = "Offline (${item.qualityLabel})", quality = item.quality)),
            subtitles = emptyList(),
            initialIndex = 0,
            watchId = "offline_${item.id}",
            posterUrl = item.posterUrl,
            data = "",
            pageUrl = "",
            mode = _contentMode.value.name,
            startPositionMs = 0L
        )
    }

    fun addRepository(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _repoLoading.value = true
            runtime.addRepository(url)
                .onSuccess { repo ->
                    _statusMessage.value = "Added repo: ${repo.name}"
                    openRepository(repo)
                }
                .onFailure { err ->
                    _statusMessage.value = "Failed to add repo: ${err.message}"
                }
            _repoLoading.value = false
        }
    }

    fun openRepository(repo: SavedRepo) {
        _selectedRepo.value = repo
        viewModelScope.launch {
            _repoLoading.value = true
            runtime.fetchRepoPlugins(repo)
                .onSuccess { _repoPlugins.value = it }
                .onFailure { _statusMessage.value = "Failed fetching plugins: ${it.message}" }
            _repoLoading.value = false
        }
    }

    fun closeRepository() {
        _selectedRepo.value = null
        _repoPlugins.value = emptyList()
    }

    fun removeRepository(repo: SavedRepo) {
        viewModelScope.launch {
            runtime.removeRepository(repo.url)
            if (_selectedRepo.value?.url == repo.url) {
                closeRepository()
            }
        }
    }

    fun installPlugin(remote: RemotePlugin) {
        viewModelScope.launch {
            _statusMessage.value = "Installing ${remote.name}..."
            runtime.installPlugin(remote)
                .onSuccess { _statusMessage.value = "Installed & loaded ${it.name}" }
                .onFailure { _statusMessage.value = "Install failed (${remote.name}): ${it.message}" }
        }
    }

    fun uninstallPlugin(plugin: InstalledPlugin) {
        viewModelScope.launch {
            runtime.uninstallPlugin(plugin)
            _statusMessage.value = "Removed ${plugin.name}"
        }
    }
}
