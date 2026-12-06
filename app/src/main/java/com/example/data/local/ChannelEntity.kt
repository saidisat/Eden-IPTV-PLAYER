package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "channels",
    indices = [
        Index(value = ["playlistId", "mediaType"]),
        Index(value = ["playlistId", "mediaType", "categoryId"]),
        Index(value = ["playlistId", "isFavorite"]),
        Index(value = ["playlistId", "lastWatchedAt"])
    ]
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val streamId: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val categoryId: String = "",
    val categoryName: String = "Uncategorized",
    val mediaType: MediaType,
    val tvgId: String = "",
    val epgChannelId: String = "",
    val channelNumber: Int = 0,
    val containerExtension: String = "",
    val rating: String = "",
    val plot: String = "",
    val year: String = "",
    val backdropUrl: String = "",
    val cast: String = "",
    val director: String = "",
    val genre: String = "",
    val userAgent: String = "",
    val referrer: String = "",
    val addedTimestamp: Long = 0L,
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long = 0L,
    val resumePositionMs: Long = 0L,
    val durationMs: Long = 0L
)
