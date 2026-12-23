package com.simohypers.limusic.wear.auth

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.simohypers.limusic.wear.WearApplication
import com.simohypers.limusic.wear.protocol.WearProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Receives YouTube Music session updates pushed from :androidApp over Wearable Data Layer,
 * even while the watch UI is closed.
 */
class WearAuthListenerService : WearableListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val container = (applicationContext as WearApplication).container
        dataEvents.forEach { event ->
            if (event.type != DataEvent.TYPE_CHANGED) return@forEach
            val uri = event.dataItem.uri
            if (uri.path != WearProtocol.PATH_AUTH_SESSION) return@forEach

            val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
            val json = dataMap.getString(WearProtocol.KEY_PAYLOAD_JSON) ?: return@forEach
            val payload = WearProtocol.decode(json) ?: return@forEach
            if (!payload.isSignedIn) return@forEach

            scope.launch {
                container.preferences.saveAuthPayload(payload)
                container.libraryRepository.applySessionFromPreferences()
                sendAckToPhone()
                container.libraryRepository.syncLibrary()
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == WearProtocol.PATH_AUTH_LOGOUT) {
            val container = (applicationContext as WearApplication).container
            scope.launch {
                container.libraryRepository.logout()
            }
        }
    }

    private suspend fun sendAckToPhone() {
        runCatching {
            val nodes = Wearable.getNodeClient(applicationContext).connectedNodes.await()
            nodes.forEach { node ->
                Wearable
                    .getMessageClient(applicationContext)
                    .sendMessage(node.id, WearProtocol.PATH_AUTH_ACK, ByteArray(0))
                    .await()
            }
        }
    }
}
