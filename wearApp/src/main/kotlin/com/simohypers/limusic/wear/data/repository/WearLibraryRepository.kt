package com.simohypers.limusic.wear.data.repository

import com.simohypers.limusic.kotlinytmusicscraper.YouTube
import com.simohypers.limusic.kotlinytmusicscraper.models.SongItem
import com.simohypers.limusic.kotlinytmusicscraper.models.response.PlayerResponse
import com.simohypers.limusic.wear.data.db.WearDao
import com.simohypers.limusic.wear.data.db.WearPlaylistEntity
import com.simohypers.limusic.wear.data.db.WearSongEntity
import com.simohypers.limusic.wear.data.db.WearStreamCacheEntity
import com.simohypers.limusic.wear.data.prefs.WearPreferences
import com.simohypers.limusic.wear.data.prefs.WearSession
import com.simohypers.limusic.wear.data.prefs.WearSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class ResolvedStream(
    val url: String,
    val itag: Int,
    val mimeType: String,
)

class WearLibraryRepository(
    private val dao: WearDao,
    private val preferences: WearPreferences,
) {
    private val youTube =
        YouTube().apply {
            // Wear OS has no WebView; skip BotGuard/WEB_REMIX and resolve directly via VISIONOS.
            preferDirectClients = true
        }

    private val syncMutex = Mutex()
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    val sessionFlow: Flow<WearSession> = preferences.sessionFlow
    val settingsFlow: Flow<WearSettings> = preferences.settingsFlow
    val playlistsFlow: Flow<List<WearPlaylistEntity>> = dao.observePlaylists()
    val downloadedSongsFlow: Flow<List<WearSongEntity>> = dao.observeDownloadedSongs()
    val likedSongsFlow: Flow<List<WearSongEntity>> = dao.observeLikedSongs()
    val downloadedCountFlow: Flow<Int> = dao.observeDownloadedCount()
    val likedCountFlow: Flow<Int> = dao.observeLikedCount()

    fun observePlaylist(playlistId: String): Flow<WearPlaylistEntity?> = dao.observePlaylist(playlistId)

    fun observePlaylistSongs(playlistId: String): Flow<List<WearSongEntity>> = dao.observeSongsForPlaylist(playlistId)

    fun observeSong(videoId: String): Flow<WearSongEntity?> = dao.observeSong(videoId)

    suspend fun getPlaylistSongs(playlistId: String): List<WearSongEntity> = dao.getSongsForPlaylist(playlistId)

    suspend fun getSong(videoId: String): WearSongEntity? = dao.getSong(videoId)

    suspend fun applySessionFromPreferences() {
        val session = preferences.getSession()
        val settings = preferences.getSettings()
        youTube.cookie = session.cookie.ifBlank { null }
        youTube.pageId = session.pageId.ifBlank { null }
        youTube.authUser = session.authUser.toIntOrNull() ?: 0
        youTube.dataSyncId = session.dataSyncId
        if (settings.visitorData.isNotBlank()) {
            youTube.visitorData = settings.visitorData
        }
    }

    suspend fun syncLibrary(): Result<Unit> =
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                _isSyncing.value = true
                try {
                    applySessionFromPreferences()
                    val session = preferences.getSession()
                    if (!session.isSignedIn) {
                        return@withContext Result.failure(IllegalStateException("Inicia sesión desde tu teléfono"))
                    }
                    if (youTube.visitorData.isNullOrBlank()) {
                        youTube.visitorData()?.let {
                            youTube.visitorData = it
                            preferences.setVisitorData(it)
                        }
                    }

                    val nowMs = System.currentTimeMillis()
                    val response = youTube.getLibraryPlaylists().getOrThrow()
                    val items =
                        response.contents
                            ?.singleColumnBrowseResultsRenderer
                            ?.tabs
                            ?.firstOrNull()
                            ?.tabRenderer
                            ?.content
                            ?.sectionListRenderer
                            ?.contents
                            ?.firstOrNull()
                            ?.gridRenderer
                            ?.items
                            .orEmpty()

                    val parsed =
                        items.mapNotNull { item ->
                            val renderer = item.musicTwoRowItemRenderer ?: return@mapNotNull null
                            val rawId = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return@mapNotNull null
                            val normalizedId = rawId.removePrefix("VL")
                            val title = renderer.title?.runs?.firstOrNull()?.text ?: return@mapNotNull null
                            val author = renderer.subtitle?.runs?.firstOrNull()?.text.orEmpty()
                            val thumb =
                                renderer.thumbnailRenderer
                                    ?.musicThumbnailRenderer
                                    ?.thumbnail
                                    ?.thumbnails
                                    ?.lastOrNull()
                                    ?.url
                                    .orEmpty()
                            val existing = dao.getPlaylist(normalizedId)
                            WearPlaylistEntity(
                                id = normalizedId,
                                title = title,
                                author = author,
                                thumbnailUrl = thumb,
                                trackCount = existing?.trackCount ?: 0,
                                isOfflineEnabled = existing?.isOfflineEnabled ?: false,
                                lastSyncedAtMs = existing?.lastSyncedAtMs ?: 0L,
                            )
                        }

                    val hasLiked = parsed.any { it.id == LIKED_PLAYLIST_ID }
                    val playlists =
                        if (hasLiked) {
                            parsed
                        } else {
                            val existingLiked = dao.getPlaylist(LIKED_PLAYLIST_ID)
                            listOf(
                                WearPlaylistEntity(
                                    id = LIKED_PLAYLIST_ID,
                                    title = "Me gusta",
                                    author = session.name.ifBlank { "YouTube Music" },
                                    thumbnailUrl = existingLiked?.thumbnailUrl.orEmpty(),
                                    trackCount = existingLiked?.trackCount ?: 0,
                                    isOfflineEnabled = existingLiked?.isOfflineEnabled ?: false,
                                    lastSyncedAtMs = existingLiked?.lastSyncedAtMs ?: 0L,
                                ),
                            ) + parsed
                        }

                    dao.upsertPlaylists(playlists)
                    dao.deleteStalePlaylists(playlists.map { it.id })

                    // Keep Liked songs fresh without letting huge libraries hang the watch indefinitely.
                    withTimeoutOrNull(25_000L) { syncPlaylistInternal(LIKED_PLAYLIST_ID, nowMs) }
                    playlists
                        .filter { it.isOfflineEnabled && it.id != LIKED_PLAYLIST_ID }
                        .forEach { withTimeoutOrNull(20_000L) { syncPlaylistInternal(it.id, nowMs) } }

                    preferences.setLastSyncMs(nowMs)
                    dao.pruneExpiredStreams(nowMs)
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                } finally {
                    _isSyncing.value = false
                }
            }
        }

    suspend fun syncPlaylist(playlistId: String): Result<List<WearSongEntity>> =
        withContext(Dispatchers.IO) {
            runCatching {
                applySessionFromPreferences()
                syncPlaylistInternal(playlistId, System.currentTimeMillis())
            }
        }

    private suspend fun syncPlaylistInternal(
        playlistId: String,
        nowMs: Long,
    ): List<WearSongEntity> {
        val browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId"
        val rawTracks = youTube.getPlaylistFullTracks(browseId).getOrThrow()
        val songs = rawTracks.map { it.toWearSong(nowMs, isLikedPlaylist = playlistId == LIKED_PLAYLIST_ID) }
        dao.replacePlaylistSongs(playlistId, songs, nowMs)
        return dao.getSongsForPlaylist(playlistId)
    }

    suspend fun setPlaylistOffline(playlistId: String, enabled: Boolean) {
        dao.setPlaylistOffline(playlistId, enabled)
    }

    suspend fun searchSongs(query: String): Result<List<WearSongEntity>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
            runCatching {
                applySessionFromPreferences()
                val result = youTube.search(trimmed, YouTube.SearchFilter.FILTER_SONG).getOrThrow()
                val nowMs = System.currentTimeMillis()
                result.items
                    .filterIsInstance<SongItem>()
                    .map { item ->
                        val incoming = item.toWearSong(nowMs, isLikedPlaylist = false)
                        val existing = dao.getSong(incoming.videoId)
                        if (existing != null) {
                            incoming.copy(
                                downloadState = existing.downloadState,
                                liked = existing.liked || incoming.liked,
                            )
                        } else {
                            incoming
                        }
                    }
            }
        }

    suspend fun cacheSongs(songs: List<WearSongEntity>) {
        if (songs.isEmpty()) return
        withContext(Dispatchers.IO) {
            val merged =
                songs.map { incoming ->
                    val existing = dao.getSong(incoming.videoId)
                    if (existing != null) {
                        incoming.copy(
                            downloadState = existing.downloadState,
                            liked = existing.liked || incoming.liked,
                        )
                    } else {
                        incoming
                    }
                }
            dao.upsertSongs(merged)
        }
    }

    suspend fun toggleLike(videoId: String, liked: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            dao.updateLiked(videoId, liked)
            applySessionFromPreferences()
            if (youTube.cookie.isNullOrBlank()) return@withContext Result.success(Unit)
            val result =
                if (liked) {
                    youTube.addToLiked(videoId)
                } else {
                    youTube.removeFromLiked(videoId)
                }
            result.map { Unit }
        }

    suspend fun resolveAudioStream(videoId: String, forceRefresh: Boolean = false): Result<ResolvedStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val settings = preferences.getSettings()
                val nowMs = System.currentTimeMillis()
                if (!forceRefresh) {
                    val cached = dao.getStreamCache(videoId)
                    if (cached != null && cached.lowQuality == settings.lowAudioQuality && cached.expiresAtMs > nowMs + 60_000L) {
                        return@runCatching ResolvedStream(
                            url = cached.url,
                            itag = cached.itag,
                            mimeType = "audio/mp4",
                        )
                    }
                }

                applySessionFromPreferences()
                val (_, response, _) =
                    youTube
                        .player(
                            videoId = videoId,
                            noLogIn = true,
                            lowAudioQuality = settings.lowAudioQuality,
                        ).getOrThrow()

                val streaming = response.streamingData ?: error("Sin datos de audio para $videoId")
                val format =
                    pickBestWatchAudioFormat(streaming.adaptiveFormats, settings.lowAudioQuality)
                        ?: error("Sin formato de audio compatible para $videoId")
                val url = format.url ?: error("URL de audio vacía para $videoId")
                val ttlMs = (streaming.expiresInSeconds.coerceAtLeast(300) - 120).toLong() * 1000L
                dao.upsertStreamCache(
                    WearStreamCacheEntity(
                        videoId = videoId,
                        url = url,
                        itag = format.itag,
                        lowQuality = settings.lowAudioQuality,
                        expiresAtMs = nowMs + ttlMs,
                    ),
                )
                ResolvedStream(
                    url = url,
                    itag = format.itag,
                    mimeType = format.mimeType,
                )
            }
        }

    suspend fun updateDownloadState(videoId: String, state: Int) = dao.updateDownloadState(videoId, state)

    suspend fun updateDownloadStates(videoIds: List<String>, state: Int) {
        if (videoIds.isNotEmpty()) dao.updateDownloadStates(videoIds, state)
    }

    suspend fun getVideoIdsPinnedOffline(): Set<String> = dao.getVideoIdsPinnedOffline().toSet()

    suspend fun clearStreamCache() = dao.clearStreamCache()

    suspend fun logout() {
        preferences.clearSession()
        youTube.cookie = null
        youTube.pageId = null
        youTube.dataSyncId = ""
        dao.clearStreamCache()
        dao.clearAllLinks()
        dao.clearNonOfflinePlaylists()
    }

    companion object {
        const val LIKED_PLAYLIST_ID = "LM"

        internal fun pickBestWatchAudioFormat(
            formats: List<PlayerResponse.StreamingData.Format>,
            lowQuality: Boolean,
        ): PlayerResponse.StreamingData.Format? {
            val playable = formats.filter { it.isAudio && !it.url.isNullOrBlank() }
            if (playable.isEmpty()) return null
            // Prefer Opus/M4A formats suitable for Wear OS battery & storage.
            return if (lowQuality) {
                playable.filter { it.bitrate <= 80_000 }.maxByOrNull { it.bitrate }
                    ?: playable.minByOrNull { it.bitrate }
            } else {
                playable.filter { it.bitrate <= 160_000 }.maxByOrNull { it.bitrate }
                    ?: playable.maxByOrNull { it.bitrate }
            }
        }

        private fun SongItem.toWearSong(nowMs: Long, isLikedPlaylist: Boolean): WearSongEntity {
            val cleanThumb =
                thumbnails?.thumbnails?.lastOrNull()?.url?.ifBlank { thumbnail } ?: thumbnail
            return WearSongEntity(
                videoId = id,
                title = title,
                artist = artists.joinToString(", ") { it.name }.ifBlank { "Artista desconocido" },
                album = album?.name.orEmpty(),
                thumbnailUrl = cleanThumb,
                durationSec = duration ?: 0,
                liked = isLikedPlaylist || likeStatus?.name == "LIKE",
                updatedAtMs = nowMs,
            )
        }
    }
}
