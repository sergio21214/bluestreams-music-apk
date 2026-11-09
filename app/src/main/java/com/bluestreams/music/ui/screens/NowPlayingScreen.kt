package com.bluestreams.music.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bluestreams.music.R
import com.bluestreams.music.service.MediaConnection
import com.bluestreams.music.ui.components.AppBackground
import com.bluestreams.music.ui.components.GlassSurface
import com.bluestreams.music.ui.components.NowPlayingIndicator
import com.bluestreams.music.ui.theme.BluePrimary
import com.bluestreams.music.ui.theme.BlueTertiary
import com.bluestreams.music.ui.theme.GradientEnd
import com.bluestreams.music.ui.theme.GradientStart
import com.bluestreams.music.ui.theme.SurfaceVariant
import com.bluestreams.music.ui.theme.TextMuted
import com.bluestreams.music.ui.theme.TextSecondary
import kotlinx.coroutines.delay

private fun formatTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

/**
 * Full-screen now-playing view, opened by tapping the [NowPlayingBar].
 */
@Composable
fun NowPlayingScreen(
    onClose: () -> Unit,
    onGoToAlbum: (artist: String, album: String) -> Unit,
    onGoToArtist: (artist: String) -> Unit
) {
    val title by MediaConnection.currentTitle.collectAsState()
    val artist by MediaConnection.currentArtist.collectAsState()
    val album by MediaConnection.currentAlbum.collectAsState()
    val artworkUrl by MediaConnection.currentArtworkUrl.collectAsState()
    val positionMs by MediaConnection.currentPositionMs.collectAsState()
    val durationMs by MediaConnection.currentDurationMs.collectAsState()
    val isPlaying by MediaConnection.isPlaying.collectAsState()
    val isBuffering by MediaConnection.isBuffering.collectAsState()

    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            MediaConnection.updatePosition()
            delay(250)
        }
    }

    var dragPosition by remember { mutableStateOf<Long?>(null) }

    val sliderPosition = (dragPosition ?: positionMs).toFloat()
        .coerceIn(0f, if (durationMs > 0) durationMs.toFloat() else 1f)
    val maxSlider = if (durationMs > 0) durationMs.toFloat() else 1f

    AppBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = "Close",
                        tint = Color.White
                    )
                }

                Spacer(Modifier.width(12.dp))

                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "BlueStreams",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "Now playing",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )

                Spacer(Modifier.weight(1f))

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More options",
                            tint = Color.White
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Go to album") },
                            enabled = artist.isNotBlank() && album.isNotBlank(),
                            onClick = {
                                menuExpanded = false
                                val artistName = artist
                                val albumName = album
                                if (artistName.isNotBlank() && albumName.isNotBlank()) {
                                    onClose()
                                    onGoToAlbum(artistName, albumName)
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Go to artist") },
                            enabled = artist.isNotBlank(),
                            onClick = {
                                menuExpanded = false
                                val artistName = artist
                                if (artistName.isNotBlank()) {
                                    onClose()
                                    onGoToArtist(artistName)
                                }
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    GradientStart.copy(alpha = 0.75f),
                                    BluePrimary.copy(alpha = 0.35f),
                                    GradientEnd.copy(alpha = 0.6f)
                                )
                            ),
                            RoundedCornerShape(34.dp)
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(7.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(SurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val artUrl = artworkUrl
                    if (artUrl != null) {
                        AsyncImage(
                            model = artUrl,
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(96.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title.ifBlank { "Unknown track" },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = artist.ifBlank { "Unknown artist" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = BlueTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (album.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = album,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Slider(
                value = sliderPosition,
                onValueChange = { dragPosition = it.toLong() },
                onValueChangeFinished = {
                    dragPosition?.let { MediaConnection.seekTo(it) }
                    dragPosition = null
                },
                valueRange = 0f..maxSlider,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = BlueTertiary,
                    inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatTime(dragPosition ?: positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = formatTime(durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Spacer(Modifier.height(12.dp))

            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { MediaConnection.previous() }) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(GradientStart, GradientEnd)
                                )
                            )
                            .clickable { MediaConnection.playPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(32.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) {
                                    Icons.Filled.Pause
                                } else {
                                    Icons.Filled.PlayArrow
                                },
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }

                    IconButton(onClick = { MediaConnection.next() }) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isPlaying) {
                    NowPlayingIndicator()
                }

                Text(
                    text = if (isPlaying) "Playing" else "Paused",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}
