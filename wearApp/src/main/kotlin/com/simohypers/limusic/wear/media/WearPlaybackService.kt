package com.simohypers.limusic.wear.media

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.simohypers.limusic.wear.MainActivity
import com.simohypers.limusic.wear.WearApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Battery-optimized single-ExoPlayer MediaSessionService for Wear OS:
 * - No crossfade (no second player instance)
 * - No video track renderer usage
 * - No FFmpeg or software EQ processors
 * - Plays straight from downloadCache when offline
 */
@OptIn(UnstableApi::class)
class WearPlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer

    override fun onCreate() {
        super.onCreate()
        val container = (application as WearApplication).container
        val caches = container.caches
        val repository = container.libraryRepository

        val okHttp =
            OkHttpClient
                .Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()

        val upstreamFactory =
            CacheDataSource
                .Factory()
                .setCache(caches.downloadCache)
                .setCacheWriteDataSinkFactory(null)
                .setUpstreamDataSourceFactory(
                    CacheDataSource
                        .Factory()
                        .setCache(caches.playerCache)
                        .setUpstreamDataSourceFactory(
                            DefaultDataSource.Factory(this, OkHttpDataSource.Factory(okHttp)),
                        ),
                ).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val resolvingFactory =
            ResolvingDataSource.Factory(upstreamFactory) { spec ->
                val mediaId = spec.key ?: spec.uri.host ?: throw IOException("Missing mediaId")
                val cachedOffline = caches.downloadCache.isCached(mediaId, spec.position, 1L)
                if (cachedOffline) {
                    return@Factory spec.buildUpon().setKey(mediaId).build()
                }
                val resolved =
                    runBlocking(Dispatchers.IO) {
                        repository.resolveAudioStream(mediaId).getOrThrow()
                    }
                spec
                    .buildUpon()
                    .setKey(mediaId)
                    .setUri(Uri.parse(resolved.url))
                    .build()
            }

        val loadControl =
            DefaultLoadControl
                .Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 15_000,
                    /* maxBufferMs = */ 45_000,
                    /* bufferForPlaybackMs = */ 1_500,
                    /* bufferForPlaybackAfterRebufferMs = */ 3_000,
                ).build()

        player =
            ExoPlayer
                .Builder(this)
                .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
                .setLoadControl(loadControl)
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    /* handleAudioFocus = */ true,
                ).setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build()

        val sessionActivity =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        mediaSession =
            MediaSession
                .Builder(this, player)
                .setSessionActivity(sessionActivity)
                .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val current = mediaSession?.player
        if (current == null || !current.playWhenReady || current.mediaItemCount == 0 || current.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}

fun buildWearMediaItem(
    videoId: String,
    title: String,
    artist: String,
    album: String = "",
    artworkUrl: String = "",
): MediaItem =
    MediaItem
        .Builder()
        .setMediaId(videoId)
        .setCustomCacheKey(videoId)
        .setUri(Uri.parse("wear://$videoId"))
        .setMediaMetadata(
            androidx.media3.common.MediaMetadata
                .Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(artworkUrl.takeIf { it.isNotBlank() }?.let(Uri::parse))
                .build(),
        ).build()
