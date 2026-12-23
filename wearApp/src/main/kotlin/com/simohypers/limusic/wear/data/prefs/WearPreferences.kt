package com.simohypers.limusic.wear.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.simohypers.limusic.wear.protocol.WearAuthPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.wearDataStore: DataStore<Preferences> by preferencesDataStore(name = "limusic_wear_prefs")

data class WearSession(
    val cookie: String = "",
    val pageId: String = "",
    val authUser: String = "0",
    val dataSyncId: String = "",
    val email: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val updatedAtMs: Long = 0L,
) {
    val isSignedIn: Boolean
        get() = cookie.isNotBlank() && ("SAPISID=" in cookie || "__Secure-3PAPISID=" in cookie || "__Secure-1PAPISID=" in cookie)
}

data class WearSettings(
    val wifiOnlyDownloads: Boolean = true,
    val lowAudioQuality: Boolean = true,
    val lastSyncMs: Long = 0L,
    val visitorData: String = "",
)

class WearPreferences(private val context: Context) {
    val sessionFlow: Flow<WearSession> =
        context.wearDataStore.data.map { prefs ->
            WearSession(
                cookie = prefs[KEY_COOKIE].orEmpty(),
                pageId = prefs[KEY_PAGE_ID].orEmpty(),
                authUser = prefs[KEY_AUTH_USER] ?: "0",
                dataSyncId = prefs[KEY_DATA_SYNC_ID].orEmpty(),
                email = prefs[KEY_EMAIL].orEmpty(),
                name = prefs[KEY_NAME].orEmpty(),
                avatarUrl = prefs[KEY_AVATAR_URL].orEmpty(),
                updatedAtMs = prefs[KEY_SESSION_UPDATED_AT] ?: 0L,
            )
        }

    val settingsFlow: Flow<WearSettings> =
        context.wearDataStore.data.map { prefs ->
            WearSettings(
                wifiOnlyDownloads = prefs[KEY_WIFI_ONLY] ?: true,
                lowAudioQuality = prefs[KEY_LOW_QUALITY] ?: true,
                lastSyncMs = prefs[KEY_LAST_SYNC_MS] ?: 0L,
                visitorData = prefs[KEY_VISITOR_DATA].orEmpty(),
            )
        }

    suspend fun getSession(): WearSession = sessionFlow.first()

    suspend fun getSettings(): WearSettings = settingsFlow.first()

    suspend fun saveAuthPayload(payload: WearAuthPayload) {
        context.wearDataStore.edit { prefs ->
            prefs[KEY_COOKIE] = payload.cookie
            prefs[KEY_PAGE_ID] = payload.pageId
            prefs[KEY_AUTH_USER] = payload.authUser.ifBlank { "0" }
            prefs[KEY_DATA_SYNC_ID] = payload.dataSyncId
            prefs[KEY_EMAIL] = payload.email
            prefs[KEY_NAME] = payload.name
            prefs[KEY_AVATAR_URL] = payload.avatarUrl
            prefs[KEY_SESSION_UPDATED_AT] = payload.updatedAtMs
            if (payload.visitorData.isNotBlank()) {
                prefs[KEY_VISITOR_DATA] = payload.visitorData
            }
        }
    }

    suspend fun clearSession() {
        context.wearDataStore.edit { prefs ->
            prefs.remove(KEY_COOKIE)
            prefs.remove(KEY_PAGE_ID)
            prefs.remove(KEY_AUTH_USER)
            prefs.remove(KEY_DATA_SYNC_ID)
            prefs.remove(KEY_EMAIL)
            prefs.remove(KEY_NAME)
            prefs.remove(KEY_AVATAR_URL)
            prefs.remove(KEY_SESSION_UPDATED_AT)
        }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.wearDataStore.edit { it[KEY_WIFI_ONLY] = enabled }
    }

    suspend fun setLowAudioQuality(enabled: Boolean) {
        context.wearDataStore.edit { it[KEY_LOW_QUALITY] = enabled }
    }

    suspend fun setLastSyncMs(ms: Long) {
        context.wearDataStore.edit { it[KEY_LAST_SYNC_MS] = ms }
    }

    suspend fun setVisitorData(value: String) {
        context.wearDataStore.edit { it[KEY_VISITOR_DATA] = value }
    }

    private companion object {
        val KEY_COOKIE = stringPreferencesKey("auth_cookie")
        val KEY_PAGE_ID = stringPreferencesKey("auth_page_id")
        val KEY_AUTH_USER = stringPreferencesKey("auth_user")
        val KEY_DATA_SYNC_ID = stringPreferencesKey("auth_data_sync_id")
        val KEY_EMAIL = stringPreferencesKey("auth_email")
        val KEY_NAME = stringPreferencesKey("auth_name")
        val KEY_AVATAR_URL = stringPreferencesKey("auth_avatar_url")
        val KEY_SESSION_UPDATED_AT = longPreferencesKey("auth_updated_at_ms")
        val KEY_WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val KEY_LOW_QUALITY = booleanPreferencesKey("low_audio_quality")
        val KEY_LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
        val KEY_VISITOR_DATA = stringPreferencesKey("visitor_data")
    }
}
