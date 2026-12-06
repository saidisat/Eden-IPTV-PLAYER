package com.example.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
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
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.data.local.BufferPreset
import com.example.data.local.DEFAULT_STREAM_USER_AGENT
import com.example.data.local.PlayerEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout

enum class VideoResizeMode(val label: String, val media3Mode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM);

    fun toVlcScale(): MediaPlayer.ScaleType = when (this) {
        FIT -> MediaPlayer.ScaleType.SURFACE_BEST_FIT
        FILL -> MediaPlayer.ScaleType.SURFACE_FILL
        ZOOM -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
    }
}

data class MediaTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val trackType: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean,
    val isSupported: Boolean,
    val vlcTrackId: Int = -1
)

data class ExternalSubtitleConfig(
    val uri: Uri,
    val mimeType: String,
    val label: String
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
    val subtitleTracks: List<MediaTrackInfo> = emptyList(),
    val activeEngine: PlayerEngine = PlayerEngine.EXOPLAYER,
    val activeSubtitleLabel: String? = null
)

@OptIn(UnstableApi::class)
class EdenPlayerManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private var exoPlayer: ExoPlayer? = null
    private var libVlc: LibVLC? = null
    private var vlcPlayer: MediaPlayer? = null
    private var attachedVlcLayout: VLCVideoLayout? = null

    private var currentBufferPreset: BufferPreset = BufferPreset.BALANCED
    private var currentEngine: PlayerEngine = PlayerEngine.EXOPLAYER
    private var currentOriginalUrl: String = ""
    private var currentCandidateUrls: List<String> = emptyList()
    private var currentCandidateIndex: Int = 0
    private var currentIsLive: Boolean = false
    private var currentPreferredFormat: String = "ts"
    private var currentExternalSubtitle: ExternalSubtitleConfig? = null

    @Volatile
    private var currentUserAgent: String = DEFAULT_STREAM_USER_AGENT

    @Volatile
    private var currentReferrer: String = ""

    private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)
    val playerFlow: StateFlow<ExoPlayer?> = _playerFlow.asStateFlow()

    private val _playbackState = MutableStateFlow(PlayerPlaybackState())
    val playbackState: StateFlow<PlayerPlaybackState> = _playbackState.asStateFlow()

    private val streamingHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .addInterceptor { chain ->
                val reqBuilder = chain.request().newBuilder()
                val ua = resolveUserAgent(currentUserAgent)
                reqBuilder.header("User-Agent", ua)
                reqBuilder.header("Accept", "*/*")
                reqBuilder.header("Connection", "keep-alive")
                val ref = currentReferrer
                if (ref.isNotBlank()) {
                    reqBuilder.header("Referer", ref)
                }
                chain.proceed(reqBuilder.build())
            }
            .build()
    }

    private val exoListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (currentEngine != PlayerEngine.EXOPLAYER) return
            _playbackState.value = _playbackState.value.copy(isPlaying = isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (currentEngine != PlayerEngine.EXOPLAYER) return
            val buffering = playbackState == Player.STATE_BUFFERING
            val player = exoPlayer
            _playbackState.value = _playbackState.value.copy(
                isBuffering = buffering,
                isLive = player?.isCurrentMediaItemLive ?: currentIsLive,
                durationMs = (player?.duration ?: 0L).coerceAtLeast(0L)
            )
        }

        override fun onRenderedFirstFrame() {
            if (currentEngine != PlayerEngine.EXOPLAYER) return
            _playbackState.value = _playbackState.value.copy(isBuffering = false, errorMessage = null)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (currentEngine != PlayerEngine.EXOPLAYER) return
            _playbackState.value = _playbackState.value.copy(
                videoWidth = videoSize.width,
                videoHeight = videoSize.height
            )
        }

        override fun onTracksChanged(tracks: Tracks) {
            if (currentEngine != PlayerEngine.EXOPLAYER) return
            extractExoTracks(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            if (currentEngine != PlayerEngine.EXOPLAYER) return
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                exoPlayer?.apply {
                    seekToDefaultPosition()
                    prepare()
                    play()
                }
                _playbackState.value = _playbackState.value.copy(errorMessage = null, isBuffering = true)
                return
            }

            if (tryNextLiveFallback()) {
                return
            }

            _playbackState.value = _playbackState.value.copy(
                isBuffering = false,
                errorMessage = error.localizedMessage ?: "Stream playback error (${error.errorCodeName})"
            )
        }
    }

    private val vlcListener = MediaPlayer.EventListener { event ->
        mainHandler.post {
            if (currentEngine != PlayerEngine.VLC) return@post
            val vp = vlcPlayer ?: return@post
            when (event.type) {
                MediaPlayer.Event.Opening -> {
                    _playbackState.value = _playbackState.value.copy(
                        isBuffering = true,
                        errorMessage = null
                    )
                }
                MediaPlayer.Event.Buffering -> {
                    val buffering = event.buffering < 99.5f && !vp.isPlaying
                    _playbackState.value = _playbackState.value.copy(isBuffering = buffering)
                }
                MediaPlayer.Event.Playing -> {
                    val vt = runCatching { vp.currentVideoTrack }.getOrNull()
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = true,
                        isBuffering = false,
                        errorMessage = null,
                        durationMs = vp.length.coerceAtLeast(0L),
                        videoWidth = vt?.width ?: _playbackState.value.videoWidth,
                        videoHeight = vt?.height ?: _playbackState.value.videoHeight
                    )
                    extractVlcTracks()
                }
                MediaPlayer.Event.Paused,
                MediaPlayer.Event.Stopped -> {
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        isBuffering = false
                    )
                }
                MediaPlayer.Event.Vout -> {
                    val vt = runCatching { vp.currentVideoTrack }.getOrNull()
                    _playbackState.value = _playbackState.value.copy(
                        isBuffering = false,
                        errorMessage = null,
                        videoWidth = vt?.width ?: _playbackState.value.videoWidth,
                        videoHeight = vt?.height ?: _playbackState.value.videoHeight
                    )
                    extractVlcTracks()
                }
                MediaPlayer.Event.ESAdded,
                MediaPlayer.Event.ESDeleted,
                MediaPlayer.Event.ESSelected -> {
                    extractVlcTracks()
                }
                MediaPlayer.Event.EncounteredError -> {
                    if (!tryNextLiveFallback()) {
                        _playbackState.value = _playbackState.value.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = "VLC unable to open stream"
                        )
                    }
                }
            }
        }
    }

    fun getOrCreateExoPlayer(
        bufferPreset: BufferPreset = BufferPreset.BALANCED,
        userAgent: String = DEFAULT_STREAM_USER_AGENT,
        referrer: String = ""
    ): ExoPlayer {
        currentUserAgent = resolveUserAgent(userAgent)
        currentReferrer = referrer

        val existing = exoPlayer
        if (existing != null && bufferPreset == currentBufferPreset) {
            return existing
        }

        releaseExoPlayer()
        currentBufferPreset = bufferPreset

        val dataSourceFactory = OkHttpDataSource.Factory(streamingHttpClient)
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )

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

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setExceedVideoConstraintsIfNecessary(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowVideoNonSeamlessAdaptiveness(true)
                .build()
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                addListener(exoListener)
                playWhenReady = true
            }

        exoPlayer = player
        _playerFlow.value = player
        return player
    }

    private fun getOrCreateVlcPlayer(bufferPreset: BufferPreset): MediaPlayer {
        val existing = vlcPlayer
        if (existing != null && libVlc != null && bufferPreset == currentBufferPreset) {
            return existing
        }

        releaseVlcPlayer()
        currentBufferPreset = bufferPreset

        val cachingMs = (bufferPreset.minBufferMs / 2).coerceIn(1500, 8000)
        val options = arrayListOf(
            "--network-caching=$cachingMs",
            "--live-caching=$cachingMs",
            "--http-reconnect",
            "--rtsp-tcp",
            "--avcodec-fast"
        )
        val vlc = LibVLC(context, options)
        val mp = MediaPlayer(vlc).apply {
            setEventListener(vlcListener)
            videoScale = _playbackState.value.resizeMode.toVlcScale()
        }
        libVlc = vlc
        vlcPlayer = mp
        attachedVlcLayout?.let { layout ->
            runCatching { mp.attachViews(layout, null, false, false) }
        }
        return mp
    }

    fun attachVlcLayout(layout: VLCVideoLayout) {
        attachedVlcLayout = layout
        if (currentEngine == PlayerEngine.VLC) {
            val mp = vlcPlayer ?: getOrCreateVlcPlayer(currentBufferPreset)
            runCatching {
                mp.detachViews()
                mp.attachViews(layout, null, false, false)
                mp.videoScale = _playbackState.value.resizeMode.toVlcScale()
            }
        }
    }

    fun detachVlcLayout(layout: VLCVideoLayout) {
        if (attachedVlcLayout === layout) {
            attachedVlcLayout = null
            runCatching { vlcPlayer?.detachViews() }
        }
    }

    fun playMedia(
        url: String,
        isLive: Boolean,
        startPositionMs: Long = 0L,
        bufferPreset: BufferPreset = BufferPreset.BALANCED,
        userAgent: String = DEFAULT_STREAM_USER_AGENT,
        referrer: String = "",
        engine: PlayerEngine = currentEngine,
        preferredXtreamFormat: String = currentPreferredFormat,
        externalSubtitle: ExternalSubtitleConfig? = null
    ) {
        currentOriginalUrl = url
        currentIsLive = isLive
        currentPreferredFormat = preferredXtreamFormat
        currentEngine = engine
        currentUserAgent = resolveUserAgent(userAgent)
        currentReferrer = referrer
        currentExternalSubtitle = externalSubtitle

        currentCandidateUrls = if (isLive) {
            buildLiveCandidateUrls(url, preferredXtreamFormat)
        } else {
            listOf(url)
        }
        currentCandidateIndex = 0

        _playbackState.value = PlayerPlaybackState(
            isBuffering = true,
            isLive = isLive,
            resizeMode = _playbackState.value.resizeMode,
            activeEngine = engine,
            activeSubtitleLabel = externalSubtitle?.label
        )

        playCandidateAtCurrentIndex(startPositionMs, bufferPreset)
    }

    fun switchEngineAndReplay(
        engine: PlayerEngine,
        bufferPreset: BufferPreset = currentBufferPreset
    ) {
        val url = currentOriginalUrl
        if (url.isBlank()) {
            currentEngine = engine
            _playbackState.value = _playbackState.value.copy(activeEngine = engine)
            return
        }
        val resumePos = if (currentIsLive) 0L else _playbackState.value.positionMs
        playMedia(
            url = url,
            isLive = currentIsLive,
            startPositionMs = resumePos,
            bufferPreset = bufferPreset,
            userAgent = currentUserAgent,
            referrer = currentReferrer,
            engine = engine,
            preferredXtreamFormat = currentPreferredFormat,
            externalSubtitle = currentExternalSubtitle
        )
    }

    fun attachExternalSubtitle(uri: Uri, mimeType: String, label: String) {
        val sub = ExternalSubtitleConfig(uri = uri, mimeType = mimeType, label = label)
        currentExternalSubtitle = sub
        _playbackState.value = _playbackState.value.copy(activeSubtitleLabel = label)

        if (currentEngine == PlayerEngine.VLC) {
            val mp = vlcPlayer ?: return
            runCatching {
                mp.addSlave(IMedia.Slave.Type.Subtitle, uri, true)
            }
            mainHandler.postDelayed({ extractVlcTracks() }, 450L)
        } else {
            val player = exoPlayer ?: return
            val activeUrl = currentCandidateUrls.getOrNull(currentCandidateIndex) ?: currentOriginalUrl
            if (activeUrl.isBlank()) return
            val resumeMs = if (currentIsLive) 0L else player.currentPosition.coerceAtLeast(0L)
            val mediaItem = buildExoMediaItem(
                url = activeUrl,
                forceHlsMime = activeUrl.substringBefore('?').lowercase().endsWith(".m3u8") && currentCandidateIndex == 0,
                subtitle = sub
            )
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
            player.setMediaItem(mediaItem)
            if (!currentIsLive && resumeMs > 0L) {
                player.seekTo(resumeMs)
            }
            player.prepare()
            player.playWhenReady = true
        }
    }

    private fun playCandidateAtCurrentIndex(
        startPositionMs: Long,
        bufferPreset: BufferPreset
    ) {
        val targetUrl = currentCandidateUrls.getOrNull(currentCandidateIndex) ?: return

        if (currentEngine == PlayerEngine.VLC) {
            exoPlayer?.pause()
            exoPlayer?.clearMediaItems()
            val mp = getOrCreateVlcPlayer(bufferPreset)
            val vlc = libVlc ?: return

            runCatching { mp.stop() }
            val media = Media(vlc, Uri.parse(targetUrl)).apply {
                setHWDecoderEnabled(true, false)
                addOption(":http-user-agent=${resolveUserAgent(currentUserAgent)}")
                if (currentReferrer.isNotBlank()) {
                    addOption(":http-referrer=$currentReferrer")
                }
                addOption(":http-reconnect")
                if (!currentIsLive && startPositionMs > 0L) {
                    val startSec = (startPositionMs / 1000L).coerceAtLeast(0L)
                    if (startSec > 0L) addOption(":start-time=$startSec")
                }
            }
            mp.media = media
            media.release()
            attachedVlcLayout?.let { layout ->
                runCatching {
                    mp.detachViews()
                    mp.attachViews(layout, null, false, false)
                }
            }
            mp.videoScale = _playbackState.value.resizeMode.toVlcScale()
            mp.play()
            currentExternalSubtitle?.let { sub ->
                mainHandler.postDelayed({
                    runCatching { mp.addSlave(IMedia.Slave.Type.Subtitle, sub.uri, true) }
                }, 400L)
            }
        } else {
            runCatching { vlcPlayer?.stop() }
            val player = getOrCreateExoPlayer(bufferPreset, currentUserAgent, currentReferrer)
            val lower = targetUrl.substringBefore('?').lowercase()
            val forceHls = lower.endsWith(".m3u8") && currentCandidateIndex == 0
            val mediaItem = buildExoMediaItem(
                url = targetUrl,
                forceHlsMime = forceHls,
                subtitle = currentExternalSubtitle
            )
            if (currentExternalSubtitle != null) {
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .build()
            }
            player.setMediaItem(mediaItem)
            if (!currentIsLive && startPositionMs > 0L) {
                player.seekTo(startPositionMs)
            }
            player.prepare()
            player.playWhenReady = true
        }
    }

    private fun buildExoMediaItem(
        url: String,
        forceHlsMime: Boolean,
        subtitle: ExternalSubtitleConfig?
    ): MediaItem {
        val builder = MediaItem.Builder().setUri(url)
        val lower = url.substringBefore('?').lowercase()
        when {
            forceHlsMime -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lower.endsWith(".mpd") -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
        }
        if (subtitle != null) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subtitle.uri)
                .setMimeType(subtitle.mimeType)
                .setLanguage("und")
                .setLabel(subtitle.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        return builder.build()
    }

    private fun tryNextLiveFallback(): Boolean {
        if (!currentIsLive) return false
        val nextIndex = currentCandidateIndex + 1
        if (nextIndex >= currentCandidateUrls.size) return false
        currentCandidateIndex = nextIndex
        _playbackState.value = _playbackState.value.copy(
            isBuffering = true,
            errorMessage = null
        )
        playCandidateAtCurrentIndex(0L, currentBufferPreset)
        return true
    }

    fun refreshProgress() {
        if (currentEngine == PlayerEngine.VLC) {
            val mp = vlcPlayer ?: return
            val len = mp.length.coerceAtLeast(0L)
            val time = mp.time.coerceAtLeast(0L)
            _playbackState.value = _playbackState.value.copy(
                positionMs = time,
                durationMs = len,
                bufferedPositionMs = time,
                isPlaying = mp.isPlaying,
                isLive = currentIsLive || len == 0L
            )
        } else {
            val player = exoPlayer ?: return
            _playbackState.value = _playbackState.value.copy(
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.coerceAtLeast(0L),
                bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
                isPlaying = player.isPlaying,
                isLive = player.isCurrentMediaItemLive || currentIsLive
            )
        }
    }

    fun togglePlayPause() {
        if (currentEngine == PlayerEngine.VLC) {
            val mp = vlcPlayer ?: return
            if (mp.isPlaying) mp.pause() else mp.play()
        } else {
            val player = exoPlayer ?: return
            if (player.isPlaying) player.pause() else player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        if (currentEngine == PlayerEngine.VLC) {
            vlcPlayer?.time = target
        } else {
            exoPlayer?.seekTo(target)
        }
    }

    fun seekBy(deltaMs: Long) {
        if (currentEngine == PlayerEngine.VLC) {
            val mp = vlcPlayer ?: return
            val len = mp.length.coerceAtLeast(0L)
            val target = (mp.time + deltaMs).let { if (len > 0L) it.coerceIn(0L, len) else it.coerceAtLeast(0L) }
            mp.time = target
        } else {
            val player = exoPlayer ?: return
            val target = (player.currentPosition + deltaMs).coerceIn(0L, player.duration.coerceAtLeast(0L))
            player.seekTo(target)
        }
    }

    fun cycleResizeMode() {
        val modes = VideoResizeMode.entries
        val next = modes[(modes.indexOf(_playbackState.value.resizeMode) + 1) % modes.size]
        _playbackState.value = _playbackState.value.copy(resizeMode = next)
        if (currentEngine == PlayerEngine.VLC) {
            vlcPlayer?.videoScale = next.toVlcScale()
        }
    }

    fun selectTrack(track: MediaTrackInfo) {
        if (currentEngine == PlayerEngine.VLC) {
            val mp = vlcPlayer ?: return
            if (track.trackType == C.TRACK_TYPE_AUDIO) {
                mp.audioTrack = track.vlcTrackId
            } else if (track.trackType == C.TRACK_TYPE_TEXT) {
                mp.spuTrack = track.vlcTrackId
            }
            extractVlcTracks()
        } else {
            val player = exoPlayer ?: return
            val group = player.currentTracks.groups.getOrNull(track.groupIndex) ?: return
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(track.trackType, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex))
                .build()
        }
    }

    fun disableSubtitles() {
        if (currentEngine == PlayerEngine.VLC) {
            vlcPlayer?.spuTrack = -1
            extractVlcTracks()
        } else {
            val player = exoPlayer ?: return
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        }
    }

    fun retry() {
        if (currentOriginalUrl.isBlank()) return
        currentCandidateIndex = 0
        _playbackState.value = _playbackState.value.copy(errorMessage = null, isBuffering = true)
        val resumeMs = if (currentIsLive) 0L else _playbackState.value.positionMs
        playCandidateAtCurrentIndex(resumeMs, currentBufferPreset)
    }

    fun pause() {
        exoPlayer?.pause()
        runCatching { vlcPlayer?.pause() }
    }

    fun stopPlayback() {
        exoPlayer?.pause()
        exoPlayer?.clearMediaItems()
        runCatching { vlcPlayer?.stop() }
    }

    private fun releaseExoPlayer() {
        exoPlayer?.removeListener(exoListener)
        exoPlayer?.release()
        exoPlayer = null
        _playerFlow.value = null
    }

    private fun releaseVlcPlayer() {
        runCatching {
            vlcPlayer?.setEventListener(null)
            vlcPlayer?.stop()
            vlcPlayer?.detachViews()
            vlcPlayer?.release()
        }
        vlcPlayer = null
        runCatching { libVlc?.release() }
        libVlc = null
    }

    fun release() {
        releaseExoPlayer()
        releaseVlcPlayer()
    }

    private fun extractExoTracks(tracks: Tracks) {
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

    private fun extractVlcTracks() {
        val mp = vlcPlayer ?: return
        val currentAudioId = runCatching { mp.audioTrack }.getOrDefault(-1)
        val currentSpuId = runCatching { mp.spuTrack }.getOrDefault(-1)

        val audio = runCatching { mp.audioTracks }.getOrNull()
            ?.filter { it.id != -1 }
            ?.mapIndexed { idx, desc ->
                MediaTrackInfo(
                    groupIndex = 0,
                    trackIndex = idx,
                    trackType = C.TRACK_TYPE_AUDIO,
                    label = desc.name ?: "Audio ${idx + 1}",
                    language = "",
                    isSelected = desc.id == currentAudioId,
                    isSupported = true,
                    vlcTrackId = desc.id
                )
            } ?: emptyList()

        val subs = runCatching { mp.spuTracks }.getOrNull()
            ?.filter { it.id != -1 }
            ?.mapIndexed { idx, desc ->
                MediaTrackInfo(
                    groupIndex = 1,
                    trackIndex = idx,
                    trackType = C.TRACK_TYPE_TEXT,
                    label = desc.name ?: "Subtitle ${idx + 1}",
                    language = "",
                    isSelected = desc.id == currentSpuId,
                    isSupported = true,
                    vlcTrackId = desc.id
                )
            } ?: emptyList()

        _playbackState.value = _playbackState.value.copy(
            audioTracks = audio,
            subtitleTracks = subs
        )
    }

    companion object {
        fun resolveUserAgent(rawUa: String): String {
            return if (rawUa.isBlank() || rawUa.startsWith("EDEN-IPTV", ignoreCase = true)) {
                DEFAULT_STREAM_USER_AGENT
            } else {
                rawUa
            }
        }

        fun buildLiveCandidateUrls(rawUrl: String, preferredFormat: String): List<String> {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) return emptyList()

            val querySuffix = if ('?' in trimmed) "?" + trimmed.substringAfter('?') else ""
            val pathPart = trimmed.substringBefore('?')
            val lower = pathPart.lowercase()

            val isXtreamLivePath = Regex(""".*/live/[^/]+/[^/]+/[^/]+$""", RegexOption.IGNORE_CASE)
                .matches(pathPart)

            val candidates = linkedSetOf<String>()
            if (isXtreamLivePath) {
                val base = when {
                    lower.endsWith(".m3u8") -> pathPart.dropLast(5)
                    lower.endsWith(".ts") -> pathPart.dropLast(3)
                    else -> pathPart
                }
                if (preferredFormat.equals("m3u8", ignoreCase = true)) {
                    candidates.add("$base.m3u8$querySuffix")
                    candidates.add("$base.ts$querySuffix")
                } else {
                    candidates.add("$base.ts$querySuffix")
                    candidates.add("$base.m3u8$querySuffix")
                }
                candidates.add("$base$querySuffix")
            } else if (lower.endsWith(".m3u8")) {
                val base = pathPart.dropLast(5)
                candidates.add(trimmed)
                candidates.add("$base.ts$querySuffix")
                candidates.add("$base$querySuffix")
            } else if (lower.endsWith(".ts")) {
                val base = pathPart.dropLast(3)
                candidates.add(trimmed)
                candidates.add("$base.m3u8$querySuffix")
                candidates.add("$base$querySuffix")
            } else {
                candidates.add(trimmed)
            }
            return candidates.toList()
        }
    }
}
