package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import com.example.data.local.AppThemeColor
import com.example.data.local.PlayerEngine
import com.example.data.local.UserSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlaylistEntity
import com.example.data.repository.SyncProgress
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.EdenSearchBar
import com.example.ui.components.EmptyPlaylistOnboarding
import com.example.ui.components.LiveChannelCard
import com.example.ui.viewmodel.MediaFilterState

@Composable
fun LiveTvScreen(
    activePlaylist: PlaylistEntity?,
    playlists: List<PlaylistEntity>,
    categories: List<CategoryEntity>,
    channels: List<ChannelEntity>,
    filterState: MediaFilterState,
    epgByChannel: Map<String, List<EpgProgramEntity>>,
    syncProgress: SyncProgress,
    dialogError: String?,
    onClearError: () -> Unit,
    onLogin: (username: String, password: String) -> Unit,
    onActivatePlaylist: (Long) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectAll: () -> Unit,
    onSelectFavorites: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onChannelClick: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onSyncEpg: (Long) -> Unit,
    settings: UserSettings = UserSettings(),
    onSelectThemeColor: (AppThemeColor) -> Unit = {},
    onSelectPlayerEngine: (PlayerEngine) -> Unit = {},
    onToggleDarkTheme: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (activePlaylist == null) {
        EmptyPlaylistOnboarding(
            syncProgress = syncProgress,
            errorMessage = dialogError,
            onClearError = onClearError,
            onLogin = onLogin,
            playlists = playlists,
            onActivatePlaylist = onActivatePlaylist,
            settings = settings,
            onSelectThemeColor = onSelectThemeColor,
            onSelectPlayerEngine = onSelectPlayerEngine,
            onToggleDarkTheme = onToggleDarkTheme,
            modifier = modifier
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Live TV",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${channels.size} channels",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                if (activePlaylist.epgUrl.isNotBlank()) {
                    IconButton(
                        onClick = { onSyncEpg(activePlaylist.id) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("live_sync_epg_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Update TV Guide (XMLTV EPG)",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("live_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        EdenSearchBar(
            query = filterState.searchQuery,
            onQueryChange = onSearchChange,
            placeholder = "Search channels or categories...",
            modifier = Modifier.padding(horizontal = 16.dp),
            testTag = "live_search_input"
        )

        Spacer(modifier = Modifier.height(10.dp))

        CategoryFilterRow(
            categories = categories,
            selectedCategoryId = filterState.selectedCategoryId,
            favoritesOnly = filterState.favoritesOnly,
            onSelectAll = onSelectAll,
            onSelectFavorites = onSelectFavorites,
            onSelectCategory = onSelectCategory
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (channels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.height(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No matching channels",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Try clearing your search or selecting another category.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val nowMs = System.currentTimeMillis()
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 310.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(channels, key = { it.id }) { channel ->
                    val programs = epgByChannel[channel.epgChannelId].orEmpty()
                    val current = programs.firstOrNull { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
                    val next = programs.firstOrNull { it.startTimeMs > nowMs }
                    LiveChannelCard(
                        channel = channel,
                        currentProgram = current,
                        nextProgram = next,
                        onClick = { onChannelClick(channel) },
                        onToggleFavorite = { onToggleFavorite(channel) }
                    )
                }
            }
        }
    }
}
