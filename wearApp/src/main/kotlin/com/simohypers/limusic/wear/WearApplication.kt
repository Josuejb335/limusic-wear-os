package com.simohypers.limusic.wear

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.request.CachePolicy
import okio.Path.Companion.toOkioPath
import com.simohypers.limusic.wear.sync.WearSyncWorker

class WearApplication :
    Application(),
    SingletonImageLoader.Factory {
    val container: WearContainer by lazy { WearContainer(this) }

    override fun onCreate() {
        super.onCreate()
        WearSyncWorker.schedule(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .diskCachePolicy(CachePolicy.ENABLED)
            .diskCache(
                DiskCache
                    .Builder()
                    .directory(cacheDir.resolve("wear_images").toOkioPath())
                    // Small 24 MB cover cache sized for a watch screen.
                    .maxSizeBytes(24L * 1024L * 1024L)
                    .build(),
            ).build()
}
