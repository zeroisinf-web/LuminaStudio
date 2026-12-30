package com.lumina.media.ui.photos

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lumina.media.core.ui.EmptyStateView
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.ui.ThumbIconButton
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.core.util.MediaSorter
import com.lumina.media.data.model.AlbumBucket
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.model.MediaKind
import com.lumina.media.data.repo.MediaSortBy
import com.lumina.media.data.repo.MediaViewMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PhotosFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    FAVORITES("Favs")
}

@Composable
fun PhotosScreen(
    items: List<MediaItem>,
    albums: List<AlbumBucket>,
    favorites: Set<String>,
    columns: Int,
    viewMode: MediaViewMode,
    sortBy: MediaSortBy,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onChangeColumns: (Int) -> Unit,
    onChangeViewMode: (MediaViewMode) -> Unit,
    onChangeSort: (MediaSortBy) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenItem: (MediaItem, List<MediaItem>) -> Unit,
    onMakeCollage: (List<Uri>) -> Unit,
    onDeleteItems: (List<MediaItem>) -> Unit,
    onEditPhoto: (MediaItem) -> Unit,
    onTransferToAlbum: (List<MediaItem>, String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var filter by remember { mutableStateOf(PhotosFilter.ALL) }
    var activeAlbum by remember { mutableStateOf<String?>(null) }
    var albumSheetIsMove by remember { mutableStateOf<Boolean?>(null) }
    var showNewAlbumDialog by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var showViewSortSheet by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    val selectionMode = selectedKeys.isNotEmpty()

    BackHandler(enabled = selectionMode || activeAlbum != null || searchOpen) {
        when {
            selectionMode -> selectedKeys = emptySet()
            searchOpen -> { searchOpen = false; query = "" }
            activeAlbum != null -> activeAlbum = null
        }
    }

    val filtered = remember(items, filter, activeAlbum, favorites, query, sortBy) {
        val base = items.filter { item ->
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
        MediaSorter.sortMedia(base, sortBy)
    }

    val groupedByDate = remember(filtered, sortBy) {
        if (sortBy == MediaSortBy.DATE_DESC || sortBy == MediaSortBy.DATE_ASC) {
            filtered.groupBy { Formatters.dateHeader(it.dateModifiedSec) }
        } else {
            mapOf(sortBy.label to filtered)
        }
    }

    // Track continuous drag-to-select state (Google Photos slide gesture!)
    var autoScrollDelta by remember { mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(autoScrollDelta) {
        while (autoScrollDelta != 0f) {
            gridState.scrollBy(autoScrollDelta)
            delay(16L)
        }
    }

    val photosHaze = remember { HazeState() }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().haze(photosHaze)) {
            // Minimal airy header — read-only title & count
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = when {
                        selectionMode -> "${selectedKeys.size} Selected"
                        activeAlbum != null -> activeAlbum!!
                        else -> "YouExplore"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        selectionMode -> "Slide finger to select more"
                        hasPermission -> "${filtered.size} items · ${viewMode.label} · ${sortBy.label}"
                        else -> "Grant media access to begin"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Full-bleed content region scrolls UNDERNEATH real GPU-blurred Liquid Glass dock & nav bar!
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    !hasPermission -> EmptyStateView(
                        icon = Icons.Rounded.PermMedia,
                        title = "YouExplore",
                        subtitle = "Pure monochrome media explorer & studio — 100% offline, zero ads.",
                        actionLabel = "Grant Access",
                        onAction = onRequestPermission,
                        modifier = Modifier.align(Alignment.Center).padding(bottom = 140.dp)
                    )

                    filter == PhotosFilter.ALBUMS && activeAlbum == null -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 220.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(albums, key = { it.name }) { album ->
                                AlbumCard(album = album, onClick = { activeAlbum = album.name })
                            }
                        }
                    }

                    filtered.isEmpty() -> EmptyStateView(
                        icon = Icons.Rounded.PermMedia,
                        title = "Nothing found",
                        subtitle = if (query.isNotBlank()) "No items match \"$query\"." else "Photos and videos on your device appear here.",
                        modifier = Modifier.align(Alignment.Center).padding(bottom = 140.dp)
                    )

                    viewMode == MediaViewMode.LIST -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { mediaKey(it) }) { media ->
                                val key = mediaKey(media)
                                val isSel = key in selectedKeys
                                MediaListRow(
                                    item = media,
                                    selected = isSel,
                                    isFavorite = favorites.contains(media.uri.toString()),
                                    selectionMode = selectionMode,
                                    onClick = {
                                        if (selectionMode) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedKeys = if (isSel) selectedKeys - key else selectedKeys + key
                                        } else onOpenItem(media, filtered)
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedKeys = if (isSel) selectedKeys - key else selectedKeys + key
                                    }
                                )
                            }
                        }
                    }

                    else -> {
                        // Grid with true Google-Photos slide-finger multi-select + edge auto-scroll!
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 220.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(filtered) {
                                var dragAdds = true
                                val touchedThisDrag = mutableSetOf<String>()
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { startOffset ->
                                        touchedThisDrag.clear()
                                        val hit = findMediaKeyAt(gridState, startOffset)
                                        if (hit != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragAdds = hit !in selectedKeys
                                            selectedKeys = if (dragAdds) selectedKeys + hit else selectedKeys - hit
                                            touchedThisDrag.add(hit)
                                        }
                                    },
                                    onDragEnd = {
                                        autoScrollDelta = 0f
                                        touchedThisDrag.clear()
                                    },
                                    onDragCancel = {
                                        autoScrollDelta = 0f
                                        touchedThisDrag.clear()
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val y = change.position.y
                                        val h = size.height.toFloat()
                                        autoScrollDelta = when {
                                            y < 90f -> -18f
                                            y > h - 90f -> 18f
                                            else -> 0f
                                        }
                                        val hit = findMediaKeyAt(gridState, change.position)
                                        if (hit != null && touchedThisDrag.add(hit)) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedKeys = if (dragAdds) selectedKeys + hit else selectedKeys - hit
                                        }
                                    }
                                )
                            }
                    ) {
                        groupedByDate.forEach { (dateLabel, groupItems) ->
                            item(key = "hdr_$dateLabel", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = dateLabel.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                            items(groupItems, key = { mediaKey(it) }) { media ->
                                val key = mediaKey(media)
                                val isSel = key in selectedKeys
                                val isFav = favorites.contains(media.uri.toString())
                                MediaGridTile(
                                    item = media,
                                    selected = isSel,
                                    isFavorite = isFav,
                                    selectionMode = selectionMode,
                                    onClick = {
                                        if (selectionMode) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedKeys = if (isSel) selectedKeys - key else selectedKeys + key
                                        } else {
                                            onOpenItem(media, filtered)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        } // end Column.haze(photosHaze)

        // Floating REAL GPU-blurred Liquid Glass Dock (clears FloatingBottomNav!)
        if (hasPermission) {
            androidx.compose.runtime.CompositionLocalProvider(com.lumina.media.core.ui.LocalHazeState provides photosHaze) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 14.dp, end = 14.dp, bottom = 82.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedVisibility(visible = searchOpen && !selectionMode) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Search photos, videos, albums…", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                            singleLine = true,
                            shape = CircleShape,
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    Icon(Icons.Rounded.Close, "Clear", modifier = Modifier.clickable { query = "" })
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.76f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (selectionMode) {
                        val selectedItems = filtered.filter { mediaKey(it) in selectedKeys }
                        val photoUris = selectedItems.filter { it.kind == MediaKind.PHOTO }.map { it.uri }
                        GlassCard(cornerRadius = 24.dp, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, blurBackdrop = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DockAction(Icons.Rounded.Close, "Clear") { selectedKeys = emptySet() }
                                DockAction(Icons.Rounded.SelectAll, "All") {
                                    selectedKeys = if (selectedKeys.size == filtered.size) emptySet() else filtered.map { mediaKey(it) }.toSet()
                                }
                                DockAction(Icons.AutoMirrored.Rounded.DriveFileMove, "Move") {
                                    albumSheetIsMove = true
                                }
                                DockAction(Icons.Rounded.ContentCopy, "Copy") {
                                    albumSheetIsMove = false
                                }
                                if (photoUris.size >= 2) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                        modifier = Modifier.clickable {
                                            onMakeCollage(photoUris)
                                            selectedKeys = emptySet()
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesomeMosaic, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Collage", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                                        }
                                    }
                                } else if (selectedItems.size == 1 && selectedItems.first().kind == MediaKind.PHOTO) {
                                    DockAction(Icons.Rounded.Tune, "Edit") {
                                        onEditPhoto(selectedItems.first())
                                        selectedKeys = emptySet()
                                    }
                                }
                                DockAction(Icons.Rounded.Share, "Share") {
                                    MediaSaver.shareMultiple(context, selectedItems.map { it.uri })
                                    selectedKeys = emptySet()
                                }
                                DockAction(Icons.Rounded.DeleteOutline, "Del") {
                                    onDeleteItems(selectedItems)
                                    selectedKeys = emptySet()
                                }
                            }
                        }
                    } else {
                        if (activeAlbum == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PhotosFilter.entries.forEach { f ->
                                    FilterChipPill(f.label, filter == f, { filter = f }, blurBackdrop = true)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (activeAlbum != null) {
                                    ThumbIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", { activeAlbum = null }, size = 40.dp, blurBackdrop = true)
                                }
                                FilterChipPill(
                                    label = sortBy.label,
                                    selected = false,
                                    leadingIcon = Icons.AutoMirrored.Rounded.Sort,
                                    blurBackdrop = true,
                                    onClick = { showViewSortSheet = true }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThumbIconButton(
                                    icon = if (viewMode == MediaViewMode.GRID) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                    contentDescription = "View & Sort",
                                    onClick = { showViewSortSheet = true },
                                    size = 40.dp,
                                    blurBackdrop = true
                                )
                                ThumbIconButton(
                                    icon = Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    active = searchOpen,
                                    onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" },
                                    size = 40.dp,
                                    blurBackdrop = true
                                )
                                ThumbIconButton(
                                    icon = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    onClick = onOpenSettings,
                                    size = 40.dp,
                                    blurBackdrop = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Move / Copy Selected Photos to Album Sheet
    albumSheetIsMove?.let { isMove ->
        val selectedItems = filtered.filter { mediaKey(it) in selectedKeys }
        ModalBottomSheet(
            onDismissRequest = { albumSheetIsMove = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${if (isMove) "Move" else "Copy"} ${selectedItems.size} item${if (selectedItems.size == 1) "" else "s"} to Album",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Button(
                    onClick = { showNewAlbumDialog = true },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("New Album")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    albums.forEach { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    onTransferToAlbum(selectedItems, album.path, album.name, isMove)
                                    albumSheetIsMove = null
                                    selectedKeys = emptySet()
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(album.coverUri).size(120).build(),
                                contentDescription = album.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(album.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${album.count} items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                if (isMove) Icons.AutoMirrored.Rounded.DriveFileMove else Icons.Rounded.ContentCopy,
                                null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewAlbumDialog) {
        val isMove = albumSheetIsMove ?: true
        val selectedItems = filtered.filter { mediaKey(it) in selectedKeys }
        var newAlbumName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewAlbumDialog = false },
            title = { Text("New Album") },
            text = {
                OutlinedTextField(
                    value = newAlbumName,
                    onValueChange = { newAlbumName = it },
                    label = { Text("Album name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newAlbumName.trim().isNotEmpty(),
                    onClick = {
                        onTransferToAlbum(selectedItems, "", newAlbumName.trim(), isMove)
                        showNewAlbumDialog = false
                        albumSheetIsMove = null
                        selectedKeys = emptySet()
                    }
                ) { Text(if (isMove) "Create & Move" else "Create & Copy") }
            },
            dismissButton = {
                TextButton(onClick = { showNewAlbumDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showViewSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showViewSortSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("View & Sort", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                SegmentedPillBar(
                    options = listOf("Grid", "List"),
                    selectedIndex = if (viewMode == MediaViewMode.GRID) 0 else 1,
                    onSelect = { onChangeViewMode(if (it == 0) MediaViewMode.GRID else MediaViewMode.LIST) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (viewMode == MediaViewMode.GRID) {
                    Text("GRID COLUMNS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 4, 5).forEach { c ->
                            FilterChipPill("${c}×", columns == c, { onChangeColumns(c) })
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("SORT BY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MediaSortBy.entries.forEach { s ->
                        val active = sortBy == s
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { onChangeSort(s); showViewSortSheet = false }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                s.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            if (active) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun mediaKey(item: MediaItem): String = "${item.kind}_${item.id}"

private fun findMediaKeyAt(state: LazyGridState, pos: Offset): String? {
    val hit = state.layoutInfo.visibleItemsInfo.firstOrNull { info ->
        val k = info.key as? String ?: return@firstOrNull false
        if (k.startsWith("hdr_")) return@firstOrNull false
        val x0 = info.offset.x
        val y0 = info.offset.y
        pos.x >= x0 && pos.x <= x0 + info.size.width &&
            pos.y >= y0 && pos.y <= y0 + info.size.height
    }
    return hit?.key as? String
}

@Composable
private fun DockAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun MediaGridTile(
    item: MediaItem,
    selected: Boolean,
    isFavorite: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (selected) Modifier.padding(4.dp).border(2.dp, MaterialTheme.colorScheme.primary) else Modifier)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(item.uri).size(320).crossfade(true).build(),
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (item.kind == MediaKind.VIDEO) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(11.dp))
                Text(Formatters.duration(item.durationMs), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = Color.White)
            }
        }
        if (isFavorite && !selectionMode) {
            Icon(Icons.Rounded.Favorite, "Favorite", tint = Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(5.dp).size(13.dp))
        }
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else Color.Black.copy(alpha = 0.6f))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun MediaListRow(
    item: MediaItem,
    selected: Boolean,
    isFavorite: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val sub = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onLongClick() },
                    onDrag = { _, _ -> }
                )
            }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(item.uri).size(160).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.displayName, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = buildString {
                append(Formatters.dateHeader(item.dateModifiedSec))
                append(" · ")
                append(Formatters.bytes(item.sizeBytes))
                if (item.durationMs > 0) append(" · ${Formatters.duration(item.durationMs)}")
            }
            Text(meta, style = MaterialTheme.typography.bodySmall, color = sub)
        }
        if (isFavorite) Icon(Icons.Rounded.Favorite, null, tint = fg, modifier = Modifier.size(16.dp).padding(end = 2.dp))
        if (selectionMode) {
            Icon(
                if (selected) Icons.Rounded.Check else Icons.Rounded.PermMedia,
                null, tint = fg, modifier = Modifier.size(18.dp).padding(start = 6.dp)
            )
        }
    }
}

@Composable
private fun AlbumCard(album: AlbumBucket, onClick: () -> Unit) {
    val context = LocalContext.current
    Column(modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(album.coverUri).size(480).crossfade(true).build(),
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text("${album.count}", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(album.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(Formatters.bytes(album.totalBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
