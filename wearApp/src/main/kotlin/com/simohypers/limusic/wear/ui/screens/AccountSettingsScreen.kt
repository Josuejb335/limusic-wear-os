package com.simohypers.limusic.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.simohypers.limusic.wear.data.prefs.WearSession
import com.simohypers.limusic.wear.data.prefs.WearSettings
import com.simohypers.limusic.wear.ui.theme.WearColors
import com.simohypers.limusic.wear.ui.theme.WearIcons

@Composable
fun AccountSettingsScreen(
    session: WearSession,
    settings: WearSettings,
    statusMessage: String?,
    downloadsSizeMb: Float,
    cacheSizeMb: Float,
    isSyncing: Boolean,
    onConnectPhone: () -> Unit,
    onSyncNow: () -> Unit,
    onBackToLibrary: () -> Unit,
    onToggleWifiOnly: () -> Unit,
    onToggleLowQuality: () -> Unit,
    onClearCache: () -> Unit,
    onDeleteAllDownloads: () -> Unit,
    onLogout: () -> Unit,
) {
    val listState = rememberScalingLazyListState()

    ScreenScaffold(
        scrollState = listState,
        modifier = Modifier.fillMaxSize().background(WearColors.Background),
    ) {
        ScalingLazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 28.dp),
            modifier = Modifier.fillMaxSize().background(WearColors.Background),
        ) {
            item {
                ListHeader { Text("Cuenta y ajustes") }
            }

            if (!statusMessage.isNullOrBlank()) {
                item {
                    Text(
                        text = statusMessage,
                        color = WearColors.Accent,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                WearRowButton(
                    label = if (session.isSignedIn) "Cambiar / reconectar" else "Conectar teléfono",
                    secondary = session.email.ifBlank { session.name.ifBlank { "Abre Limusic en el móvil" } },
                    icon = WearIcons.PhoneLink,
                    containerColor = if (session.isSignedIn) WearColors.Surface else WearColors.Accent,
                    secondaryTint =
                        if (session.isSignedIn) {
                            WearColors.OnSurfaceMuted
                        } else {
                            WearColors.OnBackground.copy(alpha = 0.85f)
                        },
                    onClick = onConnectPhone,
                )
            }

            if (session.isSignedIn) {
                item {
                    WearRowButton(
                        label = "Ver biblioteca",
                        secondary = "Playlists y Me gusta",
                        icon = WearIcons.MusicNote,
                        containerColor = WearColors.AccentSoft,
                        iconTint = WearColors.Accent,
                        onClick = onBackToLibrary,
                    )
                }
                item {
                    WearRowButton(
                        label = if (isSyncing) "Sincronizando…" else "Sincronizar ahora",
                        secondary = "Actualizar playlists",
                        icon = WearIcons.Sync,
                        onClick = onSyncNow,
                    )
                }
            }

            item {
                WearRowButton(
                    label = "Solo Wi-Fi",
                    secondary = if (settings.wifiOnlyDownloads) "Activo (ahorra datos)" else "Desactivado",
                    icon = if (settings.wifiOnlyDownloads) WearIcons.Check else WearIcons.Download,
                    iconTint = if (settings.wifiOnlyDownloads) WearColors.OfflineGreen else WearColors.OnSurfaceMuted,
                    onClick = onToggleWifiOnly,
                )
            }

            item {
                WearRowButton(
                    label = "Calidad de audio",
                    secondary = if (settings.lowAudioQuality) "Baja (~64 kbps, ahorro)" else "Estándar (~128 kbps)",
                    icon = WearIcons.MusicNote,
                    onClick = onToggleLowQuality,
                )
            }

            item {
                WearRowButton(
                    label = "Limpiar caché",
                    secondary = "${"%.1f".format(cacheSizeMb)} MB usados",
                    icon = WearIcons.Trash,
                    onClick = onClearCache,
                )
            }

            item {
                WearRowButton(
                    label = "Borrar descargas",
                    secondary = "${"%.1f".format(downloadsSizeMb)} MB offline",
                    icon = WearIcons.Trash,
                    iconTint = WearColors.Error,
                    onClick = onDeleteAllDownloads,
                )
            }

            if (session.isSignedIn) {
                item {
                    WearRowButton(
                        label = "Cerrar sesión",
                        secondary = "Conserva solo offline",
                        icon = WearIcons.Trash,
                        iconTint = WearColors.Error,
                        onClick = onLogout,
                    )
                }
            }
        }
    }
}
