package com.simohypers.limusic.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.simohypers.limusic.wear.data.db.WearPlaylistEntity
import com.simohypers.limusic.wear.data.prefs.WearSession
import com.simohypers.limusic.wear.media.WearDownloadQueueState
import com.simohypers.limusic.wear.media.WearPlayerUiState
import com.simohypers.limusic.wear.ui.theme.WearColors
import com.simohypers.limusic.wear.ui.theme.WearIcons

@Composable
fun LibraryScreen(
    session: WearSession,
    playlists: List<WearPlaylistEntity>,
    downloadedCount: Int,
    likedCount: Int,
    isSyncing: Boolean,
    playerState: WearPlayerUiState,
    downloadState: WearDownloadQueueState,
    onOpenNowPlaying: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDownloadsPlaylist: () -> Unit,
    onOpenLikedPlaylist: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenQueueAndDownloads: () -> Unit,
    onOpenAccountSettings: () -> Unit,
    onConnectPhone: () -> Unit,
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
                ListHeader {
                    Text(
                        text = if (isSyncing) "Sincronizando…" else "Limusic",
                        color = WearColors.OnBackground,
                    )
                }
            }

            if (!playerState.currentMediaId.isNullOrBlank()) {
                item {
                    WearRowButton(
                        label = playerState.title.ifBlank { "Reproduciendo" },
                        secondary = if (playerState.isPlaying) "Reproduciendo ahora" else "En pausa",
                        icon = if (playerState.isPlaying) WearIcons.Pause else WearIcons.Play,
                        containerColor = WearColors.AccentSoft,
                        iconTint = WearColors.Accent,
                        onClick = onOpenNowPlaying,
                    )
                }
            }

            if (!session.isSignedIn) {
                item {
                    WearRowButton(
                        label = "Conectar teléfono",
                        secondary = "Abrir en el móvil",
                        icon = WearIcons.PhoneLink,
                        containerColor = WearColors.Accent,
                        iconTint = WearColors.OnBackground,
                        secondaryTint = WearColors.OnBackground.copy(alpha = 0.85f),
                        onClick = onConnectPhone,
                    )
                }
            }

            item {
                WearRowButton(
                    label = "Buscar",
                    secondary = "Canciones en YouTube Music",
                    icon = WearIcons.Search,
                    iconTint = WearColors.OnBackground,
                    onClick = onOpenSearch,
                )
            }

            item {
                WearRowButton(
                    label = "Descargadas",
                    secondary = "$downloadedCount canciones offline",
                    icon = WearIcons.Download,
                    iconTint = WearColors.OfflineGreen,
                    onClick = onOpenDownloadsPlaylist,
                )
            }

            item {
                WearRowButton(
                    label = "Me gusta",
                    secondary = "$likedCount canciones",
                    icon = WearIcons.Heart,
                    iconTint = WearColors.Accent,
                    onClick = onOpenLikedPlaylist,
                )
            }

            if (downloadState.activeCount > 0) {
                item {
                    WearRowButton(
                        label = "Descargas (${downloadState.activeCount})",
                        secondary =
                            if (downloadState.waitingForWifi) {
                                "Esperando Wi-Fi"
                            } else {
                                "${downloadState.progressPercent.toInt()}%"
                            },
                        icon = WearIcons.Sync,
                        iconTint = WearColors.OfflineGreen,
                        onClick = onOpenQueueAndDownloads,
                    )
                }
            }

            val customPlaylists = playlists.filterNot { it.id == "LM" }
            if (customPlaylists.isNotEmpty()) {
                item {
                    ListHeader {
                        Text(text = "Playlists", color = WearColors.OnSurfaceMuted)
                    }
                }
                items(customPlaylists, key = { it.id }) { playlist ->
                    val status =
                        buildString {
                            if (playlist.trackCount > 0) append("${playlist.trackCount} canciones")
                            if (playlist.isOfflineEnabled) {
                                if (isNotEmpty()) append(" · ")
                                append("Offline")
                            }
                        }.ifBlank { playlist.author.ifBlank { "Playlist" } }
                    WearRowButton(
                        label = playlist.title,
                        secondary = status,
                        icon = if (playlist.isOfflineEnabled) WearIcons.Check else WearIcons.MusicNote,
                        iconTint = if (playlist.isOfflineEnabled) WearColors.OfflineGreen else WearColors.OnBackground,
                        onClick = { onOpenPlaylist(playlist.id) },
                    )
                }
            }

            item {
                WearRowButton(
                    label = "Cola y descargas",
                    secondary = "${playerState.queue.size} en cola",
                    icon = WearIcons.Queue,
                    onClick = onOpenQueueAndDownloads,
                )
            }

            item {
                WearRowButton(
                    label = "Cuenta y ajustes",
                    secondary = session.email.ifBlank { if (session.isSignedIn) "Conectado" else "Sin cuenta" },
                    icon = WearIcons.Settings,
                    onClick = onOpenAccountSettings,
                )
            }
        }
    }
}

@Composable
internal fun WearRowButton(
    label: String,
    secondary: String? = null,
    icon: ImageVector,
    containerColor: androidx.compose.ui.graphics.Color = WearColors.Surface,
    iconTint: androidx.compose.ui.graphics.Color = WearColors.OnBackground,
    secondaryTint: androidx.compose.ui.graphics.Color = WearColors.OnSurfaceMuted,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor),
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        },
        secondaryLabel =
            secondary?.let {
                {
                    Text(
                        text = it,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = secondaryTint,
                    )
                }
            },
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = WearColors.OnBackground,
            )
        },
    )
}
