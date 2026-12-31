package com.soratoon.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.CommonActivity
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.soratoon.app.data.AppSettings
import com.soratoon.app.ui.AsmrSound
import com.soratoon.app.ui.ContentMode
import com.soratoon.app.ui.DetailState
import com.soratoon.app.ui.DownloadPickerState
import com.soratoon.app.ui.ExtractState
import com.soratoon.app.ui.PlayerActivity
import com.soratoon.app.ui.SoratoonViewModel
import com.soratoon.app.ui.asmrClickable

private val NetflixRed = Color(0xFFE50914)
private val CrunchyrollOrange = Color(0xFFF47521)
private val NetflixDarkSurface = Color(0xFF141414)
private val NetflixButtonGray = Color(0xFF2B2B2E)
private val SoratoonPurple = Color(0xFFE50914)

private val SoratoonNetflixColors = darkColorScheme(
    primary = NetflixRed,
    onPrimary = Color.White,
    secondary = NetflixRed,
    background = Color(0xFF000000),
    surface = NetflixDarkSurface,
    surfaceVariant = Color(0xFF1E1E22),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF)
)

class MainActivity : ComponentActivity() {

    private val viewModel: SoratoonViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CommonActivity.activity = this
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
        setContent {
            MaterialTheme(colorScheme = SoratoonNetflixColors) {
                SoratoonRoot(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        CommonActivity.activity = this
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoratoonRoot(vm: SoratoonViewModel) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabHistory = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
    fun switchTab(target: Int) {
        if (target != selectedTab) {
            tabHistory.add(selectedTab)
            selectedTab = target
        }
    }
    var modeMenuExpanded by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val contentMode by vm.contentMode.collectAsState()
    val statusMessage by vm.statusMessage.collectAsState()
    val detailState by vm.detailState.collectAsState()
    val extractState by vm.extractState.collectAsState()
    val downloadPickerState by vm.downloadPickerState.collectAsState()
    val directPlayEvent by vm.directPlayEvent.collectAsState()

    BackHandler(
        enabled = downloadPickerState != null ||
            extractState != null ||
            detailState != null ||
            tabHistory.isNotEmpty() ||
            selectedTab != 0
    ) {
        AsmrSound.playTap()
        when {
            downloadPickerState != null -> vm.closeDownloadPicker()
            extractState != null -> vm.closeExtract()
            detailState != null -> vm.closeDetail()
            tabHistory.isNotEmpty() -> {
                selectedTab = tabHistory.removeAt(tabHistory.lastIndex)
            }
            selectedTab != 0 -> selectedTab = 0
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearStatus()
        }
    }

    LaunchedEffect(directPlayEvent) {
        directPlayEvent?.let { payload ->
            PlayerActivity.launch(
                context = context,
                title = payload.title,
                streams = payload.streams,
                subtitles = payload.subtitles,
                initialIndex = payload.initialIndex,
                watchId = payload.watchId,
                posterUrl = payload.posterUrl,
                data = payload.data,
                pageUrl = payload.pageUrl,
                mode = payload.mode,
                startPositionMs = payload.startPositionMs
            )
            vm.consumeDirectPlay()
        }
    }

    val isTv = remember {
        val uiMode = context.getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager
        uiMode?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A0A0D).copy(alpha = 0.96f)
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.kakashi_logo),
                            contentDescription = "SORATOON Logo",
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "SORATOON",
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.5.sp,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                actions = {
                    // Top Mode Button: ANIME / EVERYTHING / LIVE CHANNELS
                    val modeAccent = when (contentMode) {
                        ContentMode.ANIME -> CrunchyrollOrange
                        ContentMode.LIVE_CHANNELS -> Color(0xFF38BDF8)
                        ContentMode.EVERYTHING -> NetflixRed
                    }
                    Box {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = when (contentMode) {
                                ContentMode.ANIME -> Color(0xFF231914)
                                ContentMode.LIVE_CHANNELS -> Color(0xFF10202A)
                                ContentMode.EVERYTHING -> Color(0xFF1F1F29)
                            },
                            border = BorderStroke(1.dp, modeAccent.copy(alpha = 0.8f)),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .asmrClickable { modeMenuExpanded = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = contentMode.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = "Switch Mode",
                                    tint = modeAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = modeMenuExpanded,
                            onDismissRequest = { modeMenuExpanded = false },
                            containerColor = Color(0xFF1B1B24)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "ANIME",
                                        fontWeight = FontWeight.Bold,
                                        color = if (contentMode == ContentMode.ANIME) CrunchyrollOrange else Color.White
                                    )
                                },
                                trailingIcon = if (contentMode == ContentMode.ANIME) {
                                    { Icon(Icons.Default.Check, contentDescription = null, tint = CrunchyrollOrange) }
                                } else null,
                                onClick = {
                                    AsmrSound.playTap()
                                    vm.setContentMode(ContentMode.ANIME)
                                    modeMenuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "EVERYTHING",
                                        fontWeight = FontWeight.Bold,
                                        color = if (contentMode == ContentMode.EVERYTHING) NetflixRed else Color.White
                                    )
                                },
                                trailingIcon = if (contentMode == ContentMode.EVERYTHING) {
                                    { Icon(Icons.Default.Check, contentDescription = null, tint = NetflixRed) }
                                } else null,
                                onClick = {
                                    AsmrSound.playTap()
                                    vm.setContentMode(ContentMode.EVERYTHING)
                                    modeMenuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "LIVE CHANNELS",
                                        fontWeight = FontWeight.Bold,
                                        color = if (contentMode == ContentMode.LIVE_CHANNELS) Color(0xFF38BDF8) else Color.White
                                    )
                                },
                                trailingIcon = if (contentMode == ContentMode.LIVE_CHANNELS) {
                                    { Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF38BDF8)) }
                                } else null,
                                onClick = {
                                    AsmrSound.playTap()
                                    vm.setContentMode(ContentMode.LIVE_CHANNELS)
                                    modeMenuExpanded = false
                                }
                            )
                        }
                    }

                    if (selectedTab == 0) {
                        IconButton(onClick = {
                            AsmrSound.playTap()
                            vm.loadHome()
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!isTv) {
                NavigationBar(
                    containerColor = Color(0xFF121212),
                    tonalElevation = 0.dp
                ) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color.White,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = Color(0xFF7A7A7A),
                        unselectedTextColor = Color(0xFF7A7A7A)
                    )
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = {
                            AsmrSound.playTap()
                            switchTab(0)
                        },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home") },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = {
                            AsmrSound.playTap()
                            switchTab(1)
                        },
                        icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        label = { Text("Search") },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = {
                            AsmrSound.playTap()
                            switchTab(2)
                        },
                        icon = { Icon(Icons.Default.Download, contentDescription = "Downloads") },
                        label = { Text("Downloads") },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = {
                            AsmrSound.playTap()
                            switchTab(3)
                        },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") },
                        colors = navColors
                    )
                }
            }
        }
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isTv) {
                val railAccent = when (contentMode) {
                    ContentMode.ANIME -> CrunchyrollOrange
                    ContentMode.LIVE_CHANNELS -> Color(0xFF38BDF8)
                    ContentMode.EVERYTHING -> NetflixRed
                }
                NavigationRail(
                    containerColor = Color(0xFF0E0E13),
                    modifier = Modifier.fillMaxHeight()
                ) {
                    val railColors = NavigationRailItemDefaults.colors(
                        selectedIconColor = railAccent,
                        selectedTextColor = Color.White,
                        indicatorColor = railAccent.copy(alpha = 0.18f),
                        unselectedIconColor = Color(0xFF9A9AA6),
                        unselectedTextColor = Color(0xFF9A9AA6)
                    )
                    Spacer(Modifier.height(16.dp))
                    NavigationRailItem(
                        selected = selectedTab == 0,
                        onClick = {
                            AsmrSound.playTap()
                            switchTab(0)
                        },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home", fontSize = 11.sp) },
                        colors = railColors
                    )
                    Spacer(Modifier.height(8.dp))
                    NavigationRailItem(
                        selected = selectedTab == 1,
                        onClick = {
                            AsmrSound.playTap()
                            switchTab(1)
                        },
                        icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        label = { Text("Search", fontSize = 11.sp) },
                        colors = railColors
                    )
                    Spacer(Modifier.height(8.dp))
                    NavigationRailItem(
                        selected = selectedTab == 2,
                        onClick = {
                            AsmrSound.playTap()
                            switchTab(2)
                        },
                        icon = { Icon(Icons.Default.Download, contentDescription = "Downloads") },
                        label = { Text("Downloads", fontSize = 11.sp) },
                        colors = railColors
                    )
                    Spacer(Modifier.height(8.dp))
                    NavigationRailItem(
                        selected = selectedTab == 3,
                        onClick = {
                            AsmrSound.playTap()
                            switchTab(3)
                        },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Settings", fontSize = 11.sp) },
                        colors = railColors
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (isTv) Modifier.padding(horizontal = 12.dp) else Modifier)
            ) {
                when (selectedTab) {
                    0 -> HomeTab(vm)
                    1 -> SearchTab(vm)
                    2 -> DownloadsTab(vm)
                    3 -> SettingsTab(vm)
                }
            }
        }
    }

    detailState?.let { detail ->
        FullScreenDetailOverlay(
            state = detail,
            onDismiss = {
                AsmrSound.playTap()
                vm.closeDetail()
            },
            onWatch = { data, title ->
                AsmrSound.playTap()
                vm.extractStreams(detail.provider, data, title, posterUrl = detail.response?.posterUrl)
            },
            onDownload = { data, title ->
                AsmrSound.playTap()
                vm.prepareDownload(detail.provider, data, title, posterUrl = detail.response?.posterUrl)
            }
        )
    }

    extractState?.let { extract ->
        ExtractingOverlayDialog(
            state = extract,
            onDismiss = { vm.closeExtract() }
        )
    }

    downloadPickerState?.let { picker ->
        DownloadQualityPickerDialog(
            state = picker,
            onSelect = { stream ->
                AsmrSound.playTap()
                vm.startDownload(picker.title, stream, picker.posterUrl)
            },
            onDismiss = { vm.closeDownloadPicker() }
        )
    }

    val remoteCfg by com.soratoon.app.data.RemoteConfigManager.config.collectAsState()
    var updateDismissed by remember { mutableStateOf(false) }

    if (remoteCfg.maintenanceMode) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Maintenance") },
            text = {
                Text(
                    remoteCfg.announcement.ifBlank { "SORATOON is currently under maintenance. Please check back soon." }
                )
            },
            confirmButton = {}
        )
    } else if (!updateDismissed && remoteCfg.latestVersionCode > BuildConfig.VERSION_CODE && remoteCfg.apkUrl.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { if (!remoteCfg.forceUpdate) updateDismissed = true },
            title = { Text("Update Available (v${remoteCfg.latestVersionName})") },
            text = {
                Text(remoteCfg.changelog.ifBlank { "A new version of SORATOON is available." })
            },
            confirmButton = {
                Button(
                    onClick = {
                        AsmrSound.playTap()
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(remoteCfg.apkUrl)))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NetflixRed)
                ) {
                    Text("Download Update")
                }
            },
            dismissButton = if (!remoteCfg.forceUpdate) {
                {
                    TextButton(onClick = { updateDismissed = true }) { Text("Later") }
                }
            } else null
        )
    }
}

