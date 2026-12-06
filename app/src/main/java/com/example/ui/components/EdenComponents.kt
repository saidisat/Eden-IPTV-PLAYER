package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.MediaType
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.repository.SyncProgress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EdenSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "search_input"
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        )
    )
}

@Composable
fun CategoryFilterRow(
    categories: List<CategoryEntity>,
    selectedCategoryId: String,
    favoritesOnly: Boolean,
    onSelectAll: () -> Unit,
    onSelectFavorites: () -> Unit,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "cat_all") {
            val selected = selectedCategoryId.isEmpty() && !favoritesOnly
            FilterChip(
                selected = selected,
                onClick = onSelectAll,
                label = { Text("All") },
                modifier = Modifier.testTag("filter_all"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
        item(key = "cat_fav") {
            FilterChip(
                selected = favoritesOnly,
                onClick = onSelectFavorites,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (favoritesOnly) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                label = { Text("Favorites") },
                modifier = Modifier.testTag("filter_favorites"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            )
        }
        items(categories, key = { it.categoryId }) { cat ->
            val selected = !favoritesOnly && selectedCategoryId == cat.categoryId
            FilterChip(
                selected = selected,
                onClick = { onSelectCategory(cat.categoryId) },
                label = {
                    Text(
                        text = cat.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

@Composable
fun ChannelLogoBox(
    logoUrl: String,
    name: String,
    mediaType: MediaType,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isNotBlank()) {
            SubcomposeAsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                error = {
                    ChannelInitialFallback(name = name, mediaType = mediaType)
                },
                loading = {
                    ChannelInitialFallback(name = name, mediaType = mediaType)
                }
            )
        } else {
            ChannelInitialFallback(name = name, mediaType = mediaType)
        }
    }
}

@Composable
private fun ChannelInitialFallback(name: String, mediaType: MediaType) {
    val icon = when (mediaType) {
        MediaType.LIVE -> Icons.Default.LiveTv
        MediaType.VOD -> Icons.Default.Movie
        MediaType.SERIES -> Icons.Default.Tv
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
            modifier = Modifier.size(22.dp)
        )
        val initials = name.trim().take(3).uppercase()
        if (initials.isNotBlank()) {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun LiveChannelCard(
    channel: ChannelEntity,
    currentProgram: EpgProgramEntity?,
    nextProgram: EpgProgramEntity?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_channel_card_${channel.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelLogoBox(
                logoUrl = channel.logoUrl,
                name = channel.name,
                mediaType = MediaType.LIVE,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (channel.channelNumber > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = channel.channelNumber.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (currentProgram != null) {
                    val now = System.currentTimeMillis()
                    val total = (currentProgram.endTimeMs - currentProgram.startTimeMs).coerceAtLeast(1L)
                    val progress = ((now - currentProgram.startTimeMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    Text(
                        text = "${formatShortTime(currentProgram.startTimeMs)} · ${currentProgram.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                    if (nextProgram != null) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Next: ${formatShortTime(nextProgram.startTimeMs)} ${nextProgram.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = channel.categoryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("fav_toggle_${channel.id}")
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (channel.isFavorite) "Remove from favorites" else "Add to favorites",
                    tint = if (channel.isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PosterCard(
    channel: ChannelEntity,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("poster_card_${channel.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (channel.logoUrl.isNotBlank()) {
                    SubcomposeAsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = {
                            PosterFallback(channel.name, channel.mediaType)
                        },
                        loading = {
                            PosterFallback(channel.name, channel.mediaType)
                        }
                    )
                } else {
                    PosterFallback(channel.name, channel.mediaType)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                                startY = 120f
                            )
                        )
                )

                if (channel.rating.isNotBlank() && channel.rating != "0") {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = channel.rating.take(4),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(40.dp)
                ) {
                    Icon(
                        imageVector = if (channel.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (channel.isFavorite) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.85f)
                    )
                }

                if (channel.resumePositionMs > 0L && channel.durationMs > 0L) {
                    val progress = (channel.resumePositionMs.toFloat() / channel.durationMs.toFloat()).coerceIn(0.02f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.BottomCenter),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = channel.categoryName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PosterFallback(name: String, mediaType: MediaType) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    )
                )
            )
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (mediaType == MediaType.SERIES) Icons.Default.Tv else Icons.Default.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmptyPlaylistOnboarding(
    defaultOutputFormat: String,
    syncProgress: SyncProgress,
    errorMessage: String?,
    onClearError: () -> Unit,
    onConnectXtream: (name: String, serverUrl: String, username: String, password: String, format: String) -> Unit,
    onConnectM3uUrl: (name: String, m3uUrl: String, epgUrl: String) -> Unit,
    playlists: List<PlaylistEntity> = emptyList(),
    onActivatePlaylist: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var playlistName by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var outputFormat by remember(defaultOutputFormat) { mutableStateOf(defaultOutputFormat) }

    var m3uUrl by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayedError = localError ?: errorMessage

    val portalBgBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF0D0C24),
                Color(0xFF1F1326),
                Color(0xFF2E1718),
                Color(0xFF0C0B1B)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(portalBgBrush)
            .statusBarsPadding()
            .imePadding()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 680.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Left Pane: Header + Playlist Tiles + Disclaimer
                    Column(
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            PlaylistPortalHeader()
                            PlaylistTilesSection(
                                playlists = playlists,
                                onActivatePlaylist = onActivatePlaylist,
                                onAddPlaylistClick = {
                                    selectedTab = 0
                                    localError = null
                                    onClearError()
                                }
                            )
                        }
                        PlaylistPortalDisclaimer(modifier = Modifier.padding(top = 24.dp))
                    }

                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = Color.White.copy(alpha = 0.25f)
                    )

                    // Right Pane: Direct Xtream (Host/User/Pass) & M3U URL Login Form
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        PortalLoginFormCard(
                            selectedTab = selectedTab,
                            onSelectTab = { tab -> selectedTab = tab; localError = null; onClearError() },
                            playlistName = playlistName,
                            onPlaylistNameChange = { playlistName = it },
                            serverUrl = serverUrl,
                            onServerUrlChange = { serverUrl = it; localError = null; onClearError() },
                            username = username,
                            onUsernameChange = { username = it; localError = null; onClearError() },
                            password = password,
                            onPasswordChange = { password = it; localError = null; onClearError() },
                            showPassword = showPassword,
                            onTogglePassword = { showPassword = !showPassword },
                            outputFormat = outputFormat,
                            onSelectFormat = { outputFormat = it },
                            m3uUrl = m3uUrl,
                            onM3uUrlChange = { m3uUrl = it; localError = null; onClearError() },
                            epgUrl = epgUrl,
                            onEpgUrlChange = { epgUrl = it },
                            syncProgress = syncProgress,
                            displayedError = displayedError,
                            onSubmit = {
                                when (selectedTab) {
                                    0 -> {
                                        if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
                                            localError = "Please enter Host / Server URL, Username, and Password."
                                        } else {
                                            onConnectXtream(
                                                playlistName.trim(),
                                                serverUrl.trim(),
                                                username.trim(),
                                                password.trim(),
                                                outputFormat
                                            )
                                        }
                                    }
                                    else -> {
                                        if (m3uUrl.isBlank()) {
                                            localError = "Please enter an M3U Plus URL."
                                        } else {
                                            onConnectM3uUrl(playlistName.trim(), m3uUrl.trim(), epgUrl.trim())
                                        }
                                    }
                                }
                            }
                        )

                        Text(
                            text = "v1.0",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(top = 12.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    PlaylistPortalHeader()

                    PlaylistTilesSection(
                        playlists = playlists,
                        onActivatePlaylist = onActivatePlaylist,
                        onAddPlaylistClick = {
                            selectedTab = 0
                            localError = null
                            onClearError()
                        }
                    )

                    HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

                    PortalLoginFormCard(
                        selectedTab = selectedTab,
                        onSelectTab = { tab -> selectedTab = tab; localError = null; onClearError() },
                        playlistName = playlistName,
                        onPlaylistNameChange = { playlistName = it },
                        serverUrl = serverUrl,
                        onServerUrlChange = { serverUrl = it; localError = null; onClearError() },
                        username = username,
                        onUsernameChange = { username = it; localError = null; onClearError() },
                        password = password,
                        onPasswordChange = { password = it; localError = null; onClearError() },
                        showPassword = showPassword,
                        onTogglePassword = { showPassword = !showPassword },
                        outputFormat = outputFormat,
                        onSelectFormat = { outputFormat = it },
                        m3uUrl = m3uUrl,
                        onM3uUrlChange = { m3uUrl = it; localError = null; onClearError() },
                        epgUrl = epgUrl,
                        onEpgUrlChange = { epgUrl = it },
                        syncProgress = syncProgress,
                        displayedError = displayedError,
                        onSubmit = {
                            when (selectedTab) {
                                0 -> {
                                    if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
                                        localError = "Please enter Host / Server URL, Username, and Password."
                                    } else {
                                        onConnectXtream(
                                            playlistName.trim(),
                                            serverUrl.trim(),
                                            username.trim(),
                                            password.trim(),
                                            outputFormat
                                        )
                                    }
                                }
                                else -> {
                                    if (m3uUrl.isBlank()) {
                                        localError = "Please enter an M3U Plus URL."
                                    } else {
                                        onConnectM3uUrl(playlistName.trim(), m3uUrl.trim(), epgUrl.trim())
                                    }
                                }
                            }
                        }
                    )

                    PlaylistPortalDisclaimer()

                    Text(
                        text = "v1.0",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistPortalHeader() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFFF3344), Color(0xFFA00814))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "EDEN IPTV",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = "EDEN",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        VerticalDivider(
            modifier = Modifier.height(22.dp),
            thickness = 1.5.dp,
            color = Color.White.copy(alpha = 0.7f)
        )
        Text(
            text = "Playlist",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Normal,
            color = Color.White.copy(alpha = 0.92f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaylistTilesSection(
    playlists: List<PlaylistEntity>,
    onActivatePlaylist: (Long) -> Unit,
    onAddPlaylistClick: () -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        playlists.forEach { playlist ->
            val isConnected = playlist.isActive
            Surface(
                modifier = Modifier
                    .width(152.dp)
                    .height(106.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onActivatePlaylist(playlist.id) }
                    .testTag("playlist_tile_${playlist.id}"),
                shape = RoundedCornerShape(10.dp),
                color = if (isConnected) {
                    Color(0xFF756D84).copy(alpha = 0.75f)
                } else {
                    Color(0xFF28233C).copy(alpha = 0.85f)
                },
                border = if (isConnected) BorderStroke(1.5.dp, Color.White.copy(alpha = 0.9f)) else null
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (playlist.type == PlaylistType.XTREAM) "Protected" else playlist.m3uUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isConnected) {
                        Surface(
                            color = Color(0xFF1976D2),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Connected",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        // + Add Playlist Tile (matching reference screenshot)
        Surface(
            modifier = Modifier
                .width(152.dp)
                .height(106.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onAddPlaylistClick)
                .testTag("add_playlist_tile"),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF25213A).copy(alpha = 0.85f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF474066)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Playlist",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Add Playlist",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun PortalLoginFormCard(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    playlistName: String,
    onPlaylistNameChange: (String) -> Unit,
    serverUrl: String,
    onServerUrlChange: (String) -> Unit,
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    showPassword: Boolean,
    onTogglePassword: () -> Unit,
    outputFormat: String,
    onSelectFormat: (String) -> Unit,
    m3uUrl: String,
    onM3uUrlChange: (String) -> Unit,
    epgUrl: String,
    onEpgUrlChange: (String) -> Unit,
    syncProgress: SyncProgress,
    displayedError: String?,
    onSubmit: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF17152B).copy(alpha = 0.9f)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF23203D),
                contentColor = Color.White,
                modifier = Modifier.clip(RoundedCornerShape(10.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    text = { Text("Xtream API", maxLines = 1) },
                    modifier = Modifier.testTag("login_tab_xtream")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    text = { Text("M3U URL", maxLines = 1) },
                    modifier = Modifier.testTag("login_tab_m3u_url")
                )
            }

            OutlinedTextField(
                value = playlistName,
                onValueChange = onPlaylistNameChange,
                label = { Text("Playlist Name (Optional)") },
                placeholder = { Text("My IPTV") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inline_name_input")
            )

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = onServerUrlChange,
                    label = { Text("Host / Server URL") },
                    placeholder = { Text("http://server.domain:8080") },
                    leadingIcon = {
                        Icon(Icons.Default.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inline_xtream_host_input")
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = onUsernameChange,
                    label = { Text("Username") },
                    placeholder = { Text("Enter username") },
                    leadingIcon = {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inline_xtream_user_input")
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = { Text("Password") },
                    placeholder = { Text("Enter password") },
                    leadingIcon = {
                        Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    trailingIcon = {
                        IconButton(onClick = onTogglePassword) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inline_xtream_pass_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Format:",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    FilterChip(
                        selected = outputFormat == "m3u8",
                        onClick = { onSelectFormat("m3u8") },
                        label = { Text("HLS (.m3u8)") }
                    )
                    FilterChip(
                        selected = outputFormat == "ts",
                        onClick = { onSelectFormat("ts") },
                        label = { Text("MPEG-TS (.ts)") }
                    )
                }
            } else {
                OutlinedTextField(
                    value = m3uUrl,
                    onValueChange = onM3uUrlChange,
                    label = { Text("M3U Plus URL") },
                    placeholder = { Text("http://provider.com/get.php?username=...&type=m3u_plus") },
                    leadingIcon = {
                        Icon(Icons.Default.AddLink, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inline_m3u_url_input")
                )
                OutlinedTextField(
                    value = epgUrl,
                    onValueChange = onEpgUrlChange,
                    label = { Text("XMLTV EPG URL (Optional)") },
                    placeholder = { Text("Auto-detected from #EXTM3U if blank") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (syncProgress.isSyncing) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = syncProgress.message.ifBlank { "Connecting..." },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(
                        progress = { syncProgress.progress.coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                }
            }

            if (!displayedError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                enabled = !syncProgress.isSyncing,
                onClick = onSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("inline_connect_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        syncProgress.isSyncing -> "Connecting..."
                        selectedTab == 0 -> "Connect Xtream-Codes"
                        else -> "Connect M3U URL"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PlaylistPortalDisclaimer(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "EDEN IPTV doesn't sell playlists or subscriptions.",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "EDEN IPTV is a General Media Player and it doesn't include any content or playlists.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SyncProgressBanner(
    syncProgress: SyncProgress,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = syncProgress.isSyncing, modifier = modifier) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = syncProgress.message.ifBlank { "Syncing playlist..." },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "${(syncProgress.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { syncProgress.progress.coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                )
            }
        }
    }
}

fun formatShortTime(timestampMs: Long): String {
    return try {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMs))
    } catch (_: Exception) {
        ""
    }
}
