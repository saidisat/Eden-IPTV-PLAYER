package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.CategoryDao
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelDao
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgDao
import com.example.data.local.EpgProgramEntity
import com.example.data.local.MediaType
import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.local.PreferencesManager
import com.example.data.remote.M3uPlusParser
import com.example.data.remote.ParsedM3uPlaylist
import com.example.data.remote.XmltvParser
import com.example.data.remote.XtreamApiClient
import com.example.data.remote.XtreamSeriesDetail
import com.example.data.remote.XtreamVodInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

data class SyncProgress(
    val isSyncing: Boolean = false,
    val message: String = "",
    val progress: Float = 0f
)

class IptvRepository(
    private val context: Context,
    private val playlistDao: PlaylistDao,
    private val categoryDao: CategoryDao,
    private val channelDao: ChannelDao,
    private val epgDao: EpgDao,
    private val xtreamApiClient: XtreamApiClient,
    private val m3uPlusParser: M3uPlusParser,
    private val xmltvParser: XmltvParser,
    private val okHttpClient: OkHttpClient,
    private val preferencesManager: PreferencesManager
) {
    val allPlaylists: Flow<List<PlaylistEntity>> = playlistDao.observeAllPlaylists()
    val activePlaylist: Flow<PlaylistEntity?> = playlistDao.observeActivePlaylist()

    fun observeCategories(playlistId: Long, mediaType: MediaType): Flow<List<CategoryEntity>> =
        categoryDao.observeCategories(playlistId, mediaType)

    fun observeChannels(
        playlistId: Long,
        mediaType: MediaType,
        categoryId: String,
        favoritesOnly: Boolean,
        query: String,
        sortBy: String = "DEFAULT"
    ): Flow<List<ChannelEntity>> =
        channelDao.observeFilteredChannels(playlistId, mediaType, categoryId, favoritesOnly, query, sortBy)

    fun observeFavorites(playlistId: Long): Flow<List<ChannelEntity>> =
        channelDao.observeFavorites(playlistId)

    fun observeRecentlyWatched(playlistId: Long): Flow<List<ChannelEntity>> =
        channelDao.observeRecentlyWatched(playlistId)

    fun observeChannel(channelId: Long): Flow<ChannelEntity?> =
        channelDao.observeChannelById(channelId)

    suspend fun getChannelById(channelId: Long): ChannelEntity? =
        channelDao.getChannelById(channelId)

    suspend fun getLiveChannelsForSwitcher(playlistId: Long): List<ChannelEntity> =
        channelDao.getChannelsForPlaylist(playlistId, MediaType.LIVE)

    fun observeUpcomingEpg(playlistId: Long): Flow<List<EpgProgramEntity>> =
        epgDao.observeUpcomingPrograms(playlistId, System.currentTimeMillis())

    fun observeChannelEpg(playlistId: Long, epgChannelId: String): Flow<List<EpgProgramEntity>> =
        epgDao.observeProgramsForChannel(playlistId, epgChannelId, System.currentTimeMillis())

    suspend fun setActivePlaylist(playlistId: Long) {
        playlistDao.setActivePlaylist(playlistId)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        channelDao.deleteByPlaylist(playlistId)
        categoryDao.deleteByPlaylist(playlistId)
        epgDao.deleteByPlaylist(playlistId)
        playlistDao.deletePlaylistById(playlistId)
        val remaining = playlistDao.observeAllPlaylists().first()
        if (remaining.isNotEmpty() && remaining.none { it.isActive }) {
            playlistDao.setActivePlaylist(remaining.first().id)
        }
    }

    suspend fun toggleFavorite(channelId: Long, isFavorite: Boolean) {
        channelDao.updateFavorite(channelId, isFavorite)
    }

    suspend fun updateWatchProgress(channelId: Long, positionMs: Long, durationMs: Long) {
        channelDao.updateWatchProgress(
            channelId = channelId,
            timestamp = System.currentTimeMillis(),
            positionMs = positionMs,
            durationMs = durationMs
        )
    }

    suspend fun addXtreamPlaylist(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        outputFormat: String,
        onProgress: (SyncProgress) -> Unit = {}
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(SyncProgress(true, "Authenticating Xtream-Codes server...", 0.1f))
            val settings = preferencesManager.settingsFlow.first()
            val normalizedUrl = xtreamApiClient.normalizeServerUrl(serverUrl)
            val auth = xtreamApiClient.authenticate(
                rawServerUrl = normalizedUrl,
                username = username,
                password = password,
                userAgent = settings.defaultUserAgent
            )
            if (!auth.isAuthorized) {
                throw IOException("Account rejected (status: ${auth.status})")
            }

            val chosenOutput = if (outputFormat in auth.allowedOutputFormats) {
                outputFormat
            } else {
                auth.allowedOutputFormats.firstOrNull() ?: "m3u8"
            }

            val playlist = PlaylistEntity(
                name = name.ifBlank { normalizedUrl.substringAfter("://").substringBefore(":") },
                type = PlaylistType.XTREAM,
                serverUrl = auth.serverUrl,
                username = auth.username,
                password = auth.password,
                epgUrl = xtreamApiClient.buildXmltvUrl(auth.serverUrl, auth.username, auth.password),
                userAgent = settings.defaultUserAgent,
                outputFormat = chosenOutput,
                accountStatus = auth.status,
                expirationTimestampSec = auth.expirationTimestampSec,
                activeConnections = auth.activeConnections,
                maxConnections = auth.maxConnections,
                isTrial = auth.isTrial,
                serverTimezone = auth.serverTimezone,
                isActive = true
            )
            val id = playlistDao.insertAndActivate(playlist)
            syncXtreamInternal(playlist.copy(id = id), onProgress)
        }
    }

    suspend fun addM3uUrlPlaylist(
        name: String,
        m3uUrl: String,
        epgUrl: String,
        onProgress: (SyncProgress) -> Unit = {}
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanedUrl = m3uUrl.trim()
            require(cleanedUrl.startsWith("http://", true) || cleanedUrl.startsWith("https://", true)) {
                "M3U URL must start with http:// or https://"
            }
            val settings = preferencesManager.settingsFlow.first()
            val playlist = PlaylistEntity(
                name = name.ifBlank { "M3U Plus Playlist" },
                type = PlaylistType.M3U_URL,
                m3uUrl = cleanedUrl,
                epgUrl = epgUrl.trim(),
                userAgent = settings.defaultUserAgent,
                accountStatus = "Active",
                isActive = true
            )
            val id = playlistDao.insertAndActivate(playlist)
            syncM3uUrlInternal(playlist.copy(id = id), onProgress)
        }
    }

    suspend fun addM3uTextPlaylist(
        name: String,
        rawM3uContent: String,
        epgUrl: String,
        onProgress: (SyncProgress) -> Unit = {}
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = rawM3uContent.trim().removePrefix("\uFEFF")
            require(cleaned.isNotBlank()) { "Playlist text cannot be empty" }
            val settings = preferencesManager.settingsFlow.first()
            onProgress(SyncProgress(true, "Parsing M3U Plus text...", 0.35f))
            val parsed = cleaned.byteInputStream(Charsets.UTF_8).use { input ->
                m3uPlusParser.parse(input)
            }
            if (parsed.items.isEmpty()) {
                throw IOException("No valid stream URLs found in the pasted M3U content")
            }
            val resolvedEpg = epgUrl.trim().ifBlank { parsed.epgUrl }
            val playlist = PlaylistEntity(
                name = name.ifBlank { "Pasted M3U Playlist" },
                type = PlaylistType.M3U_FILE,
                m3uUrl = "",
                epgUrl = resolvedEpg,
                userAgent = settings.defaultUserAgent,
                accountStatus = "Active",
                isActive = true
            )
            val id = playlistDao.insertAndActivate(playlist)
            saveParsedM3u(playlist.copy(id = id), parsed, onProgress)
        }
    }

    suspend fun addM3uFilePlaylist(
        name: String,
        fileUri: Uri,
        epgUrl: String,
        onProgress: (SyncProgress) -> Unit = {}
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = preferencesManager.settingsFlow.first()
            onProgress(SyncProgress(true, "Reading M3U Plus file...", 0.25f))
            val parsed = context.contentResolver.openInputStream(fileUri)?.use { input ->
                m3uPlusParser.parse(input)
            } ?: throw IOException("Unable to open selected M3U file")

            if (parsed.items.isEmpty()) {
                throw IOException("No valid streams found in M3U file")
            }

            val resolvedEpg = epgUrl.trim().ifBlank { parsed.epgUrl }
            val playlist = PlaylistEntity(
                name = name.ifBlank { "Local M3U Playlist" },
                type = PlaylistType.M3U_FILE,
                m3uUrl = fileUri.toString(),
                epgUrl = resolvedEpg,
                userAgent = settings.defaultUserAgent,
                accountStatus = "Local File",
                isActive = true
            )
            val id = playlistDao.insertAndActivate(playlist)
            saveParsedM3u(playlist.copy(id = id), parsed, onProgress)
        }
    }

    suspend fun syncPlaylist(
        playlistId: Long,
        onProgress: (SyncProgress) -> Unit = {}
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val playlist = playlistDao.getPlaylistById(playlistId)
                ?: throw IOException("Playlist not found")
            when (playlist.type) {
                PlaylistType.XTREAM -> syncXtreamInternal(playlist, onProgress)
                PlaylistType.M3U_URL -> syncM3uUrlInternal(playlist, onProgress)
                PlaylistType.M3U_FILE -> {
                    if (playlist.m3uUrl.isBlank()) {
                        throw IOException("Pasted M3U playlists cannot be auto-refreshed from a URL")
                    }
                    val uri = Uri.parse(playlist.m3uUrl)
                    val parsed = context.contentResolver.openInputStream(uri)?.use {
                        m3uPlusParser.parse(it)
                    } ?: throw IOException("Local M3U file is no longer accessible. Please re-import.")
                    saveParsedM3u(playlist, parsed, onProgress)
                }
            }
        }
    }

    private suspend fun syncXtreamInternal(
        playlist: PlaylistEntity,
        onProgress: (SyncProgress) -> Unit
    ): PlaylistEntity {
        val ua = playlist.userAgent.takeIf { it.isNotBlank() && !it.startsWith("EDEN-IPTV", ignoreCase = true) }
            ?: com.example.data.local.DEFAULT_STREAM_USER_AGENT
        onProgress(SyncProgress(true, "Refreshing Xtream account info...", 0.15f))
        val auth = xtreamApiClient.authenticate(
            playlist.serverUrl,
            playlist.username,
            playlist.password,
            ua
        )

        onProgress(SyncProgress(true, "Loading categories...", 0.25f))
        val liveCats = runCatching {
            xtreamApiClient.getLiveCategories(playlist.serverUrl, playlist.username, playlist.password, ua)
        }.getOrDefault(emptyList())
        val vodCats = runCatching {
            xtreamApiClient.getVodCategories(playlist.serverUrl, playlist.username, playlist.password, ua)
        }.getOrDefault(emptyList())
        val seriesCats = runCatching {
            xtreamApiClient.getSeriesCategories(playlist.serverUrl, playlist.username, playlist.password, ua)
        }.getOrDefault(emptyList())

        val liveCatMap = liveCats.associate { it.categoryId to it.categoryName }
        val vodCatMap = vodCats.associate { it.categoryId to it.categoryName }
        val seriesCatMap = seriesCats.associate { it.categoryId to it.categoryName }

        onProgress(SyncProgress(true, "Fetching Live TV channels...", 0.45f))
        val liveStreams = runCatching {
            xtreamApiClient.getLiveStreams(playlist.serverUrl, playlist.username, playlist.password, ua)
        }.getOrDefault(emptyList())

        onProgress(SyncProgress(true, "Fetching VOD Movies...", 0.65f))
        val vodStreams = runCatching {
            xtreamApiClient.getVodStreams(playlist.serverUrl, playlist.username, playlist.password, ua)
        }.getOrDefault(emptyList())

        onProgress(SyncProgress(true, "Fetching Series catalog...", 0.80f))
        val seriesList = runCatching {
            xtreamApiClient.getSeries(playlist.serverUrl, playlist.username, playlist.password, ua)
        }.getOrDefault(emptyList())

        if (liveStreams.isEmpty() && vodStreams.isEmpty() && seriesList.isEmpty()) {
            throw IOException("Connected to server, but no channels, movies, or series were returned")
        }

        onProgress(SyncProgress(true, "Saving catalog locally...", 0.90f))
        val existingFavIds = channelDao.getFavoriteStreamIds(playlist.id).toHashSet()

        val categoryEntities = buildList {
            liveCats.forEachIndexed { idx, c ->
                add(CategoryEntity(playlistId = playlist.id, categoryId = c.categoryId, name = c.categoryName, mediaType = MediaType.LIVE, sortOrder = idx))
            }
            vodCats.forEachIndexed { idx, c ->
                add(CategoryEntity(playlistId = playlist.id, categoryId = c.categoryId, name = c.categoryName, mediaType = MediaType.VOD, sortOrder = idx))
            }
            seriesCats.forEachIndexed { idx, c ->
                add(CategoryEntity(playlistId = playlist.id, categoryId = c.categoryId, name = c.categoryName, mediaType = MediaType.SERIES, sortOrder = idx))
            }
        }

        val settings = preferencesManager.settingsFlow.first()
        val format = settings.preferredXtreamOutput.ifBlank { playlist.outputFormat }

        val channelEntities = ArrayList<ChannelEntity>(liveStreams.size + vodStreams.size + seriesList.size)
        liveStreams.forEach { s ->
            val key = "LIVE_${s.streamId}"
            channelEntities.add(
                ChannelEntity(
                    playlistId = playlist.id,
                    streamId = key,
                    name = s.name,
                    streamUrl = xtreamApiClient.buildLiveStreamUrl(
                        playlist.serverUrl,
                        playlist.username,
                        playlist.password,
                        s.streamId,
                        format
                    ),
                    logoUrl = s.streamIcon,
                    categoryId = s.categoryId,
                    categoryName = liveCatMap[s.categoryId] ?: "Uncategorized",
                    mediaType = MediaType.LIVE,
                    tvgId = s.epgChannelId,
                    epgChannelId = s.epgChannelId.ifBlank { s.streamId },
                    channelNumber = s.channelNumber,
                    addedTimestamp = s.addedTimestamp,
                    userAgent = ua,
                    isFavorite = key in existingFavIds
                )
            )
        }

        vodStreams.forEach { m ->
            val key = "VOD_${m.streamId}"
            channelEntities.add(
                ChannelEntity(
                    playlistId = playlist.id,
                    streamId = key,
                    name = m.name,
                    streamUrl = xtreamApiClient.buildVodStreamUrl(
                        playlist.serverUrl,
                        playlist.username,
                        playlist.password,
                        m.streamId,
                        m.containerExtension
                    ),
                    logoUrl = m.streamIcon,
                    categoryId = m.categoryId,
                    categoryName = vodCatMap[m.categoryId] ?: "Movies",
                    mediaType = MediaType.VOD,
                    containerExtension = m.containerExtension,
                    rating = m.rating,
                    addedTimestamp = m.addedTimestamp,
                    userAgent = ua,
                    isFavorite = key in existingFavIds
                )
            )
        }

        seriesList.forEach { sr ->
            val key = "SER_${sr.seriesId}"
            channelEntities.add(
                ChannelEntity(
                    playlistId = playlist.id,
                    streamId = key,
                    name = sr.name,
                    streamUrl = "",
                    logoUrl = sr.coverUrl,
                    backdropUrl = sr.backdropUrl,
                    plot = sr.plot,
                    cast = sr.cast,
                    director = sr.director,
                    genre = sr.genre,
                    year = sr.releaseDate,
                    rating = sr.rating,
                    categoryId = sr.categoryId,
                    categoryName = seriesCatMap[sr.categoryId] ?: "Series",
                    mediaType = MediaType.SERIES,
                    addedTimestamp = sr.lastModifiedTimestamp,
                    userAgent = ua,
                    isFavorite = key in existingFavIds
                )
            )
        }

        categoryDao.deleteByPlaylist(playlist.id)
        channelDao.deleteByPlaylist(playlist.id)
        categoryEntities.chunked(500).forEach { categoryDao.insertCategories(it) }
        channelEntities.chunked(1000).forEach { channelDao.insertChannels(it) }

        val updated = playlist.copy(
            accountStatus = auth.status,
            expirationTimestampSec = auth.expirationTimestampSec,
            activeConnections = auth.activeConnections,
            maxConnections = auth.maxConnections,
            isTrial = auth.isTrial,
            serverTimezone = auth.serverTimezone,
            outputFormat = format,
            totalChannels = liveStreams.size,
            totalMovies = vodStreams.size,
            totalSeries = seriesList.size,
            lastSyncedAt = System.currentTimeMillis()
        )
        playlistDao.updatePlaylist(updated)
        onProgress(SyncProgress(false, "Sync complete", 1f))
        return updated
    }

    private suspend fun syncM3uUrlInternal(
        playlist: PlaylistEntity,
        onProgress: (SyncProgress) -> Unit
    ): PlaylistEntity {
        onProgress(SyncProgress(true, "Downloading M3U Plus playlist...", 0.25f))
        val request = Request.Builder()
            .url(playlist.m3uUrl)
            .header(
                "User-Agent",
                playlist.userAgent.takeIf { it.isNotBlank() && !it.startsWith("EDEN-IPTV", ignoreCase = true) }
                    ?: com.example.data.local.DEFAULT_STREAM_USER_AGENT
            )
            .get()
            .build()
        val parsed: ParsedM3uPlaylist = okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            val bodyStream = response.body?.byteStream()
                ?: throw IOException("Empty M3U playlist response")
            onProgress(SyncProgress(true, "Parsing channels and metadata...", 0.55f))
            m3uPlusParser.parse(bodyStream)
        }
        if (parsed.items.isEmpty()) {
            throw IOException("Playlist downloaded, but no valid stream URLs were found")
        }
        return saveParsedM3u(playlist, parsed, onProgress)
    }

    private suspend fun saveParsedM3u(
        playlist: PlaylistEntity,
        parsed: ParsedM3uPlaylist,
        onProgress: (SyncProgress) -> Unit
    ): PlaylistEntity {
        onProgress(SyncProgress(true, "Indexing ${parsed.items.size} streams...", 0.8f))
        val existingFavIds = channelDao.getFavoriteStreamIds(playlist.id).toHashSet()

        val categoriesSeen = linkedSetOf<Pair<MediaType, String>>()
        val channels = ArrayList<ChannelEntity>(parsed.items.size)
        var liveCount = 0
        var vodCount = 0
        var seriesCount = 0

        parsed.items.forEachIndexed { idx, item ->
            when (item.mediaType) {
                MediaType.LIVE -> liveCount++
                MediaType.VOD -> vodCount++
                MediaType.SERIES -> seriesCount++
            }
            val catId = "${item.mediaType.name}_${item.groupTitle.lowercase()}"
            categoriesSeen.add(item.mediaType to item.groupTitle)
            val streamKey = "${item.mediaType.name}_${item.streamUrl.hashCode()}_${idx}"
            channels.add(
                ChannelEntity(
                    playlistId = playlist.id,
                    streamId = streamKey,
                    name = item.name,
                    streamUrl = item.streamUrl,
                    logoUrl = item.logoUrl,
                    categoryId = catId,
                    categoryName = item.groupTitle,
                    mediaType = item.mediaType,
                    tvgId = item.tvgId,
                    epgChannelId = item.tvgId,
                    channelNumber = item.channelNumber,
                    containerExtension = item.containerExtension,
                    userAgent = item.userAgent.ifBlank { playlist.userAgent },
                    referrer = item.referrer,
                    isFavorite = streamKey in existingFavIds
                )
            )
        }

        val categoryEntities = categoriesSeen.mapIndexed { idx, (type, groupName) ->
            CategoryEntity(
                playlistId = playlist.id,
                categoryId = "${type.name}_${groupName.lowercase()}",
                name = groupName,
                mediaType = type,
                sortOrder = idx
            )
        }

        categoryDao.deleteByPlaylist(playlist.id)
        channelDao.deleteByPlaylist(playlist.id)
        categoryEntities.chunked(500).forEach { categoryDao.insertCategories(it) }
        channels.chunked(1000).forEach { channelDao.insertChannels(it) }

        val resolvedEpg = playlist.epgUrl.ifBlank { parsed.epgUrl }
        val updated = playlist.copy(
            epgUrl = resolvedEpg,
            totalChannels = liveCount,
            totalMovies = vodCount,
            totalSeries = seriesCount,
            lastSyncedAt = System.currentTimeMillis()
        )
        playlistDao.updatePlaylist(updated)
        onProgress(SyncProgress(false, "Sync complete", 1f))
        return updated
    }

    suspend fun syncXmltvEpg(playlistId: Long): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val playlist = playlistDao.getPlaylistById(playlistId)
                ?: throw IOException("Playlist not found")
            val epgUrl = playlist.epgUrl.trim()
            if (epgUrl.isBlank()) throw IOException("No XMLTV EPG URL configured for this playlist")

            val request = Request.Builder()
                .url(epgUrl)
                .header(
                    "User-Agent",
                    playlist.userAgent.takeIf { it.isNotBlank() && !it.startsWith("EDEN-IPTV", ignoreCase = true) }
                        ?: com.example.data.local.DEFAULT_STREAM_USER_AGENT
                )
                .get()
                .build()

            var insertedCount = 0
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("EPG HTTP ${response.code}")
                val stream = response.body?.byteStream() ?: throw IOException("Empty EPG response")
                epgDao.deleteByPlaylist(playlistId)
                xmltvParser.parse(stream, playlistId) { batch ->
                    insertedCount += batch.size
                    kotlinx.coroutines.runBlocking {
                        epgDao.insertPrograms(batch)
                    }
                }
            }
            epgDao.pruneExpired(System.currentTimeMillis() - 3_600_000L)
            insertedCount
        }
    }

    suspend fun refreshShortEpgForChannel(channel: ChannelEntity) = withContext(Dispatchers.IO) {
        runCatching {
            val playlist = playlistDao.getPlaylistById(channel.playlistId) ?: return@runCatching
            if (playlist.type != PlaylistType.XTREAM) return@runCatching
            val rawStreamId = channel.streamId.removePrefix("LIVE_")
            val items = xtreamApiClient.getShortEpg(
                serverUrl = playlist.serverUrl,
                username = playlist.username,
                password = playlist.password,
                streamId = rawStreamId,
                userAgent = playlist.userAgent
            )
            if (items.isNotEmpty()) {
                val epgKey = channel.epgChannelId.ifBlank { rawStreamId }
                epgDao.deleteForChannel(playlist.id, epgKey)
                epgDao.insertPrograms(
                    items.map {
                        EpgProgramEntity(
                            playlistId = playlist.id,
                            epgChannelId = epgKey,
                            title = it.title,
                            description = it.description,
                            startTimeMs = it.startTimeMs,
                            endTimeMs = it.endTimeMs
                        )
                    }
                )
            }
        }
    }

    suspend fun fetchVodDetails(channel: ChannelEntity): XtreamVodInfo? = withContext(Dispatchers.IO) {
        val playlist = playlistDao.getPlaylistById(channel.playlistId) ?: return@withContext null
        if (playlist.type != PlaylistType.XTREAM) return@withContext null
        val vodId = channel.streamId.removePrefix("VOD_")
        val info = runCatching {
            xtreamApiClient.getVodInfo(
                serverUrl = playlist.serverUrl,
                username = playlist.username,
                password = playlist.password,
                vodId = vodId,
                userAgent = playlist.userAgent
            )
        }.getOrNull()

        if (info != null) {
            channelDao.updateVodMetadata(
                channelId = channel.id,
                plot = info.plot.ifBlank { channel.plot },
                cast = info.cast.ifBlank { channel.cast },
                director = info.director.ifBlank { channel.director },
                genre = info.genre.ifBlank { channel.genre },
                rating = info.rating.ifBlank { channel.rating },
                year = info.releaseDate.ifBlank { channel.year },
                backdropUrl = info.backdropUrl.ifBlank { channel.backdropUrl },
                durationMs = if (info.durationSecs > 0) info.durationSecs * 1000L else channel.durationMs
            )
        }
        info
    }

    suspend fun fetchSeriesDetails(channel: ChannelEntity): XtreamSeriesDetail? = withContext(Dispatchers.IO) {
        val playlist = playlistDao.getPlaylistById(channel.playlistId) ?: return@withContext null
        if (playlist.type != PlaylistType.XTREAM) return@withContext null
        val seriesId = channel.streamId.removePrefix("SER_")
        runCatching {
            xtreamApiClient.getSeriesInfo(
                serverUrl = playlist.serverUrl,
                username = playlist.username,
                password = playlist.password,
                seriesId = seriesId,
                userAgent = playlist.userAgent
            )
        }.getOrNull()
    }
}