@Composable
fun HomeTab(vm: SoratoonViewModel) {
    val selected by vm.selectedProvider.collectAsState()
    val homeLists by vm.homeLists.collectAsState()
    val loading by vm.homeLoading.collectAsState()
    val bootstrapping by vm.bootstrapping.collectAsState()
    val bootstrapError by vm.bootstrapError.collectAsState()
    val contentMode by vm.contentMode.collectAsState()
    val continueList by vm.continueWatching.collectAsState()
    val myList by vm.myList.collectAsState()
    val m3uModeActive by vm.m3uModeActive.collectAsState()
    val m3uPlaylist by vm.m3uPlaylist.collectAsState()
    val m3uLoading by vm.m3uLoading.collectAsState()
    val m3uError by vm.m3uError.collectAsState()
    val m3uCurrentUrl by vm.m3uCurrentUrl.collectAsState()
    val selectedLiveCategory by vm.selectedLiveCategory.collectAsState()

    if (contentMode == ContentMode.LIVE_CHANNELS) {
        LiveChannelsHomeScreen(
            vm = vm,
            selected = selected,
            homeLists = homeLists,
            homeLoading = loading,
            bootstrapping = bootstrapping,
            bootstrapError = bootstrapError,
            m3uModeActive = true,
            m3uPlaylist = m3uPlaylist,
            m3uLoading = m3uLoading,
            m3uError = m3uError,
            m3uCurrentUrl = m3uCurrentUrl,
            selectedCategory = selectedLiveCategory
        )
        return
    }

    if (selected == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.kakashi_logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.height(16.dp))
                if (bootstrapping) {
                    CircularProgressIndicator(color = NetflixRed)
                    Spacer(Modifier.height(12.dp))
                    Text("Loading SORATOON...", color = Color.Gray)
                } else {
                    Text(
                        bootstrapError ?: "Unable to initialize providers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFF6B6B),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            AsmrSound.playTap()
                            vm.retryBootstrap()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NetflixRed)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Retry")
                    }
                }
            }
        }
        return
    }

    if (loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NetflixRed)
        }
        return
    }

    if (homeLists.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No items right now for ${contentMode.label}. Try Search!",
                color = Color.Gray
            )
        }
        return
    }

    val popularSection = remember(homeLists) {
        homeLists.firstOrNull {
            it.name.contains("Trending", ignoreCase = true) ||
                it.name.contains("Popular", ignoreCase = true)
        } ?: homeLists.firstOrNull {
            it.name.contains("Web Series", ignoreCase = true)
        } ?: homeLists.firstOrNull()
    }
    val firstSection = homeLists.firstOrNull()
    val heroItem = remember(popularSection, firstSection) {
        val candidates = (popularSection?.list.orEmpty() + firstSection?.list.orEmpty())
        candidates.firstOrNull {
            !it.posterUrl.isNullOrBlank() && it.url.isNotBlank() && it.name.isNotBlank() &&
                (it.type == com.lagradost.cloudstream3.TvType.TvSeries ||
                    it.type == com.lagradost.cloudstream3.TvType.Anime ||
                    it.type == com.lagradost.cloudstream3.TvType.Movie ||
                    it.type == com.lagradost.cloudstream3.TvType.AsianDrama)
        } ?: candidates.firstOrNull { !it.posterUrl.isNullOrBlank() && it.url.isNotBlank() }
            ?: firstSection?.list?.firstOrNull()
    }
    val modeContinueList = remember(continueList, contentMode) {
        continueList.filter { it.mode == contentMode.name }
    }
    var removeContinueTarget by remember { mutableStateOf<com.soratoon.app.data.ContinueWatchingItem?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Exact Netflix-style Full-Bleed Hero Banner
        heroItem?.let { featured ->
            val inMyList = myList.any { it.url == featured.url }
            item(key = "hero_banner", contentType = "hero") {
                val heroLandscape = remember(featured.posterUrl) {
                    featured.posterUrl?.let { landscapeImageCache[it] } ?: false
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (heroLandscape) Modifier.aspectRatio(16f / 9f) else Modifier.height(380.dp))
                        .background(Color(0xFF0A0A0D))
                        .asmrClickable(scaleDown = 0.99f) {
                            selected?.let { p -> vm.openDetail(p, featured) }
                        }
                ) {
                    if (!featured.posterUrl.isNullOrBlank()) {
                        val heroCtx = LocalContext.current
                        val heroReq = remember(featured.posterUrl) {
                            coil.request.ImageRequest.Builder(heroCtx)
                                .data(featured.posterUrl)
                                .size(720, 480)
                                .precision(coil.size.Precision.INEXACT)
                                .allowRgb565(true)
                                .crossfade(false)
                                .allowHardware(true)
                                .build()
                        }
                        AsyncImage(
                            model = heroReq,
                            contentDescription = featured.name,
                            contentScale = ContentScale.Crop,
                            onSuccess = { state ->
                                val sz = state.painter.intrinsicSize
                                if (sz.width > 0f && sz.height > 0f) {
                                    landscapeImageCache[featured.posterUrl!!] = sz.width > sz.height * 1.15f
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF1C1C26))
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF0A0A0D).copy(alpha = 0.25f),
                                        Color.Transparent,
                                        Color(0xFF0A0A0D).copy(alpha = 0.72f),
                                        Color(0xFF0A0A0D)
                                    )
                                )
                            )
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        val isAnimeMode = contentMode == ContentMode.ANIME
                        val animeAccent = if (isAnimeMode) CrunchyrollOrange else NetflixRed
                        if (isAnimeMode) {
                            Surface(
                                color = CrunchyrollOrange.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, CrunchyrollOrange.copy(alpha = 0.7f)),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Text(
                                    text = "CRUNCHYROLL • SUB | DUB",
                                    color = CrunchyrollOrange,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = featured.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = popularSection?.name ?: firstSection?.name.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAnimeMode) CrunchyrollOrange else Color.LightGray
                        )
                        Spacer(Modifier.height(16.dp))

                        // Action row: + My List | Play / Watch Now | Info
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.asmrClickable {
                                    com.soratoon.app.data.WatchHistoryStore.toggleMyList(
                                        url = featured.url,
                                        name = featured.name,
                                        posterUrl = featured.posterUrl,
                                        mode = contentMode.name
                                    )
                                }
                            ) {
                                Icon(
                                    imageVector = if (inMyList) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = "My List",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (inMyList) "In Watchlist" else if (isAnimeMode) "Watchlist" else "My List",
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }

                            Surface(
                                color = if (isAnimeMode) CrunchyrollOrange else Color.White,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.asmrClickable {
                                    selected?.let { p -> vm.openDetail(p, featured) }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (isAnimeMode) "Watch Now" else "Play",
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.asmrClickable {
                                    selected?.let { p -> vm.openDetail(p, featured, forceInfo = true) }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = "Info",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text("Info", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Continue Watching Row (Separated by ANIME / EVERYTHING + Long-press to remove)
        if (modeContinueList.isNotEmpty()) {
            item {
                Text(
                    text = "Continue Watching",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(modeContinueList, key = { it.id }, contentType = { "cw_card" }) { cw ->
                        val cwLandscape = remember(cw.posterUrl) {
                            cw.posterUrl?.let { landscapeImageCache[it] } ?: false
                        }
                        @OptIn(ExperimentalFoundationApi::class)
                        Column(
                            modifier = Modifier
                                .width(if (cwLandscape) 204.dp else 126.dp)
                                .combinedClickable(
                                    onClick = {
                                        AsmrSound.playTap()
                                        vm.resumeContinueItem(cw)
                                    },
                                    onLongClick = {
                                        AsmrSound.playTap()
                                        removeContinueTarget = cw
                                    }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(if (cwLandscape) 16f / 9f else 2f / 3f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF14141A))
                            ) {
                                if (!cw.posterUrl.isNullOrBlank()) {
                                    val cwCtx = LocalContext.current
                                    val cwReq = remember(cw.posterUrl, cwLandscape) {
                                        coil.request.ImageRequest.Builder(cwCtx)
                                            .data(cw.posterUrl)
                                            .size(if (cwLandscape) 360 else 240, if (cwLandscape) 202 else 360)
                                            .precision(coil.size.Precision.INEXACT)
                                            .allowRgb565(true)
                                            .crossfade(false)
                                            .allowHardware(true)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = cwReq,
                                        contentDescription = cw.title,
                                        contentScale = ContentScale.Crop,
                                        onSuccess = { state ->
                                            val sz = state.painter.intrinsicSize
                                            if (sz.width > 0f && sz.height > 0f) {
                                                landscapeImageCache[cw.posterUrl!!] = sz.width > sz.height * 1.15f
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                // Centered Play circle overlay
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "Resume",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                // Progress bar at bottom (Crunchyroll Orange in ANIME, Netflix Red otherwise)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .background(Color.White.copy(alpha = 0.25f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(cw.progressFraction.coerceAtLeast(0.05f))
                                            .height(4.dp)
                                            .background(if (contentMode == ContentMode.ANIME) CrunchyrollOrange else NetflixRed)
                                    )
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = cw.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFEAEAEF),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        removeContinueTarget?.let { target ->
            item(key = "remove_cw_dialog") {
                AlertDialog(
                    onDismissRequest = { removeContinueTarget = null },
                    title = { Text("Remove from Continue Watching?") },
                    text = { Text(target.title, color = Color.LightGray) },
                    confirmButton = {
                        Button(
                            onClick = {
                                AsmrSound.playTap()
                                com.soratoon.app.data.WatchHistoryStore.removeContinueItem(target.id)
                                removeContinueTarget = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NetflixRed)
                        ) { Text("Remove", color = Color.White) }
                    },
                    dismissButton = {
                        TextButton(onClick = { removeContinueTarget = null }) { Text("Cancel") }
                    }
                )
            }
        }

        // Netflix-style Horizontal Carousels
        items(homeLists, key = { it.name }, contentType = { "carousel" }) { section ->
            Text(
                text = section.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 8.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(section.list, key = { "${section.name}_${it.url}_${it.name}" }, contentType = { "media_card" }) { item ->
                    NetflixMediaCard(item = item) {
                        selected?.let { p -> vm.openDetail(p, item) }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveChannelsHomeScreen(
    vm: SoratoonViewModel,
    selected: com.lagradost.cloudstream3.MainAPI?,
    homeLists: List<com.lagradost.cloudstream3.HomePageList>,
    homeLoading: Boolean,
    bootstrapping: Boolean,
    bootstrapError: String?,
    m3uModeActive: Boolean,
    m3uPlaylist: com.soratoon.app.data.M3uPlaylistResult?,
    m3uLoading: Boolean,
    m3uError: String?,
    m3uCurrentUrl: String,
    selectedCategory: String?
) {
    val categories: List<String> = if (m3uModeActive) {
        m3uPlaylist?.categories.orEmpty()
    } else {
        homeLists.map { it.name }.distinct()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (categories.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = {
                            AsmrSound.playTap()
                            vm.setSelectedLiveCategory(null)
                        },
                        label = { Text("All (${categories.size})") }
                    )
                }
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            AsmrSound.playTap()
                            vm.setSelectedLiveCategory(if (selectedCategory == cat) null else cat)
                        },
                        label = { Text(cat) }
                    )
                }
            }
        }

        if (m3uModeActive) {
            when {
                m3uLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = NetflixRed)
                            Spacer(Modifier.height(10.dp))
                            Text("Loading Live Channels...", color = Color.Gray)
                        }
                    }
                }
                m3uError != null -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(m3uError, color = Color(0xFFFF6B6B), textAlign = TextAlign.Center)
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { vm.toggleM3uMode(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = NetflixRed)
                            ) { Text("Retry") }
                        }
                    }
                }
                m3uPlaylist != null -> {
                    if (selectedCategory != null) {
                        val channels = m3uPlaylist.channelsByCategory[selectedCategory].orEmpty()
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 112.dp),
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(channels, key = { "${selectedCategory}_${it.name}" }) { ch ->
                                LiveChannelCard(name = ch.name, logoUrl = ch.logoUrl) {
                                    vm.playM3uChannel(ch)
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(m3uPlaylist.categories, key = { it }) { cat ->
                                val list = m3uPlaylist.channelsByCategory[cat].orEmpty()
                                Text(
                                    text = "$cat (${list.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(list, key = { "${cat}_${it.name}" }) { ch ->
                                        LiveChannelCard(name = ch.name, logoUrl = ch.logoUrl) {
                                            vm.playM3uChannel(ch)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when {
                selected == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            if (bootstrapping) {
                                CircularProgressIndicator(color = NetflixRed)
                                Spacer(Modifier.height(10.dp))
                                Text("Loading Live Channels...", color = Color.Gray)
                            } else {
                                Text(
                                    bootstrapError ?: "Unable to load Live plugin.",
                                    color = Color(0xFFFF6B6B),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { vm.retryBootstrap() },
                                        colors = ButtonDefaults.buttonColors(containerColor = NetflixRed)
                                    ) { Text("Retry") }
                                    OutlinedButton(onClick = { vm.toggleM3uMode(true) }) {
                                        Text("Open M3U Player")
                                    }
                                }
                            }
                        }
                    }
                }
                homeLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NetflixRed)
                    }
                }
                homeLists.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No live channels loaded.", color = Color.Gray)
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { vm.toggleM3uMode(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = NetflixRed)
                            ) { Text("Switch to Built-in M3U Player") }
                        }
                    }
                }
                selectedCategory != null -> {
                    val itemsInCat = homeLists
                        .filter { it.name == selectedCategory }
                        .flatMap { it.list }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(itemsInCat) { item ->
                            LiveChannelCard(name = item.name, logoUrl = item.posterUrl) {
                                vm.openDetail(selected, item)
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(homeLists) { section ->
                            Text(
                                text = "${section.name} (${section.list.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(section.list) { item ->
                                    LiveChannelCard(name = item.name, logoUrl = item.posterUrl) {
                                        vm.openDetail(selected, item)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveChannelCard(
    name: String,
    logoUrl: String?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(114.dp)
            .asmrClickable(scaleDown = 0.94f, onClick = onClick)
    ) {
        Card(
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF18181D)),
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (!logoUrl.isNullOrBlank()) {
                    val imgCtx = LocalContext.current
                    val req = remember(logoUrl) {
                        coil.request.ImageRequest.Builder(imgCtx)
                            .data(logoUrl)
                            .size(240, 180)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                } else {
                    Text(
                        name.take(3).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.LightGray
                    )
                }
                Surface(
                    color = NetflixRed,
                    shape = RoundedCornerShape(3.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        "LIVE",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFE5E5E5),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SearchTab(vm: SoratoonViewModel) {
    val contentMode by vm.contentMode.collectAsState()
    var query by remember(contentMode) { mutableStateOf("") }
    val results by vm.searchResults.collectAsState()
    val liveResults by vm.liveSearchResults.collectAsState()
    val m3uPlaylist by vm.m3uPlaylist.collectAsState()
    val searching by vm.searching.collectAsState()

    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(query, contentMode) {
        val q = query.trim()
        if (contentMode == ContentMode.LIVE_CHANNELS) {
            vm.search(q)
        } else if (q.length >= 3) {
            kotlinx.coroutines.delay(350)
            vm.search(q)
        } else if (q.isEmpty()) {
            vm.search("")
        }
    }
    fun triggerSearch() {
        AsmrSound.playTap()
        keyboardController?.hide()
        vm.search(query)
    }

    val placeholderText = when (contentMode) {
        ContentMode.ANIME -> "Search anime..."
        ContentMode.LIVE_CHANNELS -> "Search live channels..."
        ContentMode.EVERYTHING -> "Search movies & series..."
    }
    val accentColor = when (contentMode) {
        ContentMode.ANIME -> CrunchyrollOrange
        ContentMode.LIVE_CHANNELS -> Color(0xFF38BDF8)
        ContentMode.EVERYTHING -> NetflixRed
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(placeholderText) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { triggerSearch() },
                    onGo = { triggerSearch() },
                    onDone = { triggerSearch() }
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { triggerSearch() },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(54.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search")
            }
        }

        if (contentMode == ContentMode.LIVE_CHANNELS) {
            val channelsToShow = if (query.isBlank()) {
                m3uPlaylist?.allChannels.orEmpty()
            } else {
                liveResults
            }
            if (channelsToShow.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (query.isBlank()) "Loading live channels..." else "No channels found for \"$query\"",
                        color = Color.Gray
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(channelsToShow, key = { "${it.group}_${it.name}" }) { ch ->
                        LiveChannelCard(name = ch.name, logoUrl = ch.logoUrl) {
                            vm.playM3uChannel(ch)
                        }
                    }
                }
            }
        } else if (searching) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accentColor)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 115.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(results) { (provider, item) ->
                    NetflixMediaCard(item = item, fillWidth = true) {
                        vm.openDetail(provider, item)
                    }
                }
            }
        }
    }
}

private enum class SettingsPage { ROOT, GENERAL, PLAYER, SUBTITLES, UI, STORAGE }

@Composable
fun SettingsTab(vm: SoratoonViewModel) {
    val context = LocalContext.current
    val defaultQuality by AppSettings.defaultQuality.collectAsState()
    val resizeMode by AppSettings.resizeMode.collectAsState()
    val directPlay by AppSettings.directPlay.collectAsState()
    val asmrSound by AppSettings.asmrSound.collectAsState()
    val highVolume by AppSettings.highVolumeBoost.collectAsState()
    val dohProvider by AppSettings.dohProvider.collectAsState()

    var currentPage by remember { mutableStateOf(SettingsPage.ROOT) }
    BackHandler(enabled = currentPage != SettingsPage.ROOT) {
        AsmrSound.playTap()
        currentPage = SettingsPage.ROOT
    }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showResizeDialog by remember { mutableStateOf(false) }
    var showDohDialog by remember { mutableStateOf(false) }
    var cacheCleared by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "shashank_glow")
    val colorA by infiniteTransition.animateColor(
        initialValue = NetflixRed,
        targetValue = SoratoonPurple,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "colorA"
    )
    val colorB by infiniteTransition.animateColor(
        initialValue = Color(0xFF00D2FF),
        targetValue = NetflixRed,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "colorB"
    )

    if (currentPage != SettingsPage.ROOT) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    AsmrSound.playTap()
                    currentPage = SettingsPage.ROOT
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = when (currentPage) {
                        SettingsPage.GENERAL -> "General"
                        SettingsPage.PLAYER -> "Player"
                        SettingsPage.SUBTITLES -> "Subtitles"
                        SettingsPage.UI -> "UI & Appearance"
                        SettingsPage.STORAGE -> "Storage & Info"
                        SettingsPage.ROOT -> "Settings"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                when (currentPage) {
                    SettingsPage.GENERAL -> {
                        item {
                            SettingsToggleRow(
                                title = "Tap Sound",
                                subtitle = "Soft ASMR click & haptic feedback",
                                checked = asmrSound,
                                onCheckedChange = {
                                    AppSettings.setAsmrSound(context, it)
                                    if (it) AsmrSound.playTap()
                                }
                            )
                        }
                        item {
                            SettingsClickRow(
                                title = "Language",
                                subtitle = "English (Default)",
                                onClick = { AsmrSound.playTap() }
                            )
                        }
                    }

                    SettingsPage.PLAYER -> {
                        item {
                            SettingsClickRow(
                                title = "Preferred Quality",
                                subtitle = if (defaultQuality == "auto") "Auto (Highest)" else "${defaultQuality}p",
                                onClick = {
                                    AsmrSound.playTap()
                                    showQualityDialog = true
                                }
                            )
                        }
                        item {
                            SettingsClickRow(
                                title = "Resize Mode",
                                subtitle = when (resizeMode) {
                                    "fit" -> "Fit"
                                    "fill" -> "Stretch"
                                    else -> "Full Screen"
                                },
                                onClick = {
                                    AsmrSound.playTap()
                                    showResizeDialog = true
                                }
                            )
                        }
                        item {
                            SettingsToggleRow(
                                title = "Direct Play",
                                subtitle = "Play movies immediately on tap",
                                checked = directPlay,
                                onCheckedChange = {
                                    AsmrSound.playTap()
                                    AppSettings.setDirectPlay(context, it)
                                }
                            )
                        }
                        item {
                            SettingsToggleRow(
                                title = "High Audio Gain",
                                subtitle = "Start player at full internal volume",
                                checked = highVolume,
                                onCheckedChange = {
                                    AsmrSound.playTap()
                                    AppSettings.setHighVolumeBoost(context, it)
                                }
                            )
                        }
                    }

                    SettingsPage.SUBTITLES -> {
                        item {
                            SettingsClickRow(
                                title = "Preferred Subtitle Language",
                                subtitle = "English (Adjustable inside player)",
                                onClick = { AsmrSound.playTap() }
                            )
                        }
                    }

                    SettingsPage.UI -> {
                        item {
                            SettingsClickRow(
                                title = "Theme",
                                subtitle = "Netflix Dark",
                                onClick = { AsmrSound.playTap() }
                            )
                        }
                    }

                    SettingsPage.STORAGE -> {
                        item {
                            SettingsClickRow(
                                title = "Clear Cache",
                                subtitle = if (cacheCleared) "Cache cleared" else "Free temporary image & stream cache",
                                onClick = {
                                    AsmrSound.playTap()
                                    runCatching { context.cacheDir.deleteRecursively() }
                                    cacheCleared = true
                                }
                            )
                        }
                        item {
                            SettingsClickRow(
                                title = "Version",
                                subtitle = "SORATOON v1.0.0",
                                onClick = { AsmrSound.playTap() }
                            )
                        }
                    }

                    SettingsPage.ROOT -> Unit
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            item {
                SettingsCategoryRow(
                    icon = Icons.Default.Tune,
                    title = "General",
                    subtitle = "Language, tap sound & behavior",
                    onClick = { currentPage = SettingsPage.GENERAL }
                )
            }
            item {
                SettingsCategoryRow(
                    icon = Icons.Default.PlayCircleOutline,
                    title = "Player",
                    subtitle = "Quality, resize mode, direct play",
                    onClick = { currentPage = SettingsPage.PLAYER }
                )
            }
            item {
                SettingsCategoryRow(
                    icon = Icons.Default.Subtitles,
                    title = "Subtitles",
                    subtitle = "Subtitle preferences",
                    onClick = { currentPage = SettingsPage.SUBTITLES }
                )
            }
            item {
                SettingsCategoryRow(
                    icon = Icons.Default.Palette,
                    title = "UI",
                    subtitle = "Theme & layout",
                    onClick = { currentPage = SettingsPage.UI }
                )
            }
            item {
                SettingsCategoryRow(
                    icon = Icons.Default.Storage,
                    title = "Storage & Info",
                    subtitle = "Clear cache, app version",
                    onClick = { currentPage = SettingsPage.STORAGE }
                )
            }

            // Big Dynamic MADE BY SHASHANK Banner
            item {
                Spacer(Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(listOf(colorA.copy(alpha = 0.25f), colorB.copy(alpha = 0.25f)))
                        )
                        .padding(vertical = 26.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "MADE BY SHASHANK",
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            brush = Brush.horizontalGradient(listOf(colorA, Color.White, colorB)),
                            fontSize = 27.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.2.sp
                        )
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showDohDialog) {
        var tempSelected by remember(showDohDialog) { mutableStateOf(dohProvider) }
        AlertDialog(
            onDismissRequest = { showDohDialog = false },
            title = { Text("DNS over HTTPS", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    AppSettings.DohProvider.entries.forEach { provider ->
                        val isSelected = tempSelected == provider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AsmrSound.playTap()
                                    tempSelected = provider
                                }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Spacer(Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = provider.label,
                                color = if (isSelected) Color.White else Color(0xFFB3B3B3),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        AsmrSound.playTap()
                        AppSettings.setDohProvider(context, tempSelected)
                        showDohDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text("Ok", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    AsmrSound.playTap()
                    showDohDialog = false
                }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            title = { Text("Preferred Quality") },
            text = {
                Column {
                    listOf("1080" to "1080p", "720" to "720p", "480" to "480p", "auto" to "Auto (Highest)").forEach { (key, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AsmrSound.playTap()
                                    AppSettings.setDefaultQuality(context, key)
                                    showQualityDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                label,
                                modifier = Modifier.weight(1f),
                                color = if (defaultQuality == key) NetflixRed else Color.White,
                                fontWeight = if (defaultQuality == key) FontWeight.Bold else FontWeight.Normal
                            )
                            if (defaultQuality == key) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = NetflixRed)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) { Text("Close") }
            }
        )
    }

    if (showResizeDialog) {
        AlertDialog(
            onDismissRequest = { showResizeDialog = false },
            title = { Text("Resize Mode") },
            text = {
                Column {
                    listOf("zoom" to "Full Screen", "fit" to "Fit", "fill" to "Stretch").forEach { (key, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AsmrSound.playTap()
                                    AppSettings.setResizeMode(context, key)
                                    showResizeDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                label,
                                modifier = Modifier.weight(1f),
                                color = if (resizeMode == key) NetflixRed else Color.White,
                                fontWeight = if (resizeMode == key) FontWeight.Bold else FontWeight.Normal
                            )
                            if (resizeMode == key) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = NetflixRed)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showResizeDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsCategoryRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .asmrClickable(scaleDown = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color.Gray
        )
    }
}

@Composable
private fun SettingsClickRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .asmrClickable(scaleDown = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private val landscapeImageCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
private val CardShape = RoundedCornerShape(6.dp)
private val CardBgColor = Color(0xFF121216)
private val CardBorderColor = Color.White.copy(alpha = 0.12f)
private val CardTitleColor = Color(0xFFE5E5E5)

@Composable
fun NetflixMediaCard(
    item: SearchResponse,
    fillWidth: Boolean = false,
    onClick: () -> Unit
) {
    val isLandscape = remember(item.posterUrl) {
        item.posterUrl?.let { landscapeImageCache[it] } ?: false
    }
    Column(
        modifier = Modifier
            .then(
                if (fillWidth) Modifier.fillMaxWidth()
                else Modifier.width(if (isLandscape) 204.dp else 120.dp)
            )
            .asmrClickable(scaleDown = 0.94f, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (isLandscape) 16f / 9f else 2f / 3f)
                .clip(CardShape)
                .background(CardBgColor)
                .border(0.5.dp, CardBorderColor, CardShape)
        ) {
            if (!item.posterUrl.isNullOrBlank()) {
                val imgCtx = LocalContext.current
                val cardReq = remember(item.posterUrl, isLandscape) {
                    coil.request.ImageRequest.Builder(imgCtx)
                        .data(item.posterUrl)
                        .size(if (isLandscape) 360 else 240, if (isLandscape) 202 else 360)
                        .precision(coil.size.Precision.INEXACT)
                        .allowRgb565(true)
                        .crossfade(false)
                        .allowHardware(true)
                        .build()
                }
                AsyncImage(
                    model = cardReq,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state ->
                        val sz = state.painter.intrinsicSize
                        if (sz.width > 0f && sz.height > 0f) {
                            landscapeImageCache[item.posterUrl!!] = sz.width > sz.height * 1.15f
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        item.name.take(2).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.Gray
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = CardTitleColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FullScreenDetailOverlay(
    state: DetailState,
    onDismiss: () -> Unit,
    onWatch: (data: String, title: String) -> Unit,
    onDownload: (data: String, title: String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Black
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NetflixRed)
                    }
                }
                state.error != null -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(state.error, color = Color(0xFFFF6B6B), textAlign = TextAlign.Center)
                    }
                }
                state.response == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No details returned by provider.", color = Color.Gray)
                    }
                }
                else -> {
                    val resp: LoadResponse = state.response
                    val episodes: List<Episode> = when (resp) {
                        is TvSeriesLoadResponse -> resp.episodes
                        is AnimeLoadResponse -> resp.episodes.values.flatten()
                        else -> emptyList()
                    }
                    val seasons = remember(episodes) {
                        episodes.map { it.season ?: 1 }.distinct().sorted()
                    }
                    var selectedSeason by remember(seasons) {
                        mutableIntStateOf(seasons.firstOrNull() ?: 1)
                    }
                    val seasonEpisodes = remember(episodes, selectedSeason) {
                        episodes.filter { (it.season ?: 1) == selectedSeason }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp)
                    ) {
                        // Netflix-style full-bleed Hero Backdrop
                        item {
                            var detailLandscape by remember(resp.posterUrl) {
                                mutableStateOf(resp.posterUrl?.let { landscapeImageCache[it] } ?: false)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (detailLandscape) Modifier.aspectRatio(16f / 9f) else Modifier.height(310.dp))
                            ) {
                                if (!resp.posterUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = resp.posterUrl,
                                        contentDescription = resp.name,
                                        contentScale = ContentScale.Crop,
                                        onSuccess = { state ->
                                            val sz = state.painter.intrinsicSize
                                            if (sz.width > 0f && sz.height > 0f) {
                                                val land = sz.width > sz.height * 1.15f
                                                landscapeImageCache[resp.posterUrl!!] = land
                                                if (detailLandscape != land) detailLandscape = land
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFF0A0A0D))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFF181818))
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.45f),
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.80f),
                                                    Color.Black
                                                )
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = resp.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (resp is MovieLoadResponse || resp is LiveStreamLoadResponse) {
                            val playData = when (resp) {
                                is MovieLoadResponse -> resp.dataUrl
                                is LiveStreamLoadResponse -> resp.dataUrl
                                else -> resp.url
                            }
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onWatch(playData, resp.name) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color.Black
                                        ),
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Play", fontWeight = FontWeight.Bold, color = Color.Black)
                                    }
                                    Button(
                                        onClick = { onDownload(playData, resp.name) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NetflixButtonGray,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = Color.White)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Download", fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        } else if (episodes.isEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onWatch(resp.url, resp.name) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color.Black
                                        ),
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Play", fontWeight = FontWeight.Bold, color = Color.Black)
                                    }
                                    Button(
                                        onClick = { onDownload(resp.url, resp.name) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NetflixButtonGray,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = Color.White)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Download", fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }

                        resp.plot?.takeIf { it.isNotBlank() }?.let { plot ->
                            item {
                                Text(
                                    plot,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFB3B3B3),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        }

                        if (episodes.isNotEmpty()) {
                            item {
                                Text(
                                    if (seasons.size > 1) {
                                        "Season $selectedSeason (${seasonEpisodes.size} Episodes)"
                                    } else {
                                        "Episodes (${seasonEpisodes.size})"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                            if (seasons.size > 1) {
                                item {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(seasons, key = { it }) { seasonNum ->
                                            FilterChip(
                                                selected = selectedSeason == seasonNum,
                                                onClick = {
                                                    AsmrSound.playTap()
                                                    selectedSeason = seasonNum
                                                },
                                                label = { Text("Season $seasonNum") }
                                            )
                                        }
                                    }
                                }
                            }
                            items(seasonEpisodes, key = { "${it.season}_${it.episode}_${it.data}" }) { ep ->
                                val epLabel = buildString {
                                    ep.season?.let { append("S${it} ") }
                                    ep.episode?.let { append("E${it} ") }
                                    append(ep.name ?: "Episode")
                                }
                                val fullTitle = "${resp.name} - $epLabel"
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color(0xFF161618),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                        .asmrClickable { onWatch(ep.data, fullTitle) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            epLabel,
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { onDownload(ep.data, fullTitle) }) {
                                            Icon(
                                                Icons.Default.Download,
                                                contentDescription = "Download $epLabel",
                                                tint = Color(0xFFB3B3B3)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating Netflix circular back button
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .size(40.dp)
                    .background(Color.Black.copy(alpha = 0.65f), CircleShape)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun ExtractingOverlayDialog(
    state: ExtractState,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            if (state.loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = NetflixRed, modifier = Modifier.size(28.dp))
                    Text("Loading stream...")
                }
            } else {
                Text(state.error ?: "Unable to load stream.", color = Color(0xFFFF6B6B))
            }
        },
        confirmButton = {
            if (!state.loading) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
fun DownloadQualityPickerDialog(
    state: DownloadPickerState,
    onSelect: (com.soratoon.app.ui.StreamOption) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Choose Download Quality", fontWeight = FontWeight.Bold)
                Text(
                    state.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            when {
                state.loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(color = NetflixRed, modifier = Modifier.size(26.dp))
                        Text("Fetching available qualities...")
                    }
                }
                state.error != null -> {
                    Text(state.error, color = Color(0xFFFF6B6B))
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(state.options) { option ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, NetflixRed.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .asmrClickable { onSelect(option) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = null,
                                        tint = NetflixRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = option.label,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "8x Fast",
                                        fontSize = 11.sp,
                                        color = Color(0xFF6BCB77),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun DownloadsTab(vm: SoratoonViewModel) {
    val downloads by vm.downloads.collectAsState()

    if (downloads.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    Icons.Default.Download,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "No Downloads Yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Open any movie or episode and tap Download to save it offline at full speed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(downloads, key = { it.id }) { item ->
            val isRunning = item.status == com.soratoon.app.data.DownloadStatus.DOWNLOADING ||
                item.status == com.soratoon.app.data.DownloadStatus.QUEUED
            val isDone = item.status == com.soratoon.app.data.DownloadStatus.COMPLETED

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isDone) Modifier.asmrClickable { vm.playOfflineDownload(item) }
                        else Modifier
                    )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!item.posterUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.posterUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(64.dp)
                                .height(90.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = NetflixRed.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = item.qualityLabel,
                                    color = NetflixRed,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = when (item.status) {
                                    com.soratoon.app.data.DownloadStatus.QUEUED -> "Queued..."
                                    com.soratoon.app.data.DownloadStatus.DOWNLOADING -> {
                                        val speed = com.soratoon.app.data.SoratoonDownloadManager.formatSpeed(item.speedBytesPerSec)
                                        val dl = com.soratoon.app.data.SoratoonDownloadManager.formatBytes(item.downloadedBytes)
                                        val total = if (item.totalBytes > 0L) {
                                            " / ${com.soratoon.app.data.SoratoonDownloadManager.formatBytes(item.totalBytes)}"
                                        } else ""
                                        val pct = (item.progress * 100f).toInt().coerceIn(0, 100)
                                        "$dl$total ($pct%) • $speed"
                                    }
                                    com.soratoon.app.data.DownloadStatus.COMPLETED ->
                                        com.soratoon.app.data.SoratoonDownloadManager.formatBytes(item.totalBytes) + " • Offline Ready"
                                    com.soratoon.app.data.DownloadStatus.FAILED -> item.error ?: "Failed"
                                    com.soratoon.app.data.DownloadStatus.CANCELLED -> "Stopped"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.status == com.soratoon.app.data.DownloadStatus.FAILED) Color(0xFFFF6B6B) else Color(0xFFB3B3B3)
                            )
                        }

                        if (isRunning) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { item.progress },
                                color = NetflixRed,
                                trackColor = Color.White.copy(alpha = 0.15f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }

                    if (isRunning) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NetflixRed.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, NetflixRed),
                            modifier = Modifier.asmrClickable { vm.cancelDownload(item.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Stop,
                                    contentDescription = "Stop",
                                    tint = NetflixRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Stop",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        if (isDone) {
                            IconButton(onClick = {
                                AsmrSound.playTap()
                                vm.playOfflineDownload(item)
                            }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Play Offline", tint = NetflixRed)
                            }
                        }
                        IconButton(onClick = {
                            AsmrSound.playTap()
                            vm.deleteDownload(item.id)
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}
