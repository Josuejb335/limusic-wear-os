package com.simohypers.limusic.wear.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Requirements
import com.simohypers.limusic.wear.data.db.WearDownloadState
import com.simohypers.limusic.wear.data.db.WearSongEntity
import com.simohypers.limusic.wear.data.repository.WearLibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

data class WearDownloadQueueState(
    val activeCount: Int = 0,
    val failedCount: Int = 0,
    val progressPercent: Float = 0f,
    val paused: Boolean = false,
    val waitingForWifi: Boolean = false,
    val currentItems: List<WearDownloadItem> = emptyList(),
)

data class WearDownloadItem(
    val videoId: String,
    val title: String,
    val percent: Float,
    val state: Int,
)

@OptIn(UnstableApi::class)
class WearDownloadManager(
    private val context: Context,
    private val caches: WearAudioCaches,
    private val repository: WearLibraryRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var progressTicker: Job? = null

    private val okHttp =
        OkHttpClient
            .Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

    private val resolvingFactory =
        ResolvingDataSource.Factory(
            CacheDataSource
                .Factory()
                .setCache(caches.playerCache)
                .setUpstreamDataSourceFactory(
                    // Bounded 4 MiB byte ranges bypass googlevideo full-file download throttling.
                    WearChunkedDataSource.Factory(OkHttpDataSource.Factory(okHttp)),
                ),
        ) { spec ->
            val videoId = spec.key ?: throw IOException("Missing media id")
            if (caches.downloadCache.isCached(videoId, spec.position, 1L)) {
                return@Factory spec
            }
            val resolved =
                runBlocking(Dispatchers.IO) {
                    repository.resolveAudioStream(videoId).getOrThrow()
                }
            spec.withUri(Uri.parse(resolved.url))
        }

    val media3Manager: DownloadManager =
        DownloadManager(
            context,
            caches.databaseProvider,
            caches.downloadCache,
            resolvingFactory,
            Executor(Runnable::run),
        ).apply {
            // Keep watch battery and memory low: strictly 1 download at a time.
            maxParallelDownloads = 1
            minRetryCount = 2
            requirements = Requirements(Requirements.NETWORK_UNMETERED)
        }

    private val _state = MutableStateFlow(WearDownloadQueueState())
    val state: StateFlow<WearDownloadQueueState> = _state.asStateFlow()

    init {
        scope.launch {
            repository.settingsFlow
                .map { it.wifiOnlyDownloads }
                .distinctUntilChanged()
                .collect { wifiOnly ->
                    media3Manager.requirements =
                        Requirements(if (wifiOnly) Requirements.NETWORK_UNMETERED else Requirements.NETWORK)
                    refreshState()
                }
        }

        media3Manager.addListener(
            object : DownloadManager.Listener {
                override fun onDownloadChanged(
                    downloadManager: DownloadManager,
                    download: Download,
                    finalException: Exception?,
                ) {
                    val mapped =
                        when (download.state) {
                            Download.STATE_COMPLETED -> WearDownloadState.DOWNLOADED
                            Download.STATE_DOWNLOADING -> WearDownloadState.DOWNLOADING
                            Download.STATE_QUEUED, Download.STATE_RESTARTING -> WearDownloadState.QUEUED
                            Download.STATE_FAILED -> WearDownloadState.FAILED
                            else -> WearDownloadState.NOT_DOWNLOADED
                        }
                    scope.launch {
                        repository.updateDownloadState(download.request.id, mapped)
                        if (download.state == Download.STATE_COMPLETED) {
                            runCatching { caches.playerCache.removeResource(download.request.id) }
                        }
                    }
                    refreshState()
                }

                override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                    scope.launch {
                        repository.updateDownloadState(download.request.id, WearDownloadState.NOT_DOWNLOADED)
                    }
                    refreshState()
                }

                override fun onDownloadsPausedChanged(downloadManager: DownloadManager, downloadsPaused: Boolean) {
                    refreshState()
                }

                override fun onRequirementsStateChanged(
                    downloadManager: DownloadManager,
                    requirements: Requirements,
                    notMetRequirements: Int,
                ) {
                    refreshState()
                }
            },
        )
        reconcileExistingDownloads()
        refreshState()
    }

    fun enqueueSongs(songs: List<WearSongEntity>) {
        if (songs.isEmpty()) return
        songs.distinctBy { it.videoId }.forEach { song ->
            val request =
                DownloadRequest
                    .Builder(song.videoId, Uri.parse("wear://${song.videoId}"))
                    .setCustomCacheKey(song.videoId)
                    .setData(song.title.toByteArray())
                    .build()
            media3Manager.addDownload(request)
        }
        runCatching { DownloadService.start(context, WearDownloadService::class.java) }
        refreshState()
    }

    fun removeSong(videoId: String) {
        media3Manager.removeDownload(videoId)
        refreshState()
    }

    fun removePlaylistDownloads(videoIds: List<String>) {
        scope.launch {
            val pinned = repository.getVideoIdsPinnedOffline()
            videoIds.filterNot { it in pinned }.forEach { id ->
                media3Manager.removeDownload(id)
            }
            refreshState()
        }
    }

    fun removeAllDownloads() {
        media3Manager.removeAllDownloads()
        refreshState()
    }

    fun setPaused(paused: Boolean) {
        if (paused) {
            media3Manager.pauseDownloads()
        } else {
            media3Manager.resumeDownloads()
            runCatching { DownloadService.start(context, WearDownloadService::class.java) }
        }
        refreshState()
    }

    private fun reconcileExistingDownloads() {
        scope.launch {
            val completed = mutableListOf<String>()
            val active = mutableListOf<String>()
            media3Manager.downloadIndex.getDownloads().use { cursor ->
                while (cursor.moveToNext()) {
                    when (cursor.download.state) {
                        Download.STATE_COMPLETED -> completed += cursor.download.request.id
                        Download.STATE_DOWNLOADING, Download.STATE_QUEUED, Download.STATE_RESTARTING ->
                            active += cursor.download.request.id
                    }
                }
            }
            repository.updateDownloadStates(completed, WearDownloadState.DOWNLOADED)
            repository.updateDownloadStates(active, WearDownloadState.QUEUED)
        }
    }

    private fun refreshState() {
        val current = media3Manager.currentDownloads
        val items =
            current.map { dl ->
                WearDownloadItem(
                    videoId = dl.request.id,
                    title = dl.request.data.decodeToString(),
                    percent = dl.percentDownloaded.coerceAtLeast(0f),
                    state = dl.state,
                )
            }
        val active = items.count { it.state != Download.STATE_FAILED && it.state != Download.STATE_COMPLETED }
        val failed = items.count { it.state == Download.STATE_FAILED }
        val avgProgress = if (items.isEmpty()) 0f else items.map { it.percent }.average().toFloat()
        val waitingWifi = (media3Manager.notMetRequirements and Requirements.NETWORK_UNMETERED) != 0
        _state.value =
            WearDownloadQueueState(
                activeCount = active,
                failedCount = failed,
                progressPercent = avgProgress,
                paused = media3Manager.downloadsPaused,
                waitingForWifi = waitingWifi,
                currentItems = items,
            )
        if (active > 0 && progressTicker?.isActive != true) {
            progressTicker =
                scope.launch(Dispatchers.Main) {
                    while (_state.value.activeCount > 0) {
                        delay(1000L)
                        refreshState()
                    }
                }
        }
    }
}
