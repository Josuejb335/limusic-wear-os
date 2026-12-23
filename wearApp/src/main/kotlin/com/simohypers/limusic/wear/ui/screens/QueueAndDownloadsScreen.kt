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
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.simohypers.limusic.wear.media.WearDownloadQueueState
import com.simohypers.limusic.wear.media.WearPlayerUiState
import com.simohypers.limusic.wear.ui.theme.WearColors
import com.simohypers.limusic.wear.ui.theme.WearIcons

@Composable
fun QueueAndDownloadsScreen(
    playerState: WearPlayerUiState,
    downloadState: WearDownloadQueueState,
    onSkipToIndex: (Int) -> Unit,
    onTogglePauseDownloads: () -> Unit,
    onRemoveDownload: (String) -> Unit,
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
                ListHeader { Text("Descargas") }
            }

            if (downloadState.currentItems.isEmpty()) {
                item {
                    Text(
                        text = "Sin descargas activas",
                        color = WearColors.OnSurfaceMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                item {
                    WearRowButton(
                        label = if (downloadState.paused) "Reanudar descargas" else "Pausar descargas",
                        secondary =
                            if (downloadState.waitingForWifi) {
                                "Esperando Wi-Fi"
                            } else {
                                "${downloadState.activeCount} pendientes"
                            },
                        icon = if (downloadState.paused) WearIcons.Play else WearIcons.Pause,
                        onClick = onTogglePauseDownloads,
                    )
                }
                items(downloadState.currentItems, key = { "dl_${it.videoId}" }) { item ->
                    WearRowButton(
                        label = item.title.ifBlank { item.videoId },
                        secondary = "${item.percent.toInt()}% · Toca para quitar",
                        icon = WearIcons.Trash,
                        iconTint = WearColors.Error,
                        onClick = { onRemoveDownload(item.videoId) },
                    )
                }
            }

            item {
                ListHeader { Text("Cola actual") }
            }

            if (playerState.queue.isEmpty()) {
                item {
                    Text(
                        text = "La cola está vacía",
                        color = WearColors.OnSurfaceMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                items(playerState.queue, key = { "q_${it.index}_${it.mediaId}" }) { entry ->
                    val current = entry.mediaId == playerState.currentMediaId
                    WearRowButton(
                        label = entry.title.ifBlank { entry.mediaId },
                        secondary = entry.artist.ifBlank { null },
                        icon = if (current) WearIcons.Play else WearIcons.MusicNote,
                        containerColor = if (current) WearColors.AccentSoft else WearColors.Surface,
                        iconTint = if (current) WearColors.Accent else WearColors.OnBackground,
                        onClick = { onSkipToIndex(entry.index) },
                    )
                }
            }
        }
    }
}
