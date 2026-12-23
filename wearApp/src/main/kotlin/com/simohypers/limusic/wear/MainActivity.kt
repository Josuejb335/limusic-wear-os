package com.simohypers.limusic.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.simohypers.limusic.wear.ui.WearApp

class MainActivity : ComponentActivity() {
    private val container by lazy { (application as WearApplication).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container.playbackController.connect()
        setContent {
            WearApp(container = container)
        }
    }

    override fun onDestroy() {
        container.playbackController.disconnect()
        super.onDestroy()
    }
}
