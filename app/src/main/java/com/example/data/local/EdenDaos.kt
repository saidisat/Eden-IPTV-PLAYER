package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY isActive DESC, id DESC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE isActive = 1 LIMIT 1")
    fun observeActivePlaylist(): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getPlaylistById(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE isActive = 1 LIMIT 1")
    suspend fun getActivePlaylist(): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET isActive = CASE WHEN id = :playlistId THEN 1 ELSE 0 END")
    suspend fun setActivePlaylist(playlistId: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylistById(playlistId: Long)

    @Transaction
    suspend fun insertAndActivate(playlist: PlaylistEntity): Long {
        val insertedId = insertPlaylist(playlist.copy(isActive = true))
        setActivePlaylist(insertedId)
        return insertedId
    }
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE playlistId = :playlistId AND mediaType = :mediaType ORDER BY sortOrder ASC, name ASC")
    fun observeCategories(playlistId: Long, mediaType: MediaType): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE playlistId = :playlistId")
    suspend fun deleteByPlaylist(playlistId: Long)
}

@Dao
interface ChannelDao {
    @Query(
        """
        SELECT * FROM channels
        WHERE playlistId = :playlistId AND mediaType = :mediaType
        AND (:categoryId = '' OR categoryId = :categoryId)
        AND (:favoritesOnly = 0 OR isFavorite = 1)
        AND (:query = '' OR name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%')
        ORDER BY
            CASE WHEN :sortBy = 'NAME' THEN name END ASC,
            CASE WHEN :sortBy = 'RECENT' THEN addedTimestamp END DESC,
            CASE WHEN :sortBy = 'NUMBER' THEN channelNumber END ASC,
            id ASC
        """
    )
    fun observeFilteredChannels(
        playlistId: Long,
        mediaType: MediaType,
        categoryId: String,
        favoritesOnly: Boolean,
        query: String,
        sortBy: String = "DEFAULT"
    ): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId AND isFavorite = 1 ORDER BY mediaType ASC, name ASC")
    fun observeFavorites(playlistId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId AND lastWatchedAt > 0 ORDER BY lastWatchedAt DESC LIMIT 20")
    fun observeRecentlyWatched(playlistId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE id = :id LIMIT 1")
    suspend fun getChannelById(id: Long): ChannelEntity?

    @Query("SELECT * FROM channels WHERE id = :id LIMIT 1")
    fun observeChannelById(id: Long): Flow<ChannelEntity?>

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId AND mediaType = :mediaType ORDER BY channelNumber ASC, id ASC")
    suspend fun getChannelsForPlaylist(playlistId: Long, mediaType: MediaType): List<ChannelEntity>

    @Query("SELECT streamId FROM channels WHERE playlistId = :playlistId AND isFavorite = 1")
    suspend fun getFavoriteStreamIds(playlistId: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun updateFavorite(channelId: Long, isFavorite: Boolean)

    @Query("UPDATE channels SET lastWatchedAt = :timestamp, resumePositionMs = :positionMs, durationMs = :durationMs WHERE id = :channelId")
    suspend fun updateWatchProgress(channelId: Long, timestamp: Long, positionMs: Long, durationMs: Long)

    @Query(
        """
        UPDATE channels
        SET plot = :plot, cast = :cast, director = :director, genre = :genre,
            rating = :rating, year = :year, backdropUrl = :backdropUrl, durationMs = :durationMs
        WHERE id = :channelId
        """
    )
    suspend fun updateVodMetadata(
        channelId: Long,
        plot: String,
        cast: String,
        director: String,
        genre: String,
        rating: String,
        year: String,
        backdropUrl: String,
        durationMs: Long
    )

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteByPlaylist(playlistId: Long)
}

@Dao
interface EpgDao {
    @Query(
        """
        SELECT * FROM epg_programs
        WHERE playlistId = :playlistId AND endTimeMs > :nowMs
        ORDER BY startTimeMs ASC
        """
    )
    fun observeUpcomingPrograms(playlistId: Long, nowMs: Long): Flow<List<EpgProgramEntity>>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE playlistId = :playlistId AND epgChannelId = :epgChannelId AND endTimeMs > :nowMs
        ORDER BY startTimeMs ASC
        LIMIT 8
        """
    )
    fun observeProgramsForChannel(playlistId: Long, epgChannelId: String, nowMs: Long): Flow<List<EpgProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE playlistId = :playlistId AND epgChannelId = :epgChannelId")
    suspend fun deleteForChannel(playlistId: Long, epgChannelId: String)

    @Query("DELETE FROM epg_programs WHERE playlistId = :playlistId")
    suspend fun deleteByPlaylist(playlistId: Long)

    @Query("DELETE FROM epg_programs WHERE endTimeMs < :thresholdMs")
    suspend fun pruneExpired(thresholdMs: Long)
}
