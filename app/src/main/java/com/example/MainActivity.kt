package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.MediaType
import com.example.ui.navigation.EdenRoute
import com.example.ui.screens.AddM3uDialog
import com.example.ui.screens.AddXtreamDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.MovieDetailScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SeriesDetailScreen
import com.example.ui.screens.SeriesScreen
import com.example.ui.theme.EdenIptvTheme
import com.example.ui.viewmodel.DetailViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PlayerViewModel

private data class NavTabItem(
    val label: String,
    val route: EdenRoute,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as EdenIptvApp).container

        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(appContainer.repository, appContainer.preferencesManager)
            )
            val detailViewModel: DetailViewModel = viewModel(
                factory = DetailViewModel.Factory(appContainer.repository)
            )
            val playerViewModel: PlayerViewModel = viewModel(
                factory = PlayerViewModel.Factory(
                    appContainer.repository,
                    appContainer.preferencesManager,
                    appContainer.playerManager
                )
            )

            val settings by mainViewModel.settings.collectAsStateWithLifecycle()

            EdenIptvTheme(darkTheme = settings.darkTheme) {
                EdenAppRoot(
                    mainViewModel = mainViewModel,
                    detailViewModel = detailViewModel,
                    playerViewModel = playerViewModel
                )
            }
        }
    }
}

