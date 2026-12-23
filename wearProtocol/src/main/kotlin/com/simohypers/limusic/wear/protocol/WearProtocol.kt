package com.simohypers.limusic.wear.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Shared Wearable Data Layer contract between the phone app (:androidApp) and watch app (:wearApp).
 */
object WearProtocol {
    /** Deep link URI opened on the phone by RemoteActivityHelper from the watch. */
    const val PHONE_AUTH_DEEP_LINK = "limusic://wear-auth"

    /** Capability advertised by :androidApp so the watch can discover the paired phone. */
    const val CAPABILITY_PHONE_AUTH = "limusic_phone_auth"

    /** Capability advertised by :wearApp so the phone can discover paired watches. */
    const val CAPABILITY_WATCH_APP = "limusic_watch_app"

    /** Message path sent watch -> phone asking to open auth handoff. */
    const val PATH_AUTH_REQUEST = "/limusic/auth/request"

    /** DataItem path sent phone -> watch carrying serialized [WearAuthPayload]. */
    const val PATH_AUTH_SESSION = "/limusic/auth/session"

    /** Message path sent watch -> phone confirming session receipt. */
    const val PATH_AUTH_ACK = "/limusic/auth/ack"

    /** Message path sent phone -> watch or watch -> phone to clear watch session. */
    const val PATH_AUTH_LOGOUT = "/limusic/auth/logout"

    /** DataMap key storing the JSON-encoded [WearAuthPayload]. */
    const val KEY_PAYLOAD_JSON = "payload_json"

    /** DataMap key storing a monotonic timestamp so DataClient always delivers updates. */
    const val KEY_UPDATED_AT_MS = "updated_at_ms"

    val json: Json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

    fun encode(payload: WearAuthPayload): String = json.encodeToString(payload)

    fun decode(raw: String): WearAuthPayload? = runCatching { json.decodeFromString<WearAuthPayload>(raw) }.getOrNull()
}

/**
 * YouTube Music session snapshot transferred locally over Wearable Data Layer (no external server).
 */
@Serializable
data class WearAuthPayload(
    val cookie: String,
    val pageId: String = "",
    val authUser: String = "0",
    val dataSyncId: String = "",
    val visitorData: String = "",
    val email: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val updatedAtMs: Long = 0L,
) {
    val isSignedIn: Boolean
        get() = cookie.isNotBlank() && ("SAPISID=" in cookie || "__Secure-3PAPISID=" in cookie || "__Secure-1PAPISID=" in cookie)
}
