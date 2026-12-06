package com.example.data.remote

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class XtreamApiClient(
    private val okHttpClient: OkHttpClient
) {
    fun normalizeServerUrl(rawUrl: String): String {
        var cleaned = rawUrl.trim()
        if (cleaned.isEmpty()) return ""
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
            !cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned = "http://$cleaned"
        }
        cleaned = cleaned.trimEnd('/')
        val suffixes = listOf("/player_api.php", "/get.php", "/xmltv.php")
        for (suffix in suffixes) {
            if (cleaned.endsWith(suffix, ignoreCase = true)) {
                cleaned = cleaned.dropLast(suffix.length)
            }
        }
        return cleaned.trimEnd('/')
    }

    suspend fun authenticate(
        rawServerUrl: String,
        username: String,
        password: String,
        userAgent: String
    ): XtreamAuthResult = withContext(Dispatchers.IO) {
        val baseUrl = normalizeServerUrl(rawServerUrl)
        require(baseUrl.isNotBlank()) { "Server URL cannot be empty" }
        val url = buildPlayerApiUrl(baseUrl, username, password)
        val body = executeGet(url, userAgent)
        val root = JSONObject(body)
        val userInfo = root.optJSONObject("user_info")
            ?: throw IOException("Invalid Xtream response: missing user_info")
        val serverInfo = root.optJSONObject("server_info")

        val authFlag = userInfo.optString("auth", "0")
        val status = userInfo.optString("status", "Unknown")
        val isAuthorized = authFlag == "1" ||
            authFlag.equals("true", ignoreCase = true) ||
            status.equals("Active", ignoreCase = true)

        val expRaw = userInfo.optString("exp_date", "").takeIf { it.isNotBlank() && it != "null" }
        val expSec = expRaw?.toLongOrNull()

        val formats = mutableListOf<String>()
        val formatsArray = userInfo.optJSONArray("allowed_output_formats")
        if (formatsArray != null) {
            for (i in 0 until formatsArray.length()) {
                val fmt = formatsArray.optString(i)
                if (fmt.isNotBlank()) formats.add(fmt)
            }
        }

        XtreamAuthResult(
            serverUrl = baseUrl,
            username = username.trim(),
            password = password.trim(),
            status = status,
            isAuthorized = isAuthorized,
            expirationTimestampSec = expSec,
            isTrial = userInfo.optString("is_trial", "0") == "1",
            activeConnections = userInfo.optString("active_cons", "").toIntOrNull(),
            maxConnections = userInfo.optString("max_connections", "").toIntOrNull(),
            allowedOutputFormats = formats.ifEmpty { listOf("m3u8", "ts") },
            serverTimezone = serverInfo?.optString("timezone", "") ?: ""
        )
    }

    suspend fun getLiveCategories(
        serverUrl: String,
        username: String,
        password: String,
        userAgent: String
    ): List<XtreamCategory> = fetchCategories(serverUrl, username, password, "get_live_categories", userAgent)

    suspend fun getVodCategories(
        serverUrl: String,
        username: String,
        password: String,
        userAgent: String
    ): List<XtreamCategory> = fetchCategories(serverUrl, username, password, "get_vod_categories", userAgent)

    suspend fun getSeriesCategories(
        serverUrl: String,
        username: String,
        password: String,
        userAgent: String
    ): List<XtreamCategory> = fetchCategories(serverUrl, username, password, "get_series_categories", userAgent)

    private suspend fun fetchCategories(
        serverUrl: String,
        username: String,
        password: String,
        action: String,
        userAgent: String
    ): List<XtreamCategory> = withContext(Dispatchers.IO) {
        val url = buildPlayerApiUrl(serverUrl, username, password, action)
        val body = executeGet(url, userAgent).trim()
        if (!body.startsWith("[")) return@withContext emptyList()
        val array = JSONArray(body)
        val result = ArrayList<XtreamCategory>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("category_id", "")
            val name = obj.optString("category_name", "Uncategorized").ifBlank { "Uncategorized" }
            if (id.isNotBlank()) {
                result.add(XtreamCategory(categoryId = id, categoryName = name))
            }
        }
        result
    }

    suspend fun getLiveStreams(
        serverUrl: String,
        username: String,
        password: String,
        userAgent: String
    ): List<XtreamLiveStream> = withContext(Dispatchers.IO) {
        val url = buildPlayerApiUrl(serverUrl, username, password, "get_live_streams")
        val body = executeGet(url, userAgent).trim()
        if (!body.startsWith("[")) return@withContext emptyList()
        val array = JSONArray(body)
        val result = ArrayList<XtreamLiveStream>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id", "")
            if (streamId.isBlank()) continue
            result.add(
                XtreamLiveStream(
                    streamId = streamId,
                    name = obj.optString("name", "Channel $streamId").ifBlank { "Channel $streamId" },
                    streamIcon = obj.optString("stream_icon", "").cleanNull(),
                    epgChannelId = obj.optString("epg_channel_id", "").cleanNull(),
                    categoryId = obj.optString("category_id", "").cleanNull(),
                    channelNumber = obj.optString("num", "0").toIntOrNull() ?: (i + 1),
                    addedTimestamp = obj.optString("added", "0").toLongOrNull() ?: 0L
                )
            )
        }
        result
    }

    suspend fun getVodStreams(
        serverUrl: String,
        username: String,
        password: String,
        userAgent: String
    ): List<XtreamVodStream> = withContext(Dispatchers.IO) {
        val url = buildPlayerApiUrl(serverUrl, username, password, "get_vod_streams")
        val body = executeGet(url, userAgent).trim()
        if (!body.startsWith("[")) return@withContext emptyList()
        val array = JSONArray(body)
        val result = ArrayList<XtreamVodStream>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id", "")
            if (streamId.isBlank()) continue
            result.add(
                XtreamVodStream(
                    streamId = streamId,
                    name = obj.optString("name", "Movie $streamId").ifBlank { "Movie $streamId" },
                    streamIcon = obj.optString("stream_icon", "").cleanNull(),
                    rating = obj.optString("rating", "").cleanNull(),
                    categoryId = obj.optString("category_id", "").cleanNull(),
                    containerExtension = obj.optString("container_extension", "mp4")
                        .cleanNull()
                        .ifBlank { "mp4" },
                    addedTimestamp = obj.optString("added", "0").toLongOrNull() ?: 0L
                )
            )
        }
        result
    }

    suspend fun getSeries(
        serverUrl: String,
        username: String,
        password: String,
        userAgent: String
    ): List<XtreamSeriesItem> = withContext(Dispatchers.IO) {
        val url = buildPlayerApiUrl(serverUrl, username, password, "get_series")
        val body = executeGet(url, userAgent).trim()
        if (!body.startsWith("[")) return@withContext emptyList()
        val array = JSONArray(body)
        val result = ArrayList<XtreamSeriesItem>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val seriesId = obj.optString("series_id", "")
            if (seriesId.isBlank()) continue
            result.add(
                XtreamSeriesItem(
                    seriesId = seriesId,
                    name = obj.optString("name", "Series $seriesId").ifBlank { "Series $seriesId" },
                    coverUrl = obj.optString("cover", "").cleanNull(),
                    backdropUrl = extractBackdrop(obj),
                    plot = obj.optString("plot", "").cleanNull(),
                    cast = obj.optString("cast", "").cleanNull(),
                    director = obj.optString("director", "").cleanNull(),
                    genre = obj.optString("genre", "").cleanNull(),
                    releaseDate = obj.optString("releaseDate", "").cleanNull(),
                    rating = obj.optString("rating", "").cleanNull(),
                    categoryId = obj.optString("category_id", "").cleanNull(),
                    lastModifiedTimestamp = obj.optString("last_modified", "0").toLongOrNull() ?: 0L
                )
            )
        }
        result
    }

    suspend fun getVodInfo(
        serverUrl: String,
        username: String,
        password: String,
        vodId: String,
        userAgent: String
    ): XtreamVodInfo? = withContext(Dispatchers.IO) {
        val url = buildPlayerApiUrl(
            serverUrl = serverUrl,
            username = username,
            password = password,
            action = "get_vod_info",
            extraParams = mapOf("vod_id" to vodId)
        )
        val body = executeGet(url, userAgent).trim()
        if (!body.startsWith("{")) return@withContext null
        val root = JSONObject(body)
        val info = root.optJSONObject("info") ?: JSONObject()
        val movieData = root.optJSONObject("movie_data") ?: JSONObject()
        XtreamVodInfo(
            plot = info.optString("plot", "").cleanNull(),
            cast = info.optString("cast", "").cleanNull(),
            director = info.optString("director", "").cleanNull(),
            genre = info.optString("genre", "").cleanNull(),
            releaseDate = info.optString("releasedate", info.optString("releaseDate", "")).cleanNull(),
            durationText = info.optString("duration", "").cleanNull(),
            durationSecs = info.optString("duration_secs", "0").toLongOrNull() ?: 0L,
            rating = info.optString("rating", "").cleanNull(),
            backdropUrl = extractBackdrop(info).ifBlank { info.optString("movie_image", "").cleanNull() },
            containerExtension = movieData.optString("container_extension", "mp4").cleanNull().ifBlank { "mp4" }
        )
    }

    suspend fun getSeriesInfo(
        serverUrl: String,
        username: String,
        password: String,
        seriesId: String,
        userAgent: String
    ): XtreamSeriesDetail? = withContext(Dispatchers.IO) {
        val baseUrl = normalizeServerUrl(serverUrl)
        val url = buildPlayerApiUrl(
            serverUrl = baseUrl,
            username = username,
            password = password,
            action = "get_series_info",
            extraParams = mapOf("series_id" to seriesId)
        )
        val body = executeGet(url, userAgent).trim()
        if (!body.startsWith("{")) return@withContext null
        val root = JSONObject(body)
        val info = root.optJSONObject("info") ?: JSONObject()

        val seasonNames = mutableMapOf<Int, String>()
        val seasonsArray = root.optJSONArray("seasons")
        if (seasonsArray != null) {
            for (i in 0 until seasonsArray.length()) {
                val sObj = seasonsArray.optJSONObject(i) ?: continue
                val num = sObj.optString("season_number", "").toIntOrNull() ?: continue
                val name = sObj.optString("name", "Season $num").ifBlank { "Season $num" }
                seasonNames[num] = name
            }
        }

        val seasonsList = mutableListOf<XtreamSeason>()
        val episodesObj = root.optJSONObject("episodes")
        if (episodesObj != null) {
            val keys = episodesObj.keys().asSequence().toList()
                .sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
            for (seasonKey in keys) {
                val seasonNum = seasonKey.toIntOrNull() ?: 1
                val epArray = episodesObj.optJSONArray(seasonKey) ?: continue
                val episodes = mutableListOf<XtreamEpisode>()
                for (i in 0 until epArray.length()) {
                    val epObj = epArray.optJSONObject(i) ?: continue
                    val epId = epObj.optString("id", "")
                    if (epId.isBlank()) continue
                    val ext = epObj.optString("container_extension", "mp4")
                        .cleanNull()
                        .ifBlank { "mp4" }
                    val epInfo = epObj.optJSONObject("info") ?: JSONObject()
                    val epNum = epObj.optString("episode_num", "${i + 1}").toIntOrNull() ?: (i + 1)
                    episodes.add(
                        XtreamEpisode(
                            id = epId,
                            seasonNumber = seasonNum,
                            episodeNumber = epNum,
                            title = epObj.optString("title", "Episode $epNum")
                                .cleanNull()
                                .ifBlank { "Episode $epNum" },
                            containerExtension = ext,
                            plot = epInfo.optString("plot", "").cleanNull(),
                            durationText = epInfo.optString("duration", "").cleanNull(),
                            durationSecs = epInfo.optString("duration_secs", "0").toLongOrNull() ?: 0L,
                            coverUrl = epInfo.optString("movie_image", "").cleanNull(),
                            rating = epInfo.optString("rating", "").cleanNull(),
                            streamUrl = buildSeriesEpisodeUrl(baseUrl, username, password, epId, ext)
                        )
                    )
                }
                if (episodes.isNotEmpty()) {
                    seasonsList.add(
                        XtreamSeason(
                            seasonNumber = seasonNum,
                            name = seasonNames[seasonNum] ?: "Season $seasonNum",
                            episodes = episodes.sortedBy { it.episodeNumber }
                        )
                    )
                }
            }
        } else {
            // Some servers return episodes as JSONArray indexed by season or flat
            val epArray = root.optJSONArray("episodes")
            if (epArray != null) {
                val grouped = mutableMapOf<Int, MutableList<XtreamEpisode>>()
                for (i in 0 until epArray.length()) {
                    val maybeInner = epArray.optJSONArray(i)
                    if (maybeInner != null) {
                        for (j in 0 until maybeInner.length()) {
                            parseEpisodeObject(maybeInner.optJSONObject(j), baseUrl, username, password, j + 1)
                                ?.let { grouped.getOrPut(it.seasonNumber) { mutableListOf() }.add(it) }
                        }
                    } else {
                        parseEpisodeObject(epArray.optJSONObject(i), baseUrl, username, password, i + 1)
                            ?.let { grouped.getOrPut(it.seasonNumber) { mutableListOf() }.add(it) }
                    }
                }
                grouped.keys.sorted().forEach { sNum ->
                    seasonsList.add(
                        XtreamSeason(
                            seasonNumber = sNum,
                            name = seasonNames[sNum] ?: "Season $sNum",
                            episodes = grouped[sNum]!!.sortedBy { it.episodeNumber }
                        )
                    )
                }
            }
        }

        XtreamSeriesDetail(
            seriesId = seriesId,
            name = info.optString("name", "").cleanNull(),
            coverUrl = info.optString("cover", "").cleanNull(),
            backdropUrl = extractBackdrop(info),
            plot = info.optString("plot", "").cleanNull(),
            cast = info.optString("cast", "").cleanNull(),
            director = info.optString("director", "").cleanNull(),
            genre = info.optString("genre", "").cleanNull(),
            releaseDate = info.optString("releaseDate", "").cleanNull(),
            rating = info.optString("rating", "").cleanNull(),
            seasons = seasonsList
        )
    }

    private fun parseEpisodeObject(
        epObj: JSONObject?,
        baseUrl: String,
        username: String,
        password: String,
        fallbackEpNum: Int
    ): XtreamEpisode? {
        if (epObj == null) return null
        val epId = epObj.optString("id", "")
        if (epId.isBlank()) return null
        val ext = epObj.optString("container_extension", "mp4").cleanNull().ifBlank { "mp4" }
        val epInfo = epObj.optJSONObject("info") ?: JSONObject()
        val sNum = epObj.optString("season", "1").toIntOrNull() ?: 1
        val epNum = epObj.optString("episode_num", "$fallbackEpNum").toIntOrNull() ?: fallbackEpNum
        return XtreamEpisode(
            id = epId,
            seasonNumber = sNum,
            episodeNumber = epNum,
            title = epObj.optString("title", "Episode $epNum").cleanNull().ifBlank { "Episode $epNum" },
            containerExtension = ext,
            plot = epInfo.optString("plot", "").cleanNull(),
            durationText = epInfo.optString("duration", "").cleanNull(),
            durationSecs = epInfo.optString("duration_secs", "0").toLongOrNull() ?: 0L,
            coverUrl = epInfo.optString("movie_image", "").cleanNull(),
            rating = epInfo.optString("rating", "").cleanNull(),
            streamUrl = buildSeriesEpisodeUrl(baseUrl, username, password, epId, ext)
        )
    }

    suspend fun getShortEpg(
        serverUrl: String,
        username: String,
        password: String,
        streamId: String,
        userAgent: String,
        limit: Int = 6
    ): List<XtreamEpgItem> = withContext(Dispatchers.IO) {
        val url = buildPlayerApiUrl(
            serverUrl = serverUrl,
            username = username,
            password = password,
            action = "get_short_epg",
            extraParams = mapOf("stream_id" to streamId, "limit" to limit.toString())
        )
        val body = executeGet(url, userAgent).trim()
        if (!body.startsWith("{")) return@withContext emptyList()
        val root = JSONObject(body)
        val listings = root.optJSONArray("epg_listings") ?: return@withContext emptyList()
        val result = ArrayList<XtreamEpgItem>(listings.length())
        for (i in 0 until listings.length()) {
            val obj = listings.optJSONObject(i) ?: continue
            val title = decodeBase64Safe(obj.optString("title", ""))
            if (title.isBlank()) continue
            val desc = decodeBase64Safe(obj.optString("description", ""))
            val startMs = parseEpgTimeMs(
                timestampStr = obj.optString("start_timestamp", ""),
                dateStr = obj.optString("start", "")
            )
            val endMs = parseEpgTimeMs(
                timestampStr = obj.optString("stop_timestamp", ""),
                dateStr = obj.optString("end", "")
            )
            if (startMs > 0L && endMs > startMs) {
                result.add(
                    XtreamEpgItem(
                        title = title,
                        description = desc,
                        startTimeMs = startMs,
                        endTimeMs = endMs
                    )
                )
            }
        }
        result
    }

    fun buildLiveStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: String,
        outputFormat: String
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val ext = if (outputFormat == "ts") "ts" else "m3u8"
        return "$base/live/$username/$password/$streamId.$ext"
    }

    fun buildVodStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: String,
        containerExtension: String
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val ext = containerExtension.ifBlank { "mp4" }
        return "$base/movie/$username/$password/$streamId.$ext"
    }

    fun buildSeriesEpisodeUrl(
        serverUrl: String,
        username: String,
        password: String,
        episodeId: String,
        containerExtension: String
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val ext = containerExtension.ifBlank { "mp4" }
        return "$base/series/$username/$password/$episodeId.$ext"
    }

    fun buildXmltvUrl(serverUrl: String, username: String, password: String): String {
        val base = normalizeServerUrl(serverUrl)
        return "$base/xmltv.php?username=$username&password=$password"
    }

    private fun buildPlayerApiUrl(
        serverUrl: String,
        username: String,
        password: String,
        action: String? = null,
        extraParams: Map<String, String> = emptyMap()
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val parsed = "$base/player_api.php".toHttpUrlOrNull()
            ?: throw IOException("Invalid server URL: $serverUrl")
        val builder = parsed.newBuilder()
            .addQueryParameter("username", username.trim())
            .addQueryParameter("password", password.trim())
        if (!action.isNullOrBlank()) {
            builder.addQueryParameter("action", action)
        }
        extraParams.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    private fun executeGet(url: String, userAgent: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent.ifBlank { "VLC/3.0.20 LibVLC/3.0.20" })
            .header("Accept", "application/json, */*")
            .get()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            return response.body?.string() ?: throw IOException("Empty server response")
        }
    }

    private fun extractBackdrop(obj: JSONObject): String {
        val arr = obj.optJSONArray("backdrop_path")
        if (arr != null && arr.length() > 0) {
            val first = arr.optString(0, "").cleanNull()
            if (first.isNotBlank()) return first
        }
        return obj.optString("backdrop_path", "").cleanNull()
    }

    private fun decodeBase64Safe(raw: String): String {
        val cleaned = raw.cleanNull()
        if (cleaned.isBlank()) return ""
        return try {
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            val decoded = String(bytes, Charsets.UTF_8)
            if (decoded.any { it.code < 9 || (it.code in 14..31) }) cleaned else decoded
        } catch (_: Exception) {
            cleaned
        }
    }

    private fun parseEpgTimeMs(timestampStr: String, dateStr: String): Long {
        timestampStr.cleanNull().toLongOrNull()?.let { sec ->
            if (sec > 0L) return sec * 1000L
        }
        val cleanedDate = dateStr.cleanNull()
        if (cleanedDate.isNotBlank()) {
            val formats = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss")
            for (pattern in formats) {
                try {
                    val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    sdf.parse(cleanedDate)?.time?.let { return it }
                } catch (_: Exception) {
                }
            }
        }
        return 0L
    }

    private fun String.cleanNull(): String = if (this == "null") "" else this.trim()

    companion object {
        const val INTEGRATED_PORTAL_URL = "http://rv.saidisat.com"
    }
}