@Composable
private fun EdenAppRoot(
    mainViewModel: MainViewModel,
    detailViewModel: DetailViewModel,
    playerViewModel: PlayerViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val playlists by mainViewModel.playlists.collectAsStateWithLifecycle()
    val activePlaylist by mainViewModel.activePlaylist.collectAsStateWithLifecycle()
    val syncProgress by mainViewModel.syncProgress.collectAsStateWithLifecycle()
    val statusBanner by mainViewModel.statusBanner.collectAsStateWithLifecycle()
    val dialogError by mainViewModel.dialogError.collectAsStateWithLifecycle()

    val liveCategories by mainViewModel.liveCategories.collectAsStateWithLifecycle()
    val liveChannels by mainViewModel.liveChannels.collectAsStateWithLifecycle()
    val liveFilter by mainViewModel.liveFilter.collectAsStateWithLifecycle()
    val epgByChannel by mainViewModel.epgByChannel.collectAsStateWithLifecycle()

    val vodCategories by mainViewModel.vodCategories.collectAsStateWithLifecycle()
    val vodChannels by mainViewModel.vodChannels.collectAsStateWithLifecycle()
    val vodFilter by mainViewModel.vodFilter.collectAsStateWithLifecycle()

    val seriesCategories by mainViewModel.seriesCategories.collectAsStateWithLifecycle()
    val seriesChannels by mainViewModel.seriesChannels.collectAsStateWithLifecycle()
    val seriesFilter by mainViewModel.seriesFilter.collectAsStateWithLifecycle()

    val favorites by mainViewModel.favoriteChannels.collectAsStateWithLifecycle()
    val recentlyWatched by mainViewModel.recentlyWatched.collectAsStateWithLifecycle()

    var showAddXtreamDialog by remember { mutableStateOf(false) }
    var showAddM3uDialog by remember { mutableStateOf(false) }
    var m3uInitialTab by remember { mutableIntStateOf(0) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearStatusBanner()
        }
    }

    val isFullScreenPlayer = currentDest?.hasRoute<EdenRoute.Player>() == true
    val isDetailScreen = currentDest?.hasRoute<EdenRoute.MovieDetail>() == true ||
        currentDest?.hasRoute<EdenRoute.SeriesDetail>() == true
    val isFullScreenPortal = activePlaylist == null && currentDest?.hasRoute<EdenRoute.Home>() == true
    val showChrome = !isFullScreenPlayer && !isDetailScreen && !isFullScreenPortal

    val navTabs = remember {
        listOf(
            NavTabItem("Home", EdenRoute.Home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavTabItem("Live", EdenRoute.LiveTv, Icons.Filled.LiveTv, Icons.Outlined.LiveTv, "nav_live"),
            NavTabItem("Movies", EdenRoute.Movies, Icons.Filled.Movie, Icons.Outlined.Movie, "nav_movies"),
            NavTabItem("Series", EdenRoute.Series, Icons.Filled.Tv, Icons.Outlined.Tv, "nav_series"),
            NavTabItem("Sources", EdenRoute.Playlists, Icons.AutoMirrored.Filled.PlaylistPlay, Icons.AutoMirrored.Outlined.PlaylistPlay, "nav_playlists")
        )
    }

    val openTab: (EdenRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(EdenRoute.Home) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val launchChannel: (com.example.data.local.ChannelEntity) -> Unit = { ch ->
        when (ch.mediaType) {
            MediaType.LIVE -> {
                navController.navigate(
                    EdenRoute.Player(
                        title = ch.name,
                        streamUrl = ch.streamUrl,
                        logoUrl = ch.logoUrl,
                        channelId = ch.id,
                        isLive = true,
                        startPositionMs = 0L,
                        userAgent = ch.userAgent,
                        referrer = ch.referrer,
                        epgChannelId = ch.epgChannelId,
                        playlistId = ch.playlistId
                    )
                )
            }
            MediaType.VOD -> navController.navigate(EdenRoute.MovieDetail(ch.id))
            MediaType.SERIES -> navController.navigate(EdenRoute.SeriesDetail(ch.id))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = if (isFullScreenPlayer || isFullScreenPortal) WindowInsets(0, 0, 0, 0) else WindowInsets.statusBars,
            bottomBar = {
                if (showChrome && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { openTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { openTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = EdenRoute.Home,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<EdenRoute.Home> {
                        HomeScreen(
                            activePlaylist = activePlaylist,
                            playlists = playlists,
                            settings = settings,
                            recentlyWatched = recentlyWatched,
                            favorites = favorites,
                            syncProgress = syncProgress,
                            dialogError = dialogError,
                            onClearError = mainViewModel::clearDialogError,
                            onConnectXtream = { name, url, user, pass, fmt ->
                                mainViewModel.addXtreamPlaylist(name, url, user, pass, fmt)
                            },
                            onConnectM3uUrl = { name, url, epg ->
                                mainViewModel.addM3uUrlPlaylist(name, url, epg)
                            },
                            onActivatePlaylist = mainViewModel::activatePlaylist,
                            onNavigateToFavorites = {
                                mainViewModel.updateLiveCategory("", true)
                                openTab(EdenRoute.LiveTv)
                            },
                            onNavigateToLive = {
                                mainViewModel.updateLiveCategory("", false)
                                openTab(EdenRoute.LiveTv)
                            },
                            onNavigateToMovies = { openTab(EdenRoute.Movies) },
                            onNavigateToSeries = { openTab(EdenRoute.Series) },
                            onNavigateToPlaylists = { openTab(EdenRoute.Playlists) },
                            onOpenAddXtreamDialog = {
                                mainViewModel.clearDialogError()
                                showAddXtreamDialog = true
                            },
                            onOpenAddM3uDialog = {
                                mainViewModel.clearDialogError()
                                m3uInitialTab = 0
                                showAddM3uDialog = true
                            },
                            onRefreshPlaylist = { mainViewModel.refreshPlaylist(it) },
                            onToggleDarkTheme = mainViewModel::setDarkTheme,
                            onSelectXtreamFormat = mainViewModel::setPreferredXtreamOutput,
                            onSelectBufferPreset = mainViewModel::setBufferPreset,
                            onChannelClick = launchChannel
                        )
                    }

                    composable<EdenRoute.LiveTv> {
                        LiveTvScreen(
                            activePlaylist = activePlaylist,
                            playlists = playlists,
                            categories = liveCategories,
                            channels = liveChannels,
                            filterState = liveFilter,
                            epgByChannel = epgByChannel,
                            syncProgress = syncProgress,
                            defaultOutputFormat = settings.preferredXtreamOutput,
                            dialogError = dialogError,
                            onClearError = mainViewModel::clearDialogError,
                            onConnectXtream = { name, url, user, pass, fmt ->
                                mainViewModel.addXtreamPlaylist(name, url, user, pass, fmt)
                            },
                            onConnectM3uUrl = { name, url, epg ->
                                mainViewModel.addM3uUrlPlaylist(name, url, epg)
                            },
                            onActivatePlaylist = mainViewModel::activatePlaylist,
                            onSearchChange = mainViewModel::updateLiveSearch,
                            onSelectAll = { mainViewModel.updateLiveCategory("", false) },
                            onSelectFavorites = { mainViewModel.updateLiveCategory("", true) },
                            onSelectCategory = { mainViewModel.updateLiveCategory(it, false) },
                            onChannelClick = launchChannel,
                            onToggleFavorite = mainViewModel::toggleFavorite,
                            onSyncEpg = mainViewModel::syncXmltvEpg
                        )
                    }

                    composable<EdenRoute.Movies> {
                        MoviesScreen(
                            activePlaylist = activePlaylist,
                            playlists = playlists,
                            categories = vodCategories,
                            movies = vodChannels,
                            filterState = vodFilter,
                            syncProgress = syncProgress,
                            defaultOutputFormat = settings.preferredXtreamOutput,
                            dialogError = dialogError,
                            onClearError = mainViewModel::clearDialogError,
                            onConnectXtream = { name, url, user, pass, fmt ->
                                mainViewModel.addXtreamPlaylist(name, url, user, pass, fmt)
                            },
                            onConnectM3uUrl = { name, url, epg ->
                                mainViewModel.addM3uUrlPlaylist(name, url, epg)
                            },
                            onActivatePlaylist = mainViewModel::activatePlaylist,
                            onSearchChange = mainViewModel::updateVodSearch,
                            onSortChange = mainViewModel::updateVodSort,
                            onSelectAll = { mainViewModel.updateVodCategory("", false) },
                            onSelectFavorites = { mainViewModel.updateVodCategory("", true) },
                            onSelectCategory = { mainViewModel.updateVodCategory(it, false) },
                            onMovieClick = launchChannel,
                            onToggleFavorite = mainViewModel::toggleFavorite
                        )
                    }

                    composable<EdenRoute.Series> {
                        SeriesScreen(
                            activePlaylist = activePlaylist,
                            playlists = playlists,
                            categories = seriesCategories,
                            seriesList = seriesChannels,
                            filterState = seriesFilter,
                            syncProgress = syncProgress,
                            defaultOutputFormat = settings.preferredXtreamOutput,
                            dialogError = dialogError,
                            onClearError = mainViewModel::clearDialogError,
                            onConnectXtream = { name, url, user, pass, fmt ->
                                mainViewModel.addXtreamPlaylist(name, url, user, pass, fmt)
                            },
                            onConnectM3uUrl = { name, url, epg ->
                                mainViewModel.addM3uUrlPlaylist(name, url, epg)
                            },
                            onActivatePlaylist = mainViewModel::activatePlaylist,
                            onSearchChange = mainViewModel::updateSeriesSearch,
                            onSortChange = mainViewModel::updateSeriesSort,
                            onSelectAll = { mainViewModel.updateSeriesCategory("", false) },
                            onSelectFavorites = { mainViewModel.updateSeriesCategory("", true) },
                            onSelectCategory = { mainViewModel.updateSeriesCategory(it, false) },
                            onSeriesClick = launchChannel,
                            onToggleFavorite = mainViewModel::toggleFavorite
                        )
                    }

                    composable<EdenRoute.Playlists> {
                        PlaylistsScreen(
                            playlists = playlists,
                            settings = settings,
                            syncProgress = syncProgress,
                            onActivatePlaylist = mainViewModel::activatePlaylist,
                            onRefreshPlaylist = mainViewModel::refreshPlaylist,
                            onSyncEpg = mainViewModel::syncXmltvEpg,
                            onDeletePlaylist = mainViewModel::deletePlaylist,
                            onOpenAddXtream = { mainViewModel.clearDialogError(); showAddXtreamDialog = true },
                            onOpenAddM3uUrl = { mainViewModel.clearDialogError(); m3uInitialTab = 0; showAddM3uDialog = true },
                            onToggleDarkTheme = mainViewModel::setDarkTheme,
                            onSelectXtreamFormat = mainViewModel::setPreferredXtreamOutput,
                            onSelectBufferPreset = mainViewModel::setBufferPreset,
                            onUpdateUserAgent = mainViewModel::setDefaultUserAgent
                        )
                    }

                    composable<EdenRoute.MovieDetail> { entry ->
                        val args = entry.toRoute<EdenRoute.MovieDetail>()
                        MovieDetailScreen(
                            channelId = args.channelId,
                            detailViewModel = detailViewModel,
                            onBack = { navController.popBackStack() },
                            onPlayMovie = { ch, startMs ->
                                navController.navigate(
                                    EdenRoute.Player(
                                        title = ch.name,
                                        streamUrl = ch.streamUrl,
                                        logoUrl = ch.logoUrl,
                                        channelId = ch.id,
                                        isLive = false,
                                        startPositionMs = startMs,
                                        userAgent = ch.userAgent,
                                        referrer = ch.referrer,
                                        playlistId = ch.playlistId
                                    )
                                )
                            }
                        )
                    }

                    composable<EdenRoute.SeriesDetail> { entry ->
                        val args = entry.toRoute<EdenRoute.SeriesDetail>()
                        SeriesDetailScreen(
                            channelId = args.channelId,
                            detailViewModel = detailViewModel,
                            onBack = { navController.popBackStack() },
                            onPlayEpisode = { title, url, logo, chId, ua, ref ->
                                navController.navigate(
                                    EdenRoute.Player(
                                        title = title,
                                        streamUrl = url,
                                        logoUrl = logo,
                                        channelId = chId,
                                        isLive = false,
                                        startPositionMs = 0L,
                                        userAgent = ua,
                                        referrer = ref
                                    )
                                )
                            }
                        )
                    }

                    composable<EdenRoute.Player> { entry ->
                        val args = entry.toRoute<EdenRoute.Player>()
                        PlayerScreen(
                            route = args,
                            playerViewModel = playerViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    if (showAddXtreamDialog) {
        AddXtreamDialog(
            defaultOutputFormat = settings.preferredXtreamOutput,
            syncProgress = syncProgress,
            errorMessage = dialogError,
            onClearError = mainViewModel::clearDialogError,
            onDismiss = { showAddXtreamDialog = false; mainViewModel.clearDialogError() },
            onSubmit = { name, url, user, pass, format ->
                mainViewModel.addXtreamPlaylist(name, url, user, pass, format) { success ->
                    if (success) showAddXtreamDialog = false
                }
            }
        )
    }

    if (showAddM3uDialog) {
        AddM3uDialog(
            initialTab = m3uInitialTab,
            syncProgress = syncProgress,
            errorMessage = dialogError,
            onClearError = mainViewModel::clearDialogError,
            onDismiss = { showAddM3uDialog = false; mainViewModel.clearDialogError() },
            onSubmitUrl = { name, url, epg ->
                mainViewModel.addM3uUrlPlaylist(name, url, epg) { success ->
                    if (success) showAddM3uDialog = false
                }
            },
            onSubmitText = { name, rawText, epg ->
                mainViewModel.addM3uTextPlaylist(name, rawText, epg) { success ->
                    if (success) showAddM3uDialog = false
                }
            }
        )
    }
}
