package com.simohypers.limusic.wear.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object WearDownloadState {
    const val NOT_DOWNLOADED = 0
    const val QUEUED = 1
    const val DOWNLOADING = 2
    const val DOWNLOADED = 3
    const val FAILED = 4
}

@Entity(tableName = "wear_playlists")
data class WearPlaylistEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String = "",
    val thumbnailUrl: String = "",
    val trackCount: Int = 0,
    val isOfflineEnabled: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
)

@Entity(tableName = "wear_songs")
data class WearSongEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val thumbnailUrl: String = "",
    val durationSec: Int = 0,
    val liked: Boolean = false,
    val downloadState: Int = WearDownloadState.NOT_DOWNLOADED,
    val updatedAtMs: Long = 0L,
)

@Entity(
    tableName = "wear_playlist_songs",
    primaryKeys = ["playlistId", "videoId"],
    foreignKeys = [
        ForeignKey(
            entity = WearPlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WearSongEntity::class,
            parentColumns = ["videoId"],
            childColumns = ["videoId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index("videoId")],
)
data class WearPlaylistSongCrossRef(
    val playlistId: String,
    val videoId: String,
    val position: Int,
)

@Entity(tableName = "wear_stream_cache")
data class WearStreamCacheEntity(
    @PrimaryKey val videoId: String,
    val url: String,
    val itag: Int,
    val lowQuality: Boolean,
    val expiresAtMs: Long,
)
