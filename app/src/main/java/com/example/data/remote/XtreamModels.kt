package com.example.data.remote

data class XtreamAuthResult(
    val serverUrl: String,
    val username: String,
    val password: String,
    val status: String,
    val isAuthorized: Boolean,
    val expirationTimestampSec: Long?,
    val isTrial: Boolean,
    val activeConnections: Int?,
    val maxConnections: Int?,
    val allowedOutputFormats: List<String>,
    val serverTimezone: String
)

data class XtreamCategory(
    val categoryId: String,
    val categoryName: String
)

data class XtreamLiveStream(
    val streamId: String,
    val name: String,
    val streamIcon: String,
    val epgChannelId: String,
    val categoryId: String,
    val channelNumber: Int,
    val addedTimestamp: Long
)

data class XtreamVodStream(
    val streamId: String,
    val name: String,
    val streamIcon: String,
    val rating: String,
    val categoryId: String,
    val containerExtension: String,
    val addedTimestamp: Long
)

data class XtreamSeriesItem(
    val seriesId: String,
    val name: String,
    val coverUrl: String,
    val backdropUrl: String,
    val plot: String,
    val cast: String,
    val director: String,
    val genre: String,
    val releaseDate: String,
    val rating: String,
    val categoryId: String,
    val lastModifiedTimestamp: Long
)

data class XtreamVodInfo(
    val plot: String,
    val cast: String,
    val director: String,
    val genre: String,
    val releaseDate: String,
    val durationText: String,
    val durationSecs: Long,
    val rating: String,
    val backdropUrl: String,
    val containerExtension: String
)

data class XtreamEpisode(
    val id: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val containerExtension: String,
    val plot: String,
    val durationText: String,
    val durationSecs: Long,
    val coverUrl: String,
    val rating: String,
    val streamUrl: String
)

data class XtreamSeason(
    val seasonNumber: Int,
    val name: String,
    val episodes: List<XtreamEpisode>
)

data class XtreamSeriesDetail(
    val seriesId: String,
    val name: String,
    val coverUrl: String,
    val backdropUrl: String,
    val plot: String,
    val cast: String,
    val director: String,
    val genre: String,
    val releaseDate: String,
    val rating: String,
    val seasons: List<XtreamSeason>
)

data class XtreamEpgItem(
    val title: String,
    val description: String,
    val startTimeMs: Long,
    val endTimeMs: Long
)
