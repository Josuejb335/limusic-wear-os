package com.simohypers.limusic.wear.media

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.simohypers.limusic.wear.data.db.WearSongEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WearPlayerUiState(
    val connected: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentMediaId: String? = null,
    val title: String = "",
    val artist: String = "",
    val artworkUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val queue: List<WearQueueEntry> = emptyList(),
)

data class WearQueueEntry(
    val index: Int,
    val mediaId: String,
    val title: String,
    val artist: String,
)

class WearPlaybackController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(WearPlayerUiState())
    val state: StateFlow<WearPlayerUiState> = _state.asStateFlow()

    private val listener =
        object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                syncFromPlayer(player)
            }
        }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, WearPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    mc.addListener(listener)
                    syncFromPlayer(mc)
                    startProgressLoop()
                }
            },
            MoreExecutors.directExecutor(),
        )
    }

    fun disconnect() {
        progressJob?.cancel()
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    fun playSongs(songs: List<WearSongEntity>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val mc = controller ?: run {
            connect()
            return
        }
        val items =
            songs.map { song ->
                buildWearMediaItem(
                    videoId = song.videoId,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    artworkUrl = song.thumbnailUrl,
                )
            }
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        mc.shuffleModeEnabled = shuffle
        mc.setMediaItems(items, if (shuffle) items.indices.random() else safeIndex, 0L)
        mc.prepare()
        mc.play()
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) mc.pause() else mc.play()
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        controller?.seekToPreviousMediaItem()
    }

    fun toggleShuffle() {
        val mc = controller ?: return
        mc.shuffleModeEnabled = !mc.shuffleModeEnabled
        syncFromPlayer(mc)
    }

    fun skipToIndex(index: Int) {
        val mc = controller ?: return
        if (index in 0 until mc.mediaItemCount) {
            mc.seekTo(index, 0L)
            mc.play()
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob =
            scope.launch {
                while (true) {
                    val mc = controller
                    if (mc != null && mc.isPlaying) {
                        _state.update {
                            it.copy(
                                positionMs = mc.currentPosition.coerceAtLeast(0L),
                                durationMs = mc.duration.coerceAtLeast(0L),
                            )
                        }
                    }
                    delay(500L)
                }
            }
    }

    private fun syncFromPlayer(player: Player) {
        val current = player.currentMediaItem
        val queue =
            (0 until player.mediaItemCount).map { i ->
                val item: MediaItem = player.getMediaItemAt(i)
                WearQueueEntry(
                    index = i,
                    mediaId = item.mediaId,
                    title = item.mediaMetadata.title?.toString().orEmpty(),
                    artist = item.mediaMetadata.artist?.toString().orEmpty(),
                )
            }
        _state.value =
            WearPlayerUiState(
                connected = true,
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                currentMediaId = current?.mediaId,
                title = current?.mediaMetadata?.title?.toString().orEmpty(),
                artist = current?.mediaMetadata?.artist?.toString().orEmpty(),
                artworkUrl = current?.mediaMetadata?.artworkUri?.toString().orEmpty(),
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.coerceAtLeast(0L),
                hasNext = player.hasNextMediaItem(),
                hasPrevious = player.hasPreviousMediaItem(),
                shuffleEnabled = player.shuffleModeEnabled,
                queue = queue,
            )
    }
}
