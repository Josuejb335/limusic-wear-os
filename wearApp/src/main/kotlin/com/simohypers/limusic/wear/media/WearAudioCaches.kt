package com.simohypers.limusic.wear.media

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * Lightweight audio-only caches for Wear OS:
 * - downloadCache: explicit user offline downloads (no eviction)
 * - playerCache: small 48 MB LRU cache for streaming replays
 */
@OptIn(UnstableApi::class)
class WearAudioCaches(context: Context) {
    private val appContext = context.applicationContext
    val databaseProvider: DatabaseProvider = StandaloneDatabaseProvider(appContext)

    val downloadCache: SimpleCache =
        SimpleCache(
            File(appContext.filesDir, "wear_downloads"),
            NoOpCacheEvictor(),
            databaseProvider,
        )

    val playerCache: SimpleCache =
        SimpleCache(
            File(appContext.cacheDir, "wear_player_cache"),
            LeastRecentlyUsedCacheEvictor(MAX_PLAYER_CACHE_BYTES),
            databaseProvider,
        )

    fun downloadBytes(): Long = directorySize(File(appContext.filesDir, "wear_downloads"))

    fun playerCacheBytes(): Long = directorySize(File(appContext.cacheDir, "wear_player_cache"))

    fun clearPlayerCache() {
        playerCache.keys.toList().forEach { key ->
            runCatching { playerCache.removeResource(key) }
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    companion object {
        const val MAX_PLAYER_CACHE_BYTES = 48L * 1024L * 1024L
    }
}
