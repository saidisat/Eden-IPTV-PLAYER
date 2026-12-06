package com.example.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.data.local.BufferPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient

enum class VideoResizeMode(val label: String, val media3Mode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
}

data class MediaTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val trackType: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean,
    val isSupported: Boolean
)

data class PlayerPlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isLive: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val errorMessage: String? = null,
    val resizeMode: VideoResizeMode = VideoResizeMode.FIT,
    val audioTracks: List<MediaTrackInfo> = emptyList(),
    val subtitleTracks: List<MediaTrackInfo> = emptyList()
)

@OptIn(UnstableApi::class)
class EdenPlayerManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private var exoPlayer: ExoPlayer? = null
    private var currentBufferPreset: BufferPreset = BufferPreset.BALANCED
    private var currentUserAgent: String = "EDEN-IPTV/1.0"
    private var currentReferrer: String = ""

    private val _playbackState = MutableStateFlow(PlayerPlaybackState())
    val playbackState: StateFlow<PlayerPlaybackState> = _playbackState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.value = _playbackState.value.copy(isPlaying = isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val player = exoPlayer
            _playbackState.value = _playbackState.value.copy(
                isBuffering = buffering,
                isLive = player?.isCurrentMediaItemLive ?: _playbackState.value.isLive,
                durationMs = (player?.duration ?: 0L).coerceAtLeast(0L)
            )
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _playbackState.value = _playbackState.value.copy(
                videoWidth = videoSize.width,
                videoHeight = videoSize.height
            )
        }

        override fun onTracksChanged(tracks: Tracks) {
            extractTracks(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                exoPlayer?.apply {
                    seekToDefaultPosition()
                    prepare()
                    play()
                }
                _playbackState.value = _playbackState.value.copy(errorMessage = null, isBuffering = true)
            } else {
                _playbackState.value = _playbackState.value.copy(
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Stream playback error (${error.errorCodeName})"
                )
            }
        }
    }

    fun getOrCreatePlayer(
        bufferPreset: BufferPreset = BufferPreset.BALANCED,
        userAgent: String = "EDEN-IPTV/1.0",
        referrer: String = ""
    ): ExoPlayer {
        val headersChanged = userAgent != currentUserAgent || referrer != currentReferrer
        val presetChanged = bufferPreset != currentBufferPreset
        if (exoPlayer != null && !headersChanged && !presetChanged) {
            return exoPlayer!!
        }

        release()
        currentBufferPreset = bufferPreset
        currentUserAgent = userAgent.ifBlank { "EDEN-IPTV/1.0" }
        currentReferrer = referrer

        val headers = mutableMapOf<String, String>()
        if (currentReferrer.isNotBlank()) {
            headers["Referer"] = currentReferrer
        }

        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(currentUserAgent)
            .setDefaultRequestProperties(headers)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                bufferPreset.minBufferMs,
                bufferPreset.maxBufferMs,
                1500,
                3000
            )
            .build()

        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .build()
            .apply {
                addListener(playerListener)
                playWhenReady = true
            }

        exoPlayer = player
        return player
    }

    fun playMedia(
        url: String,
        isLive: Boolean,
        startPositionMs: Long = 0L,
        bufferPreset: BufferPreset = BufferPreset.BALANCED,
        userAgent: String = "EDEN-IPTV/1.0",
        referrer: String = ""
    ) {
        val player = getOrCreatePlayer(bufferPreset, userAgent, referrer)
        _playbackState.value = PlayerPlaybackState(
            isBuffering = true,
            isLive = isLive,
            resizeMode = _playbackState.value.resizeMode
        )

        val mediaItemBuilder = MediaItem.Builder().setUri(url)
        val lower = url.substringBefore('?').lowercase()
        when {
            lower.endsWith(".m3u8") -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lower.endsWith(".mpd") -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            lower.endsWith(".ts") -> mediaItemBuilder.setMimeType(MimeTypes.VIDEO_MP2T)
        }

        player.setMediaItem(mediaItemBuilder.build())
        if (!isLive && startPositionMs > 0L) {
            player.seekTo(startPositionMs)
        }
        player.prepare()
        player.playWhenReady = true
    }

    fun refreshProgress() {
        val player = exoPlayer ?: return
        _playbackState.value = _playbackState.value.copy(
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.coerceAtLeast(0L),
            bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
            isPlaying = player.isPlaying,
            isLive = player.isCurrentMediaItemLive
        )
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        val target = (player.currentPosition + deltaMs).coerceIn(0L, player.duration.coerceAtLeast(0L))
        player.seekTo(target)
    }

    fun cycleResizeMode() {
        val modes = VideoResizeMode.entries
        val next = modes[(modes.indexOf(_playbackState.value.resizeMode) + 1) % modes.size]
        _playbackState.value = _playbackState.value.copy(resizeMode = next)
    }

    fun selectTrack(track: MediaTrackInfo) {
        val player = exoPlayer ?: return
        val group = player.currentTracks.groups.getOrNull(track.groupIndex) ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(track.trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex))
            .build()
    }

    fun disableSubtitles() {
        val player = exoPlayer ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    fun retry() {
        val player = exoPlayer ?: return
        _playbackState.value = _playbackState.value.copy(errorMessage = null, isBuffering = true)
        player.prepare()
        player.play()
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun release() {
        exoPlayer?.removeListener(playerListener)
        exoPlayer?.release()
        exoPlayer = null
    }

    private fun extractTracks(tracks: Tracks) {
        val audio = mutableListOf<MediaTrackInfo>()
        val subs = mutableListOf<MediaTrackInfo>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            val type = group.type
            if (type == C.TRACK_TYPE_AUDIO || type == C.TRACK_TYPE_TEXT) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val lang = format.language.orEmpty()
                    val label = format.label ?: lang.ifBlank { "Track ${i + 1}" }
                    val info = MediaTrackInfo(
                        groupIndex = groupIdx,
                        trackIndex = i,
                        trackType = type,
                        label = label,
                        language = lang,
                        isSelected = group.isTrackSelected(i),
                        isSupported = group.isTrackSupported(i)
                    )
                    if (type == C.TRACK_TYPE_AUDIO) audio.add(info) else subs.add(info)
                }
            }
        }
        _playbackState.value = _playbackState.value.copy(
            audioTracks = audio,
            subtitleTracks = subs
        )
    }
}
