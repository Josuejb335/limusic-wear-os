package com.simohypers.limusic.wear

import android.content.Context
import com.simohypers.limusic.wear.auth.WearAuthBridge
import com.simohypers.limusic.wear.data.db.WearDatabase
import com.simohypers.limusic.wear.data.prefs.WearPreferences
import com.simohypers.limusic.wear.data.repository.WearLibraryRepository
import com.simohypers.limusic.wear.media.WearAudioCaches
import com.simohypers.limusic.wear.media.WearDownloadManager
import com.simohypers.limusic.wear.media.WearPlaybackController

class WearContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: WearDatabase by lazy { WearDatabase.get(appContext) }
    val preferences: WearPreferences by lazy { WearPreferences(appContext) }
    val caches: WearAudioCaches by lazy { WearAudioCaches(appContext) }
    val libraryRepository: WearLibraryRepository by lazy { WearLibraryRepository(database.wearDao(), preferences) }
    val downloadManager: WearDownloadManager by lazy { WearDownloadManager(appContext, caches, libraryRepository) }
    val playbackController: WearPlaybackController by lazy { WearPlaybackController(appContext) }
    val authBridge: WearAuthBridge by lazy { WearAuthBridge(appContext) }
}
