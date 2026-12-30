package com.lumina.media.ui.music

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.lumina.media.core.ui.EmptyStateView
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.ui.ThumbIconButton
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.MediaSorter
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.player.AudioPlayerController
import com.lumina.media.data.player.AudioPlayerState
import androidx.compose.foundation.layout.navigationBarsPadding
import dev.chrisbanes.haze.haze
import com.lumina.media.data.repo.MediaSortBy
import com.lumina.media.data.repo.MediaViewMode

@Composable
fun MusicScreen(
    tracks: List<MediaItem>,
    playerController: AudioPlayerController,
    viewMode: MediaViewMode,
    sortBy: MediaSortBy,
    onChangeViewMode: (MediaViewMode) -> Unit,
    onChangeSort: (MediaSortBy) -> Unit,
    onEditAudio: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val playerState by playerController.state.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var searchOpen by remember { mutableStateOf(false) }
    var showViewSortSheet by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showFullPlayer by remember { mutableStateOf(false) }

    BackHandler(enabled = searchOpen) { searchOpen = false; query = "" }

    val filtered = remember(tracks, query, sortBy) {
        val base = if (query.isBlank()) tracks
        else tracks.filter {
            it.displayName.contains(query, true) ||
                it.artist.contains(query, true) ||
                it.album.contains(query, true)
        }
        MediaSorter.sortMedia(base, sortBy)
    }

    val musicHaze = androidx.compose.runtime.remember { dev.chrisbanes.haze.HazeState() }

    // Edge-to-edge scrolling tracks underneath REAL GPU-blurred Liquid Glass dock & nav bar!
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().haze(musicHaze)) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text("Music", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Text("${filtered.size} tracks · ${sortBy.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (filtered.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.MusicNote,
                        title = "No audio files",
                        subtitle = "MP3, M4A, WAV, FLAC and voice memos appear here.",
                        modifier = Modifier.align(Alignment.Center).padding(bottom = 140.dp)
                    )
                } else {
                    when (tab) {
                        0 -> if (viewMode == MediaViewMode.GRID) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 220.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(filtered, key = { _, t -> t.id }) { idx, track ->
                                    val isCurrent = playerState.currentTrack?.id == track.id
                                    TrackGridCard(track, isCurrent, { playerController.playQueue(filtered, idx) }, { onEditAudio(track) })
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 220.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(filtered, key = { _, t -> t.id }) { idx, track ->
                                    val isCurrent = playerState.currentTrack?.id == track.id
                                    TrackRow(track, isCurrent, isCurrent && playerState.isPlaying, { playerController.playQueue(filtered, idx) }, { onEditAudio(track) })
                                }
                            }
                        }
                        1 -> {
                            val groups = remember(filtered) { filtered.groupBy { it.artist }.entries.sortedByDescending { it.value.size } }
                            LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                                itemsIndexed(groups) { _, (artist, list) ->
                                    GlassCard(cornerRadius = 16.dp, onClick = { playerController.playQueue(list, 0) }) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.onSurface)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(artist, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                                Text("${list.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            val folders = remember(filtered) { filtered.groupBy { it.bucketName }.entries.sortedByDescending { it.value.size } }
                            LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                                itemsIndexed(folders) { _, (folder, list) ->
                                    GlassCard(cornerRadius = 16.dp, onClick = { playerController.playQueue(list, 0) }) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.onSurface)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(folder, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                                Text("${list.size} files", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating REAL GPU-blurred Liquid Glass Dock (clears FloatingBottomNav!)
        androidx.compose.runtime.CompositionLocalProvider(com.lumina.media.core.ui.LocalHazeState provides musicHaze) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, bottom = 82.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                playerState.currentTrack?.let { current ->
                    MiniPlayerBar(playerState, current, { showFullPlayer = true }, { playerController.togglePlayPause() }, { playerController.next() })
                }
                AnimatedVisibility(visible = searchOpen) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search tracks, artists…", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentedPillBar(listOf("Tracks", "Artists", "Folders"), tab, { tab = it }, blurBackdrop = true, modifier = Modifier.weight(1f))
                    ThumbIconButton(Icons.AutoMirrored.Rounded.Sort, "View & Sort", { showViewSortSheet = true }, size = 40.dp, blurBackdrop = true)
                    ThumbIconButton(Icons.Rounded.Search, "Search", { searchOpen = !searchOpen; if (!searchOpen) query = "" }, active = searchOpen, size = 40.dp, blurBackdrop = true)
                }
            }
        }
    }

    if (showViewSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showViewSortSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("View & Sort Music", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                SegmentedPillBar(listOf("List", "Grid"), if (viewMode == MediaViewMode.LIST) 0 else 1, { onChangeViewMode(if (it == 0) MediaViewMode.LIST else MediaViewMode.GRID) }, modifier = Modifier.fillMaxWidth())
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                MediaSortBy.entries.forEach { s ->
                    val active = sortBy == s
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { onChangeSort(s); showViewSortSheet = false }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(s.label, style = MaterialTheme.typography.titleSmall, color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                        if (active) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    if (showFullPlayer && playerState.currentTrack != null) {
        val current = playerState.currentTrack!!
        val eqPresets = remember { playerController.eqPresets() }
        ModalBottomSheet(
            onDismissRequest = { showFullPlayer = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(200.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (current.albumArtUri != null) AsyncImage(model = current.albumArtUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(68.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(current.displayName.substringBeforeLast('.'), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${current.artist} · ${current.album}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Spacer(Modifier.height(14.dp))
                val dur = playerState.durationMs.coerceAtLeast(1L)
                Slider(
                    value = (playerState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { playerController.seekTo((it * dur).toLong()) },
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Formatters.duration(playerState.positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formatters.duration(playerState.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { playerController.toggleShuffle() }) {
                        Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (playerState.shuffle) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { playerController.previous() }) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(34.dp)) }
                    Box(modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable { playerController.togglePlayPause() }, contentAlignment = Alignment.Center) {
                        Icon(if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(32.dp))
                    }
                    IconButton(onClick = { playerController.next() }) { Icon(Icons.Rounded.SkipNext, "Next", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(34.dp)) }
                    IconButton(onClick = { playerController.cycleRepeat() }) {
                        Icon(
                            if (playerState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            "Repeat", tint = if (playerState.repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                        FilterChipPill("${sp}×", kotlin.math.abs(playerState.speed - sp) < 0.02f, { playerController.setSpeed(sp) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Bass", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(52.dp))
                    Slider(value = playerState.bassBoostStrength / 1000f, onValueChange = { playerController.setBassBoost((it * 1000).toInt()) }, modifier = Modifier.weight(1f))
                }
                if (eqPresets.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        eqPresets.forEachIndexed { idx, name -> FilterChipPill(name, false, { playerController.setEqPreset(idx) }) }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { showFullPlayer = false; onEditAudio(current) }, shape = CircleShape, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Multi-Trim / Denoise")
                    }
                    FilterChipPill(
                        if (playerState.sleepTimerRemainingSec > 0) "${playerState.sleepTimerRemainingSec / 60}m" else "15m",
                        playerState.sleepTimerRemainingSec > 0,
                        { playerController.startSleepTimer(if (playerState.sleepTimerRemainingSec > 0) 0 else 15) },
                        Icons.Rounded.Timer
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackRow(track: MediaItem, isCurrent: Boolean, isPlaying: Boolean, onClick: () -> Unit, onEdit: () -> Unit) {
    val bg = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val subFg = if (isCurrent) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg)
            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(if (isCurrent) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            if (track.albumArtUri != null) AsyncImage(model = track.albumArtUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote, null, tint = fg, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(track.displayName.substringBeforeLast('.'), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${track.artist} · ${Formatters.duration(track.durationMs)}", style = MaterialTheme.typography.bodySmall, color = subFg, maxLines = 1)
        }
        IconButton(onClick = onEdit) { Icon(Icons.Rounded.AutoFixHigh, "Edit Audio", tint = fg, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun TrackGridCard(track: MediaItem, isCurrent: Boolean, onClick: () -> Unit, onEdit: () -> Unit) {
    val bg = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val sub = if (isCurrent) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(bg)
            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(12.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.2f).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            if (track.albumArtUri != null) AsyncImage(model = track.albumArtUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(track.displayName.substringBeforeLast('.'), style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(Formatters.duration(track.durationMs), style = MaterialTheme.typography.bodySmall, color = sub)
            Icon(Icons.Rounded.AutoFixHigh, "Edit", tint = fg, modifier = Modifier.size(16.dp).clickable(onClick = onEdit))
        }
    }
}

@Composable
private fun MiniPlayerBar(state: AudioPlayerState, track: MediaItem, onClick: () -> Unit, onTogglePlay: () -> Unit, onNext: () -> Unit) {
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    GlassCard(cornerRadius = 20.dp, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, onClick = onClick) {
        Column {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                    if (track.albumArtUri != null) AsyncImage(model = track.albumArtUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.displayName.substringBeforeLast('.'), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.size(34.dp)) { Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onSurface) }
                IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) { Icon(Icons.Rounded.SkipNext, null, tint = MaterialTheme.colorScheme.onSurface) }
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(2.5.dp)) {
                drawRoundRect(Color.Gray.copy(alpha = 0.25f), size = size, cornerRadius = CornerRadius(4f))
                drawRoundRect(Color.White, Offset.Zero, Size(size.width * progress, size.height), CornerRadius(4f))
            }
        }
    }
}
