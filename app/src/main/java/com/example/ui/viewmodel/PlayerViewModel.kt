package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PreferencesManager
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

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModel(
    private val repository: IptvRepository,
    private val preferencesManager: PreferencesManager,
    val playerManager: EdenPlayerManager
) : ViewModel() {

    val playbackState: StateFlow<PlayerPlaybackState> = playerManager.playbackState
    val currentPlayer: StateFlow<ExoPlayer?> = playerManager.playerFlow

    private val _mediaMeta = MutableStateFlow(ActiveMediaMeta())
    val mediaMeta: StateFlow<ActiveMediaMeta> = _mediaMeta.asStateFlow()

    private val _liveChannels = MutableStateFlow<List<ChannelEntity>>(emptyList())
    val liveChannels: StateFlow<List<ChannelEntity>> = _liveChannels.asStateFlow()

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
            val resolvedUa = userAgent.ifBlank { settings.defaultUserAgent }
            playerManager.playMedia(
                url = streamUrl,
                isLive = isLive,
                startPositionMs = startPositionMs,
                bufferPreset = settings.bufferPreset,
                userAgent = resolvedUa,
                referrer = referrer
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
            val resolvedUa = channel.userAgent.ifBlank { settings.defaultUserAgent }
            playerManager.playMedia(
                url = channel.streamUrl,
                isLive = true,
                startPositionMs = 0L,
                bufferPreset = settings.bufferPreset,
                userAgent = resolvedUa,
                referrer = channel.referrer
            )
            repository.updateWatchProgress(channel.id, 0L, 0L)
            repository.refreshShortEpgForChannel(channel)
        }
    }

    fun zapNextChannel(delta: Int) {
        val list = _liveChannels.value
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == _mediaMeta.value.channelId }
        val nextIdx = if (currentIdx == -1) 0 else (currentIdx + delta + list.size) % list.size
        switchLiveChannel(list[nextIdx])
    }

    fun getExoPlayer(): ExoPlayer? = runCatching { playerManager.getOrCreatePlayer() }.getOrNull()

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
        playerManager.pause()
        _mediaMeta.value = ActiveMediaMeta()
    }

    override fun onCleared() {
        saveCurrentProgress()
        playerManager.pause()
        super.onCleared()
    }

    class Factory(
        private val repository: IptvRepository,
        private val preferencesManager: PreferencesManager,
        private val playerManager: EdenPlayerManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(repository, preferencesManager, playerManager) as T
        }
    }
}
