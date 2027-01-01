package com.soratoon.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.utils.DrmExtractorLink
import com.soratoon.app.SoratoonApp
import com.soratoon.app.data.AppSettings
import com.soratoon.app.data.InstalledPlugin
import com.soratoon.app.data.M3uChannel
import com.soratoon.app.data.M3uPlaylistLoader
import com.soratoon.app.data.M3uPlaylistResult
import com.soratoon.app.data.RemoteConfigManager
import com.soratoon.app.data.RemotePlugin
import com.soratoon.app.data.SavedRepo
import com.soratoon.app.runtime.CloudStreamRuntime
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
    ANIME("ANIME"),
    LIVE_CHANNELS("LIVE CHANNELS")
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

    private val _m3uModeActive = MutableStateFlow(false)
    val m3uModeActive: StateFlow<Boolean> = _m3uModeActive.asStateFlow()

    private val _m3uPlaylist = MutableStateFlow<M3uPlaylistResult?>(null)
    val m3uPlaylist: StateFlow<M3uPlaylistResult?> = _m3uPlaylist.asStateFlow()

    private val _m3uLoading = MutableStateFlow(false)
    val m3uLoading: StateFlow<Boolean> = _m3uLoading.asStateFlow()

    private val _m3uError = MutableStateFlow<String?>(null)
    val m3uError: StateFlow<String?> = _m3uError.asStateFlow()

    private val _m3uCurrentUrl = MutableStateFlow("")
    val m3uCurrentUrl: StateFlow<String> = _m3uCurrentUrl.asStateFlow()

    private val _selectedLiveCategory = MutableStateFlow<String?>(null)
    val selectedLiveCategory: StateFlow<String?> = _selectedLiveCategory.asStateFlow()

    private val _sonyProvider = MutableStateFlow<MainAPI?>(null)
    private val _sonyLiveItems = MutableStateFlow<List<SearchResponse>>(emptyList())
    val sonyLiveItems: StateFlow<List<SearchResponse>> = _sonyLiveItems.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Pair<MainAPI, SearchResponse>>>(emptyList())
    val searchResults: StateFlow<List<Pair<MainAPI, SearchResponse>>> = _searchResults.asStateFlow()

    private val _liveSearchResults = MutableStateFlow<List<M3uChannel>>(emptyList())
    val liveSearchResults: StateFlow<List<M3uChannel>> = _liveSearchResults.asStateFlow()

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
                    if (target != null && target !== _selectedProvider.value) {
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
            // Home, Search, Play & Download ALL use Phisher MovieBoxProvider (apig.inmoviebox.com)
            ContentMode.EVERYTHING -> list.firstOrNull {
                val fileName = it.sourcePlugin?.substringAfterLast('/') ?: ""
                it.javaClass.name.contains("MovieBox", ignoreCase = true) ||
                    it.name.contains("moviebox", ignoreCase = true) ||
                    fileName.contains("moviebox", ignoreCase = true)
            }
            ContentMode.LIVE_CHANNELS -> list.firstOrNull {
                val fileName = it.sourcePlugin?.substringAfterLast('/') ?: ""
                fileName.contains(CloudStreamRuntime.LIVE_PLUGIN_NAME, ignoreCase = true) ||
                    it.name.contains("jiotv", ignoreCase = true) ||
                    it.name.contains("live", ignoreCase = true) ||
                    it.name.contains("cricify", ignoreCase = true) ||
                    it.name.contains("m3u", ignoreCase = true)
            }
        }
    }

    fun setContentMode(mode: ContentMode) {
        if (_contentMode.value == mode) return
        homeJob?.cancel()
        searchJob?.cancel()
        _homeLoading.value = false
        _contentMode.value = mode
        _homeLists.value = emptyList()
        _searchResults.value = emptyList()
        _liveSearchResults.value = emptyList()
        _searching.value = false
        _selectedLiveCategory.value = null

        val cfg = RemoteConfigManager.config.value
        if (mode == ContentMode.LIVE_CHANNELS) {
            _m3uModeActive.value = true
            val m3uUrl = cfg.liveM3uUrl.ifBlank { "https://premiumplugx.live/stb/playlist.php" }
            loadM3uPlaylist(m3uUrl)
            return
        } else {
            _m3uModeActive.value = false
        }

        val target = pickProviderForMode(mode, providers.value)
        if (target != null) {
            selectProvider(target)
        } else {
            _selectedProvider.value = null
            retryBootstrap()
        }
    }

    fun setSelectedLiveCategory(cat: String?) {
        _selectedLiveCategory.value = cat
    }

    fun toggleM3uMode(enable: Boolean, customUrl: String? = null) {
        _m3uModeActive.value = enable
        _selectedLiveCategory.value = null
        if (enable) {
            val cfg = RemoteConfigManager.config.value
            val targetUrl = customUrl?.trim()?.takeIf { it.isNotBlank() }
                ?: _m3uCurrentUrl.value.takeIf { it.isNotBlank() }
                ?: cfg.liveM3uUrl.ifBlank { "https://premiumplugx.live/stb/playlist.php" }
            loadM3uPlaylist(targetUrl)
        }
    }

    fun loadM3uPlaylist(url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        _m3uCurrentUrl.value = cleanUrl
        _selectedLiveCategory.value = null
        viewModelScope.launch {
            _m3uLoading.value = true
            _m3uError.value = null
            M3uPlaylistLoader.loadPlaylist(cleanUrl)
                .onSuccess { result ->
                    if (result.allChannels.isEmpty()) {
                        _m3uError.value = "No channels found in M3U playlist."
                    }
                    _m3uPlaylist.value = result
                }
                .onFailure { err ->
                    _m3uError.value = err.message ?: "Failed to load M3U playlist"
                }
            _m3uLoading.value = false
        }
    }

    private fun loadSonyLiveChannels() {
        viewModelScope.launch {
            val result = runtime.fetchPlayFySonyChannels() ?: return@launch
            _sonyProvider.value = result.first
            _sonyLiveItems.value = result.second
        }
    }

    fun openSonyLiveItem(item: SearchResponse) {
        val sony = _sonyProvider.value ?: return
        openDetail(sony, item)
    }

    fun playM3uChannel(channel: M3uChannel) {
        if (channel.streams.isEmpty()) {
            _statusMessage.value = "No streams available for ${channel.name}"
            return
        }
        _directPlayEvent.value = DirectPlayPayload(
            title = channel.name,
            streams = channel.streams,
            subtitles = emptyList(),
            initialIndex = 0,
            watchId = "live_${channel.name}",
            posterUrl = channel.logoUrl,
            data = "",
            pageUrl = "",
            mode = ContentMode.LIVE_CHANNELS.name,
            startPositionMs = 0L
        )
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
            val primaryRes = runtime.fetchHomePage(target)
            primaryRes
                .onSuccess { list ->
                    if (_contentMode.value == expectedMode && _selectedProvider.value?.name == target.name) {
                        val effectiveList = if (expectedMode == ContentMode.EVERYTHING && list.isEmpty()) {
                            findSecondaryBackend(exclude = target)?.let { mb ->
                                runtime.fetchHomePage(mb).getOrNull()
                            }.orEmpty()
                        } else {
                            list
                        }
                        _homeLists.value = if (expectedMode == ContentMode.EVERYTHING || expectedMode == ContentMode.ANIME) {
                            effectiveList
                                .filterNot { isAdultSection(it.name) }
                                .map { sec -> sec.copy(list = sec.list.filter { isPlayableCatalogItem(it) }) }
                                .filter { it.list.isNotEmpty() }
                                .ifEmpty { effectiveList }
                        } else {
                            effectiveList
                        }
                        if (expectedMode == ContentMode.LIVE_CHANNELS && effectiveList.isEmpty()) {
                            val fallbackM3u = RemoteConfigManager.config.value.liveM3uUrl
                            if (fallbackM3u.isNotBlank()) {
                                _m3uModeActive.value = true
                                loadM3uPlaylist(fallbackM3u)
                            }
                        }
                    }
                }
                .onFailure { err ->
                    if (_contentMode.value == expectedMode) {
                        if (expectedMode == ContentMode.EVERYTHING) {
                            val mbList = findSecondaryBackend(exclude = target)?.let { mb ->
                                runtime.fetchHomePage(mb).getOrNull()
                            }.orEmpty()
                            if (mbList.isNotEmpty()) {
                                _homeLists.value = mbList
                                    .filterNot { isAdultSection(it.name) }
                                    .map { sec -> sec.copy(list = sec.list.filter { isPlayableCatalogItem(it) }) }
                                    .filter { it.list.isNotEmpty() }
                                    .ifEmpty { mbList }
                            } else {
                                _statusMessage.value = "Error loading ${expectedMode.label}: ${err.message}"
                            }
                        } else if (expectedMode == ContentMode.LIVE_CHANNELS) {
                            val fallbackM3u = RemoteConfigManager.config.value.liveM3uUrl
                            if (fallbackM3u.isNotBlank()) {
                                _m3uModeActive.value = true
                                loadM3uPlaylist(fallbackM3u)
                            } else {
                                _statusMessage.value = "Error loading ${expectedMode.label}: ${err.message}"
                            }
                        } else {
                            _statusMessage.value = "Error loading ${expectedMode.label}: ${err.message}"
                        }
                    }
                }
            if (_contentMode.value == expectedMode) {
                _homeLoading.value = false
            }
        }
    }

    private fun isAdultSection(sectionName: String): Boolean {
        val n = sectionName.lowercase()
        val adultSectionKeys = listOf(
            "18+", "adult", "nsfw", "erotic", "erotica", "nudity", "nude", "naked",
            "xxx", "porn", "hentai", "ecchi", "uncut", "uncensored", "softcore",
            "steamy", "sensual", "seduct", "intimate", "hot scenes", "hot movies",
            "hot series", "hot web", "hot shows", "bold ", "b-grade", "vivamax", "vmx",
            "ullu", "kooku", "fliz", "primeshots", "voovi", "besharam", "nuefliks",
            "altbalaji", "altt", "hunters", "moodx", "boomex", "rabbit", "kangan",
            "hothit", "atrangii", "desi ", "midnight", "after dark", "mature only",
            "a-rated", "r18", "nc-17", "pinay", "bomba"
        )
        return adultSectionKeys.any { n.contains(it) }
    }

    private fun isPlayableCatalogItem(item: SearchResponse): Boolean {
        val name = item.name.trim()
        val url = item.url.trim()
        if (name.length < 2) return false
        if (item.posterUrl.isNullOrBlank()) return false
        if (url.isBlank() || url == "#" || url.startsWith("javascript:", ignoreCase = true) || url.equals("about:blank", ignoreCase = true)) {
            return false
        }
        when (item.type) {
            com.lagradost.cloudstream3.TvType.Live,
            com.lagradost.cloudstream3.TvType.Audio,
            com.lagradost.cloudstream3.TvType.AudioBook,
            com.lagradost.cloudstream3.TvType.Podcast,
            com.lagradost.cloudstream3.TvType.Torrent,
            com.lagradost.cloudstream3.TvType.CustomMedia,
            com.lagradost.cloudstream3.TvType.NSFW -> return false
            else -> Unit
        }
        val lower = name.lowercase()
        val urlLower = url.lowercase()
        val junkKeywords = listOf(
            "official trailer", "teaser", "coming soon", "official clip",
            "behind the scenes", "making of", "live match", "live stream",
            "full match", "highlights", "music video", "lyrical video",
            "audio song", "sneak peek", "interview", "official promo"
        )
        if (junkKeywords.any { lower.contains(it) }) return false

        val adultKeywords = listOf(
            "18+", "(18+)", "[18+]", "21+", "a-rated", "adult", "nsfw", "erotic", "erotica",
            "erotik", "nudity", "nude", "naked", "topless", "xxx", "porn", "porno",
            "hentai", "ecchi", "softcore", "hardcore", "uncut", "uncensored", "sexy",
            "steamy", "sensual", "seduct", "intimate", "bikini", "lingerie", "stripper",
            "strip ", "lap dance", "bedroom", "fetish", "bdsm", "kinky", "naughty",
            "bhabhi", "savita", "palang", "charmsukh", "gandii baat", "gandi baat",
            "mastram", "jalebi bai", "kavita bhabhi", "rita ", "lovely massage",
            "ullu", "kooku", "voovi", "fliz", "primeshots", "nuefliks", "altbalaji",
            "altt", "hunters", "moodx", "boomex", "rabbit movies", "kangan", "hothit",
            "atrangii", "besharam", "masti", "kamuk", "jism", "hawas", "wasna", "vaasna",
            "lust ", "lustful", "lust stories", "stepmom", "stepsis", "stepbro", "milf",
            "playboy", "penthouse", "hustler", "onlyfans", "camgirl", "escort", "brothel",
            "call girl", "massage parlor", "body massage", "threesome", "swingers",
            "one night stand", "friends with benefits", "dark desire", "sex/life",
            "ragini mms", "hate story", "50 shades", "fifty shades", "365 days",
            "nymphomaniac", "caligula", "emmanuelle", "blue is the warmest", "love (2015)",
            "vivamax", "vmx", "pinay", "bomba", "bold ", "hot girl", "hot wife",
            "hot aunt", "hot teacher", "hot neighbor", "hot maid", "desi girl", "desi hot"
        )
        if (adultKeywords.any { lower.contains(it) || urlLower.contains(it) }) return false

        // Word-boundary check for short sensitive tokens
        val adultRegex = Regex(
            """\b(sex|sexual|porn|xxx|nude|nudity|nsfw|18\+|21\+|r18|nc-17|av|jav|b-grade|vmx|bold|hot|desi|erotic)\b""",
            RegexOption.IGNORE_CASE
        )
        if (adultRegex.containsMatchIn(lower)) return false

        return true
    }

    private fun curateEverythingHome(raw: List<HomePageList>): List<HomePageList> {
        if (raw.isEmpty()) return raw

        val trending = mutableListOf<SearchResponse>()
        val movies = mutableListOf<SearchResponse>()
        val webSeries = mutableListOf<SearchResponse>()
        val anime = mutableListOf<SearchResponse>()
        val asianDrama = mutableListOf<SearchResponse>()
        val southRegional = mutableListOf<SearchResponse>()
        val more = mutableListOf<SearchResponse>()

        val globalSeen = hashSetOf<String>()
        val popularityScore = hashMapOf<String, Int>()
        val appearanceCount = hashMapOf<String, Int>()

        val evergreenPopular = listOf(
            "avengers", "spider-man", "spiderman", "batman", "dark knight", "interstellar",
            "inception", "john wick", "oppenheimer", "deadpool", "iron man", "thor",
            "harry potter", "lord of the rings", "star wars", "avatar", "fast & furious",
            "mission impossible", "jurassic", "transformers", "matrix", "joker", "dune",
            "pushpa", "kgf", "k.g.f", "rrr", "baahubali", "bahubali", "dangal", "jawan",
            "pathaan", "animal", "stree", "kalki", "sholay", "3 idiots", "pk", "drishyam",
            "kantara", "salaar", "leo", "vikram", "jailer", "master", "sita ramam",
            "stranger things", "breaking bad", "better call saul", "game of thrones",
            "house of the dragon", "money heist", "squid game", "wednesday", "the boys",
            "peaky blinders", "dark", "sherlock", "friends", "the office", "vikings",
            "lucifer", "the witcher", "prison break", "walking dead", "last of us",
            "fallout", "reacher", "loki", "mirzapur", "panchayat", "sacred games",
            "family man", "farzi", "scam 1992", "paatal lok", "kota factory", "asur",
            "naruto", "one piece", "demon slayer", "attack on titan", "jujutsu kaisen",
            "solo leveling", "dragon ball", "death note", "bleach", "my hero academia",
            "chainsaw man", "dandadan", "blue lock", "vinland saga", "hunter x hunter",
            "tokyo revengers", "spy x family", "fullmetal alchemist", "haikyu", "gintama",
            "black clover", "one punch man", "sword art online", "frieren", "kaiju no. 8",
            "goblin", "crash landing", "vincenzo", "all of us are dead", "business proposal",
            "alchemy of souls", "weak hero", "true beauty", "descendants of the sun",
            "itaewon class", "sweet home", "kingdom", "my name", "queen of tears",
            "lovely runner", "twenty five twenty one", "hotel del luna", "bloodhounds"
        )

        fun itemKey(item: SearchResponse): String = item.url.ifBlank { item.name.trim().lowercase() }

        fun sectionPopBoost(sectionName: String): Int {
            val n = sectionName.lowercase()
            return when {
                n.contains("all time") || n.contains("blockbuster") || n.contains("best") ||
                    n.contains("must watch") || n.contains("top ") -> 60
                n.contains("popular") || n.contains("trending") || n.contains("hot") ||
                    n.contains("hit") || n.contains("featured") || n.contains("top") -> 50
                n.contains("netflix") || n.contains("prime") || n.contains("hotstar") ||
                    n.contains("disney") || n.contains("hbo") || n.contains("hollywood") ||
                    n.contains("bollywood") || n.contains("hindi") -> 30
                n.contains("latest") || n.contains("new") || n.contains("recent") -> 20
                else -> 10
            }
        }

        // Pass 1: compute popularity score across ALL non-adult, non-anime raw rows (all-time + current + mid-popular)
        for (section in raw) {
            if (isAdultSection(section.name)) continue
            val secLower = section.name.lowercase()
            if (secLower.contains("anime") || secLower.contains("hentai")) continue
            val sBoost = sectionPopBoost(section.name)
            section.list.forEachIndexed { idx, item ->
                if (!isPlayableCatalogItem(item)) return@forEachIndexed
                if (item.type == com.lagradost.cloudstream3.TvType.Anime ||
                    item.type == com.lagradost.cloudstream3.TvType.AnimeMovie ||
                    item.type == com.lagradost.cloudstream3.TvType.OVA
                ) return@forEachIndexed
                val key = itemKey(item)
                val count = (appearanceCount[key] ?: 0) + 1
                appearanceCount[key] = count

                var score = (popularityScore[key] ?: 0)
                if (count == 1) {
                    val lower = item.name.lowercase()
                    if (evergreenPopular.any { lower.contains(it) }) score += 55
                    if (item.quality != null) score += 15
                    score += (25 - idx).coerceAtLeast(0)
                    score += sBoost
                } else {
                    // Appears in multiple lists => strongly popular
                    score += 35 + (sBoost / 3)
                }
                popularityScore[key] = score
            }
        }

        fun normalizeHomeTitle(name: String): String =
            name.lowercase().replace(Regex("""\s*\(\d{4}\).*$"""), "").replace(Regex("""[^a-z0-9]"""), "")

        val globalSeenTitles = hashSetOf<String>()

        fun addUnique(bucket: MutableList<SearchResponse>, items: List<SearchResponse>, allowCrossRow: Boolean = false) {
            for (item in items) {
                if (!isPlayableCatalogItem(item)) continue
                if (item.type == com.lagradost.cloudstream3.TvType.Anime ||
                    item.type == com.lagradost.cloudstream3.TvType.AnimeMovie ||
                    item.type == com.lagradost.cloudstream3.TvType.OVA
                ) continue
                val key = itemKey(item)
                val titleKey = normalizeHomeTitle(item.name)
                val alreadyInBucket = bucket.any { itemKey(it) == key || (titleKey.isNotBlank() && normalizeHomeTitle(it.name) == titleKey) }
                if (alreadyInBucket) continue
                if (!allowCrossRow) {
                    val addedUrl = globalSeen.add(key)
                    val addedTitle = titleKey.isBlank() || globalSeenTitles.add(titleKey)
                    if (!addedUrl || !addedTitle) continue
                }
                bucket.add(item)
            }
        }

        // Pass 2: assign items to clean major categories (skipping adult and anime sections)
        for (section in raw) {
            if (isAdultSection(section.name)) continue
            val n = section.name.lowercase()
            if (n.contains("anime") || n.contains("hentai")) continue
            when {
                n.contains("k-drama") || n.contains("kdrama") || n.contains("korean") ||
                    n.contains("c-drama") || n.contains("cdrama") || n.contains("chinese") ||
                    n.contains("japanese") || n.contains("j-drama") || n.contains("asian") ||
                    n.contains("thai") -> {
                    addUnique(asianDrama, section.list)
                }
                n.contains("south") || n.contains("tamil") || n.contains("telugu") ||
                    n.contains("malayalam") || n.contains("kannada") || n.contains("punjabi") ||
                    n.contains("bengali") || n.contains("marathi") || n.contains("dubbed") -> {
                    addUnique(southRegional, section.list)
                }
                n.contains("series") || n.contains("tv show") || n.contains("show") ||
                    n.contains("web series") || n.contains("drama") || n.contains("season") -> {
                    addUnique(webSeries, section.list)
                }
                n.contains("trending") || n.contains("popular") || n.contains("top") ||
                    n.contains("hot") || n.contains("featured") || n.contains("hit") -> {
                    addUnique(trending, section.list)
                }
                n.contains("movie") || n.contains("film") || n.contains("cinema") ||
                    n.contains("hollywood") || n.contains("bollywood") || n.contains("action") ||
                    n.contains("comedy") || n.contains("horror") || n.contains("thriller") -> {
                    addUnique(movies, section.list)
                }
                else -> {
                    addUnique(more, section.list)
                }
            }
        }

        // Sort remaining items by TvType so nothing popular is wasted
        for (item in more.toList()) {
            when (item.type) {
                com.lagradost.cloudstream3.TvType.TvSeries,
                com.lagradost.cloudstream3.TvType.AsianDrama -> {
                    webSeries.add(item); more.remove(item)
                }
                com.lagradost.cloudstream3.TvType.Movie -> {
                    movies.add(item); more.remove(item)
                }
                else -> Unit
            }
        }

        // Keep Trending Now in live trending order; sort ALL other categories by popularity score (all-time + current + mid-popular)
        fun sortByPopularity(list: List<SearchResponse>, limit: Int): List<SearchResponse> {
            return list
                .sortedByDescending { popularityScore[itemKey(it)] ?: 0 }
                .take(limit)
        }

        val curated = mutableListOf<HomePageList>()
        if (trending.isNotEmpty()) curated.add(HomePageList("Trending Now", trending.take(24)))
        if (movies.isNotEmpty()) curated.add(HomePageList("Movies", sortByPopularity(movies, 28)))
        if (webSeries.isNotEmpty()) curated.add(HomePageList("Web Series", sortByPopularity(webSeries, 28)))
        if (asianDrama.isNotEmpty()) curated.add(HomePageList("K-Drama & Asian", sortByPopularity(asianDrama, 24)))
        if (southRegional.isNotEmpty()) curated.add(HomePageList("South & Regional", sortByPopularity(southRegional, 24)))
        if (more.isNotEmpty() && curated.size < 5) {
            curated.add(HomePageList("More to Watch", sortByPopularity(more, 24)))
        }

        return if (curated.isNotEmpty()) curated else raw
    }

    private var searchJob: kotlinx.coroutines.Job? = null

    fun search(query: String) {
        val q = query.trim()
        searchJob?.cancel()
        val mode = _contentMode.value

        if (mode == ContentMode.LIVE_CHANNELS) {
            _searchResults.value = emptyList()
            _searching.value = false
            if (q.isBlank()) {
                _liveSearchResults.value = emptyList()
                return
            }
            val all = _m3uPlaylist.value?.allChannels.orEmpty()
            _liveSearchResults.value = all.filter { ch ->
                ch.name.contains(q, ignoreCase = true) || ch.group.contains(q, ignoreCase = true)
            }.sortedWith(
                compareBy<M3uChannel>(
                    { !it.name.startsWith(q, ignoreCase = true) },
                    { !it.name.contains(q, ignoreCase = true) }
                )
            )
            return
        }

        _liveSearchResults.value = emptyList()
        if (q.isBlank()) {
            _searchResults.value = emptyList()
            _searching.value = false
            return
        }
        val modeProvider = pickProviderForMode(mode, providers.value)
        if (modeProvider == null) {
            _searchResults.value = emptyList()
            _searching.value = false
            _statusMessage.value = "Provider is still loading"
            return
        }
        val targets = listOf(modeProvider)
        searchJob = viewModelScope.launch {
            _searching.value = true
            val aggregated = mutableListOf<Pair<MainAPI, SearchResponse>>()
            val seenUrls = hashSetOf<String>()
            val seenTitles = hashSetOf<String>()

            fun normSearchKey(item: SearchResponse): String {
                val yr = Regex("""\b((?:19|20)\d{2})\b""").find(item.name)?.groupValues?.getOrNull(1).orEmpty()
                val base = item.name.lowercase()
                    .replace(Regex("""\s*\(\d{4}\).*$"""), "")
                    .replace(Regex("""[^a-z0-9]"""), "")
                return if (yr.isNotBlank()) "${base}_$yr" else base
            }

            val perProviderResults = coroutineScope {
                targets.map { p ->
                    async { p to runtime.searchProvider(p, q).getOrNull().orEmpty() }
                }.awaitAll()
            }
            for ((provider, list) in perProviderResults) {
                list.forEach { item ->
                    val tk = normSearchKey(item)
                    if (seenUrls.add(item.url) && (tk.isBlank() || seenTitles.add(tk))) {
                        aggregated.add(provider to item)
                    }
                }
            }
            val primaryProvider = modeProvider
            _homeLists.value
                .flatMap { it.list }
                .filter { it.name.contains(q, ignoreCase = true) }
                .forEach { item ->
                    val owner = providers.value.firstOrNull {
                        item.apiName.isNotBlank() && it.name.equals(item.apiName, ignoreCase = true)
                    } ?: primaryProvider
                    val tk = normSearchKey(item)
                    if (seenUrls.add(item.url) && (tk.isBlank() || seenTitles.add(tk))) {
                        aggregated.add(owner to item)
                    }
                }
            val sorted = aggregated.sortedWith(
                compareBy<Pair<MainAPI, SearchResponse>>(
                    { !it.second.name.startsWith(q, ignoreCase = true) },
                    { !it.second.name.contains(q, ignoreCase = true) }
                )
            )
            _searchResults.value = sorted
            _searching.value = false
        }
    }

    fun openDetail(provider: MainAPI, item: SearchResponse, forceInfo: Boolean = false) {
        viewModelScope.launch {
            val resolvedProvider = providers.value.firstOrNull {
                item.apiName.isNotBlank() && it.name.equals(item.apiName, ignoreCase = true)
            } ?: provider
            _detailState.value = DetailState(provider = resolvedProvider, title = item.name, loading = true)

            var activeProvider = resolvedProvider
            var detailRes = runtime.loadDetails(activeProvider, item.url)

            // If primary detail failed or returned null in EVERYTHING mode, fallback across CastleTV -> MovieBox
            val primaryResp = detailRes.getOrNull()
            if ((detailRes.isFailure || primaryResp == null) && _contentMode.value == ContentMode.EVERYTHING) {
                val normTarget = item.name.lowercase().replace(Regex("""\s*\(\d{4}\).*$"""), "").replace(Regex("""[^a-z0-9]"""), "")
                for (backup in findSecondaryBackends(exclude = activeProvider)) {
                    val backupHits = runtime.searchProvider(backup, item.name).getOrNull().orEmpty()
                    val backupItem = backupHits.firstOrNull {
                        it.name.lowercase().replace(Regex("""\s*\(\d{4}\).*$"""), "").replace(Regex("""[^a-z0-9]"""), "") == normTarget
                    } ?: backupHits.firstOrNull {
                        it.name.contains(item.name, ignoreCase = true)
                    }
                    if (backupItem != null) {
                        val fbDetail = runtime.loadDetails(backup, backupItem.url)
                        if (fbDetail.isSuccess && fbDetail.getOrNull() != null) {
                            activeProvider = backup
                            detailRes = fbDetail
                            break
                        }
                    }
                }
            }

            detailRes
                .onSuccess { resp ->
                    if (!forceInfo && resp is LiveStreamLoadResponse) {
                        _detailState.value = null
                        extractStreams(
                            provider = activeProvider,
                            data = resp.dataUrl,
                            title = resp.name,
                            posterUrl = resp.posterUrl ?: item.posterUrl,
                            pageUrl = resp.url
                        )
                    } else if (!forceInfo && AppSettings.directPlay.value && resp is MovieLoadResponse) {
                        _detailState.value = null
                        extractStreams(
                            provider = activeProvider,
                            data = resp.dataUrl,
                            title = resp.name,
                            posterUrl = resp.posterUrl ?: item.posterUrl,
                            pageUrl = resp.url
                        )
                    } else {
                        _detailState.value = DetailState(
                            provider = activeProvider,
                            title = resp?.name ?: item.name,
                            loading = false,
                            response = resp
                        )
                        if (resp is MovieLoadResponse) {
                            prefetchStreams(activeProvider, resp.dataUrl)
                        }
                    }
                }
                .onFailure { err ->
                    _detailState.value = DetailState(
                        provider = activeProvider,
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
        val fallbacks = if (targetMode == ContentMode.EVERYTHING) {
            listOfNotNull(findSecondaryBackend(exclude = provider))
        } else emptyList()
        extractStreams(
            provider = provider,
            data = item.data,
            title = item.title,
            posterUrl = item.posterUrl,
            pageUrl = item.pageUrl,
            explicitMode = item.mode,
            fallbackProviders = fallbacks
        )
    }

    fun closeDetail() {
        _detailState.value = null
    }

    private fun isCineTvProvider(p: MainAPI): Boolean = false
    private fun isCastleProvider(p: MainAPI): Boolean = false
    private fun isMovieBoxProvider(p: MainAPI): Boolean {
        return p.javaClass.name.contains("MovieBox", ignoreCase = true) ||
            p.name.contains("moviebox", ignoreCase = true) ||
            (p.sourcePlugin?.contains("moviebox", ignoreCase = true) == true)
    }

    private fun findSecondaryBackends(exclude: MainAPI? = null): List<MainAPI> = emptyList()

    private fun findSecondaryBackend(exclude: MainAPI? = null): MainAPI? = null

    private fun backendSourceTag(p: MainAPI): String {
        return when {
            isMovieBoxProvider(p) -> "MovieBox"
            else -> p.name.ifBlank { "MovieBox" }
        }
    }

    private suspend fun extractViaBackend(
        backend: MainAPI,
        rawTitle: String,
        rawData: String
    ): Result<ExtractedMedia>? {
        // 1. Direct data extraction (for native items / Continue Watching)
        val direct = runtime.extractLinks(backend, rawData)
        if (direct.isSuccess && !direct.getOrNull()?.links.isNullOrEmpty()) {
            return direct
        }

        // 2. STRICT title + year + type + season/episode lookup on backend (NEVER play a different movie/animated version)
        val seMatch = Regex("""(?i)\bS(?:eason)?\s*(\d+)\s*[-:]?\s*E(?:p(?:isode)?)?\s*(\d+)\b""").find(rawTitle)
        val epOnlyMatch = if (seMatch == null) Regex("""(?i)\bE(?:p(?:isode)?)?\s*(\d+)\b""").find(rawTitle) else null
        val wantSeason = seMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        val wantEpisode = seMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
            ?: epOnlyMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        val isWantSeries = wantSeason != null || wantEpisode != null

        val yearRegex = Regex("""\b((?:19|20)\d{2})\b""")
        val wantYear = yearRegex.find(rawTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()

        val animatedHints = listOf("animated", "animation", "anime", "cartoon", "legend of prince rama")
        val rawLower = rawTitle.lowercase()
        val isWantAnimated = animatedHints.any { rawLower.contains(it) }

        fun stripNoise(s: String): String {
            return s
                .replace(Regex("""(?i)\s*-\s*S\d+.*$"""), "")
                .replace(Regex("""(?i)\s*\bS(?:eason)?\s*\d+\b.*$"""), "")
                .replace(Regex("""(?i)\s*\bE(?:p(?:isode)?)?\s*\d+\b.*$"""), "")
                .replace(Regex("""\s*\(\d{4}\).*$"""), "")
                .replace(Regex("""\s*\[.*?]"""), "")
                .trim()
        }

        val cleanedTitle = stripNoise(rawTitle)
        if (cleanedTitle.length < 2) return null

        val searchResults = runtime.searchProvider(backend, cleanedTitle).getOrNull().orEmpty()
        if (searchResults.isEmpty()) return null

        fun normalizeTitle(s: String): String =
            stripNoise(s).lowercase().replace(Regex("""[^a-z0-9]"""), "")

        val normalizedQuery = normalizeTitle(cleanedTitle)
        if (normalizedQuery.isBlank()) return null

        // Filter to strictly matching candidates only
        val verifiedCandidates = searchResults.filter { cand ->
            val candNorm = normalizeTitle(cand.name)
            if (candNorm != normalizedQuery) return@filter false

            val candLower = cand.name.lowercase()
            val candIsAnimated = (cand.type == com.lagradost.cloudstream3.TvType.Anime ||
                cand.type == com.lagradost.cloudstream3.TvType.AnimeMovie ||
                cand.type == com.lagradost.cloudstream3.TvType.OVA ||
                animatedHints.any { candLower.contains(it) })
            if (candIsAnimated != isWantAnimated) return@filter false

            if (isWantSeries && cand.type == com.lagradost.cloudstream3.TvType.Movie) return@filter false
            if (!isWantSeries && cand.type == com.lagradost.cloudstream3.TvType.TvSeries) return@filter false

            val candYear = yearRegex.find(cand.name)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (wantYear != null && candYear != null && candYear != wantYear) return@filter false

            true
        }

        if (verifiedCandidates.isEmpty()) return null

        val bestMatch = verifiedCandidates.firstOrNull { cand ->
            val candYear = yearRegex.find(cand.name)?.groupValues?.getOrNull(1)?.toIntOrNull()
            wantYear != null && candYear == wantYear
        } ?: verifiedCandidates.first()

        val details = runtime.loadDetails(backend, bestMatch.url).getOrNull() ?: return null

        // Double-check year and type on loaded details before accepting stream
        if (wantYear != null && details.year != null && details.year != wantYear) {
            return null
        }
        val detailsIsAnimated = (details.type == com.lagradost.cloudstream3.TvType.Anime ||
            details.type == com.lagradost.cloudstream3.TvType.AnimeMovie ||
            details.type == com.lagradost.cloudstream3.TvType.OVA ||
            animatedHints.any { details.name.lowercase().contains(it) })
        if (detailsIsAnimated != isWantAnimated) {
            return null
        }

        val targetData = when (details) {
            is MovieLoadResponse -> if (isWantSeries) null else details.dataUrl
            is TvSeriesLoadResponse -> {
                val eps = details.episodes
                val matched = when {
                    wantSeason != null && wantEpisode != null ->
                        eps.firstOrNull { (it.season ?: 1) == wantSeason && it.episode == wantEpisode }
                    wantEpisode != null ->
                        eps.firstOrNull { it.episode == wantEpisode }
                    else -> eps.firstOrNull()
                }
                matched?.data
            }
            is AnimeLoadResponse -> {
                val eps = details.episodes.values.flatten()
                val matched = when {
                    wantSeason != null && wantEpisode != null ->
                        eps.firstOrNull { (it.season ?: 1) == wantSeason && it.episode == wantEpisode }
                    wantEpisode != null ->
                        eps.firstOrNull { it.episode == wantEpisode }
                    else -> eps.firstOrNull()
                }
                matched?.data
            }
            is LiveStreamLoadResponse -> details.dataUrl
            else -> null
        } ?: return null

        val viaSearch = runtime.extractLinks(backend, targetData)
        return if (viaSearch.isSuccess && !viaSearch.getOrNull()?.links.isNullOrEmpty()) viaSearch else null
    }

    private var extractJob: kotlinx.coroutines.Job? = null
    private var downloadPickerJob: kotlinx.coroutines.Job? = null
    private val extractedCache = java.util.concurrent.ConcurrentHashMap<String, ExtractedMedia>()

    private fun fastStreamScore(opt: StreamOption): Int {
        val labelLower = opt.label.lowercase()
        val urlLower = opt.url.substringBefore('?').lowercase()
        val isHindi = labelLower.contains("hindi") || labelLower.contains(" hin") ||
            (labelLower.contains("dubbed") && !labelLower.contains("english dub"))
        val isMovieBox = labelLower.contains("moviebox") ||
            labelLower.contains("mavonyx") ||
            opt.url.contains("hakunaymatata", ignoreCase = true) ||
            opt.url.contains("officialmoviebox", ignoreCase = true)
        val isDirectMp4 = urlLower.endsWith(".mp4") || urlLower.endsWith(".mkv") ||
            (!opt.url.contains("m3u8", ignoreCase = true) && !urlLower.endsWith(".mpd") && !opt.isDash)
        val isHls = opt.url.contains("m3u8", ignoreCase = true)
        var score = 0
        // Priority: ONLY MovieBox (Hindi first, then best quality/direct MP4)
        if (isMovieBox) score += 1000
        if (isMovieBox && isHindi) score += 1000
        if (isDirectMp4) score += 80
        if (isHls) score += 20
        score += when (opt.quality) {
            1080 -> 20
            720 -> 16
            2160 -> 10
            1440 -> 8
            480 -> 6
            else -> 4
        }
        return score
    }

    private fun prefetchStreams(provider: MainAPI, data: String) {
        if (data.isBlank() || extractedCache.containsKey(data)) return
        viewModelScope.launch {
            val res = runtime.extractLinks(provider, data, maxWaitMs = 9_000L, earlyGraceMs = 4_500L)
            val media = res.getOrNull()
            if (media != null && media.links.isNotEmpty()) {
                extractedCache[data] = media
            }
        }
    }

    fun extractStreams(
        provider: MainAPI,
        data: String,
        title: String,
        posterUrl: String? = null,
        pageUrl: String = "",
        explicitMode: String? = null,
        fallbackProvider: MainAPI? = null,
        fallbackProviders: List<MainAPI> = emptyList()
    ) {
        extractJob?.cancel()
        extractJob = viewModelScope.launch {
            val cached = extractedCache[data]
            if (cached == null) {
                _extractState.value = ExtractState(title = title, loading = true)
            }
            val effectiveMode = explicitMode ?: _contentMode.value.name
            val secondaryBackends = if (effectiveMode == ContentMode.EVERYTHING.name) {
                findSecondaryBackends(exclude = provider)
            } else emptyList()

            val (primaryResult, backupResults) = if (cached != null) {
                Result.success(cached) to emptyList()
            } else coroutineScope {
                val primaryDef = async { runtime.extractLinks(provider, data, maxWaitMs = 9_000L, earlyGraceMs = 5_000L) }
                val backupDefs = secondaryBackends.map { bk ->
                    async {
                        bk to kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                            runCatching { extractViaBackend(bk, title, data) }.getOrNull()
                        }
                    }
                }
                primaryDef.await() to backupDefs.awaitAll()
            }
            primaryResult.getOrNull()?.takeIf { it.links.isNotEmpty() }?.let { extractedCache[data] = it }

            fun toStreamOptions(media: ExtractedMedia, sourceTag: String? = null): List<StreamOption> {
                return media.links.filter { link ->
                    val u = link.url.trim()
                    u.isNotBlank() && (u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true))
                }.map { link ->
                    val drm = link as? DrmExtractorLink
                    val baseLabel = "${link.name} (${link.quality}p)"
                    val finalLabel = if (!sourceTag.isNullOrBlank() && !baseLabel.contains(sourceTag, ignoreCase = true)) {
                        "$sourceTag • $baseLabel"
                    } else {
                        baseLabel
                    }
                    StreamOption(
                        url = link.url.trim(),
                        label = finalLabel,
                        quality = link.quality,
                        referer = link.referer,
                        headers = link.headers,
                        drmKid = drm?.kid,
                        drmKey = drm?.key,
                        drmLicenseUrl = drm?.licenseUrl,
                        isDash = link.isDash
                    )
                }
            }

            val primaryMedia = primaryResult.getOrNull()
            val primaryTag = backendSourceTag(provider)
            val primaryOptions = if (primaryMedia != null) toStreamOptions(primaryMedia, primaryTag) else emptyList()

            val seenUrls = hashSetOf<String>()
            val combinedOptions = buildList {
                primaryOptions.forEach { if (seenUrls.add(it.url)) add(it) }
                for ((bk, bkRes) in backupResults) {
                    val bkMedia = bkRes?.getOrNull() ?: continue
                    toStreamOptions(bkMedia, backendSourceTag(bk)).forEach { if (seenUrls.add(it.url)) add(it) }
                }
            }.sortedByDescending { fastStreamScore(it) }

            var finalSubs = buildList {
                primaryMedia?.subtitles?.forEach { add(SubtitleOption(it.url, it.lang)) }
                for ((_, bkRes) in backupResults) {
                    bkRes?.getOrNull()?.subtitles?.forEach { sub ->
                        if (none { it.url == sub.url }) add(SubtitleOption(sub.url, sub.lang))
                    }
                }
            }

            var finalOptions = combinedOptions

            if (finalOptions.isEmpty()) {
                val tried = secondaryBackends.toSet()
                val extraFallbacks = buildList {
                    if (fallbackProvider != null) add(fallbackProvider)
                    addAll(fallbackProviders)
                }.distinctBy { System.identityHashCode(it) }
                for (fb in extraFallbacks) {
                    if (fb in tried) continue
                    val fbRes = runtime.extractLinks(fb, data, maxWaitMs = 9_000L)
                    val fbMedia = fbRes.getOrNull()
                    if (fbRes.isSuccess && fbMedia != null && fbMedia.links.isNotEmpty()) {
                        finalOptions = toStreamOptions(fbMedia, backendSourceTag(fb)).sortedByDescending { fastStreamScore(it) }
                        finalSubs = fbMedia.subtitles.map { SubtitleOption(it.url, it.lang) }
                        break
                    }
                }
            }

            if (finalOptions.isEmpty()) {
                val errMsg = primaryResult.exceptionOrNull()?.message
                    ?: backupResults.firstNotNullOfOrNull { it.second?.exceptionOrNull()?.message }
                    ?: "No playable streams found (try a released movie or check connection)."
                _extractState.value = ExtractState(
                    title = title,
                    loading = false,
                    error = errMsg
                )
            } else {
                val preferred = AppSettings.defaultQuality.value.toIntOrNull()
                fun isMbOption(opt: StreamOption): Boolean {
                    val l = opt.label.lowercase()
                    return l.contains("moviebox") || l.contains("mavonyx") ||
                        opt.url.contains("hakunaymatata", ignoreCase = true) ||
                        opt.url.contains("officialmoviebox", ignoreCase = true)
                }
                fun isHindiOption(opt: StreamOption): Boolean {
                    val l = opt.label.lowercase()
                    return l.contains("hindi") || l.contains(" hin")
                }
                val mbIndices = finalOptions.indices.filter { isMbOption(finalOptions[it]) }
                val basePool = if (mbIndices.isNotEmpty()) mbIndices else finalOptions.indices.toList()
                val hindiInBase = basePool.filter { isHindiOption(finalOptions[it]) }
                val pool = if (hindiInBase.isNotEmpty()) hindiInBase else basePool
                val initialIdx = (if (preferred != null) pool.firstOrNull { finalOptions[it].quality == preferred } else null)
                    ?: pool.first()
                val watchId = data.ifBlank { title }
                val savedPos = com.soratoon.app.data.WatchHistoryStore.getSavedPosition(watchId)
                _extractState.value = null
                _directPlayEvent.value = DirectPlayPayload(
                    title = title,
                    streams = finalOptions,
                    subtitles = finalSubs,
                    initialIndex = initialIdx,
                    watchId = watchId,
                    posterUrl = posterUrl,
                    data = data,
                    pageUrl = pageUrl,
                    mode = effectiveMode,
                    startPositionMs = savedPos
                )
            }
        }
    }

    fun closeExtract() {
        extractJob?.cancel()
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

            suspend fun buildOptions(media: ExtractedMedia): List<StreamOption> {
                val nonDrm = media.links.filter { link ->
                    val u = link.url.trim()
                    u.isNotBlank() && (u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true))
                }.filterNot { link ->
                    val drm = link as? DrmExtractorLink
                    drm != null && (!drm.licenseUrl.isNullOrBlank() || !drm.kid.isNullOrBlank())
                }
                val directLinks = nonDrm.filterNot { link ->
                    link.url.substringBefore('?').endsWith(".mpd", ignoreCase = true)
                }
                val chosenLinks = (if (directLinks.isNotEmpty()) directLinks else nonDrm)
                    .sortedByDescending { it.quality }

                val baseOptions = chosenLinks.map { link ->
                    val path = link.url.substringBefore('?').lowercase()
                    val tag = when {
                        link.url.contains("m3u8", ignoreCase = true) -> "HLS"
                        path.endsWith(".mpd") -> "DASH"
                        else -> "MP4"
                    }
                    StreamOption(
                        url = link.url,
                        label = "${link.name} (${link.quality}p • $tag)",
                        quality = link.quality,
                        referer = link.referer,
                        headers = link.headers,
                        isDash = path.endsWith(".mpd")
                    )
                }
                if (baseOptions.isEmpty()) return emptyList()
                val probed = coroutineScope {
                    baseOptions.map { opt ->
                        async(Dispatchers.IO) {
                            val sizeBytes = com.soratoon.app.data.SoratoonDownloadManager.probeFileSizeBytes(opt)
                            sizeBytes to opt
                        }
                    }.awaitAll()
                }
                val filtered = probed.mapNotNull { (sizeBytes, opt) ->
                    if (sizeBytes in 1L until (1024L * 1024L)) {
                        null // Filter out KB manifest/error files (< 1 MB)
                    } else if (sizeBytes > 0L) {
                        val sizeStr = com.soratoon.app.data.SoratoonDownloadManager.formatBytes(sizeBytes)
                        opt.copy(label = "${opt.label} • $sizeStr")
                    } else {
                        opt
                    }
                }
                // If probing filtered out every single link (e.g., signed CDN quirk), keep the raw options
                return if (filtered.isNotEmpty()) filtered else baseOptions
            }

            val secondaryBackends = if (_contentMode.value == ContentMode.EVERYTHING) {
                findSecondaryBackends(exclude = provider)
            } else emptyList()

            val cachedMedia = extractedCache[data]
            val primaryRes = if (cachedMedia != null) {
                Result.success(cachedMedia)
            } else {
                runtime.extractLinks(provider, data, maxWaitMs = 8_000L, earlyGraceMs = 2_400L).also { r ->
                    r.getOrNull()?.takeIf { it.links.isNotEmpty() }?.let { extractedCache[data] = it }
                }
            }
            val primaryMedia = primaryRes.getOrNull()
            val primaryTag = backendSourceTag(provider)
            val primaryOptions = if (primaryRes.isSuccess && primaryMedia != null && primaryMedia.links.isNotEmpty()) {
                buildOptions(primaryMedia).map { opt ->
                    if (!opt.label.contains(primaryTag, ignoreCase = true)) {
                        opt.copy(label = "$primaryTag • ${opt.label}")
                    } else opt
                }.sortedByDescending { fastStreamScore(it) }
            } else emptyList()

            // Always fetch remaining backend (CastleTV -> MovieBox) download options alongside primary!
            val backupTimeoutMs = if (primaryOptions.isEmpty()) 15_000L else 10_000L
            val backupResults = coroutineScope {
                secondaryBackends.map { bk ->
                    async {
                        bk to kotlinx.coroutines.withTimeoutOrNull(backupTimeoutMs) {
                            runCatching { extractViaBackend(bk, title, data) }.getOrNull()
                        }
                    }
                }.awaitAll()
            }

            val seenUrls = hashSetOf<String>()
            val allDownloadGroups = buildList {
                add(provider to primaryOptions)
                for ((bk, bkRes) in backupResults) {
                    val bkMedia = bkRes?.getOrNull() ?: continue
                    val bkTag = backendSourceTag(bk)
                    val opts = buildOptions(bkMedia).map { opt ->
                        if (!opt.label.contains(bkTag, ignoreCase = true)) {
                            opt.copy(label = "$bkTag • ${opt.label}")
                        } else opt
                    }
                    add(bk to opts)
                }
            }
            val orderedDownloadGroups = if (_contentMode.value == ContentMode.EVERYTHING) {
                allDownloadGroups.sortedBy { (p, _) ->
                    when {
                        isCineTvProvider(p) -> 0
                        isCastleProvider(p) -> 1
                        isMovieBoxProvider(p) -> 2
                        else -> 3
                    }
                }
            } else allDownloadGroups
            val finalOptions = buildList {
                for ((_, opts) in orderedDownloadGroups) {
                    opts.forEach { if (seenUrls.add(it.url)) add(it) }
                }
            }

            if (finalOptions.isNotEmpty()) {
                _downloadPickerState.value = DownloadPickerState(
                    title = title,
                    posterUrl = posterUrl,
                    loading = false,
                    options = finalOptions
                )
            } else {
                val totalRawLinks = (primaryMedia?.links?.size ?: 0) +
                    backupResults.sumOf { it.second?.getOrNull()?.links?.size ?: 0 }
                val errMsg = when {
                    totalRawLinks > 0 ->
                        "Only protected/DASH stream available for this episode (no MP4/HLS download link)."
                    else ->
                        primaryRes.exceptionOrNull()?.message
                            ?: backupResults.firstNotNullOfOrNull { it.second?.exceptionOrNull()?.message }
                            ?: "No downloadable streams found."
                }
                _downloadPickerState.value = DownloadPickerState(
                    title = title,
                    posterUrl = posterUrl,
                    loading = false,
                    error = errMsg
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
