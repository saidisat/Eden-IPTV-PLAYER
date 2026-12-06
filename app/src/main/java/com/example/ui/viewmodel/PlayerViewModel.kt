package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlayerEngine
import com.example.data.local.PreferencesManager
import com.example.data.remote.OnlineSubtitleItem
import com.example.data.remote.OnlineSubtitleRepository
import com.example.data.repository.IptvRepository
import com.example.player.EdenPlayerManager
import com.example.player.MediaTrackInfo
import com.example.player.PlayerPlaybackState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.videolan.libvlc.util.VLCVideoLayout

data class ActiveMediaMeta(
    val title: String = "",
    val streamUrl: String = "",
    val logoUrl: String = "",
    val channelId: Long = -1L,
    val isLive: Boolean = true,
    val epgChannelId: String = "",
    val playlistId: Long = -1L,
    val userAgent: String = "",
    val referrer: String = ""
)

data class OnlineSubtitleUiState(
    val isSearching: Boolean = false,
    val isDownloading: Boolean = false,
    val results: List<OnlineSubtitleItem> = emptyList(),
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModel(
    private val repository: IptvRepository,
    private val preferencesManager: PreferencesManager,
    private val onlineSubtitleRepository: OnlineSubtitleRepository,
    val playerManager: EdenPlayerManager
) : ViewModel() {

    val playbackState: StateFlow<PlayerPlaybackState> = playerManager.playbackState
    val currentPlayer: StateFlow<ExoPlayer?> = playerManager.playerFlow

    private val _mediaMeta = MutableStateFlow(ActiveMediaMeta())
    val mediaMeta: StateFlow<ActiveMediaMeta> = _mediaMeta.asStateFlow()

    private val _liveChannels = MutableStateFlow<List<ChannelEntity>>(emptyList())
    val liveChannels: StateFlow<List<ChannelEntity>> = _liveChannels.asStateFlow()

    private val _subtitleUiState = MutableStateFlow(OnlineSubtitleUiState())
    val subtitleUiState: StateFlow<OnlineSubtitleUiState> = _subtitleUiState.asStateFlow()

    val channelEpg: StateFlow<List<EpgProgramEntity>> = _mediaMeta
        .flatMapLatest { meta ->
            if (meta.playlistId > 0L && meta.epgChannelId.isNotBlank()) {
                repository.observeChannelEpg(meta.playlistId, meta.epgChannelId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            while (isActive) {
                playerManager.refreshProgress()
                delay(500L)
            }
        }
    }

    fun startPlayback(
        title: String,
        streamUrl: String,
        logoUrl: String,
        channelId: Long,
        isLive: Boolean,
        startPositionMs: Long,
        userAgent: String,
        referrer: String,
        epgChannelId: String,
        playlistId: Long
    ) {
        val current = _mediaMeta.value
        if (current.streamUrl == streamUrl && current.title == title) {
            return
        }

        _subtitleUiState.value = OnlineSubtitleUiState()
        _mediaMeta.value = ActiveMediaMeta(
            title = title,
            streamUrl = streamUrl,
            logoUrl = logoUrl,
            channelId = channelId,
            isLive = isLive,
            epgChannelId = epgChannelId,
            playlistId = playlistId,
            userAgent = userAgent,
            referrer = referrer
        )

        viewModelScope.launch {
            val settings = preferencesManager.settingsFlow.first()
            val resolvedUa = EdenPlayerManager.resolveUserAgent(userAgent.ifBlank { settings.defaultUserAgent })
            playerManager.playMedia(
                url = streamUrl,
                isLive = isLive,
                startPositionMs = startPositionMs,
                bufferPreset = settings.bufferPreset,
                userAgent = resolvedUa,
                referrer = referrer,
                engine = settings.playerEngine,
                preferredXtreamFormat = settings.preferredXtreamOutput
            )

            if (channelId > 0L) {
                repository.updateWatchProgress(channelId, startPositionMs, 0L)
                val ch = repository.getChannelById(channelId)
                if (ch != null && isLive) {
                    repository.refreshShortEpgForChannel(ch)
                }
            }

            if (isLive && playlistId > 0L && _liveChannels.value.isEmpty()) {
                _liveChannels.value = repository.getLiveChannelsForSwitcher(playlistId)
            }
        }
    }

    fun switchLiveChannel(channel: ChannelEntity) {
        saveCurrentProgress()
        _subtitleUiState.value = OnlineSubtitleUiState()
        _mediaMeta.value = ActiveMediaMeta(
            title = channel.name,
            streamUrl = channel.streamUrl,
            logoUrl = channel.logoUrl,
            channelId = channel.id,
            isLive = true,
            epgChannelId = channel.epgChannelId,
            playlistId = channel.playlistId,
            userAgent = channel.userAgent,
            referrer = channel.referrer
        )
        viewModelScope.launch {
            val settings = preferencesManager.settingsFlow.first()
            val resolvedUa = EdenPlayerManager.resolveUserAgent(channel.userAgent.ifBlank { settings.defaultUserAgent })
            playerManager.playMedia(
                url = channel.streamUrl,
                isLive = true,
                startPositionMs = 0L,
                bufferPreset = settings.bufferPreset,
                userAgent = resolvedUa,
                referrer = channel.referrer,
                engine = settings.playerEngine,
                preferredXtreamFormat = settings.preferredXtreamOutput
            )
            repository.updateWatchProgress(channel.id, 0L, 0L)
            repository.refreshShortEpgForChannel(channel)
        }
    }

    fun switchPlayerEngine(engine: PlayerEngine) {
        viewModelScope.launch {
            val settings = preferencesManager.settingsFlow.first()
            preferencesManager.setPlayerEngine(engine)
            playerManager.switchEngineAndReplay(engine, settings.bufferPreset)
        }
    }

    fun searchOnlineSubtitles(
        query: String,
        season: Int?,
        episode: Int?,
        langFilter: String
    ) {
        viewModelScope.launch {
            _subtitleUiState.value = OnlineSubtitleUiState(isSearching = true)
            val result = onlineSubtitleRepository.searchSubtitles(
                rawTitle = query,
                season = season,
                episode = episode,
                langFilter = langFilter
            )
            result.onSuccess { list ->
                _subtitleUiState.value = OnlineSubtitleUiState(
                    isSearching = false,
                    results = list,
                    errorMessage = if (list.isEmpty()) "No subtitles found. Try simplifying the title or changing language." else null
                )
            }.onFailure { err ->
                _subtitleUiState.value = OnlineSubtitleUiState(
                    isSearching = false,
                    errorMessage = err.message ?: "Subtitle search failed"
                )
            }
        }
    }

    fun applyOnlineSubtitle(item: OnlineSubtitleItem, onApplied: () -> Unit = {}) {
        viewModelScope.launch {
            _subtitleUiState.value = _subtitleUiState.value.copy(
                isDownloading = true,
                errorMessage = null,
                statusMessage = "Downloading ${item.languageName} subtitle..."
            )
            val result = onlineSubtitleRepository.downloadSubtitleToCache(
                url = item.url,
                preferredName = "${item.languageName}_${item.fileName}"
            )
            result.onSuccess { downloaded ->
                playerManager.attachExternalSubtitle(
                    uri = downloaded.fileUri,
                    mimeType = downloaded.mimeType,
                    label = item.languageName
                )
                _subtitleUiState.value = _subtitleUiState.value.copy(
                    isDownloading = false,
                    statusMessage = "Loaded: ${item.languageName}"
                )
                onApplied()
            }.onFailure { err ->
                _subtitleUiState.value = _subtitleUiState.value.copy(
                    isDownloading = false,
                    statusMessage = null,
                    errorMessage = err.message ?: "Failed to load subtitle"
                )
            }
        }
    }

    fun applyDirectSubtitleUrl(rawUrl: String, onApplied: () -> Unit = {}) {
        val cleaned = rawUrl.trim()
        if (!cleaned.startsWith("http://", true) && !cleaned.startsWith("https://", true)) {
            _subtitleUiState.value = _subtitleUiState.value.copy(
                errorMessage = "Enter a valid http:// or https:// subtitle URL"
            )
            return
        }
        viewModelScope.launch {
            _subtitleUiState.value = _subtitleUiState.value.copy(
                isDownloading = true,
                errorMessage = null,
                statusMessage = "Downloading subtitle..."
            )
            val result = onlineSubtitleRepository.downloadSubtitleToCache(cleaned, "Custom Subtitle")
            result.onSuccess { downloaded ->
                playerManager.attachExternalSubtitle(
                    uri = downloaded.fileUri,
                    mimeType = downloaded.mimeType,
                    label = "Custom"
                )
                _subtitleUiState.value = _subtitleUiState.value.copy(
                    isDownloading = false,
                    statusMessage = "Loaded custom subtitle"
                )
                onApplied()
            }.onFailure {
                // Fallback: attach remote URI directly
                val mime = if (cleaned.contains(".vtt", true)) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
                playerManager.attachExternalSubtitle(Uri.parse(cleaned), mime, "Remote URL")
                _subtitleUiState.value = _subtitleUiState.value.copy(
                    isDownloading = false,
                    statusMessage = "Attached remote subtitle"
                )
                onApplied()
            }
        }
    }

    fun clearSubtitleFeedback() {
        _subtitleUiState.value = _subtitleUiState.value.copy(errorMessage = null, statusMessage = null)
    }

    fun attachVlcLayout(layout: VLCVideoLayout) = playerManager.attachVlcLayout(layout)
    fun detachVlcLayout(layout: VLCVideoLayout) = playerManager.detachVlcLayout(layout)

    fun zapNextChannel(delta: Int) {
        val list = _liveChannels.value
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == _mediaMeta.value.channelId }
        val nextIdx = if (currentIdx == -1) 0 else (currentIdx + delta + list.size) % list.size
        switchLiveChannel(list[nextIdx])
    }

    fun togglePlayPause() = playerManager.togglePlayPause()
    fun seekTo(posMs: Long) = playerManager.seekTo(posMs)
    fun seekBy(deltaMs: Long) = playerManager.seekBy(deltaMs)
    fun cycleResizeMode() = playerManager.cycleResizeMode()
    fun selectTrack(track: MediaTrackInfo) = playerManager.selectTrack(track)
    fun disableSubtitles() = playerManager.disableSubtitles()
    fun retry() = playerManager.retry()

    fun saveCurrentProgress() {
        val meta = _mediaMeta.value
        val state = playbackState.value
        if (meta.channelId > 0L) {
            viewModelScope.launch {
                val pos = if (meta.isLive) 0L else state.positionMs
                val dur = if (meta.isLive) 0L else state.durationMs
                repository.updateWatchProgress(meta.channelId, pos, dur)
            }
        }
    }

    fun stopAndReset() {
        saveCurrentProgress()
        playerManager.stopPlayback()
        _mediaMeta.value = ActiveMediaMeta()
        _subtitleUiState.value = OnlineSubtitleUiState()
    }

    override fun onCleared() {
        saveCurrentProgress()
        playerManager.pause()
        super.onCleared()
    }

    class Factory(
        private val repository: IptvRepository,
        private val preferencesManager: PreferencesManager,
        private val onlineSubtitleRepository: OnlineSubtitleRepository,
        private val playerManager: EdenPlayerManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(repository, preferencesManager, onlineSubtitleRepository, playerManager) as T
        }
    }
}
