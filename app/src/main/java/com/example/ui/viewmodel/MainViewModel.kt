package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppThemeColor
import com.example.data.local.BufferPreset
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.MediaType
import com.example.data.local.PlayerEngine
import com.example.data.local.PlaylistEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.UserSettings
import com.example.data.remote.XtreamApiClient
import com.example.data.repository.IptvRepository
import com.example.data.repository.SyncProgress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MediaFilterState(
    val selectedCategoryId: String = "",
    val favoritesOnly: Boolean = false,
    val searchQuery: String = "",
    val sortBy: String = "DEFAULT"
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: IptvRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    val settings: StateFlow<UserSettings> = preferencesManager.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePlaylist: StateFlow<PlaylistEntity?> = repository.activePlaylist
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _syncProgress = MutableStateFlow(SyncProgress())
    val syncProgress: StateFlow<SyncProgress> = _syncProgress.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _dialogError = MutableStateFlow<String?>(null)
    val dialogError: StateFlow<String?> = _dialogError.asStateFlow()

    // Live TV state
    private val _liveFilter = MutableStateFlow(MediaFilterState())
    val liveFilter: StateFlow<MediaFilterState> = _liveFilter.asStateFlow()

    val liveCategories: StateFlow<List<CategoryEntity>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList())
            else repository.observeCategories(pl.id, MediaType.LIVE)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveChannels: StateFlow<List<ChannelEntity>> = combine(activePlaylist, _liveFilter) { pl, filter ->
        pl to filter
    }.flatMapLatest { (pl, filter) ->
        if (pl == null) flowOf(emptyList())
        else repository.observeChannels(
            playlistId = pl.id,
            mediaType = MediaType.LIVE,
            categoryId = filter.selectedCategoryId,
            favoritesOnly = filter.favoritesOnly,
            query = filter.searchQuery,
            sortBy = "NUMBER"
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val epgByChannel: StateFlow<Map<String, List<EpgProgramEntity>>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList())
            else repository.observeUpcomingEpg(pl.id)
        }
        .map { programs -> programs.groupBy { it.epgChannelId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Movies (VOD) state
    private val _vodFilter = MutableStateFlow(MediaFilterState())
    val vodFilter: StateFlow<MediaFilterState> = _vodFilter.asStateFlow()

    val vodCategories: StateFlow<List<CategoryEntity>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList())
            else repository.observeCategories(pl.id, MediaType.VOD)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vodChannels: StateFlow<List<ChannelEntity>> = combine(activePlaylist, _vodFilter) { pl, filter ->
        pl to filter
    }.flatMapLatest { (pl, filter) ->
        if (pl == null) flowOf(emptyList())
        else repository.observeChannels(
            playlistId = pl.id,
            mediaType = MediaType.VOD,
            categoryId = filter.selectedCategoryId,
            favoritesOnly = filter.favoritesOnly,
            query = filter.searchQuery,
            sortBy = filter.sortBy
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Series state
    private val _seriesFilter = MutableStateFlow(MediaFilterState())
    val seriesFilter: StateFlow<MediaFilterState> = _seriesFilter.asStateFlow()

    val seriesCategories: StateFlow<List<CategoryEntity>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList())
            else repository.observeCategories(pl.id, MediaType.SERIES)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val seriesChannels: StateFlow<List<ChannelEntity>> = combine(activePlaylist, _seriesFilter) { pl, filter ->
        pl to filter
    }.flatMapLatest { (pl, filter) ->
        if (pl == null) flowOf(emptyList())
        else repository.observeChannels(
            playlistId = pl.id,
            mediaType = MediaType.SERIES,
            categoryId = filter.selectedCategoryId,
            favoritesOnly = filter.favoritesOnly,
            query = filter.searchQuery,
            sortBy = filter.sortBy
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Home dashboard collections
    val favoriteChannels: StateFlow<List<ChannelEntity>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList()) else repository.observeFavorites(pl.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyWatched: StateFlow<List<ChannelEntity>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList()) else repository.observeRecentlyWatched(pl.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateLiveCategory(categoryId: String, favoritesOnly: Boolean = false) {
        _liveFilter.value = _liveFilter.value.copy(selectedCategoryId = categoryId, favoritesOnly = favoritesOnly)
    }

    fun updateLiveSearch(query: String) {
        _liveFilter.value = _liveFilter.value.copy(searchQuery = query)
    }

    fun updateVodCategory(categoryId: String, favoritesOnly: Boolean = false) {
        _vodFilter.value = _vodFilter.value.copy(selectedCategoryId = categoryId, favoritesOnly = favoritesOnly)
    }

    fun updateVodSearch(query: String) {
        _vodFilter.value = _vodFilter.value.copy(searchQuery = query)
    }

    fun updateVodSort(sortBy: String) {
        _vodFilter.value = _vodFilter.value.copy(sortBy = sortBy)
    }

    fun updateSeriesCategory(categoryId: String, favoritesOnly: Boolean = false) {
        _seriesFilter.value = _seriesFilter.value.copy(selectedCategoryId = categoryId, favoritesOnly = favoritesOnly)
    }

    fun updateSeriesSearch(query: String) {
        _seriesFilter.value = _seriesFilter.value.copy(searchQuery = query)
    }

    fun updateSeriesSort(sortBy: String) {
        _seriesFilter.value = _seriesFilter.value.copy(sortBy = sortBy)
    }

    fun toggleFavorite(channel: ChannelEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(channel.id, !channel.isFavorite)
        }
    }

    fun activatePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.setActivePlaylist(playlistId)
            resetFilters()
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            _statusBanner.value = "Playlist removed"
        }
    }

    fun loginPortalAccount(
        username: String,
        password: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val cleanUser = username.trim()
        addXtreamPlaylist(
            name = cleanUser.ifBlank { "MAX IPTV" },
            serverUrl = XtreamApiClient.INTEGRATED_PORTAL_URL,
            username = cleanUser,
            password = password.trim(),
            outputFormat = settings.value.preferredXtreamOutput,
            onComplete = onComplete
        )
    }

    fun addXtreamPlaylist(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        outputFormat: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _dialogError.value = null
            _syncProgress.value = SyncProgress(true, "Connecting to Xtream server...", 0.05f)
            val result = repository.addXtreamPlaylist(
                name = name,
                serverUrl = serverUrl,
                username = username,
                password = password,
                outputFormat = outputFormat
            ) { progress ->
                _syncProgress.value = progress
            }
            _syncProgress.value = SyncProgress(false)
            result.onSuccess { pl ->
                resetFilters()
                _statusBanner.value = "Loaded ${pl.totalChannels} channels, ${pl.totalMovies} movies, ${pl.totalSeries} series"
                onComplete(true)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to connect Xtream server"
                _dialogError.value = msg
                _statusBanner.value = msg
                onComplete(false)
            }
        }
    }

    fun addM3uUrlPlaylist(
        name: String,
        m3uUrl: String,
        epgUrl: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _dialogError.value = null
            _syncProgress.value = SyncProgress(true, "Fetching M3U Plus URL...", 0.05f)
            val result = repository.addM3uUrlPlaylist(
                name = name,
                m3uUrl = m3uUrl,
                epgUrl = epgUrl
            ) { progress ->
                _syncProgress.value = progress
            }
            _syncProgress.value = SyncProgress(false)
            result.onSuccess { pl ->
                resetFilters()
                _statusBanner.value = "Imported ${pl.totalChannels + pl.totalMovies + pl.totalSeries} streams"
                onComplete(true)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to import M3U Plus URL"
                _dialogError.value = msg
                _statusBanner.value = msg
                onComplete(false)
            }
        }
    }

    fun addM3uTextPlaylist(
        name: String,
        rawText: String,
        epgUrl: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _dialogError.value = null
            _syncProgress.value = SyncProgress(true, "Parsing pasted M3U Plus...", 0.1f)
            val result = repository.addM3uTextPlaylist(
                name = name,
                rawM3uContent = rawText,
                epgUrl = epgUrl
            ) { progress ->
                _syncProgress.value = progress
            }
            _syncProgress.value = SyncProgress(false)
            result.onSuccess { pl ->
                resetFilters()
                _statusBanner.value = "Imported ${pl.totalChannels + pl.totalMovies + pl.totalSeries} streams"
                onComplete(true)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to parse M3U text"
                _dialogError.value = msg
                _statusBanner.value = msg
                onComplete(false)
            }
        }
    }

    fun addM3uFilePlaylist(
        name: String,
        uri: Uri,
        epgUrl: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _dialogError.value = null
            _syncProgress.value = SyncProgress(true, "Importing M3U Plus file...", 0.1f)
            val result = repository.addM3uFilePlaylist(
                name = name,
                fileUri = uri,
                epgUrl = epgUrl
            ) { progress ->
                _syncProgress.value = progress
            }
            _syncProgress.value = SyncProgress(false)
            result.onSuccess { pl ->
                resetFilters()
                _statusBanner.value = "Imported ${pl.totalChannels + pl.totalMovies + pl.totalSeries} streams"
                onComplete(true)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to read M3U file"
                _dialogError.value = msg
                _statusBanner.value = msg
                onComplete(false)
            }
        }
    }

    fun refreshPlaylist(playlistId: Long) {
        viewModelScope.launch {
            _syncProgress.value = SyncProgress(true, "Syncing playlist...", 0.05f)
            val result = repository.syncPlaylist(playlistId) { progress ->
                _syncProgress.value = progress
            }
            _syncProgress.value = SyncProgress(false)
            result.onSuccess { pl ->
                _statusBanner.value = "Synced ${pl.name}: ${pl.totalChannels} live, ${pl.totalMovies} movies, ${pl.totalSeries} series"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Playlist sync failed"
            }
        }
    }

    fun syncXmltvEpg(playlistId: Long) {
        viewModelScope.launch {
            _syncProgress.value = SyncProgress(true, "Downloading XMLTV EPG guide...", 0.4f)
            val result = repository.syncXmltvEpg(playlistId)
            _syncProgress.value = SyncProgress(false)
            result.onSuccess { count ->
                _statusBanner.value = "Updated TV Guide ($count programs)"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "EPG update failed"
            }
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setDarkTheme(enabled) }
    }

    fun setThemeColor(color: AppThemeColor) {
        viewModelScope.launch { preferencesManager.setThemeColor(color) }
    }

    fun setPlayerEngine(engine: PlayerEngine) {
        viewModelScope.launch { preferencesManager.setPlayerEngine(engine) }
    }

    fun setPreferredXtreamOutput(format: String) {
        viewModelScope.launch { preferencesManager.setPreferredXtreamOutput(format) }
    }

    fun setDefaultUserAgent(ua: String) {
        viewModelScope.launch { preferencesManager.setDefaultUserAgent(ua) }
    }

    fun setBufferPreset(preset: BufferPreset) {
        viewModelScope.launch { preferencesManager.setBufferPreset(preset) }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearDialogError() {
        _dialogError.value = null
    }

    private fun resetFilters() {
        _liveFilter.value = MediaFilterState()
        _vodFilter.value = MediaFilterState()
        _seriesFilter.value = MediaFilterState()
    }

    class Factory(
        private val repository: IptvRepository,
        private val preferencesManager: PreferencesManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, preferencesManager) as T
        }
    }
}
