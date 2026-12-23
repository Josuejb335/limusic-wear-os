package com.simohypers.limusic.wear.ui.screens

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.Text
import coil3.compose.AsyncImage
import com.simohypers.limusic.wear.media.WearAudioOutputHelper
import com.simohypers.limusic.wear.media.WearPlayerUiState
import com.simohypers.limusic.wear.ui.theme.WearColors
import com.simohypers.limusic.wear.ui.theme.WearIcons

@Composable
fun NowPlayingScreen(
    state: WearPlayerUiState,
    isLiked: Boolean,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val context = LocalContext.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val focusRequester = remember { FocusRequester() }
    val progress =
        if (state.durationMs > 0L) {
            (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(WearColors.Background)
                .focusRequester(focusRequester)
                .focusable()
                .onRotaryScrollEvent { event ->
                    val direction =
                        if (event.verticalScrollPixels > 0f) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                    audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
                    true
                },
        contentAlignment = Alignment.Center,
    ) {
        if (state.artworkUrl.isNotBlank()) {
            AsyncImage(
                model = state.artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.18f),
            )
        }

        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxSize().padding(3.dp),
            strokeWidth = 3.dp,
            colors =
                ProgressIndicatorDefaults.colors(
                    indicatorColor = WearColors.Accent,
                    trackColor = WearColors.SurfaceHigh.copy(alpha = 0.55f),
                ),
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = state.title.ifBlank { "Sin reproducción" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = WearColors.OnBackground,
                    modifier = Modifier.fillMaxWidth().basicMarquee(),
                )
                Text(
                    text = state.artist.ifBlank { "Elige una canción" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = WearColors.OnSurfaceMuted,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = WearIcons.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = WearColors.OnBackground,
                        modifier = Modifier.size(26.dp),
                    )
                }

                FilledIconButton(
                    onClick = onTogglePlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = WearColors.Accent),
                    modifier = Modifier.size(56.dp).clip(CircleShape),
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) WearIcons.Pause else WearIcons.Play,
                        contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                        tint = WearColors.OnBackground,
                        modifier = Modifier.size(30.dp),
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = WearIcons.SkipNext,
                        contentDescription = "Siguiente",
                        tint = WearColors.OnBackground,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                IconButton(onClick = onToggleLike, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (isLiked) WearIcons.Heart else WearIcons.HeartOutline,
                        contentDescription = "Me gusta",
                        tint = if (isLiked) WearColors.Accent else WearColors.OnSurfaceMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onOpenQueue, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = WearIcons.Queue,
                        contentDescription = "Cola",
                        tint = WearColors.OnSurfaceMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { WearAudioOutputHelper.openBluetoothSettings(context) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = WearIcons.Headphones,
                        contentDescription = "Salida Bluetooth",
                        tint =
                            if (WearAudioOutputHelper.hasBluetoothAudioOutput(context)) {
                                WearColors.OfflineGreen
                            } else {
                                WearColors.OnSurfaceMuted
                            },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
