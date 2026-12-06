package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface EdenRoute {
    @Serializable data object Home : EdenRoute
    @Serializable data object LiveTv : EdenRoute
    @Serializable data object Movies : EdenRoute
    @Serializable data object Series : EdenRoute
    @Serializable data object Playlists : EdenRoute
    @Serializable data class MovieDetail(val channelId: Long) : EdenRoute
    @Serializable data class SeriesDetail(val channelId: Long) : EdenRoute
    @Serializable data class Player(
        val title: String,
        val streamUrl: String,
        val logoUrl: String = "",
        val channelId: Long = -1L,
        val isLive: Boolean = true,
        val startPositionMs: Long = 0L,
        val userAgent: String = "",
        val referrer: String = "",
        val epgChannelId: String = "",
        val playlistId: Long = -1L
    ) : EdenRoute
}
