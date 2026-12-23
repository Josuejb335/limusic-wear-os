package com.simohypers.limusic.wear.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.simohypers.limusic.wear.WearContainer
import com.simohypers.limusic.wear.auth.PhoneAuthRequestResult
import com.simohypers.limusic.wear.data.prefs.WearSession
import com.simohypers.limusic.wear.data.prefs.WearSettings
import com.simohypers.limusic.wear.data.repository.WearLibraryRepository
import com.simohypers.limusic.wear.ui.screens.AccountSettingsScreen
import com.simohypers.limusic.wear.ui.screens.LibraryScreen
import com.simohypers.limusic.wear.ui.screens.NowPlayingScreen
import com.simohypers.limusic.wear.data.db.WearSongEntity
import com.simohypers.limusic.wear.ui.screens.PlaylistScreen
import com.simohypers.limusic.wear.ui.screens.QueueAndDownloadsScreen
import com.simohypers.limusic.wear.ui.screens.SearchScreen
import com.simohypers.limusic.wear.ui.theme.LimusicWearTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object WearRoutes {
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val DOWNLOADS = "playlist_downloads"
    const val PLAYLIST = "playlist/{id}"
    const val NOW_PLAYING = "now_playing"
    const val QUEUE_DOWNLOADS = "queue_downloads"
    const val ACCOUNT_SETTINGS = "account_settings"

    fun playlist(id: String): String = "playlist/${Uri.encode(id)}"
}

