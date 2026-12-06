package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.UserSettings
import com.example.data.local.BufferPreset
import com.example.data.local.ChannelEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.repository.SyncProgress
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.EmptyPlaylistOnboarding
import com.example.ui.components.SyncProgressBanner
import com.example.ui.theme.EdenCrimson
import com.example.ui.theme.EdenCrimsonBright
import com.example.ui.theme.EdenCrimsonDeep
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    activePlaylist: PlaylistEntity?,
    playlists: List<PlaylistEntity>,
    settings: UserSettings,
    recentlyWatched: List<ChannelEntity>,
    favorites: List<ChannelEntity>,
    syncProgress: SyncProgress,
    dialogError: String?,
    onClearError: () -> Unit,
    onConnectXtream: (name: String, serverUrl: String, username: String, password: String, format: String) -> Unit,
    onConnectM3uUrl: (name: String, m3uUrl: String, epgUrl: String) -> Unit,
    onActivatePlaylist: (Long) -> Unit,
    onNavigateToFavorites: () -> Unit,
    onNavigateToLive: () -> Unit,
    onNavigateToMovies: () -> Unit,
    onNavigateToSeries: () -> Unit,
    onNavigateToPlaylists: () -> Unit,
    onOpenAddXtreamDialog: () -> Unit,
    onOpenAddM3uDialog: () -> Unit,
    onRefreshPlaylist: (Long) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectXtreamFormat: (String) -> Unit,
    onSelectBufferPreset: (BufferPreset) -> Unit,
    onChannelClick: (ChannelEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (activePlaylist == null) {
        EmptyPlaylistOnboarding(
            defaultOutputFormat = settings.preferredXtreamOutput,
            syncProgress = syncProgress,
            errorMessage = dialogError,
            onClearError = onClearError,
            onConnectXtream = onConnectXtream,
            onConnectM3uUrl = onConnectM3uUrl,
            playlists = playlists,
            onActivatePlaylist = onActivatePlaylist,
            modifier = modifier
        )
        return
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var showReplayModal by remember { mutableStateOf(false) }
    var showAccountModal by remember { mutableStateOf(false) }
    var showChangeServerModal by remember { mutableStateOf(false) }
    var showThemeModal by remember { mutableStateOf(false) }

    val tvBackdropBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF060709),
                Color(0xFF151820),
                Color(0xFF0A0B0F)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tvBackdropBrush)
    ) {
        // Subtle cinema top-center radial glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            EdenCrimson.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        radius = 950f
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            // 1. IBO-style Top Bar (Brand + Date/Time Card + Expiry + Refresh/Search Orbs)
            item {
                IboTopBar(
                    nowMs = nowMs,
                    activePlaylist = activePlaylist,
                    onRefreshClick = {
                        if (activePlaylist != null) {
                            onRefreshPlaylist(activePlaylist.id)
                        } else {
                            onOpenAddXtreamDialog()
                        }
                    },
                    onSearchClick = {
                        if (activePlaylist != null) {
                            onNavigateToLive()
                        } else {
                            onOpenAddXtreamDialog()
                        }
                    }
                )
            }

            item {
                SyncProgressBanner(syncProgress = syncProgress)
            }

            // 2. Main Centerpiece: 5 Glossy Circular Orbs (Live Favorites, Live TV, Movies, Series, Replay)
            item {
                Spacer(modifier = Modifier.height(10.dp))
                IboOrbHubRow(
                    activePlaylist = activePlaylist,
                    favoritesCount = favorites.size,
                    recentCount = recentlyWatched.size,
                    onFavoritesClick = onNavigateToFavorites,
                    onLiveTvClick = onNavigateToLive,
                    onMoviesClick = onNavigateToMovies,
                    onSeriesClick = onNavigateToSeries,
                    onReplayClick = { showReplayModal = true }
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // 3. Continue Watching / Live Favorites Strips
            if (recentlyWatched.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Continue Watching",
                        actionLabel = "Replay",
                        onAction = { showReplayModal = true }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentlyWatched, key = { "recent_${it.id}" }) { item ->
                            CompactMediaTile(
                                channel = item,
                                onClick = { onChannelClick(item) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (favorites.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Live Favorites",
                        actionLabel = "See All",
                        onAction = onNavigateToFavorites
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(favorites, key = { "fav_${it.id}" }) { item ->
                            CompactMediaTile(
                                channel = item,
                                onClick = { onChannelClick(item) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 4. IBO Bottom Dock: Connection Info Box + 4 Red-Badged Control Pills
            item {
                IboBottomDock(
                    activePlaylist = activePlaylist,
                    onChannelTheme = { showThemeModal = true },
                    onChangeServer = {
                        if (playlists.isEmpty()) {
                            onOpenAddXtreamDialog()
                        } else {
                            showChangeServerModal = true
                        }
                    },
                    onUserAccount = {
                        if (activePlaylist == null) {
                            onOpenAddXtreamDialog()
                        } else {
                            showAccountModal = true
                        }
                    },
                    onSettings = onNavigateToPlaylists
                )
            }
        }
    }

    if (showReplayModal) {
        ReplayDialog(
            recentlyWatched = recentlyWatched,
            onDismiss = { showReplayModal = false },
            onSelectChannel = { ch ->
                showReplayModal = false
                onChannelClick(ch)
            }
        )
    }

    if (showAccountModal && activePlaylist != null) {
        UserAccountDialog(
            playlist = activePlaylist,
            onDismiss = { showAccountModal = false },
            onRefresh = {
                showAccountModal = false
                onRefreshPlaylist(activePlaylist.id)
            },
            onSwitchServer = {
                showAccountModal = false
                onOpenAddXtreamDialog()
            }
        )
    }

    if (showChangeServerModal) {
        ChangeServerDialog(
            playlists = playlists,
            onDismiss = { showChangeServerModal = false },
            onSelectPlaylist = { id ->
                showChangeServerModal = false
                onActivatePlaylist(id)
            },
            onAddXtream = {
                showChangeServerModal = false
                onOpenAddXtreamDialog()
            },
            onAddM3u = {
                showChangeServerModal = false
                onOpenAddM3uDialog()
            }
        )
    }

    if (showThemeModal) {
        ChannelThemeDialog(
            settings = settings,
            onDismiss = { showThemeModal = false },
            onToggleDarkTheme = onToggleDarkTheme,
            onSelectXtreamFormat = onSelectXtreamFormat,
            onSelectBufferPreset = onSelectBufferPreset
        )
    }
}

@Composable
private fun IboTopBar(
    nowMs: Long,
    activePlaylist: PlaylistEntity?,
    onRefreshClick: () -> Unit,
    onSearchClick: () -> Unit
) {
    val dateText = remember(nowMs) {
        SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(Date(nowMs))
    }
    val timeText = remember(nowMs) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(nowMs))
    }
    val expiryText = remember(activePlaylist) {
        when {
            activePlaylist == null -> "Not Connected"
            activePlaylist.expirationTimestampSec != null ->
                SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                    .format(Date(activePlaylist.expirationTimestampSec * 1000L))
            activePlaylist.type == PlaylistType.XTREAM -> "Unlimited"
            else -> "Active M3U"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Crimson Badge + EDEN TV
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(listOf(EdenCrimsonBright, EdenCrimsonDeep))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = "EDEN IPTV Logo",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column {
                    Text(
                        text = "EDEN TV",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = activePlaylist?.name ?: "Xtream & M3U Portal",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activePlaylist != null) EdenCrimsonBright else Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right Circular Glossy Refresh & Search Orbs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TopBarGlossyIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Refresh Playlist",
                    onClick = onRefreshClick,
                    testTag = "home_refresh_btn"
                )
                TopBarGlossyIconButton(
                    icon = Icons.Default.Search,
                    contentDescription = "Search Channels",
                    onClick = onSearchClick,
                    testTag = "home_search_btn"
                )
            }
        }

        // Glass Date/Time + Playlist Expiry Strip (matching the IBO TV screenshot header card)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.weight(1.25f),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF14161D).copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Surface(
                        color = if (activePlaylist != null) EdenCrimson.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (activePlaylist != null) "ONLINE" else "SIGN IN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (activePlaylist != null) EdenCrimsonBright else Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "Playlist expires",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.62f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = expiryText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (activePlaylist == null) EdenCrimsonBright else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TopBarGlossyIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .testTag(testTag),
        shape = CircleShape,
        color = Color(0xFF1C1F28),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun IboOrbHubRow(
    activePlaylist: PlaylistEntity?,
    favoritesCount: Int,
    recentCount: Int,
    onFavoritesClick: () -> Unit,
    onLiveTvClick: () -> Unit,
    onMoviesClick: () -> Unit,
    onSeriesClick: () -> Unit,
    onReplayClick: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        val isWide = maxWidth >= 540.dp
        val orbSize = if (isWide) 96.dp else 82.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                IboMenuOrb(
                    label = "Live Favorites",
                    count = if (activePlaylist != null && favoritesCount > 0) favoritesCount else null,
                    icon = Icons.Filled.Star,
                    highlighted = true,
                    orbSize = orbSize,
                    onClick = onFavoritesClick,
                    testTag = "orb_favorites"
                )
                IboMenuOrb(
                    label = "Live TV",
                    count = activePlaylist?.totalChannels,
                    icon = Icons.Default.Tv,
                    highlighted = false,
                    orbSize = orbSize,
                    onClick = onLiveTvClick,
                    testTag = "home_live_card"
                )
                IboMenuOrb(
                    label = "Movies",
                    count = activePlaylist?.totalMovies,
                    icon = Icons.Default.Movie,
                    highlighted = false,
                    orbSize = orbSize,
                    onClick = onMoviesClick,
                    testTag = "home_movies_card"
                )
                IboMenuOrb(
                    label = "Series",
                    count = activePlaylist?.totalSeries,
                    icon = Icons.Default.Theaters,
                    highlighted = false,
                    orbSize = orbSize,
                    onClick = onSeriesClick,
                    testTag = "home_series_card"
                )
                IboMenuOrb(
                    label = "Replay",
                    count = if (recentCount > 0) recentCount else null,
                    icon = Icons.Default.Replay,
                    highlighted = false,
                    orbSize = orbSize,
                    onClick = onReplayClick,
                    testTag = "orb_replay"
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IboMenuOrb(
                        label = "Live Favorites",
                        count = if (activePlaylist != null && favoritesCount > 0) favoritesCount else null,
                        icon = Icons.Filled.Star,
                        highlighted = true,
                        orbSize = orbSize,
                        onClick = onFavoritesClick,
                        testTag = "orb_favorites"
                    )
                    IboMenuOrb(
                        label = "Live TV",
                        count = activePlaylist?.totalChannels,
                        icon = Icons.Default.Tv,
                        highlighted = false,
                        orbSize = orbSize,
                        onClick = onLiveTvClick,
                        testTag = "home_live_card"
                    )
                    IboMenuOrb(
                        label = "Movies",
                        count = activePlaylist?.totalMovies,
                        icon = Icons.Default.Movie,
                        highlighted = false,
                        orbSize = orbSize,
                        onClick = onMoviesClick,
                        testTag = "home_movies_card"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally)
                ) {
                    IboMenuOrb(
                        label = "Series",
                        count = activePlaylist?.totalSeries,
                        icon = Icons.Default.Theaters,
                        highlighted = false,
                        orbSize = orbSize,
                        onClick = onSeriesClick,
                        testTag = "home_series_card"
                    )
                    IboMenuOrb(
                        label = "Replay",
                        count = if (recentCount > 0) recentCount else null,
                        icon = Icons.Default.Replay,
                        highlighted = false,
                        orbSize = orbSize,
                        onClick = onReplayClick,
                        testTag = "orb_replay"
                    )
                }
            }
        }
    }
}

@Composable
private fun IboMenuOrb(
    label: String,
    count: Int?,
    icon: ImageVector,
    highlighted: Boolean,
    orbSize: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    val sphereBrush = if (highlighted) {
        Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF4B56),
                EdenCrimson,
                Color(0xFF5A040C)
            )
        )
    } else {
        Brush.radialGradient(
            colors = listOf(
                Color(0xFF424754),
                Color(0xFF21242D),
                Color(0xFF0E1015)
            )
        )
    }

    val ringColor = if (highlighted) EdenCrimsonBright.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(orbSize + 18.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .size(orbSize)
                    .shadow(
                        elevation = if (highlighted) 14.dp else 8.dp,
                        shape = CircleShape,
                        ambientColor = if (highlighted) EdenCrimson else Color.Black,
                        spotColor = if (highlighted) EdenCrimson else Color.Black
                    )
                    .clip(CircleShape)
                    .background(sphereBrush)
                    .border(1.5.dp, ringColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(orbSize * 0.42f)
                )
            }

            if (count != null && count > 0) {
                Surface(
                    color = if (highlighted) Color(0xFF14161D) else EdenCrimson,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            color = if (highlighted) EdenCrimsonBright else Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IboBottomDock(
    activePlaylist: PlaylistEntity?,
    onChannelTheme: () -> Unit,
    onChangeServer: () -> Unit,
    onUserAccount: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Connection / Portal Info Box (real server/playlist details)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF101218).copy(alpha = 0.92f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val hostLabel = when {
                    activePlaylist == null -> "Server Host: Not connected"
                    activePlaylist.type == PlaylistType.XTREAM -> "Host: ${activePlaylist.serverUrl}"
                    activePlaylist.type == PlaylistType.M3U_URL -> "M3U URL: ${activePlaylist.m3uUrl}"
                    else -> "Source: Local M3U Playlist"
                }
                val userLabel = when {
                    activePlaylist == null -> "Account: Sign in above or tap Change Server"
                    activePlaylist.username.isNotBlank() -> "User: ${activePlaylist.username}  •  Status: ${activePlaylist.accountStatus.ifBlank { "Active" }}"
                    else -> "Playlist: ${activePlaylist.name}"
                }
                val countLabel = if (activePlaylist != null) {
                    "Live: ${activePlaylist.totalChannels}  •  Movies: ${activePlaylist.totalMovies}  •  Series: ${activePlaylist.totalSeries}"
                } else {
                    "Supports Xtream-Codes API & M3U Plus"
                }

                Text(
                    text = hostLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = userLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = EdenCrimsonBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Bottom Red-Badged Dock Buttons (Channel Theme, Change Server, User Account, Settings)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            maxItemsInEachRow = 2
        ) {
            IboDockButton(
                label = "Channel Theme",
                icon = Icons.Default.Palette,
                onClick = onChannelTheme,
                testTag = "dock_channel_theme_btn",
                modifier = Modifier.weight(1f)
            )
            IboDockButton(
                label = "Change Server",
                icon = Icons.Default.Dns,
                onClick = onChangeServer,
                testTag = "dock_change_server_btn",
                modifier = Modifier.weight(1f)
            )
            IboDockButton(
                label = "User Account",
                icon = Icons.Default.Person,
                onClick = onUserAccount,
                testTag = "dock_user_account_btn",
                modifier = Modifier.weight(1f)
            )
            IboDockButton(
                label = "Settings",
                icon = Icons.Default.Settings,
                onClick = onSettings,
                testTag = "home_manage_playlists_btn",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun IboDockButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(25.dp),
        color = Color(0xFF151821),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(EdenCrimsonBright, EdenCrimsonDeep))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReplayDialog(
    recentlyWatched: List<ChannelEntity>,
    onDismiss: () -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Replay & Recent Streams") },
        text = {
            if (recentlyWatched.isEmpty()) {
                Text(
                    text = "No recently watched channels or movies yet. Start playing any channel in Live TV, Movies, or Series and it will appear here for instant replay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentlyWatched.take(6).forEach { ch ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectChannel(ch) },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ChannelLogoBox(
                                    logoUrl = ch.logoUrl,
                                    name = ch.name,
                                    mediaType = ch.mediaType,
                                    modifier = Modifier.size(40.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ch.categoryName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play",
                                    tint = MaterialTheme.colorScheme.primary
                                )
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
private fun UserAccountDialog(
    playlist: PlaylistEntity,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchServer: () -> Unit
) {
    val expFormatted = playlist.expirationTimestampSec?.let { sec ->
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(sec * 1000L))
    } ?: "Unlimited"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("User Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountDetailRow("Profile", playlist.name)
                AccountDetailRow("Type", playlist.type.name)
                if (playlist.serverUrl.isNotBlank()) {
                    AccountDetailRow("Host / URL", playlist.serverUrl)
                } else if (playlist.m3uUrl.isNotBlank()) {
                    AccountDetailRow("M3U URL", playlist.m3uUrl)
                }
                if (playlist.username.isNotBlank()) {
                    AccountDetailRow("Username", playlist.username)
                }
                if (playlist.accountStatus.isNotBlank()) {
                    AccountDetailRow("Status", playlist.accountStatus)
                }
                AccountDetailRow("Expires", expFormatted)
                if (playlist.maxConnections != null) {
                    AccountDetailRow("Connections", "${playlist.activeConnections ?: 0} / ${playlist.maxConnections}")
                }
                AccountDetailRow(
                    "Catalog",
                    "${playlist.totalChannels} Live • ${playlist.totalMovies} Movies • ${playlist.totalSeries} Series"
                )
            }
        },
        confirmButton = {
            Button(onClick = onRefresh) {
                Text("Refresh")
            }
        },
        dismissButton = {
            TextButton(onClick = onSwitchServer) {
                Text("Change Server")
            }
        }
    )
}

@Composable
private fun AccountDetailRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ChangeServerDialog(
    playlists: List<PlaylistEntity>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onAddXtream: () -> Unit,
    onAddM3u: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Server / Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                playlists.forEach { p ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectPlaylist(p.id) },
                        color = if (p.isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = if (p.isActive) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = p.serverUrl.ifBlank { p.m3uUrl.ifBlank { "Local M3U" } },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (p.isActive) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Active",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onAddXtream,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("+ Connect Xtream-Codes (Host / User / Pass)")
                }
                OutlinedButton(
                    onClick = onAddM3u,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ Add M3U Plus URL / Paste")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun ChannelThemeDialog(
    settings: UserSettings,
    onDismiss: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectXtreamFormat: (String) -> Unit,
    onSelectBufferPreset: (BufferPreset) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Channel Theme & Stream") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Dark Cinema Mode", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (settings.darkTheme) "Obsidian & Crimson TV" else "Light Mode",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.darkTheme,
                        onCheckedChange = onToggleDarkTheme
                    )
                }

                HorizontalDivider()

                Text("Xtream Live Format", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.preferredXtreamOutput == "m3u8",
                        onClick = { onSelectXtreamFormat("m3u8") },
                        label = { Text("HLS (.m3u8)") }
                    )
                    FilterChip(
                        selected = settings.preferredXtreamOutput == "ts",
                        onClick = { onSelectXtreamFormat("ts") },
                        label = { Text("MPEG-TS (.ts)") }
                    )
                }

                Text("Buffer Stability", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BufferPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.bufferPreset == preset,
                            onClick = { onSelectBufferPreset(preset) },
                            label = {
                                Text(
                                    when (preset) {
                                        BufferPreset.FAST_ZAP -> "Fast"
                                        BufferPreset.BALANCED -> "Balanced"
                                        BufferPreset.HIGH_STABILITY -> "Stable"
                                    }
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = EdenCrimsonBright)
            }
        }
    }
}

@Composable
private fun CompactMediaTile(
    channel: ChannelEntity,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(138.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151821)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                ChannelLogoBox(
                    logoUrl = channel.logoUrl,
                    name = channel.name,
                    mediaType = channel.mediaType,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                )
                if (channel.isFavorite) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = channel.categoryName,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
