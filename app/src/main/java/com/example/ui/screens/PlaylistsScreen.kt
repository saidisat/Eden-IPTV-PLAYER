package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BufferPreset
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.local.UserSettings
import com.example.data.repository.SyncProgress
import com.example.ui.components.SyncProgressBanner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistEntity>,
    settings: UserSettings,
    syncProgress: SyncProgress,
    onActivatePlaylist: (Long) -> Unit,
    onRefreshPlaylist: (Long) -> Unit,
    onSyncEpg: (Long) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenAddXtream: () -> Unit,
    onOpenAddM3uUrl: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectXtreamFormat: (String) -> Unit,
    onSelectBufferPreset: (BufferPreset) -> Unit,
    onUpdateUserAgent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var userAgentDraft by remember(settings.defaultUserAgent) {
        mutableStateOf(settings.defaultUserAgent)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Playlists & Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Manage Xtream-Codes API accounts, M3U Plus sources, and player preferences.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            SyncProgressBanner(syncProgress = syncProgress)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenAddXtream,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("playlists_add_xtream_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Xtream API", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenAddM3uUrl,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("playlists_add_m3u_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("M3U URL", maxLines = 1)
                }
            }
        }

        if (playlists.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Saved Sources (${playlists.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(playlists, key = { it.id }) { playlist ->
                PlaylistSourceCard(
                    playlist = playlist,
                    onActivate = { onActivatePlaylist(playlist.id) },
                    onRefresh = { onRefreshPlaylist(playlist.id) },
                    onSyncEpg = { onSyncEpg(playlist.id) },
                    onDelete = { onDeletePlaylist(playlist.id) }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Playback & Appearance",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dark Cinema Theme", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Obsidian dark surface for low-light viewing",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.darkTheme,
                            onCheckedChange = onToggleDarkTheme,
                            modifier = Modifier.testTag("settings_dark_theme_switch")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Text("Xtream Live Stream Format", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("m3u8" to "HLS (.m3u8)", "ts" to "MPEG-TS (.ts)").forEach { (fmt, label) ->
                            FilterChip(
                                selected = settings.preferredXtreamOutput == fmt,
                                onClick = { onSelectXtreamFormat(fmt) },
                                label = { Text(label) }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Text("Stream Buffer Preset", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BufferPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.bufferPreset == preset,
                                onClick = { onSelectBufferPreset(preset) },
                                label = {
                                    Text(
                                        when (preset) {
                                            BufferPreset.FAST_ZAP -> "Fast Zap"
                                            BufferPreset.BALANCED -> "Balanced"
                                            BufferPreset.HIGH_STABILITY -> "Stable"
                                        }
                                    )
                                }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Text("Default HTTP User-Agent", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = userAgentDraft,
                            onValueChange = { userAgentDraft = it },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = { onUpdateUserAgent(userAgentDraft) },
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistSourceCard(
    playlist: PlaylistEntity,
    onActivate: () -> Unit,
    onRefresh: () -> Unit,
    onSyncEpg: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onActivate),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (playlist.isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        border = BorderStroke(
            width = if (playlist.isActive) 1.5.dp else 1.dp,
            color = if (playlist.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (playlist.isActive) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Active playlist",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    val label = when (playlist.type) {
                        PlaylistType.XTREAM -> "XTREAM"
                        PlaylistType.M3U_URL -> "M3U URL"
                        PlaylistType.M3U_FILE -> "M3U FILE"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val subline = when (playlist.type) {
                PlaylistType.XTREAM -> "${playlist.serverUrl}  •  ${playlist.username}"
                PlaylistType.M3U_URL -> playlist.m3uUrl
                PlaylistType.M3U_FILE -> "Local storage document"
            }
            Text(
                text = subline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Live: ${playlist.totalChannels}  •  Movies: ${playlist.totalMovies}  •  Series: ${playlist.totalSeries}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (playlist.type == PlaylistType.XTREAM) {
                val expText = playlist.expirationTimestampSec?.let { sec ->
                    SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(sec * 1000L))
                } ?: "Unlimited"
                val connText = if (playlist.maxConnections != null) {
                    "${playlist.activeConnections ?: 0}/${playlist.maxConnections} conn"
                } else ""
                Text(
                    text = listOfNotNull(
                        playlist.accountStatus.takeIf { it.isNotBlank() },
                        "Exp: $expText",
                        connText.takeIf { it.isNotBlank() }
                    ).joinToString("  •  "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!playlist.isActive) {
                    TextButton(onClick = onActivate) {
                        Text("Set Active")
                    }
                }
                if (playlist.epgUrl.isNotBlank()) {
                    IconButton(
                        onClick = onSyncEpg,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Sync XMLTV EPG",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh Playlist",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Playlist",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Playlist?") },
            text = { Text("Remove \"${playlist.name}\" and all its cached channels from EDEN IPTV?") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AddXtreamDialog(
    defaultOutputFormat: String,
    syncProgress: SyncProgress,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (name: String, serverUrl: String, username: String, password: String, format: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var outputFormat by remember { mutableStateOf(defaultOutputFormat) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val displayedError = validationError ?: errorMessage

    AlertDialog(
        onDismissRequest = { if (!syncProgress.isSyncing) onDismiss() },
        title = {
            Text(
                "Add Xtream-Codes API",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name (Optional)") },
                    placeholder = { Text("My Living Room TV") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("xtream_name_input")
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it; validationError = null; onClearError() },
                    label = { Text("Server URL") },
                    placeholder = { Text("http://domain.com:8080") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("xtream_url_input")
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; validationError = null; onClearError() },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("xtream_user_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; validationError = null; onClearError() },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("xtream_pass_input")
                )

                Text(
                    text = "Live Stream Format",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = outputFormat == "m3u8",
                        onClick = { outputFormat = "m3u8" },
                        label = { Text("HLS (.m3u8)") }
                    )
                    FilterChip(
                        selected = outputFormat == "ts",
                        onClick = { outputFormat = "ts" },
                        label = { Text("MPEG-TS (.ts)") }
                    )
                }

                if (syncProgress.isSyncing) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = syncProgress.message.ifBlank { "Connecting..." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { syncProgress.progress.coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (!displayedError.isNullOrBlank()) {
                    Text(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !syncProgress.isSyncing,
                onClick = {
                    if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
                        validationError = "Server URL, username, and password are required."
                    } else {
                        onSubmit(name.trim(), serverUrl.trim(), username.trim(), password.trim(), outputFormat)
                    }
                },
                modifier = Modifier.testTag("xtream_connect_btn")
            ) {
                Text(if (syncProgress.isSyncing) "Connecting..." else "Connect", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(enabled = !syncProgress.isSyncing, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun AddM3uDialog(
    initialTab: Int,
    syncProgress: SyncProgress,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmitUrl: (name: String, m3uUrl: String, epgUrl: String) -> Unit,
    onSubmitText: (name: String, rawText: String, epgUrl: String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var name by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val displayedError = validationError ?: errorMessage

    AlertDialog(
        onDismissRequest = { if (!syncProgress.isSyncing) onDismiss() },
        title = {
            Text(
                "Add M3U Plus Playlist",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0; validationError = null; onClearError() },
                        text = { Text("M3U URL", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; validationError = null; onClearError() },
                        text = { Text("Paste URL/Text", maxLines = 1) }
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name (Optional)") },
                    placeholder = { Text("Sports & News M3U") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("m3u_name_input")
                )

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = m3uUrl,
                        onValueChange = { m3uUrl = it; validationError = null; onClearError() },
                        label = { Text("M3U / M3U Plus URL") },
                        placeholder = { Text("https://example.com/playlist.m3u8") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("m3u_url_input")
                    )
                } else {
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it; validationError = null; onClearError() },
                        label = { Text("Paste #EXTM3U Playlist Content") },
                        placeholder = { Text("#EXTM3U\n#EXTINF:-1,Channel Name\nhttps://...") },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("m3u_paste_input")
                    )
                }

                OutlinedTextField(
                    value = epgUrl,
                    onValueChange = { epgUrl = it },
                    label = { Text("XMLTV EPG URL (Optional)") },
                    placeholder = { Text("Auto-detected from #EXTM3U if blank") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (syncProgress.isSyncing) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = syncProgress.message.ifBlank { "Importing..." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { syncProgress.progress.coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (!displayedError.isNullOrBlank()) {
                    Text(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !syncProgress.isSyncing,
                onClick = {
                    if (selectedTab == 0) {
                        if (m3uUrl.isBlank()) {
                            validationError = "Please enter an M3U Plus URL."
                        } else {
                            onSubmitUrl(name.trim(), m3uUrl.trim(), epgUrl.trim())
                        }
                    } else {
                        if (rawText.isBlank()) {
                            validationError = "Please paste your #EXTM3U playlist text."
                        } else {
                            onSubmitText(name.trim(), rawText, epgUrl.trim())
                        }
                    }
                },
                modifier = Modifier.testTag("m3u_import_btn")
            ) {
                Text(if (syncProgress.isSyncing) "Connecting..." else "Connect", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(enabled = !syncProgress.isSyncing, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
