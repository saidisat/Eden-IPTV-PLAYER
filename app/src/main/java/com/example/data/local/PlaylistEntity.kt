package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PlaylistType {
    XTREAM,
    M3U_URL,
    M3U_FILE
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: PlaylistType,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val m3uUrl: String = "",
    val epgUrl: String = "",
    val userAgent: String = "EDEN-IPTV/1.0",
    val outputFormat: String = "m3u8",
    val accountStatus: String = "",
    val expirationTimestampSec: Long? = null,
    val activeConnections: Int? = null,
    val maxConnections: Int? = null,
    val isTrial: Boolean = false,
    val serverTimezone: String = "",
    val totalChannels: Int = 0,
    val totalMovies: Int = 0,
    val totalSeries: Int = 0,
    val lastSyncedAt: Long = 0L,
    val isActive: Boolean = false
)
