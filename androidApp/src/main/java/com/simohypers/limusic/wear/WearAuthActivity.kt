package com.simohypers.limusic.wear

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.simohypers.limusic.MainActivity
import com.simohypers.limusic.domain.manager.DataStoreManager
import com.simohypers.limusic.domain.repository.AccountRepository
import com.simohypers.limusic.wear.protocol.WearAuthPayload
import com.simohypers.limusic.wear.protocol.WearProtocol
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Lightweight confirmation dialog invoked when the paired Wear OS watch requests authentication
 * via `limusic://wear-auth` or Wearable MessageClient.
 */
class WearAuthActivity : AppCompatActivity() {
    private val dataStoreManager: DataStoreManager by inject()
    private val accountRepository: AccountRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val cookie = dataStoreManager.cookie.first()
            val pageId = dataStoreManager.pageId.first()
            val authUser = dataStoreManager.authUser.first()
            val dataSyncId = dataStoreManager.dataSyncId.first()
            val visitorData = dataStoreManager.visitorData.first()
            val activeAccount = accountRepository.getUsedGoogleAccount().firstOrNull()

            val payload =
                WearAuthPayload(
                    cookie = cookie,
                    pageId = pageId,
                    authUser = authUser.toString(),
                    dataSyncId = dataSyncId,
                    visitorData = visitorData,
                    email = activeAccount?.email.orEmpty(),
                    name = activeAccount?.name.orEmpty(),
                    avatarUrl = activeAccount?.thumbnailUrl.orEmpty(),
                    updatedAtMs = System.currentTimeMillis(),
                )

            if (!payload.isSignedIn) {
                AlertDialog
                    .Builder(this@WearAuthActivity)
                    .setTitle("Conectar reloj Wear OS")
                    .setMessage("Primero inicia sesión en YouTube Music en Limusic y vuelve a intentarlo desde tu reloj.")
                    .setPositiveButton("Abrir Limusic") { _, _ ->
                        startActivity(Intent(this@WearAuthActivity, MainActivity::class.java))
                        finish()
                    }.setNegativeButton("Cancelar") { _, _ -> finish() }
                    .setOnCancelListener { finish() }
                    .show()
                return@launch
            }

            val accountLabel = payload.email.ifBlank { payload.name.ifBlank { "tu cuenta de YouTube Music" } }
            AlertDialog
                .Builder(this@WearAuthActivity)
                .setTitle("Conectar reloj Wear OS")
                .setMessage("¿Enviar tu sesión ($accountLabel) a tu reloj? La transferencia es local por Bluetooth/Wi-Fi.")
                .setPositiveButton("Conectar") { _, _ ->
                    sendPayloadToWatch(payload)
                }.setNegativeButton("Cancelar") { _, _ -> finish() }
                .setOnCancelListener { finish() }
                .show()
        }
    }

    private fun sendPayloadToWatch(payload: WearAuthPayload) {
        val request =
            PutDataMapRequest
                .create(WearProtocol.PATH_AUTH_SESSION)
                .apply {
                    dataMap.putString(WearProtocol.KEY_PAYLOAD_JSON, WearProtocol.encode(payload))
                    dataMap.putLong(WearProtocol.KEY_UPDATED_AT_MS, payload.updatedAtMs)
                }.asPutDataRequest()
                .setUrgent()

        Wearable
            .getDataClient(this)
            .putDataItem(request)
            .addOnSuccessListener {
                Toast.makeText(this, "Sesión enviada al reloj", Toast.LENGTH_SHORT).show()
                finish()
            }.addOnFailureListener { err ->
                Toast.makeText(this, "Error al enviar: ${err.message}", Toast.LENGTH_LONG).show()
                finish()
            }
    }
}
