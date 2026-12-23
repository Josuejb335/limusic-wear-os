package com.simohypers.limusic.wear.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import com.simohypers.limusic.wear.protocol.WearProtocol
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.tasks.await
import java.util.concurrent.Executors

sealed interface PhoneAuthRequestResult {
    data object OpenedOnPhone : PhoneAuthRequestResult
    data object NoPhoneConnected : PhoneAuthRequestResult
    data class Failed(val message: String) : PhoneAuthRequestResult
}

/**
 * Opens the phone's auth handoff screen via RemoteActivityHelper (Spotify-style UX) and notifies
 * :androidApp over Wearable MessageClient.
 */
class WearAuthBridge(private val context: Context) {
    private val remoteActivityHelper by lazy {
        RemoteActivityHelper(context, Executors.newSingleThreadExecutor())
    }

    suspend fun requestPhoneAuth(): PhoneAuthRequestResult {
        return try {
            val phoneNodes =
                runCatching {
                    Wearable
                        .getCapabilityClient(context)
                        .getCapability(WearProtocol.CAPABILITY_PHONE_AUTH, CapabilityClient.FILTER_REACHABLE)
                        .await()
                        .nodes
                }.getOrDefault(emptySet())

            val fallbackNodes =
                if (phoneNodes.isEmpty()) {
                    runCatching { Wearable.getNodeClient(context).connectedNodes.await() }.getOrDefault(emptyList())
                } else {
                    phoneNodes.toList()
                }

            // No paired phone reachable (e.g. standalone emulator or Bluetooth off):
            // avoid calling RemoteActivityHelper, which throws an unlocalized English error.
            if (fallbackNodes.isEmpty()) {
                return PhoneAuthRequestResult.NoPhoneConnected
            }

            // Send wake-up message to reachable phone node(s).
            fallbackNodes.forEach { node ->
                runCatching {
                    Wearable
                        .getMessageClient(context)
                        .sendMessage(node.id, WearProtocol.PATH_AUTH_REQUEST, ByteArray(0))
                        .await()
                }
            }

            // Open limusic://wear-auth directly on the paired phone.
            val intent =
                Intent(Intent.ACTION_VIEW)
                    .addCategory(Intent.CATEGORY_BROWSABLE)
                    .setData(Uri.parse(WearProtocol.PHONE_AUTH_DEEP_LINK))
            remoteActivityHelper.startRemoteActivity(intent).await()
            PhoneAuthRequestResult.OpenedOnPhone
        } catch (e: Exception) {
            PhoneAuthRequestResult.Failed(e.message ?: "No se pudo abrir en el teléfono")
        }
    }

    suspend fun sendLogoutToPhone() {
        runCatching {
            val nodes = Wearable.getNodeClient(context).connectedNodes.await()
            nodes.forEach { node ->
                Wearable
                    .getMessageClient(context)
                    .sendMessage(node.id, WearProtocol.PATH_AUTH_LOGOUT, ByteArray(0))
                    .await()
            }
        }
    }
}
