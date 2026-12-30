package com.lumina.media.ui.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.lumina.media.core.theme.CyanAccent
import com.lumina.media.core.theme.IndigoPrimary
import com.lumina.media.core.theme.PurpleAccent
import com.lumina.media.core.ui.EmptyStateView
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.util.Formatters
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.player.AudioPlayerController
import com.lumina.media.data.player.AudioPlayerState

@Composable
fun MusicScreen(
    tracks: List<MediaItem>,
    playerController: AudioPlayerController,
    onEditAudio: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val playerState by playerController.state.collectAsState()
    var tab by remember { mutableIntStateOf(0) } // 0 Tracks, 1 Artists, 2 Folders
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showFullPlayer by remember { mutableStateOf(false) }

    val filtered = remember(tracks, query) {
        if (query.isBlank()) tracks
        else tracks.filter {
            it.displayName.contains(query, true) ||
                it.artist.contains(query, true) ||
                it.album.contains(query, true)
        }
    }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Music", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${filtered.size} audio files",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                    Icon(Icons.Rounded.Search, "Search")
                }
            }

            if (searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search songs, artists, albums…") },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 10.dp)
                )
            }

            SegmentedPillBar(
                options = listOf("Tracks", "Artists", "Folders"),
                selectedIndex = tab,
                onSelect = { tab = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 10.dp)
            )

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.MusicNote,
                    title = "No audio tracks",
                    subtitle = "MP3, M4A, WAV, FLAC, and voice recordings on your device appear here.",
                    modifier = Modifier.weight(1f)
                )
            } else {
                when (tab) {
                    0 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 180.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(filtered, key = { _, t -> t.id }) { idx, track ->
                                val isCurrent = playerState.currentTrack?.id == track.id
                                TrackRow(
                                    track = track,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && playerState.isPlaying,
                                    onClick = { playerController.playQueue(filtered, idx) },
                                    onEdit = { onEditAudio(track) }
                                )
                            }
                        }
                    }
                    1 -> {
                        val groups = remember(filtered) { filtered.groupBy { it.artist }.entries.sortedByDescending { it.value.size } }
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 180.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(groups) { _, (artist, list) ->
                                GlassCard(cornerRadius = 16.dp, onClick = { playerController.playQueue(list, 0) }) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier.size(44.dp).clip(CircleShape).background(PurpleAccent.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.GraphicEq, null, tint = PurpleAccent)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(artist, style = MaterialTheme.typography.titleSmall)
                                            Text("${list.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val folders = remember(filtered) { filtered.groupBy { it.bucketName }.entries.sortedByDescending { it.value.size } }
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 180.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(folders) { _, (folder, list) ->
                                GlassCard(cornerRadius = 16.dp, onClick = { playerController.playQueue(list, 0) }) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(CyanAccent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.MusicNote, null, tint = CyanAccent)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(folder, style = MaterialTheme.typography.titleSmall)
                                            Text("${list.size} files", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mini-player pill
        playerState.currentTrack?.let { current ->
            MiniPlayerBar(
                state = playerState,
                track = current,
                onClick = { showFullPlayer = true },
                onTogglePlay = { playerController.togglePlayPause() },
                onNext = { playerController.next() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 96.dp)
            )
        }
    }

    if (showFullPlayer && playerState.currentTrack != null) {
        val current = playerState.currentTrack!!
        val eqPresets = remember { playerController.eqPresets() }
        ModalBottomSheet(
            onDismissRequest = { showFullPlayer = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Album artwork card
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(listOf(IndigoPrimary.copy(alpha = 0.5f), PurpleAccent.copy(alpha = 0.45f)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (current.albumArtUri != null) {
                        AsyncImage(
                            model = current.albumArtUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(80.dp))
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text(
                    text = current.displayName.substringBeforeLast('.'),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${current.artist} · ${current.album}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )

                Spacer(Modifier.height(16.dp))
                // Progress Slider
                val dur = playerState.durationMs.coerceAtLeast(1L)
                Slider(
                    value = (playerState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { playerController.seekTo((it * dur).toLong()) },
                    colors = SliderDefaults.colors(thumbColor = CyanAccent, activeTrackColor = CyanAccent)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Formatters.duration(playerState.positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formatters.duration(playerState.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(Modifier.height(10.dp))
                // Transport controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { playerController.toggleShuffle() }) {
                        Icon(
                            Icons.Rounded.Shuffle, "Shuffle",
                            tint = if (playerState.shuffle) CyanAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { playerController.previous() }) {
                        Icon(Icons.Rounded.SkipPrevious, "Previous", modifier = Modifier.size(34.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(IndigoPrimary, CyanAccent)))
                            .clickable { playerController.togglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(onClick = { playerController.next() }) {
                        Icon(Icons.Rounded.SkipNext, "Next", modifier = Modifier.size(34.dp))
                    }
                    IconButton(onClick = { playerController.cycleRepeat() }) {
                        Icon(
                            if (playerState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            "Repeat",
                            tint = if (playerState.repeatMode != Player.REPEAT_MODE_OFF) CyanAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                // Speed pills
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                        FilterChipPill(
                            label = "${sp}×",
                            selected = kotlin.math.abs(playerState.speed - sp) < 0.02f,
                            onClick = { playerController.setSpeed(sp) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                // Bass boost slider
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Bass Boost", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(86.dp))
                    Slider(
                        value = playerState.bassBoostStrength / 1000f,
                        onValueChange = { playerController.setBassBoost((it * 1000).toInt()) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (eqPresets.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        eqPresets.forEachIndexed { idx, name ->
                            FilterChipPill(label = name, selected = false, onClick = { playerController.setEqPreset(idx) })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showFullPlayer = false
                            onEditAudio(current)
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Trim / Denoise")
                    }
                    FilterChipPill(
                        label = if (playerState.sleepTimerRemainingSec > 0) "${playerState.sleepTimerRemainingSec / 60}m" else "Sleep 15m",
                        selected = playerState.sleepTimerRemainingSec > 0,
                        leadingIcon = Icons.Rounded.Timer,
                        onClick = {
                            playerController.startSleepTimer(if (playerState.sleepTimerRemainingSec > 0) 0 else 15)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: MediaItem,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .border(
                0.75.dp,
                if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(PurpleAccent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            if (track.albumArtUri != null) {
                AsyncImage(
                    model = track.albumArtUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                    null,
                    tint = if (isCurrent) CyanAccent else PurpleAccent
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.displayName.substringBeforeLast('.'),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} · ${Formatters.duration(track.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Edit Audio", tint = CyanAccent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MiniPlayerBar(
    state: AudioPlayerState,
    track: MediaItem,
    onClick: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = onClick
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(IndigoPrimary.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (track.albumArtUri != null) {
                        AsyncImage(model = track.albumArtUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.displayName.substringBeforeLast('.'), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
                    Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                }
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.SkipNext, null)
                }
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(2.5.dp)) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.08f),
                    size = size,
                    cornerRadius = CornerRadius(4f)
                )
                drawRoundRect(
                    color = CyanAccent,
                    topLeft = Offset.Zero,
                    size = Size(size.width * progress, size.height),
                    cornerRadius = CornerRadius(4f)
                )
            }
        }
    }
}
