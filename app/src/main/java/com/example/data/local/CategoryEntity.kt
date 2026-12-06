package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MediaType {
    LIVE,
    VOD,
    SERIES
}

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["playlistId", "mediaType"]),
        Index(value = ["playlistId", "mediaType", "categoryId"], unique = true)
    ]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val categoryId: String,
    val name: String,
    val mediaType: MediaType,
    val sortOrder: Int = 0
)
