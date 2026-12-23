package com.simohypers.limusic.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.simohypers.limusic.wear.data.db.WearSongEntity
import com.simohypers.limusic.wear.ui.theme.WearColors
import com.simohypers.limusic.wear.ui.theme.WearIcons

@Composable
fun SearchScreen(
    results: List<WearSongEntity>,
    isSearching: Boolean,
    errorMessage: String?,
    onSearch: (String) -> Unit,
    onPlaySong: (List<WearSongEntity>, Int) -> Unit,
) {
    val listState = rememberScalingLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }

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
                ListHeader { Text("Buscar") }
            }

            item {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(WearColors.SurfaceHigh, RoundedCornerShape(24.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Canción o artista…",
                                color = WearColors.OnSurfaceMuted,
                                fontSize = 13.sp,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = WearColors.OnBackground, fontSize = 14.sp),
                            cursorBrush = SolidColor(WearColors.Accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions =
                                KeyboardActions(
                                    onSearch = {
                                        keyboard?.hide()
                                        onSearch(query)
                                    },
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    FilledIconButton(
                        onClick = {
                            keyboard?.hide()
                            onSearch(query)
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = WearColors.Accent),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = WearIcons.Search,
                            contentDescription = "Buscar",
                            tint = WearColors.OnBackground,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (isSearching) {
                item {
                    Text(
                        text = "Buscando…",
                        color = WearColors.OnSurfaceMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (!errorMessage.isNullOrBlank()) {
                item {
                    Text(
                        text = errorMessage,
                        color = WearColors.Accent,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (results.isEmpty() && query.isNotBlank()) {
                item {
                    Text(
                        text = "Pulsa la lupa para buscar",
                        color = WearColors.OnSurfaceMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            itemsIndexed(results, key = { _, song -> song.videoId }) { index, song ->
                WearRowButton(
                    label = song.title,
                    secondary = song.artist,
                    icon = if (song.liked) WearIcons.Heart else WearIcons.MusicNote,
                    iconTint = if (song.liked) WearColors.Accent else WearColors.OnBackground,
                    onClick = { onPlaySong(results, index) },
                )
            }
        }
    }
}
