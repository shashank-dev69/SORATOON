package com.soratoon.app.ui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.lagradost.cloudstream3.USER_AGENT
import com.soratoon.app.data.AppSettings
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.Locale
import java.util.concurrent.TimeUnit

@Serializable
data class StreamOption(
    val url: String,
    val label: String,
    val quality: Int = 0,
    val referer: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val drmKid: String? = null,
    val drmKey: String? = null,
    val drmLicenseUrl: String? = null,
    val drmKeysJson: String? = null,
    val isDash: Boolean = false
)

@Serializable
data class SubtitleOption(
    val url: String,
    val lang: String
)

private enum class PlayerSheet { NONE, QUALITY, AUDIO, SUBTITLES, VOLUME, DOWNLOAD }

class PlayerActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_STREAMS_JSON = "extra_streams_json"
        private const val EXTRA_SUBS_JSON = "extra_subs_json"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_INITIAL_INDEX = "extra_initial_index"
        private const val EXTRA_WATCH_ID = "extra_watch_id"
        private const val EXTRA_POSTER_URL = "extra_poster_url"
        private const val EXTRA_DATA = "extra_data"
        private const val EXTRA_PAGE_URL = "extra_page_url"
        private const val EXTRA_MODE = "extra_mode"
        private const val EXTRA_START_POS = "extra_start_pos"

        private val json = Json { ignoreUnknownKeys = true }

        internal val sharedOkHttp: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .dns(com.soratoon.app.data.CloudflareDns)
                .connectionPool(okhttp3.ConnectionPool(10, 5, java.util.concurrent.TimeUnit.MINUTES))
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                .build()
        }

        fun launch(
            context: Context,
            title: String,
            streams: List<StreamOption>,
            subtitles: List<SubtitleOption> = emptyList(),
            initialIndex: Int = 0,
            watchId: String = title,
            posterUrl: String? = null,
            data: String = "",
            pageUrl: String = "",
            mode: String = "EVERYTHING",
            startPositionMs: Long = 0L
        ) {
            if (streams.isEmpty()) return
            val intent = Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_STREAMS_JSON, json.encodeToString(streams))
                putExtra(EXTRA_SUBS_JSON, json.encodeToString(subtitles))
                putExtra(EXTRA_INITIAL_INDEX, initialIndex.coerceIn(0, streams.lastIndex))
                putExtra(EXTRA_WATCH_ID, watchId)
                putExtra(EXTRA_POSTER_URL, posterUrl)
                putExtra(EXTRA_DATA, data)
                putExtra(EXTRA_PAGE_URL, pageUrl)
                putExtra(EXTRA_MODE, mode)
                putExtra(EXTRA_START_POS, startPositionMs)
            }
            context.startActivity(intent)
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val watchId = intent.getStringExtra(EXTRA_WATCH_ID).orEmpty().ifBlank { title }
        val posterUrl = intent.getStringExtra(EXTRA_POSTER_URL)
        val watchData = intent.getStringExtra(EXTRA_DATA).orEmpty()
        val pageUrl = intent.getStringExtra(EXTRA_PAGE_URL).orEmpty()
        val mode = intent.getStringExtra(EXTRA_MODE).orEmpty().ifBlank { "EVERYTHING" }
        val startPosMs = intent.getLongExtra(EXTRA_START_POS, 0L)

        val streams = runCatching {
            json.decodeFromString<List<StreamOption>>(intent.getStringExtra(EXTRA_STREAMS_JSON).orEmpty())
        }.getOrDefault(emptyList())
        val subtitles = runCatching {
            json.decodeFromString<List<SubtitleOption>>(intent.getStringExtra(EXTRA_SUBS_JSON).orEmpty())
        }.getOrDefault(emptyList())
        val initialIdx = intent.getIntExtra(EXTRA_INITIAL_INDEX, 0).coerceIn(0, (streams.size - 1).coerceAtLeast(0))

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF9D4EDD),
                    surface = Color(0xFF141824),
                    onSurface = Color.White
                )
            ) {
                VlcStylePlayerScreen(
                    title = title,
                    watchId = watchId,
                    posterUrl = posterUrl,
                    watchData = watchData,
                    pageUrl = pageUrl,
                    mode = mode,
                    startPositionMs = startPosMs,
                    streams = streams,
                    subtitles = subtitles,
                    initialStreamIndex = initialIdx,
                    audioManager = audioManager,
                    maxSystemVolume = maxVol,
                    onBack = { finish() }
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VlcStylePlayerScreen(
    title: String,
    watchId: String,
    posterUrl: String?,
    watchData: String,
    pageUrl: String,
    mode: String,
    startPositionMs: Long,
    streams: List<StreamOption>,
    subtitles: List<SubtitleOption>,
    initialStreamIndex: Int,
    audioManager: AudioManager,
    maxSystemVolume: Int,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var currentStreamIndex by remember { mutableIntStateOf(initialStreamIndex) }
    var controlsVisible by remember { mutableStateOf(true) }
    var activeSheet by remember { mutableStateOf(PlayerSheet.NONE) }

    var resizeMode by remember {
        mutableIntStateOf(
            when (AppSettings.resizeMode.value) {
                "fit" -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                "fill" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                else -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            }
        )
    }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var isSpeedBoostActive by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var triedIndices by remember { mutableStateOf(setOf<Int>()) }
    var currentPos by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }

    var systemVol by remember {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
    var playerGain by remember {
        mutableFloatStateOf(if (AppSettings.highVolumeBoost.value) 1.0f else 0.85f)
    }

    val okHttp = remember { PlayerActivity.sharedOkHttp }

    val haptics = LocalHapticFeedback.current

    val player = remember {
        val trackSelector = androidx.media3.exoplayer.trackselection.DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setPreferredAudioLanguages("hi", "hin", "hindi", "en")
                .setMaxAudioBitrate(Int.MAX_VALUE)
                .setMaxAudioChannelCount(Int.MAX_VALUE)
                .setExceedAudioConstraintsIfNecessary(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowVideoNonSeamlessAdaptiveness(true)
                .setForceHighestSupportedBitrate(false)
                .build()
        }
        val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                1_500,
                15_000,
                300,
                750
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
            }
    }

    var seekIndicatorText by remember { mutableStateOf<String?>(null) }
    var seekIndicatorSide by remember { mutableIntStateOf(0) } // -1 left, +1 right
    var seekAccumMs by remember { mutableLongStateOf(0L) }
    var seekNonce by remember { mutableIntStateOf(0) }
    var containerWidthPx by remember { mutableIntStateOf(1) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    BackHandler(enabled = activeSheet != PlayerSheet.NONE) {
        activeSheet = PlayerSheet.NONE
    }

    fun triggerSmoothSeek(deltaMs: Long) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val base = player.currentPosition.coerceAtLeast(0L)
        val maxDur = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (base + deltaMs).coerceIn(0L, maxDur)
        player.seekTo(target)
        currentPos = target

        val newSide = if (deltaMs < 0) -1 else 1
        seekAccumMs = if (seekIndicatorSide == newSide) seekAccumMs + deltaMs else deltaMs
        seekIndicatorSide = newSide
        val secs = kotlin.math.abs(seekAccumMs / 1000L)
        seekIndicatorText = if (newSide < 0) "−${secs}s" else "+${secs}s"
        seekNonce++
    }

    LaunchedEffect(seekNonce) {
        if (seekNonce > 0) {
            delay(750)
            seekIndicatorText = null
            seekAccumMs = 0L
            seekIndicatorSide = 0
        }
    }

    fun persistProgress() {
        if (watchData.isBlank()) return
        com.soratoon.app.data.WatchHistoryStore.saveProgress(
            id = watchId,
            title = title,
            posterUrl = posterUrl,
            data = watchData,
            pageUrl = pageUrl,
            mode = mode,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.coerceAtLeast(0L)
        )
    }

    fun loadStreamAt(index: Int, seekToMs: Long, resetTried: Boolean = false) {
        val stream = streams.getOrNull(index) ?: return
        playbackError = null
        isBuffering = true
        triedIndices = if (resetTried) setOf(index) else (triedIndices + index)

        val effectiveUserAgent = stream.headers.entries
            .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
            ?: USER_AGENT

        val headerMap = buildMap {
            if (!stream.referer.isNullOrBlank()) put("Referer", stream.referer)
            stream.headers.forEach { (k, v) ->
                if (!k.equals("User-Agent", ignoreCase = true) && v.isNotBlank()) {
                    put(k, v)
                }
            }
        }
        val okHttpFactory = OkHttpDataSource.Factory(okHttp)
            .setUserAgent(effectiveUserAgent)
            .setDefaultRequestProperties(headerMap)
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)

        val subConfigs = subtitles.map { sub ->
            val mime = when {
                sub.url.contains(".vtt", ignoreCase = true) -> MimeTypes.TEXT_VTT
                sub.url.contains(".ass", ignoreCase = true) || sub.url.contains(".ssa", ignoreCase = true) -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setMimeType(mime)
                .setLanguage(sub.lang)
                .setLabel(sub.lang)
                .build()
        }

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(stream.url)
            .setSubtitleConfigurations(subConfigs)

        if (stream.isDash || stream.url.contains(".mpd", ignoreCase = true)) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
        } else if (stream.url.contains(".m3u8", ignoreCase = true)) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        if (!stream.drmLicenseUrl.isNullOrBlank()) {
            mediaItemBuilder.setDrmConfiguration(
                MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                    .setLicenseUri(stream.drmLicenseUrl)
                    .build()
            )
        }

        val mediaItem = mediaItemBuilder.build()
        val sourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val clearKeyJson = buildClearKeyJson(stream)
        if (clearKeyJson != null) {
            val callback = androidx.media3.exoplayer.drm.LocalMediaDrmCallback(clearKeyJson.toByteArray())
            val drmManager = androidx.media3.exoplayer.drm.DefaultDrmSessionManager.Builder()
                .setUuidAndExoMediaDrmProvider(
                    C.CLEARKEY_UUID,
                    androidx.media3.exoplayer.drm.FrameworkMediaDrm.DEFAULT_PROVIDER
                )
                .build(callback)
            sourceFactory.setDrmSessionManagerProvider { drmManager }
        }

        val mediaSource = sourceFactory.createMediaSource(mediaItem)
        player.setMediaSource(mediaSource)
        player.prepare()
        if (seekToMs > 0L) player.seekTo(seekToMs)
        player.playWhenReady = true
        player.volume = playerGain
    }

    LaunchedEffect(Unit) {
        loadStreamAt(currentStreamIndex, startPositionMs, resetTried = true)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    isBuffering = false
                    playbackError = null
                } else {
                    persistProgress()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val nextIndex = streams.indices.firstOrNull { it !in triedIndices }
                if (nextIndex != null) {
                    currentStreamIndex = nextIndex
                    loadStreamAt(nextIndex, 0L, resetTried = false)
                } else {
                    isBuffering = false
                    isPlaying = false
                    playbackError = error.cause?.localizedMessage
                        ?: error.message
                        ?: "Stream playback failed (${error.errorCodeName})"
                }
            }

            override fun onTracksChanged(newTracks: Tracks) {
                tracks = newTracks
            }
        }
        player.addListener(listener)
        onDispose {
            persistProgress()
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        var tick = 0
        while (true) {
            currentPos = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            systemVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            tick++
            if (tick % 8 == 0) persistProgress()
            delay(400)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, activeSheet) {
        if (controlsVisible && isPlaying && activeSheet == PlayerSheet.NONE) {
            delay(4500)
            controlsVisible = false
        }
    }

    val playerFocusRequester = remember { FocusRequester() }
    LaunchedEffect(activeSheet, controlsVisible) {
        if (!controlsVisible && activeSheet == PlayerSheet.NONE) {
            runCatching { playerFocusRequester.requestFocus() }
        }
    }

    BackHandler {
        when {
            activeSheet != PlayerSheet.NONE -> activeSheet = PlayerSheet.NONE
            controlsVisible -> controlsVisible = false
            else -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode
                when (code) {
                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (player.isPlaying) player.pause() else player.play()
                        controlsVisible = true
                        true
                    }
                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        player.play()
                        controlsVisible = true
                        true
                    }
                    android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        player.pause()
                        controlsVisible = true
                        true
                    }
                    android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        triggerSmoothSeek(-10_000L)
                        controlsVisible = true
                        true
                    }
                    android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        triggerSmoothSeek(10_000L)
                        controlsVisible = true
                        true
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (activeSheet == PlayerSheet.NONE && !controlsVisible) {
                            triggerSmoothSeek(-10_000L)
                            controlsVisible = true
                            true
                        } else false
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (activeSheet == PlayerSheet.NONE && !controlsVisible) {
                            triggerSmoothSeek(10_000L)
                            controlsVisible = true
                            true
                        } else false
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                    android.view.KeyEvent.KEYCODE_ENTER -> {
                        if (activeSheet == PlayerSheet.NONE && !controlsVisible) {
                            controlsVisible = true
                            true
                        } else false
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_UP,
                    android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (activeSheet == PlayerSheet.NONE && !controlsVisible) {
                            controlsVisible = true
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .onSizeChanged { containerWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(mode) {
                detectTapGestures(
                    onTap = {
                        controlsVisible = !controlsVisible
                    },
                    onDoubleTap = { offset ->
                        if (offset.x < containerWidthPx * 0.45f) {
                            triggerSmoothSeek(-10_000L)
                        } else if (offset.x > containerWidthPx * 0.55f) {
                            triggerSmoothSeek(10_000L)
                        } else {
                            if (player.isPlaying) player.pause() else player.play()
                        }
                    },
                    onLongPress = {
                        if (activeSheet == PlayerSheet.NONE && !mode.equals("LIVE_CHANNELS", ignoreCase = true)) {
                            isSpeedBoostActive = true
                            player.setPlaybackSpeed(2.0f)
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        }
                    },
                    onPress = {
                        try {
                            tryAwaitRelease()
                        } finally {
                            if (isSpeedBoostActive) {
                                isSpeedBoostActive = false
                                player.setPlaybackSpeed(1.0f)
                            }
                        }
                    }
                )
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    this.resizeMode = resizeMode
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.resizeMode = resizeMode
            }
        )

        AnimatedVisibility(
            visible = isSpeedBoostActive,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 28.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(
                    text = "2x Speed ▸▸",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                color = Color(0xFFE50914),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
            )
        }

        if (playbackError != null) {
            Surface(
                color = Color(0xFF141824).copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Stream Error",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = playbackError.orEmpty(),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                                        loadStreamAt(currentStreamIndex, 0L, resetTried = true)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE50914))
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry", color = Color.White, fontSize = 13.sp)
                        }
                        if (streams.size > 1) {
                            Button(
                                onClick = {
                                                                val next = (currentStreamIndex + 1) % streams.size
                                    currentStreamIndex = next
                                    loadStreamAt(next, 0L, resetTried = true)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2F3D))
                            ) {
                                Text("Next Stream", color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // ASMR Floating Rewind / Fast-Forward Feedback Pill
        AnimatedVisibility(
            visible = seekIndicatorText != null,
            enter = fadeIn() + scaleIn(initialScale = 0.85f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(if (seekIndicatorSide < 0) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 48.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (seekIndicatorSide < 0) Icons.Default.Replay10 else Icons.Default.Forward10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = seekIndicatorText.orEmpty(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top gradient bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (streams.any { it.url.startsWith("http", ignoreCase = true) }) {
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable {
                                activeSheet = PlayerSheet.DOWNLOAD
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = "Download",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Download", color = Color.White, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            resizeMode = when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                else -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.AspectRatio,
                                contentDescription = "Resize",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Full"
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> "Fit"
                                    else -> "Stretch"
                                },
                                color = Color.White,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Center Play / Pause / Seek 10s (ASMR smooth)
                if (playbackError == null && !isBuffering) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { triggerSmoothSeek(-10_000L) },
                            modifier = Modifier
                                .size(56.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        ) {
                            Icon(
                                Icons.Default.Replay10,
                                contentDescription = "Rewind 10s",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (player.isPlaying) player.pause() else player.play()
                            },
                            modifier = Modifier
                                .size(70.dp)
                                .background(Color(0xFFE50914).copy(alpha = 0.90f), CircleShape)
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier.size(40.dp)
                            )
                        }

                        IconButton(
                            onClick = { triggerSmoothSeek(10_000L) },
                            modifier = Modifier
                                .size(56.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        ) {
                            Icon(
                                Icons.Default.Forward10,
                                contentDescription = "Forward 10s",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                // Bottom VLC-style bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val displayPos = if (isScrubbing && duration > 0) {
                            (scrubFraction * duration).toLong()
                        } else {
                            currentPos
                        }
                        Text(
                            formatMs(displayPos),
                            color = Color.White,
                            fontSize = 12.sp
                        )
                        Slider(
                            value = if (isScrubbing) scrubFraction else if (duration > 0) currentPos.toFloat() / duration.toFloat() else 0f,
                            onValueChange = { frac ->
                                isScrubbing = true
                                scrubFraction = frac
                            },
                            onValueChangeFinished = {
                                if (duration > 0) {
                                    val target = (scrubFraction * duration).toLong()
                                    player.seekTo(target)
                                    currentPos = target
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                isScrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFE50914),
                                activeTrackColor = Color(0xFFE50914),
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                        )
                        Text(
                            formatMs(duration),
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }

                    // Bottom action buttons row: Volume Low/High, Quality, Audio, Subtitles, Full/Fit
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val currentStream = streams.getOrNull(currentStreamIndex)
                        val videoGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
                        val hasVideoOverride = player.trackSelectionParameters.overrides.values
                            .any { it.type == C.TRACK_TYPE_VIDEO }
                        val selectedVideoHeight = videoGroups
                            .flatMap { g -> (0 until g.length).filter { g.isTrackSelected(it) }.map { g.getTrackFormat(it).height } }
                            .firstOrNull { it > 0 }
                        val qualityBadge = if (mode == "LIVE_CHANNELS") {
                            if (hasVideoOverride && selectedVideoHeight != null) "${selectedVideoHeight}p" else "Auto"
                        } else if ((currentStream?.quality ?: 0) > 0) {
                            "${currentStream?.quality}p"
                        } else {
                            "Quality"
                        }

                        PlayerBottomButton(
                            icon = Icons.Default.HighQuality,
                            label = qualityBadge,
                            onClick = { activeSheet = PlayerSheet.QUALITY }
                        )

                        PlayerBottomButton(
                            icon = Icons.Default.Audiotrack,
                            label = "Audio",
                            onClick = { activeSheet = PlayerSheet.AUDIO }
                        )

                        PlayerBottomButton(
                            icon = Icons.Default.Subtitles,
                            label = "Subtitles",
                            onClick = { activeSheet = PlayerSheet.SUBTITLES }
                        )

                        PlayerBottomButton(
                            icon = Icons.Default.AspectRatio,
                            label = when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Full"
                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> "Fit"
                                else -> "Stretch"
                            },
                            onClick = {
                                resizeMode = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                    else -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    when (activeSheet) {
        PlayerSheet.VOLUME -> {
            AlertDialog(
                onDismissRequest = { activeSheet = PlayerSheet.NONE },
                title = { Text("Volume Control") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Device Volume: ${(systemVol * 100) / maxSystemVolume}%")
                        Slider(
                            value = systemVol.toFloat(),
                            onValueChange = { v ->
                                val target = v.toInt().coerceIn(0, maxSystemVolume)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                systemVol = target
                            },
                            valueRange = 0f..maxSystemVolume.toFloat()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            TextButton(onClick = {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                                systemVol = 0
                            }) { Text("Mute") }

                            TextButton(onClick = {
                                val low = (maxSystemVolume * 0.25f).toInt().coerceAtLeast(1)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, low, 0)
                                playerGain = 0.5f
                                player.volume = playerGain
                                systemVol = low
                            }) { Text("Low") }

                            TextButton(onClick = {
                                val mid = (maxSystemVolume * 0.6f).toInt()
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, mid, 0)
                                playerGain = 0.85f
                                player.volume = playerGain
                                systemVol = mid
                            }) { Text("Medium") }

                            TextButton(onClick = {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxSystemVolume, 0)
                                playerGain = 1.0f
                                player.volume = playerGain
                                systemVol = maxSystemVolume
                            }) { Text("High") }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeSheet = PlayerSheet.NONE }) { Text("Done") }
                }
            )
        }

        PlayerSheet.DOWNLOAD -> {
            AlertDialog(
                onDismissRequest = { activeSheet = PlayerSheet.NONE },
                title = { Text("Choose Download Quality") },
                text = {
                    val downloadable = streams
                        .filter { it.url.startsWith("http", ignoreCase = true) && !it.isDash && !it.url.contains(".mpd", ignoreCase = true) }
                        .sortedByDescending { it.quality }
                    LazyColumn {
                        itemsIndexed(downloadable) { _, stream ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        com.soratoon.app.data.SoratoonDownloadManager.enqueueDownload(
                                            title = title,
                                            stream = stream,
                                            posterUrl = posterUrl
                                        )
                                        android.widget.Toast.makeText(
                                            context,
                                            "High-speed download started (${stream.quality}p)",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                        activeSheet = PlayerSheet.NONE
                                    }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = null,
                                    tint = Color(0xFFE50914),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stream.label,
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeSheet = PlayerSheet.NONE }) { Text("Close") }
                }
            )
        }

        PlayerSheet.QUALITY -> {
            val videoGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
            val hasVideoOverride = player.trackSelectionParameters.overrides.values
                .any { it.type == C.TRACK_TYPE_VIDEO }
            val selectedVideoHeight = videoGroups
                .flatMap { g -> (0 until g.length).filter { g.isTrackSelected(it) }.map { g.getTrackFormat(it).height } }
                .firstOrNull { it > 0 }
            val trackItems = videoGroups.flatMap { group ->
                (0 until group.length).map { tIdx ->
                    Triple(group, tIdx, group.getTrackFormat(tIdx))
                }
            }.filter { it.third.height > 0 }
                .groupBy { it.third.height }
                .map { (_, list) -> list.maxBy { it.third.bitrate } }
                .sortedByDescending { it.third.height }

            var pendingStreamIdx by remember(activeSheet, currentStreamIndex) { mutableIntStateOf(currentStreamIndex) }
            var pendingQualityHeight by remember(activeSheet, selectedVideoHeight, hasVideoOverride) {
                mutableStateOf(if (hasVideoOverride) selectedVideoHeight else null)
            }

            AlertDialog(
                onDismissRequest = { activeSheet = PlayerSheet.NONE },
                containerColor = Color(0xFF101014),
                title = null,
                text = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Left Column: Sources (CloudStream style)
                        if (streams.isNotEmpty() && mode != "LIVE_CHANNELS") {
                            Column(modifier = Modifier.weight(1.25f)) {
                                Text(
                                    "Sources",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                LazyColumn {
                                    itemsIndexed(streams) { idx, stream ->
                                        val selected = idx == pendingStreamIdx
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { pendingStreamIdx = idx }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                            } else {
                                                Spacer(Modifier.width(22.dp))
                                            }
                                            Text(
                                                text = stream.label.replace("MovieBox • ", ""),
                                                color = if (selected) Color.White else Color(0xFFB5B5BE),
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 13.sp,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Right Column: Quality (clean 2160p/1080p/720p/480p, NO kbps!)
                        Column(modifier = Modifier.weight(0.75f)) {
                            Text(
                                "Quality",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            LazyColumn {
                                item {
                                    val selected = pendingQualityHeight == null
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { pendingQualityHeight = null }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                        } else {
                                            Spacer(Modifier.width(22.dp))
                                        }
                                        Text(
                                            text = "Auto",
                                            color = if (selected) Color.White else Color(0xFFB5B5BE),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                items(trackItems.size) { idx ->
                                    val (_, _, format) = trackItems[idx]
                                    val selected = pendingQualityHeight == format.height
                                    val resLabel = when (format.height) {
                                        2160 -> "2160p (4K)"
                                        else -> "${format.height}p"
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { pendingQualityHeight = format.height }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                        } else {
                                            Spacer(Modifier.width(22.dp))
                                        }
                                        Text(
                                            text = resLabel,
                                            color = if (selected) Color.White else Color(0xFFB5B5BE),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (pendingStreamIdx != currentStreamIndex && mode != "LIVE_CHANNELS") {
                                val pos = player.currentPosition
                                currentStreamIndex = pendingStreamIdx
                                loadStreamAt(pendingStreamIdx, pos)
                            } else {
                                val targetH = pendingQualityHeight
                                val builder = player.trackSelectionParameters.buildUpon()
                                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                if (targetH != null) {
                                    val match = trackItems.firstOrNull { it.third.height == targetH }
                                    if (match != null) {
                                        builder.setOverrideForType(
                                            TrackSelectionOverride(match.first.mediaTrackGroup, match.second)
                                        )
                                    }
                                }
                                player.trackSelectionParameters = builder.build()
                            }
                            activeSheet = PlayerSheet.NONE
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White)
                    ) {
                        Text("Apply", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeSheet = PlayerSheet.NONE }) {
                        Text("Cancel", color = Color.LightGray)
                    }
                }
            )
        }

        PlayerSheet.AUDIO -> {
            val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
            val hasMultipleStreams = streams.size > 1 && mode != "LIVE_CHANNELS"
            AlertDialog(
                onDismissRequest = { activeSheet = PlayerSheet.NONE },
                title = { Text("Audio / Language") },
                text = {
                    if (audioGroups.isEmpty() && !hasMultipleStreams) {
                        Text("Only default audio track available for this stream.")
                    } else {
                        LazyColumn {
                            if (hasMultipleStreams) {
                                item {
                                    Text(
                                        "Available Languages / Sources",
                                        color = Color.Gray,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                                itemsIndexed(streams) { idx, stream ->
                                    val selected = idx == currentStreamIndex
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val pos = player.currentPosition
                                                currentStreamIndex = idx
                                                loadStreamAt(idx, pos)
                                                activeSheet = PlayerSheet.NONE
                                            }
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stream.label,
                                            modifier = Modifier.weight(1f),
                                            color = if (selected) Color(0xFF9D4EDD) else Color.White
                                        )
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF9D4EDD))
                                        }
                                    }
                                }
                            }
                            if (audioGroups.isNotEmpty() && (!hasMultipleStreams || audioGroups.sumOf { it.length } > 1)) {
                                item {
                                    Text(
                                        "Stream Audio Tracks",
                                        color = Color.Gray,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                    )
                                }
                                audioGroups.forEachIndexed { gIdx, group ->
                                    items(group.length) { tIdx ->
                                        val format = group.getTrackFormat(tIdx)
                                        val selected = group.isTrackSelected(tIdx)
                                        val label = buildString {
                                            append(format.label ?: format.language ?: "Track ${gIdx + 1}.${tIdx + 1}")
                                            if (format.channelCount > 0) append(" (${format.channelCount}ch)")
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    player.trackSelectionParameters = player.trackSelectionParameters
                                                        .buildUpon()
                                                        .setOverrideForType(
                                                            TrackSelectionOverride(group.mediaTrackGroup, tIdx)
                                                        )
                                                        .build()
                                                    activeSheet = PlayerSheet.NONE
                                                }
                                                .padding(vertical = 10.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = label,
                                                modifier = Modifier.weight(1f),
                                                color = if (selected) Color(0xFF9D4EDD) else Color.White
                                            )
                                            if (selected) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF9D4EDD))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeSheet = PlayerSheet.NONE }) { Text("Close") }
                }
            )
        }

        PlayerSheet.SUBTITLES -> {
            val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
            val textDisabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
            AlertDialog(
                onDismissRequest = { activeSheet = PlayerSheet.NONE },
                title = { Text("Subtitles") },
                text = {
                    LazyColumn {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        player.trackSelectionParameters = player.trackSelectionParameters
                                            .buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                            .build()
                                        activeSheet = PlayerSheet.NONE
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Off",
                                    modifier = Modifier.weight(1f),
                                    color = if (textDisabled) Color(0xFF9D4EDD) else Color.White
                                )
                                if (textDisabled) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF9D4EDD))
                                }
                            }
                        }
                        if (textGroups.isEmpty()) {
                            item {
                                Text(
                                    "No subtitle tracks in this stream.",
                                    color = Color.Gray,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        } else {
                            textGroups.forEachIndexed { gIdx, group ->
                                items(group.length) { tIdx ->
                                    val format = group.getTrackFormat(tIdx)
                                    val selected = !textDisabled && group.isTrackSelected(tIdx)
                                    val label = format.label ?: format.language ?: "Subtitle ${gIdx + 1}.${tIdx + 1}"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                player.trackSelectionParameters = player.trackSelectionParameters
                                                    .buildUpon()
                                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                    .setOverrideForType(
                                                        TrackSelectionOverride(group.mediaTrackGroup, tIdx)
                                                    )
                                                    .build()
                                                activeSheet = PlayerSheet.NONE
                                            }
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = label,
                                            modifier = Modifier.weight(1f),
                                            color = if (selected) Color(0xFF9D4EDD) else Color.White
                                        )
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF9D4EDD))
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeSheet = PlayerSheet.NONE }) { Text("Close") }
                }
            )
        }

        PlayerSheet.NONE -> Unit
    }
}

@Composable
private fun PlayerBottomButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp)
    }
}

private fun formatMs(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private fun buildClearKeyJson(stream: StreamOption): String? {
    if (!stream.drmKeysJson.isNullOrBlank()) {
        return stream.drmKeysJson
    }
    val kidRaw = stream.drmKid?.trim().orEmpty()
    val keyRaw = stream.drmKey?.trim().orEmpty()
    if (kidRaw.isBlank() || keyRaw.isBlank()) return null
    val kidB64 = normalizeClearKeyValue(kidRaw)
    val keyB64 = normalizeClearKeyValue(keyRaw)
    return """{"keys":[{"kty":"oct","kid":"$kidB64","k":"$keyB64"}],"type":"temporary"}"""
}

private fun normalizeClearKeyValue(input: String): String {
    val hexRegex = Regex("^[0-9a-fA-F]{32}$")
    return if (hexRegex.matches(input)) {
        val bytes = ByteArray(16) { idx ->
            input.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        android.util.Base64.encodeToString(
            bytes,
            android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
        )
    } else {
        input.trimEnd('=')
    }
}