@Composable
fun WearApp(container: WearContainer) {
    val navController = rememberSwipeDismissableNavController()
    val scope = rememberCoroutineScope()

    val repo = container.libraryRepository
    val player = container.playbackController
    val downloads = container.downloadManager

    val session by repo.sessionFlow.collectAsState(initial = WearSession())
    val settings by repo.settingsFlow.collectAsState(initial = WearSettings())
    val playlists by repo.playlistsFlow.collectAsState(initial = emptyList())
    val downloadedSongs by repo.downloadedSongsFlow.collectAsState(initial = emptyList())
    val likedCount by repo.likedCountFlow.collectAsState(initial = 0)
    val isSyncing by repo.isSyncing.collectAsState()
    val playerState by player.state.collectAsState()
    val downloadState by downloads.state.collectAsState()

    var statusMessage by remember { mutableStateOf<String?>(null) }

    // Clear stale auth errors as soon as a valid session arrives from the phone.
    LaunchedEffect(session.isSignedIn, session.updatedAtMs) {
        if (session.isSignedIn && statusMessage != "Sincronizando…" && statusMessage != "Sincronizado") {
            statusMessage = null
        }
    }

    val triggerPhoneAuth: () -> Unit = {
        statusMessage = "Abriendo en el teléfono…"
        scope.launch {
            statusMessage =
                when (val result = container.authBridge.requestPhoneAuth()) {
                    PhoneAuthRequestResult.OpenedOnPhone -> "Confirma en tu teléfono"
                    PhoneAuthRequestResult.NoPhoneConnected -> "Sin teléfono conectado"
                    is PhoneAuthRequestResult.Failed -> result.message
                }
        }
    }

    LimusicWearTheme {
        AppScaffold {
            SwipeDismissableNavHost(
                navController = navController,
                startDestination = WearRoutes.LIBRARY,
            ) {
                composable(WearRoutes.LIBRARY) {
                    LibraryScreen(
                        session = session,
                        playlists = playlists,
                        downloadedCount = downloadedSongs.size,
                        likedCount = likedCount,
                        isSyncing = isSyncing,
                        playerState = playerState,
                        downloadState = downloadState,
                        onOpenNowPlaying = { navController.navigate(WearRoutes.NOW_PLAYING) },
                        onOpenSearch = { navController.navigate(WearRoutes.SEARCH) },
                        onOpenDownloadsPlaylist = { navController.navigate(WearRoutes.DOWNLOADS) },
                        onOpenLikedPlaylist = { navController.navigate(WearRoutes.playlist(WearLibraryRepository.LIKED_PLAYLIST_ID)) },
                        onOpenPlaylist = { id -> navController.navigate(WearRoutes.playlist(id)) },
                        onOpenQueueAndDownloads = { navController.navigate(WearRoutes.QUEUE_DOWNLOADS) },
                        onOpenAccountSettings = { navController.navigate(WearRoutes.ACCOUNT_SETTINGS) },
                        onConnectPhone = {
                            navController.navigate(WearRoutes.ACCOUNT_SETTINGS)
                            triggerPhoneAuth()
                        },
                    )
                }

                composable(WearRoutes.SEARCH) {
                    var results by remember { mutableStateOf<List<WearSongEntity>>(emptyList()) }
                    var searching by remember { mutableStateOf(false) }
                    var searchError by remember { mutableStateOf<String?>(null) }

                    SearchScreen(
                        results = results,
                        isSearching = searching,
                        errorMessage = searchError,
                        onSearch = { query ->
                            if (query.isBlank()) return@SearchScreen
                            scope.launch {
                                searching = true
                                searchError = null
                                repo
                                    .searchSongs(query)
                                    .onSuccess { results = it }
                                    .onFailure { err ->
                                        searchError = err.message?.take(60) ?: "Error al buscar"
                                    }
                                searching = false
                            }
                        },
                        onPlaySong = { list, index ->
                            scope.launch {
                                repo.cacheSongs(list)
                                player.playSongs(list, index, shuffle = false)
                                navController.navigate(WearRoutes.NOW_PLAYING)
                            }
                        },
                    )
                }

                composable(WearRoutes.DOWNLOADS) {
                    PlaylistScreen(
                        title = "Descargadas",
                        songs = downloadedSongs,
                        isOfflineEnabled = true,
                        isLoading = false,
                        canToggleOffline = false,
                        onPlayAll = { startIndex, shuffle ->
                            player.playSongs(downloadedSongs, startIndex, shuffle)
                            navController.navigate(WearRoutes.NOW_PLAYING)
                        },
                        onToggleOffline = {},
                        onRefresh = {},
                    )
                }

                composable(WearRoutes.PLAYLIST) { backStackEntry ->
                    val rawId = backStackEntry.arguments?.getString("id") ?: return@composable
                    val playlistId = Uri.decode(rawId)
                    val playlist by repo.observePlaylist(playlistId).collectAsState(initial = null)
                    val songs by repo.observePlaylistSongs(playlistId).collectAsState(initial = emptyList())
                    var loading by remember(playlistId) { mutableStateOf(false) }

                    LaunchedEffect(playlistId, session.isSignedIn) {
                        if (session.isSignedIn && songs.isEmpty()) {
                            loading = true
                            repo.syncPlaylist(playlistId)
                            loading = false
                        }
                    }

                    val offlineEnabled = playlist?.isOfflineEnabled == true
                    PlaylistScreen(
                        title = playlist?.title ?: if (playlistId == WearLibraryRepository.LIKED_PLAYLIST_ID) "Me gusta" else "Playlist",
                        songs = songs,
                        isOfflineEnabled = offlineEnabled,
                        isLoading = loading,
                        canToggleOffline = true,
                        onPlayAll = { startIndex, shuffle ->
                            player.playSongs(songs, startIndex, shuffle)
                            navController.navigate(WearRoutes.NOW_PLAYING)
                        },
                        onToggleOffline = {
                            scope.launch {
                                val next = !offlineEnabled
                                repo.setPlaylistOffline(playlistId, next)
                                if (next) {
                                    downloads.enqueueSongs(songs)
                                } else {
                                    downloads.removePlaylistDownloads(songs.map { it.videoId })
                                }
                            }
                        },
                        onRefresh = {
                            scope.launch {
                                loading = true
                                repo.syncPlaylist(playlistId)
                                loading = false
                            }
                        },
                    )
                }

                composable(WearRoutes.NOW_PLAYING) {
                    val currentId = playerState.currentMediaId
                    val currentSong by
                        if (currentId != null) {
                            repo.observeSong(currentId).collectAsState(initial = null)
                        } else {
                            remember { mutableStateOf(null) }
                        }
                    NowPlayingScreen(
                        state = playerState,
                        isLiked = currentSong?.liked == true,
                        onTogglePlayPause = player::togglePlayPause,
                        onNext = player::next,
                        onPrevious = player::previous,
                        onToggleLike = {
                            val id = currentId ?: return@NowPlayingScreen
                            scope.launch { repo.toggleLike(id, currentSong?.liked != true) }
                        },
                        onOpenQueue = { navController.navigate(WearRoutes.QUEUE_DOWNLOADS) },
                    )
                }

                composable(WearRoutes.QUEUE_DOWNLOADS) {
                    QueueAndDownloadsScreen(
                        playerState = playerState,
                        downloadState = downloadState,
                        onSkipToIndex = player::skipToIndex,
                        onTogglePauseDownloads = { downloads.setPaused(!downloadState.paused) },
                        onRemoveDownload = downloads::removeSong,
                    )
                }

                composable(WearRoutes.ACCOUNT_SETTINGS) {
                    var downloadsMb by remember { mutableStateOf(0f) }
                    var cacheMb by remember { mutableStateOf(0f) }

                    LaunchedEffect(downloadedSongs.size) {
                        withContext(Dispatchers.IO) {
                            downloadsMb = container.caches.downloadBytes() / (1024f * 1024f)
                            cacheMb = container.caches.playerCacheBytes() / (1024f * 1024f)
                        }
                    }

                    AccountSettingsScreen(
                        session = session,
                        settings = settings,
                        statusMessage = statusMessage,
                        downloadsSizeMb = downloadsMb,
                        cacheSizeMb = cacheMb,
                        isSyncing = isSyncing,
                        onConnectPhone = triggerPhoneAuth,
                        onSyncNow = {
                            scope.launch {
                                statusMessage = "Sincronizando…"
                                val result = repo.syncLibrary()
                                statusMessage =
                                    result.fold(
                                        onSuccess = { "Sincronizado" },
                                        onFailure = { err ->
                                            val raw = err.message.orEmpty()
                                            if ("400" in raw || "401" in raw || "403" in raw) {
                                                "Error al sincronizar (${Regex("40[013]").find(raw)?.value ?: "HTTP"})"
                                            } else {
                                                raw.take(60).ifBlank { "Error al sincronizar" }
                                            }
                                        },
                                    )
                            }
                        },
                        onBackToLibrary = {
                            navController.popBackStack(WearRoutes.LIBRARY, inclusive = false)
                        },
                        onToggleWifiOnly = {
                            scope.launch { container.preferences.setWifiOnlyDownloads(!settings.wifiOnlyDownloads) }
                        },
                        onToggleLowQuality = {
                            scope.launch { container.preferences.setLowAudioQuality(!settings.lowAudioQuality) }
                        },
                        onClearCache = {
                            scope.launch(Dispatchers.IO) {
                                container.caches.clearPlayerCache()
                                repo.clearStreamCache()
                                cacheMb = container.caches.playerCacheBytes() / (1024f * 1024f)
                                statusMessage = "Caché limpia"
                            }
                        },
                        onDeleteAllDownloads = {
                            downloads.removeAllDownloads()
                            statusMessage = "Descargas borradas"
                        },
                        onLogout = {
                            scope.launch {
                                repo.logout()
                                statusMessage = "Sesión cerrada"
                            }
                        },
                    )
                }
            }
        }
    }
}
