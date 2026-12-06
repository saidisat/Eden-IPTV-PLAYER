package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.MediaType
import com.example.data.local.PlayerEngine
import com.example.data.remote.OnlineSubtitleRepository
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.EdenSearchBar
import com.example.ui.components.formatShortTime
import com.example.ui.navigation.EdenRoute
import com.example.ui.viewmodel.OnlineSubtitleUiState
import com.example.ui.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay
import org.videolan.libvlc.util.VLCVideoLayout

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    route: EdenRoute.Player,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity

    val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()
    val mediaMeta by playerViewModel.mediaMeta.collectAsStateWithLifecycle()
    val epgPrograms by playerViewModel.channelEpg.collectAsStateWithLifecycle()
    val liveChannels by playerViewModel.liveChannels.collectAsStateWithLifecycle()
    val subtitleUiState by playerViewModel.subtitleUiState.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var showTracksDialog by remember { mutableStateOf(false) }
    var showOnlineSubtitleDialog by remember { mutableStateOf(false) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var channelDrawerQuery by remember { mutableStateOf("") }

    LaunchedEffect(route) {
        playerViewModel.startPlayback(
            title = route.title,
            streamUrl = route.streamUrl,
            logoUrl = route.logoUrl,
            channelId = route.channelId,
            isLive = route.isLive,
            startPositionMs = route.startPositionMs,
            userAgent = route.userAgent,
            referrer = route.referrer,
            epgChannelId = route.epgChannelId,
            playlistId = route.playlistId
        )
    }

    // Keep screen on and manage immersive system bars
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val insetsController = activity?.let {
            WindowCompat.getInsetsController(it.window, it.window.decorView)
        }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            playerViewModel.stopAndReset()
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(isLandscape) {
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(controlsVisible, playbackState.isPlaying, isLocked) {
        if (controlsVisible && playbackState.isPlaying && !isLocked) {
            delay(4000L)
            controlsVisible = false
        }
    }

    BackHandler {
        if (isLocked) {
            isLocked = false
        } else if (isLandscape) {
            isLandscape = false
        } else {
            onBack()
        }
    }

    val exoPlayer by playerViewModel.currentPlayer.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked, mediaMeta.isLive) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        if (!isLocked && !mediaMeta.isLive) {
                            if (offset.x < size.width / 2f) {
                                playerViewModel.seekBy(-10_000L)
                            } else {
                                playerViewModel.seekBy(10_000L)
                            }
                        } else if (!isLocked) {
                            playerViewModel.togglePlayPause()
                        }
                    }
                )
            }
    ) {
        key(playbackState.activeEngine) {
            if (playbackState.activeEngine == PlayerEngine.VLC) {
                AndroidView(
                    factory = { ctx ->
                        VLCVideoLayout(ctx).also { layout ->
                            playerViewModel.attachVlcLayout(layout)
                        }
                    },
                    update = { layout ->
                        playerViewModel.attachVlcLayout(layout)
                    },
                    onRelease = { layout ->
                        playerViewModel.detachVlcLayout(layout)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (exoPlayer != null) {
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(R.layout.view_eden_player, null, false) as PlayerView).apply {
                            useController = false
                            keepScreenOn = true
                            player = exoPlayer
                        }
                    },
                    update = { playerView ->
                        if (playerView.player !== exoPlayer) {
                            playerView.player = exoPlayer
                        }
                        playerView.resizeMode = playbackState.resizeMode.media3Mode
                    },
                    onRelease = { playerView ->
                        playerView.player = null
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Buffering indicator
        if (playbackState.isBuffering && playbackState.errorMessage == null) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
            )
        }

        // Error overlay with instant Retry + VLC Intégré / ExoPlayer fallback switch
        if (playbackState.errorMessage != null) {
            Surface(
                color = Color.Black.copy(alpha = 0.88f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Playback Interrupted",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = playbackState.errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TextButton(onClick = onBack) {
                            Text("Close", color = Color.White)
                        }
                        val alternateEngine = if (playbackState.activeEngine == PlayerEngine.EXOPLAYER) {
                            PlayerEngine.VLC
                        } else {
                            PlayerEngine.EXOPLAYER
                        }
                        OutlinedButton(
                            onClick = { playerViewModel.switchPlayerEngine(alternateEngine) },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                        ) {
                            Text("Try ${alternateEngine.label}", color = Color.White)
                        }
                        Button(onClick = { playerViewModel.retry() }) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry Stream")
                        }
                    }
                }
            }
        }

        // Locked Screen Minimal Unlock Button
        AnimatedVisibility(
            visible = isLocked && controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(20.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = CircleShape
            ) {
                IconButton(
                    onClick = { isLocked = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Lock, contentDescription = "Unlock Player", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Full Cinema HUD Controls
        AnimatedVisibility(
            visible = controlsVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.8f)
                            )
                        )
                    )
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = mediaMeta.title.ifBlank { route.title },
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (playbackState.videoHeight > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "${playbackState.videoHeight}p",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        val nowMs = System.currentTimeMillis()
                        val currentProg = epgPrograms.firstOrNull { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
                        if (currentProg != null) {
                            Text(
                                text = "${formatShortTime(currentProg.startTimeMs)} · ${currentProg.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (!playbackState.activeSubtitleLabel.isNullOrBlank()) {
                            Text(
                                text = "CC: ${playbackState.activeSubtitleLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Player Engine Toggle Pill (ExoPlayer <-> VLC Intégré)
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val nextEngine = if (playbackState.activeEngine == PlayerEngine.EXOPLAYER) {
                                    PlayerEngine.VLC
                                } else {
                                    PlayerEngine.EXOPLAYER
                                }
                                playerViewModel.switchPlayerEngine(nextEngine)
                            }
                            .testTag("player_engine_toggle_btn")
                    ) {
                        Text(
                            text = if (playbackState.activeEngine == PlayerEngine.VLC) "VLC" else "EXO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    IconButton(
                        onClick = { showTracksDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_subtitles_btn")
                    ) {
                        Icon(Icons.Default.Subtitles, contentDescription = "Audio & Subtitles", tint = Color.White)
                    }

                    IconButton(
                        onClick = { playerViewModel.cycleResizeMode() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White)
                    }

                    IconButton(
                        onClick = { isLocked = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = "Lock Controls", tint = Color.White)
                    }
                }

                // Center Transport Controls
                if (playbackState.errorMessage == null) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (mediaMeta.isLive) {
                            IconButton(
                                onClick = { playerViewModel.zapNextChannel(-1) },
                                modifier = Modifier.size(52.dp)
                            ) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous Channel", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        } else {
                            IconButton(
                                onClick = { playerViewModel.seekBy(-10_000L) },
                                modifier = Modifier.size(52.dp)
                            ) {
                                Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(66.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { playerViewModel.togglePlayPause() }
                                .testTag("player_play_pause_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        if (mediaMeta.isLive) {
                            IconButton(
                                onClick = { playerViewModel.zapNextChannel(1) },
                                modifier = Modifier.size(52.dp)
                            ) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Next Channel", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        } else {
                            IconButton(
                                onClick = { playerViewModel.seekBy(10_000L) },
                                modifier = Modifier.size(52.dp)
                            ) {
                                Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                    }
                }

                // Bottom Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (!mediaMeta.isLive && playbackState.durationMs > 0L) {
                        val dur = playbackState.durationMs.toFloat().coerceAtLeast(1f)
                        val pos = playbackState.positionMs.toFloat().coerceIn(0f, dur)
                        Slider(
                            value = pos,
                            onValueChange = { playerViewModel.seekTo(it.toLong()) },
                            valueRange = 0f..dur,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (mediaMeta.isLive) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = MaterialTheme.colorScheme.error,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${playbackState.activeEngine.label}  •  ${playbackState.resizeMode.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        } else {
                            Text(
                                text = "${formatPlayerTime(playbackState.positionMs)} / ${formatPlayerTime(playbackState.durationMs)}  •  ${playbackState.activeEngine.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!mediaMeta.isLive) {
                                TextButton(
                                    onClick = {
                                        playerViewModel.clearSubtitleFeedback()
                                        showOnlineSubtitleDialog = true
                                    },
                                    modifier = Modifier.testTag("player_bottom_online_subs_btn")
                                ) {
                                    Icon(Icons.Default.Language, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Subtitles", color = Color.White)
                                }
                            }
                            if (mediaMeta.isLive && liveChannels.isNotEmpty()) {
                                TextButton(
                                    onClick = { showChannelDrawer = true },
                                    modifier = Modifier.testTag("player_channels_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Channels", color = Color.White)
                                }
                            }
                            IconButton(
                                onClick = { isLandscape = !isLandscape },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isLandscape) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = "Toggle Orientation",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    // EPG Progress bar for Live TV when available
                    if (mediaMeta.isLive) {
                        val nowMs = System.currentTimeMillis()
                        val currentProg = epgPrograms.firstOrNull { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
                        if (currentProg != null) {
                            val total = (currentProg.endTimeMs - currentProg.startTimeMs).coerceAtLeast(1L)
                            val prog = ((nowMs - currentProg.startTimeMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { prog },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Audio, Subtitles & Player Engine Dialog
    if (showTracksDialog) {
        AlertDialog(
            onDismissRequest = { showTracksDialog = false },
            title = { Text("Audio, Subtitles & Engine") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Text(
                            "Player Engine",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlayerEngine.entries.forEach { engine ->
                                FilterChip(
                                    selected = playbackState.activeEngine == engine,
                                    onClick = { playerViewModel.switchPlayerEngine(engine) },
                                    label = { Text(engine.label) }
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    }

                    if (!mediaMeta.isLive) {
                        item {
                            Button(
                                onClick = {
                                    showTracksDialog = false
                                    playerViewModel.clearSubtitleFeedback()
                                    showOnlineSubtitleDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_search_online_subs_btn")
                            ) {
                                Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Search Subtitles Online")
                            }
                            if (!playbackState.activeSubtitleLabel.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Active Online Subtitle: ${playbackState.activeSubtitleLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }

                    if (playbackState.audioTracks.isNotEmpty()) {
                        item {
                            Text(
                                "Audio Tracks",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(playbackState.audioTracks) { track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { playerViewModel.selectTrack(track) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = track.isSelected,
                                    onClick = { playerViewModel.selectTrack(track) }
                                )
                                Text(
                                    if (track.language.isNotBlank()) "${track.label} (${track.language})" else track.label
                                )
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Subtitles",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { playerViewModel.disableSubtitles() }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = playbackState.subtitleTracks.none { it.isSelected },
                                onClick = { playerViewModel.disableSubtitles() }
                            )
                            Text("Off")
                        }
                    }

                    items(playbackState.subtitleTracks) { sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { playerViewModel.selectTrack(sub) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = sub.isSelected,
                                onClick = { playerViewModel.selectTrack(sub) }
                            )
                            Text(
                                if (sub.language.isNotBlank()) "${sub.label} (${sub.language})" else sub.label
                            )
                        }
                    }

                    if (playbackState.audioTracks.isEmpty() && playbackState.subtitleTracks.isEmpty()) {
                        item {
                            Text(
                                "No embedded audio or subtitle tracks detected for this stream.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTracksDialog = false }) { Text("Done") }
            }
        )
    }

    // Online Subtitle Search & Integration Dialog for Movies & Series
    if (showOnlineSubtitleDialog) {
        OnlineSubtitlesDialog(
            rawTitle = mediaMeta.title.ifBlank { route.title },
            uiState = subtitleUiState,
            onSearch = { query, season, episode, lang ->
                playerViewModel.searchOnlineSubtitles(query, season, episode, lang)
            },
            onSelectSubtitle = { item ->
                playerViewModel.applyOnlineSubtitle(item) {
                    showOnlineSubtitleDialog = false
                }
            },
            onApplyDirectUrl = { url ->
                playerViewModel.applyDirectSubtitleUrl(url) {
                    showOnlineSubtitleDialog = false
                }
            },
            onDismiss = { showOnlineSubtitleDialog = false }
        )
    }

    // Live Channel Switcher Bottom Sheet
    if (showChannelDrawer) {
        ModalBottomSheet(onDismissRequest = { showChannelDrawer = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Switch Live Channel",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                EdenSearchBar(
                    query = channelDrawerQuery,
                    onQueryChange = { channelDrawerQuery = it },
                    placeholder = "Filter channels..."
                )
                Spacer(modifier = Modifier.height(8.dp))

                val filtered = remember(liveChannels, channelDrawerQuery) {
                    if (channelDrawerQuery.isBlank()) liveChannels
                    else liveChannels.filter {
                        it.name.contains(channelDrawerQuery, ignoreCase = true) ||
                            it.categoryName.contains(channelDrawerQuery, ignoreCase = true)
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(380.dp)
                ) {
                    items(filtered, key = { it.id }) { ch ->
                        val isCurrent = ch.id == mediaMeta.channelId
                        Surface(
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    playerViewModel.switchLiveChannel(ch)
                                    showChannelDrawer = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChannelLogoBox(
                                    logoUrl = ch.logoUrl,
                                    name = ch.name,
                                    mediaType = MediaType.LIVE,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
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
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineSubtitlesDialog(
    rawTitle: String,
    uiState: OnlineSubtitleUiState,
    onSearch: (query: String, season: Int?, episode: Int?, langFilter: String) -> Unit,
    onSelectSubtitle: (com.example.data.remote.OnlineSubtitleItem) -> Unit,
    onApplyDirectUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val parsed = remember(rawTitle) { OnlineSubtitleRepository.parseMediaTitleAndEpisode(rawTitle) }
    var query by remember(rawTitle) { mutableStateOf(parsed.cleanTitle) }
    var seasonText by remember(rawTitle) { mutableStateOf(parsed.season?.toString() ?: "") }
    var episodeText by remember(rawTitle) { mutableStateOf(parsed.episode?.toString() ?: "") }
    var selectedLang by remember { mutableStateOf("ALL") }
    var showDirectUrl by remember { mutableStateOf(false) }
    var directUrl by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    val runSearch: () -> Unit = {
        focusManager.clearFocus()
        onSearch(
            query.trim(),
            seasonText.trim().toIntOrNull(),
            episodeText.trim().toIntOrNull(),
            selectedLang
        )
    }

    LaunchedEffect(rawTitle) {
        if (parsed.cleanTitle.isNotBlank()) {
            onSearch(parsed.cleanTitle, parsed.season, parsed.episode, selectedLang)
        }
    }

    val langOptions = remember {
        listOf(
            "ALL" to "All",
            "fre" to "Français",
            "eng" to "English",
            "ara" to "العربية",
            "spa" to "Español",
            "ger" to "Deutsch",
            "ita" to "Italiano"
        )
    }

    AlertDialog(
        onDismissRequest = { if (!uiState.isDownloading) onDismiss() },
        title = { Text("Search Internet Subtitles") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Movie or Series Title") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subtitle_search_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = seasonText,
                        onValueChange = { seasonText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Season") },
                        placeholder = { Text("Opt.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = episodeText,
                        onValueChange = { episodeText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Episode") },
                        placeholder = { Text("Opt.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = runSearch,
                        enabled = !uiState.isSearching && !uiState.isDownloading && query.isNotBlank(),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("subtitle_search_go_btn")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(langOptions) { (code, label) ->
                        FilterChip(
                            selected = selectedLang == code,
                            onClick = {
                                selectedLang = code
                                if (query.isNotBlank()) {
                                    onSearch(
                                        query.trim(),
                                        seasonText.trim().toIntOrNull(),
                                        episodeText.trim().toIntOrNull(),
                                        code
                                    )
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }

                if (uiState.isSearching || uiState.isDownloading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = uiState.statusMessage ?: if (uiState.isSearching) "Searching online subtitles..." else "Downloading subtitle...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (!uiState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (uiState.results.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(uiState.results, key = { it.id + "_" + it.url }) { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !uiState.isDownloading) {
                                        onSelectSubtitle(item)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = item.format.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.languageName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = item.fileName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = "Load Subtitle",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (showDirectUrl) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = directUrl,
                            onValueChange = { directUrl = it },
                            label = { Text("Direct .SRT / .VTT URL") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onApplyDirectUrl(directUrl) },
                            enabled = !uiState.isDownloading && directUrl.isNotBlank()
                        ) {
                            Text("Load")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !uiState.isDownloading) {
                Text("Close")
            }
        },
        dismissButton = {
            TextButton(onClick = { showDirectUrl = !showDirectUrl }) {
                Text(if (showDirectUrl) "Hide URL" else "Paste URL")
            }
        }
    )
}

private fun formatPlayerTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)
}
