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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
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

@Serializable
data class StreamOption(
    val url: String,
    val label: String,
    val quality: Int = 0,
    val referer: String? = null,
    val headers: Map<String, String> = emptyMap()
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

    var isPlaying by remember { mutableStateOf(true) }
    var currentPos by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }

    var systemVol by remember {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
    var playerGain by remember {
        mutableFloatStateOf(if (AppSettings.highVolumeBoost.value) 1.0f else 0.85f)
    }

    val okHttp = remember {
        OkHttpClient.Builder()
            .dns(com.soratoon.app.data.CloudflareDns)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val haptics = LocalHapticFeedback.current

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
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
        AsmrSound.playTap()
        activeSheet = PlayerSheet.NONE
    }

    fun triggerSmoothSeek(deltaMs: Long) {
        AsmrSound.playTap()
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

    fun loadStreamAt(index: Int, seekToMs: Long) {
        val stream = streams.getOrNull(index) ?: return
        val headerMap = buildMap {
            put("User-Agent", USER_AGENT)
            if (!stream.referer.isNullOrBlank()) put("Referer", stream.referer)
            putAll(stream.headers)
        }
        val okHttpFactory = OkHttpDataSource.Factory(okHttp)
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

        val mediaItem = MediaItem.Builder()
            .setUri(stream.url)
            .setSubtitleConfigurations(subConfigs)
            .build()

        val mediaSource = DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(mediaItem)
        player.setMediaSource(mediaSource)
        player.prepare()
        if (seekToMs > 0L) player.seekTo(seekToMs)
        player.playWhenReady = true
        player.volume = playerGain
    }

    LaunchedEffect(Unit) {
        loadStreamAt(currentStreamIndex, startPositionMs)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) persistProgress()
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        AsmrSound.playTap()
                        controlsVisible = !controlsVisible
                    },
                    onDoubleTap = { offset ->
                        if (offset.x < containerWidthPx * 0.45f) {
                            triggerSmoothSeek(-10_000L)
                        } else if (offset.x > containerWidthPx * 0.55f) {
                            triggerSmoothSeek(10_000L)
                        } else {
                            AsmrSound.playTap()
                            if (player.isPlaying) player.pause() else player.play()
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
                            AsmrSound.playTap()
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
                                    AsmrSound.playTap()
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
                        val qualityBadge = if ((currentStream?.quality ?: 0) > 0) {
                            "${currentStream?.quality}p"
                        } else {
                            "Quality"
                        }

                        PlayerBottomButton(
                            icon = if (systemVol == 0) Icons.AutoMirrored.Filled.VolumeOff
                            else if (systemVol < maxSystemVolume / 2) Icons.AutoMirrored.Filled.VolumeDown
                            else Icons.AutoMirrored.Filled.VolumeUp,
                            label = "Vol ${(systemVol * 100) / maxSystemVolume}%",
                            onClick = { activeSheet = PlayerSheet.VOLUME }
                        )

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
                        .filter { it.url.startsWith("http", ignoreCase = true) }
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
            AlertDialog(
                onDismissRequest = { activeSheet = PlayerSheet.NONE },
                title = { Text("Picture Quality") },
                text = {
                    LazyColumn {
                        itemsIndexed(streams) { idx, stream ->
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
                                    color = if (idx == currentStreamIndex) Color(0xFF9D4EDD) else Color.White
                                )
                                if (idx == currentStreamIndex) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF9D4EDD))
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

        PlayerSheet.AUDIO -> {
            val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
            AlertDialog(
                onDismissRequest = { activeSheet = PlayerSheet.NONE },
                title = { Text("Audio Track") },
                text = {
                    if (audioGroups.isEmpty()) {
                        Text("Only default audio track available for this stream.")
                    } else {
                        LazyColumn {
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
