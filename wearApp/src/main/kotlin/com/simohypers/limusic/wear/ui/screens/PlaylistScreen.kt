package com.simohypers.limusic.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.simohypers.limusic.wear.data.db.WearDownloadState
import com.simohypers.limusic.wear.data.db.WearSongEntity
import com.simohypers.limusic.wear.ui.theme.WearColors
import com.simohypers.limusic.wear.ui.theme.WearIcons

@Composable
fun PlaylistScreen(
    title: String,
    songs: List<WearSongEntity>,
    isOfflineEnabled: Boolean,
    isLoading: Boolean,
    canToggleOffline: Boolean,
    onPlayAll: (startIndex: Int, shuffle: Boolean) -> Unit,
    onToggleOffline: () -> Unit,
    onRefresh: () -> Unit,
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
                        text = title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledIconButton(
                        onClick = { if (songs.isNotEmpty()) onPlayAll(0, false) },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = WearColors.Accent),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(WearIcons.Play, contentDescription = "Reproducir")
                    }
                    FilledIconButton(
                        onClick = { if (songs.isNotEmpty()) onPlayAll(0, true) },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = WearColors.SurfaceHigh),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(WearIcons.Shuffle, contentDescription = "Aleatorio")
                    }
                    if (canToggleOffline) {
                        FilledIconButton(
                            onClick = onToggleOffline,
                            colors =
                                IconButtonDefaults.filledIconButtonColors(
                                    containerColor =
                                        if (isOfflineEnabled) WearColors.OfflineGreen else WearColors.SurfaceHigh,
                                ),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = if (isOfflineEnabled) WearIcons.Check else WearIcons.Download,
                                contentDescription = if (isOfflineEnabled) "Quitar offline" else "Descargar",
                            )
                        }
                    } else {
                        FilledIconButton(
                            onClick = onRefresh,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = WearColors.SurfaceHigh),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(WearIcons.Sync, contentDescription = "Actualizar")
                        }
                    }
                }
            }

            if (isLoading && songs.isEmpty()) {
                item {
                    Text(
                        text = "Cargando canciones…",
                        color = WearColors.OnSurfaceMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (songs.isEmpty()) {
                item {
                    Text(
                        text = "No hay canciones aquí todavía.",
                        color = WearColors.OnSurfaceMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                itemsIndexed(songs, key = { _, song -> song.videoId }) { index, song ->
                    val downloaded = song.downloadState == WearDownloadState.DOWNLOADED
                    val downloading = song.downloadState == WearDownloadState.DOWNLOADING
                    val queued = song.downloadState == WearDownloadState.QUEUED
                    WearRowButton(
                        label = song.title,
                        secondary =
                            when {
                                downloaded -> "Offline · ${song.artist}"
                                downloading -> "Descargando · ${song.artist}"
                                queued -> "En cola · ${song.artist}"
                                else -> song.artist
                            },
                        icon =
                            when {
                                downloaded -> WearIcons.Check
                                downloading -> WearIcons.Download
                                queued -> WearIcons.Sync
                                else -> WearIcons.MusicNote
                            },
                        iconTint = if (downloaded) WearColors.OfflineGreen else WearColors.OnBackground,
                        onClick = { onPlayAll(index, false) },
                    )
                }
            }
        }
    }
}
