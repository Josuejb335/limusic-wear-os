package com.simohypers.limusic.wear

import android.content.Intent
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.simohypers.limusic.wear.protocol.WearProtocol

/**
 * Receives auth request pings from :wearApp and opens [WearAuthActivity] for 1-tap confirmation.
 */
class WearAuthPhoneListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        when (messageEvent.path) {
            WearProtocol.PATH_AUTH_REQUEST -> {
                val intent =
                    Intent(this, WearAuthActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                startActivity(intent)
            }
        }
    }
}
