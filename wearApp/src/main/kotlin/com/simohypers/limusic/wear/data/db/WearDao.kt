package com.simohypers.limusic.wear.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WearDao {
    @Query("SELECT * FROM wear_playlists ORDER BY CASE WHEN id = 'LM' THEN 0 ELSE 1 END, title COLLATE NOCASE ASC")
    fun observePlaylists(): Flow<List<WearPlaylistEntity>>

    @Query("SELECT * FROM wear_playlists WHERE id = :playlistId LIMIT 1")
    fun observePlaylist(playlistId: String): Flow<WearPlaylistEntity?>

    @Query("SELECT * FROM wear_playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylist(playlistId: String): WearPlaylistEntity?

    @Query("SELECT * FROM wear_playlists")
    suspend fun getAllPlaylists(): List<WearPlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylists(playlists: List<WearPlaylistEntity>)

    @Query("UPDATE wear_playlists SET isOfflineEnabled = :enabled WHERE id = :playlistId")
    suspend fun setPlaylistOffline(playlistId: String, enabled: Boolean)

    @Query("UPDATE wear_playlists SET trackCount = :count, lastSyncedAtMs = :syncedAtMs WHERE id = :playlistId")
    suspend fun updatePlaylistSyncMeta(playlistId: String, count: Int, syncedAtMs: Long)

    @Query("DELETE FROM wear_playlists WHERE id NOT IN (:keepIds) AND isOfflineEnabled = 0")
    suspend fun deleteStalePlaylists(keepIds: List<String>)

    @Query(
        """
        SELECT s.* FROM wear_songs s
        INNER JOIN wear_playlist_songs ps ON s.videoId = ps.videoId
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.position ASC
        """,
    )
    fun observeSongsForPlaylist(playlistId: String): Flow<List<WearSongEntity>>

    @Query(
        """
        SELECT s.* FROM wear_songs s
        INNER JOIN wear_playlist_songs ps ON s.videoId = ps.videoId
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.position ASC
        """,
    )
    suspend fun getSongsForPlaylist(playlistId: String): List<WearSongEntity>

    @Query("SELECT * FROM wear_songs WHERE downloadState = ${WearDownloadState.DOWNLOADED} ORDER BY title COLLATE NOCASE ASC")
    fun observeDownloadedSongs(): Flow<List<WearSongEntity>>

    @Query("SELECT * FROM wear_songs WHERE liked = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeLikedSongs(): Flow<List<WearSongEntity>>

    @Query("SELECT COUNT(*) FROM wear_songs WHERE downloadState = ${WearDownloadState.DOWNLOADED}")
    fun observeDownloadedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM wear_songs WHERE liked = 1")
    fun observeLikedCount(): Flow<Int>

    @Query("SELECT * FROM wear_songs WHERE videoId = :videoId LIMIT 1")
    suspend fun getSong(videoId: String): WearSongEntity?

    @Query("SELECT * FROM wear_songs WHERE videoId = :videoId LIMIT 1")
    fun observeSong(videoId: String): Flow<WearSongEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongs(songs: List<WearSongEntity>)

    @Query("UPDATE wear_songs SET downloadState = :state WHERE videoId = :videoId")
    suspend fun updateDownloadState(videoId: String, state: Int)

    @Query("UPDATE wear_songs SET downloadState = :state WHERE videoId IN (:videoIds)")
    suspend fun updateDownloadStates(videoIds: List<String>, state: Int)

    @Query("UPDATE wear_songs SET liked = :liked WHERE videoId = :videoId")
    suspend fun updateLiked(videoId: String, liked: Boolean)

    @Query("DELETE FROM wear_playlist_songs WHERE playlistId = :playlistId")
    suspend fun clearPlaylistLinks(playlistId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistLinks(links: List<WearPlaylistSongCrossRef>)

    @Transaction
    suspend fun replacePlaylistSongs(
        playlistId: String,
        songs: List<WearSongEntity>,
        syncedAtMs: Long,
    ) {
        val merged =
            songs.map { incoming ->
                val existing = getSong(incoming.videoId)
                if (existing != null) {
                    incoming.copy(
                        downloadState = existing.downloadState,
                        liked = if (playlistId == "LM") true else existing.liked || incoming.liked,
                    )
                } else {
                    incoming.copy(liked = incoming.liked || playlistId == "LM")
                }
            }
        upsertSongs(merged)
        clearPlaylistLinks(playlistId)
        insertPlaylistLinks(
            merged.mapIndexed { index, song ->
                WearPlaylistSongCrossRef(
                    playlistId = playlistId,
                    videoId = song.videoId,
                    position = index,
                )
            },
        )
        updatePlaylistSyncMeta(playlistId, merged.size, syncedAtMs)
    }

    @Query(
        """
        SELECT DISTINCT videoId FROM wear_playlist_songs
        WHERE playlistId IN (SELECT id FROM wear_playlists WHERE isOfflineEnabled = 1)
        """,
    )
    suspend fun getVideoIdsPinnedOffline(): List<String>

    @Query("SELECT * FROM wear_stream_cache WHERE videoId = :videoId LIMIT 1")
    suspend fun getStreamCache(videoId: String): WearStreamCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreamCache(entry: WearStreamCacheEntity)

    @Query("DELETE FROM wear_stream_cache WHERE expiresAtMs < :nowMs")
    suspend fun pruneExpiredStreams(nowMs: Long)

    @Query("DELETE FROM wear_stream_cache")
    suspend fun clearStreamCache()

    @Query("DELETE FROM wear_playlist_songs")
    suspend fun clearAllLinks()

    @Query("DELETE FROM wear_playlists WHERE isOfflineEnabled = 0")
    suspend fun clearNonOfflinePlaylists()
}
