package com.lumina.media.ui.photos

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumina.media.core.theme.CyanAccent
import com.lumina.media.core.theme.RoseAccent
import com.lumina.media.core.ui.EmptyStateView
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.data.model.AlbumBucket
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.model.MediaKind

private enum class PhotosFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    FAVORITES("Favorites")
}

@Composable
fun PhotosScreen(
    items: List<MediaItem>,
    albums: List<AlbumBucket>,
    favorites: Set<String>,
    columns: Int,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onCycleColumns: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenItem: (MediaItem, List<MediaItem>) -> Unit,
    onMakeCollage: (List<Uri>) -> Unit,
    onDeleteItems: (List<MediaItem>) -> Unit,
    onEditPhoto: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(PhotosFilter.ALL) }
    var activeAlbum by remember { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val selectionMode = selectedIds.isNotEmpty()

    val filtered = remember(items, filter, activeAlbum, favorites, query) {
        items.filter { item ->
            val matchesFilter = when {
                activeAlbum != null -> item.bucketName == activeAlbum
                filter == PhotosFilter.ALL -> true
                filter == PhotosFilter.PHOTOS -> item.kind == MediaKind.PHOTO
                filter == PhotosFilter.VIDEOS -> item.kind == MediaKind.VIDEO
                filter == PhotosFilter.FAVORITES -> favorites.contains(item.uri.toString())
                else -> true
            }
            val matchesQuery = query.isBlank() ||
                item.displayName.contains(query, ignoreCase = true) ||
                item.bucketName.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val groupedByDate = remember(filtered) {
        filtered.groupBy { Formatters.dateHeader(it.dateModifiedSec) }
    }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimalist top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (selectionMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                        }
                        Text(
                            text = "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row {
                        val selPhotos = filtered.filter { it.id in selectedIds && it.kind == MediaKind.PHOTO }
                        if (selPhotos.size >= 2) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .clickable {
                                        onMakeCollage(selPhotos.map { it.uri })
                                        selectedIds = emptySet()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.AutoAwesomeMosaic, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Collage", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                }
                            }
                        }
                    }
                } else {
                    Column {
                        Text(
                            text = activeAlbum ?: "Lumina",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (hasPermission) "${filtered.size} items" else "Media access needed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeAlbum != null) {
                            IconButton(onClick = { activeAlbum = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Exit album")
                            }
                        }
                        IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search")
                        }
                        IconButton(onClick = onCycleColumns) {
                            Icon(Icons.Rounded.GridView, contentDescription = "Grid size")
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search photos, videos, albums…") },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 10.dp)
                )
            }

            // Sleek filter chips
            if (activeAlbum == null && hasPermission) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PhotosFilter.entries.forEach { f ->
                        FilterChipPill(
                            label = f.label,
                            selected = filter == f,
                            onClick = { filter = f }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            when {
                !hasPermission -> EmptyStateView(
                    icon = Icons.Rounded.PermMedia,
                    title = "Welcome to Lumina",
                    subtitle = "Grant media access to browse photos, videos, and music at 120fps — completely offline and private.",
                    actionLabel = "Grant Access",
                    onAction = onRequestPermission,
                    modifier = Modifier.weight(1f)
                )

                filter == PhotosFilter.ALBUMS && activeAlbum == null -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(albums, key = { it.name }) { album ->
                            AlbumCard(album = album, onClick = { activeAlbum = album.name })
                        }
                    }
                }

                filtered.isEmpty() -> EmptyStateView(
                    icon = Icons.Rounded.PermMedia,
                    title = "No media found",
                    subtitle = if (query.isNotBlank()) "Try a different search term." else "Photos and videos on your device will appear here.",
                    modifier = Modifier.weight(1f)
                )

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 130.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                        verticalArrangement = Arrangement.spacedBy(2.5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        groupedByDate.forEach { (dateLabel, groupItems) ->
                            item(key = "hdr_$dateLabel", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                            items(groupItems, key = { "${it.kind}_${it.id}" }) { media ->
                                val isSel = media.id in selectedIds
                                val isFav = favorites.contains(media.uri.toString())
                                MediaGridTile(
                                    item = media,
                                    selected = isSel,
                                    isFavorite = isFav,
                                    selectionMode = selectionMode,
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (isSel) selectedIds - media.id else selectedIds + media.id
                                        } else {
                                            onOpenItem(media, filtered)
                                        }
                                    },
                                    onLongClick = {
                                        selectedIds = if (isSel) selectedIds - media.id else selectedIds + media.id
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Contextual floating selection bar
        AnimatedVisibility(
            visible = selectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 100.dp, start = 20.dp, end = 20.dp)
        ) {
            val selectedItems = filtered.filter { it.id in selectedIds }
            val photoUris = selectedItems.filter { it.kind == MediaKind.PHOTO }.map { it.uri }
            GlassCard(
                cornerRadius = 24.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (photoUris.size >= 2) {
                        SelectionBarButton(Icons.Rounded.AutoAwesomeMosaic, "Collage", CyanAccent) {
                            onMakeCollage(photoUris)
                            selectedIds = emptySet()
                        }
                    } else if (selectedItems.size == 1 && selectedItems.first().kind == MediaKind.PHOTO) {
                        SelectionBarButton(Icons.Rounded.Tune, "Edit", CyanAccent) {
                            onEditPhoto(selectedItems.first())
                            selectedIds = emptySet()
                        }
                    }
                    SelectionBarButton(Icons.Rounded.Share, "Share", MaterialTheme.colorScheme.onSurface) {
                        MediaSaver.shareMultiple(context, selectedItems.map { it.uri })
                        selectedIds = emptySet()
                    }
                    SelectionBarButton(Icons.Rounded.DeleteOutline, "Delete", RoseAccent) {
                        onDeleteItems(selectedItems)
                        selectedIds = emptySet()
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionBarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun MediaGridTile(
    item: MediaItem,
    selected: Boolean,
    isFavorite: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(
                if (selected) Modifier
                    .padding(4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(item.uri)
                .size(320)
                .crossfade(true)
                .build(),
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (item.kind == MediaKind.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)))
                    )
                    .padding(horizontal = 5.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text(
                        text = Formatters.duration(item.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White
                    )
                }
            }
        }
        if (isFavorite && !selectionMode) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = "Favorite",
                tint = RoseAccent,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .size(14.dp)
            )
        }
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun AlbumCard(album: AlbumBucket, onClick: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(album.coverUri)
                    .size(480)
                    .crossfade(true)
                    .build(),
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${album.count}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Text(
            text = Formatters.bytes(album.totalBytes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}
