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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import com.example.data.local.AppThemeColor
import com.example.data.local.PlayerEngine
import com.example.data.local.UserSettings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.PlaylistEntity
import com.example.data.repository.SyncProgress
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.EdenSearchBar
import com.example.ui.components.EmptyPlaylistOnboarding
import com.example.ui.components.PosterCard
import com.example.ui.viewmodel.MediaFilterState

@Composable
fun SeriesScreen(
    activePlaylist: PlaylistEntity?,
    playlists: List<PlaylistEntity>,
    categories: List<CategoryEntity>,
    seriesList: List<ChannelEntity>,
    filterState: MediaFilterState,
    syncProgress: SyncProgress,
    dialogError: String?,
    onClearError: () -> Unit,
    onLogin: (username: String, password: String) -> Unit,
    onActivatePlaylist: (Long) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (String) -> Unit,
    onSelectAll: () -> Unit,
    onSelectFavorites: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSeriesClick: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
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

    var sortMenuExpanded by remember { mutableStateOf(false) }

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
                    text = "Series",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${seriesList.size} shows",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort Series",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Default Order") },
                            onClick = { sortMenuExpanded = false; onSortChange("DEFAULT") }
                        )
                        DropdownMenuItem(
                            text = { Text("Recently Updated") },
                            onClick = { sortMenuExpanded = false; onSortChange("RECENT") }
                        )
                        DropdownMenuItem(
                            text = { Text("Alphabetical (A–Z)") },
                            onClick = { sortMenuExpanded = false; onSortChange("NAME") }
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.minimumInteractiveComponentSize()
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
            placeholder = "Search TV series...",
            modifier = Modifier.padding(horizontal = 16.dp),
            testTag = "series_search_input"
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

        if (seriesList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.height(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No series found",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Series from Xtream-Codes or M3U playlists will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 140.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(seriesList, key = { it.id }) { series ->
                    PosterCard(
                        channel = series,
                        onClick = { onSeriesClick(series) },
                        onToggleFavorite = { onToggleFavorite(series) }
                    )
                }
            }
        }
    }
}
