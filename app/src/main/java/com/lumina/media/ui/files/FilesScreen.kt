package com.lumina.media.ui.files

import android.content.Intent
import android.os.Environment
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.lumina.media.core.ui.EmptyStateView
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.PermissionHelper
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.ui.SegmentedStorageRing
import com.lumina.media.core.ui.ThumbIconButton
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.core.util.MediaSorter
import com.lumina.media.data.model.DuplicateGroup
import com.lumina.media.data.model.FileEntry
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.model.MediaKind
import com.lumina.media.data.model.StorageBreakdown
import com.lumina.media.data.model.TrashEntry
import com.lumina.media.data.repo.FileExplorerRepository
import com.lumina.media.data.repo.FileSortBy
import com.lumina.media.data.repo.MediaViewMode
import com.lumina.media.data.repo.TrashRepository
import com.lumina.media.engine.cleaner.DuplicateCleanerEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun FilesScreen(
    storage: StorageBreakdown?,
    visualMedia: List<MediaItem>,
    audioMedia: List<MediaItem>,
    showHidden: Boolean,
    viewMode: MediaViewMode,
    sortBy: FileSortBy,
    onChangeViewMode: (MediaViewMode) -> Unit,
    onChangeSort: (FileSortBy) -> Unit,
    fileRepo: FileExplorerRepository,
    trashRepo: TrashRepository,
    onOpenMediaItem: (MediaItem, List<MediaItem>) -> Unit,
    onEditAudio: (MediaItem) -> Unit,
    onDeleteMedia: (MediaItem) -> Unit,
    onRefreshMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    var activeTab by remember { mutableIntStateOf(0) }
    val rootPath = remember { fileRepo.rootDir.absolutePath }
    var currentPath by remember { mutableStateOf<String?>(null) }
    var rawEntries by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var clipboardPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var clipboardIsMove by remember { mutableStateOf(false) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showViewSortSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var trashItems by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }

    var scanning by remember { mutableStateOf(false) }
    var duplicates by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var topFolders by remember { mutableStateOf<List<Pair<FileEntry, Long>>>(emptyList()) }
    var emptyDirs by remember { mutableStateOf<List<File>>(emptyList()) }
    var selectedCat by remember { mutableStateOf<String?>(null) }

    val entries = remember(rawEntries, sortBy) { MediaSorter.sortFiles(rawEntries, sortBy) }
    val hasAllFiles = PermissionHelper.hasAllFilesAccess()

    fun reloadDir(path: String?) {
        if (path == null) return
        scope.launch { rawEntries = fileRepo.listDirectory(path, showHidden) }
    }

    LaunchedEffect(currentPath, showHidden) { reloadDir(currentPath) }
    LaunchedEffect(showTrashSheet) { if (showTrashSheet) trashItems = trashRepo.listTrash() }

    BackHandler(enabled = selectedPaths.isNotEmpty() || (activeTab == 0 && currentPath != null) || (activeTab == 1 && selectedCat != null)) {
        when {
            selectedPaths.isNotEmpty() -> selectedPaths = emptySet()
            activeTab == 1 && selectedCat != null -> selectedCat = null
            activeTab == 0 && currentPath != null -> {
                val parent = File(currentPath!!).parentFile
                currentPath = if (parent != null && parent.absolutePath.startsWith(rootPath) && currentPath != rootPath) parent.absolutePath else null
            }
        }
    }

    var autoScrollDelta by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(autoScrollDelta) {
        while (autoScrollDelta != 0f) {
            listState.scrollBy(autoScrollDelta)
            delay(16L)
        }
    }

    // Strict non-overlapping Column: Header -> weight(1f) Content -> Bottom Dock!
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(
                text = when {
                    selectedPaths.isNotEmpty() -> "${selectedPaths.size} Selected"
                    activeTab == 0 && currentPath != null ->
                        if (currentPath == rootPath) "Main Storage" else File(currentPath!!).name
                    activeTab == 1 && selectedCat != null -> selectedCat!!
                    activeTab == 2 -> "Clean"
                    else -> "Explore"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    selectedPaths.isNotEmpty() -> "Slide finger to select more"
                    activeTab == 0 && currentPath != null -> "${entries.size} items · ${viewMode.label} · ${sortBy.label}"
                    activeTab == 1 -> "Smart media categories"
                    activeTab == 2 -> "Duplicates, folders & clutter"
                    else -> "Storage & local files"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                0 -> {
                    if (currentPath == null) {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (storage != null) {
                                item { StorageHeroCard(storage = storage, onCleanClick = { activeTab = 2 }) }
                            }
                            if (!hasAllFiles) {
                                item {
                                    GlassCard(cornerRadius = 18.dp) {
                                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("All Files Access", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                                Text("Enable to browse, move, rename & zip anywhere.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Button(onClick = { PermissionHelper.openAllFilesSettings(context) }, shape = CircleShape) { Text("Enable") }
                                        }
                                    }
                                }
                            }
                            item {
                                GlassCard(cornerRadius = 22.dp) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        QuickPlaceTile(Icons.Rounded.Smartphone, "Main") { currentPath = rootPath }
                                        QuickPlaceTile(Icons.Rounded.Download, "Downloads") {
                                            currentPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
                                        }
                                        QuickPlaceTile(Icons.Rounded.PhotoCamera, "Camera") {
                                            currentPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).absolutePath
                                        }
                                        QuickPlaceTile(Icons.Rounded.DeleteOutline, "Trash") { showTrashSheet = true }
                                    }
                                }
                            }
                            val quickDirs = listOf(
                                "Pictures" to Environment.DIRECTORY_PICTURES,
                                "Movies" to Environment.DIRECTORY_MOVIES,
                                "Music" to Environment.DIRECTORY_MUSIC,
                                "Documents" to Environment.DIRECTORY_DOCUMENTS
                            )
                            items(quickDirs) { (label, envDir) ->
                                val dir = Environment.getExternalStoragePublicDirectory(envDir)
                                GlassCard(cornerRadius = 16.dp, onClick = { currentPath = dir.absolutePath }) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                            Text(dir.absolutePath.removePrefix(rootPath), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            val crumbs = remember(currentPath) {
                                val rel = currentPath!!.removePrefix(rootPath).trim('/')
                                if (rel.isEmpty()) listOf("Main" to rootPath)
                                else {
                                    val acc = mutableListOf("Main" to rootPath)
                                    var cur = rootPath
                                    rel.split('/').forEach { part -> cur = "$cur/$part"; acc.add(part to cur) }
                                    acc
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                crumbs.forEachIndexed { idx, (label, path) ->
                                    Text(
                                        text = if (idx < crumbs.lastIndex) "$label /" else label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (idx == crumbs.lastIndex) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { currentPath = path; selectedPaths = emptySet() }.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            if (entries.isEmpty()) {
                                EmptyStateView(
                                    icon = Icons.Rounded.Folder,
                                    title = "Empty folder",
                                    subtitle = if (hasAllFiles) "Tap + below to create a folder or paste." else "Enable All Files Access to read system folders.",
                                    modifier = Modifier.weight(1f)
                                )
                            } else if (viewMode == MediaViewMode.GRID) {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    contentPadding = PaddingValues(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(entries, key = { it.path }) { entry ->
                                        val isSel = entry.path in selectedPaths
                                        FileGridCard(entry, isSel) {
                                            if (selectedPaths.isNotEmpty()) {
                                                selectedPaths = if (isSel) selectedPaths - entry.path else selectedPaths + entry.path
                                            } else if (entry.isDirectory) currentPath = entry.path
                                            else openFileSmart(context, entry, visualMedia, audioMedia, onOpenMediaItem, onEditAudio)
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .pointerInput(entries) {
                                            var dragAdds = true
                                            val touched = mutableSetOf<String>()
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { start ->
                                                    touched.clear()
                                                    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                                                        start.y >= it.offset && start.y <= it.offset + it.size
                                                    }
                                                    val key = info?.key as? String
                                                    if (key != null) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        dragAdds = key !in selectedPaths
                                                        selectedPaths = if (dragAdds) selectedPaths + key else selectedPaths - key
                                                        touched.add(key)
                                                    }
                                                },
                                                onDragEnd = { autoScrollDelta = 0f; touched.clear() },
                                                onDragCancel = { autoScrollDelta = 0f; touched.clear() },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val y = change.position.y
                                                    autoScrollDelta = when {
                                                        y < 80f -> -16f
                                                        y > size.height - 80f -> 16f
                                                        else -> 0f
                                                    }
                                                    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                                                        y >= it.offset && y <= it.offset + it.size
                                                    }
                                                    val key = info?.key as? String
                                                    if (key != null && touched.add(key)) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedPaths = if (dragAdds) selectedPaths + key else selectedPaths - key
                                                    }
                                                }
                                            )
                                        }
                                ) {
                                    items(entries, key = { it.path }) { entry ->
                                        val isSel = entry.path in selectedPaths
                                        FileEntryRow(entry, isSel) {
                                            if (selectedPaths.isNotEmpty()) {
                                                selectedPaths = if (isSel) selectedPaths - entry.path else selectedPaths + entry.path
                                            } else if (entry.isDirectory) currentPath = entry.path
                                            else openFileSmart(context, entry, visualMedia, audioMedia, onOpenMediaItem, onEditAudio)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val photos = visualMedia.filter { it.kind == MediaKind.PHOTO }
                    val videos = visualMedia.filter { it.kind == MediaKind.VIDEO }
                    val large = (visualMedia + audioMedia).filter { it.sizeBytes > 25_000_000L }.sortedByDescending { it.sizeBytes }
                    if (selectedCat == null) {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            val cats = listOf(
                                Triple("Images", "${photos.size} · ${Formatters.bytes(photos.sumOf { it.sizeBytes })}", Icons.Rounded.Image),
                                Triple("Videos", "${videos.size} · ${Formatters.bytes(videos.sumOf { it.sizeBytes })}", Icons.Rounded.VideoLibrary),
                                Triple("Audio", "${audioMedia.size} · ${Formatters.bytes(audioMedia.sumOf { it.sizeBytes })}", Icons.Rounded.LibraryMusic),
                                Triple("Large Files (>25 MB)", "${large.size} · ${Formatters.bytes(large.sumOf { it.sizeBytes })}", Icons.AutoMirrored.Rounded.InsertDriveFile)
                            )
                            items(cats) { (title, sub, icon) ->
                                GlassCard(cornerRadius = 18.dp, onClick = { selectedCat = title }) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                            contentAlignment = Alignment.Center
                                        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp)) }
                                        Spacer(Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val list = when (selectedCat) {
                            "Images" -> photos
                            "Videos" -> videos
                            "Audio" -> audioMedia
                            else -> large
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(list, key = { "${it.kind}_${it.id}" }) { item ->
                                GlassCard(cornerRadius = 14.dp, onClick = {
                                    if (item.kind == MediaKind.AUDIO) onEditAudio(item) else onOpenMediaItem(item, list)
                                }) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (item.kind != MediaKind.AUDIO) {
                                            AsyncImage(model = item.uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
                                        } else {
                                            Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.AudioFile, null, tint = MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.displayName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${item.bucketName} · ${Formatters.bytes(item.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { MediaSaver.shareUri(context, item.uri, item.mimeType) }) {
                                            Icon(Icons.Rounded.FolderCopy, "Share", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            GlassCard(cornerRadius = 22.dp) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CleaningServices, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text("Deep Storage Scan", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                            Text("Perceptual dHash duplicates, heavy & empty folders", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Button(
                                        onClick = {
                                            if (scanning) return@Button
                                            scanning = true
                                            scope.launch {
                                                duplicates = DuplicateCleanerEngine.scanDuplicates(context, visualMedia + audioMedia)
                                                topFolders = fileRepo.analyzeTopFolders(rootPath)
                                                emptyDirs = fileRepo.findEmptyFolders(rootPath)
                                                scanning = false
                                            }
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (scanning) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Scanning…")
                                        } else Text("Run Scan")
                                    }
                                }
                            }
                        }
                        if (duplicates.isNotEmpty()) {
                            item {
                                Text("${duplicates.size} Duplicate Groups · Save ${Formatters.bytes(duplicates.sumOf { it.reclaimableBytes })}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                            }
                            items(duplicates, key = { it.hashHex }) { group ->
                                GlassCard(cornerRadius = 18.dp) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(group.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                            Text(Formatters.bytes(group.reclaimableBytes), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        group.items.forEachIndexed { idx, item ->
                                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                AsyncImage(model = item.uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)))
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(item.displayName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${if (idx == 0) "KEEP · " else ""}${Formatters.bytes(item.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                if (idx > 0) {
                                                    TextButton(onClick = {
                                                        onDeleteMedia(item)
                                                        duplicates = duplicates.mapNotNull { g ->
                                                            val rem = g.items.filterNot { it.id == item.id }
                                                            if (rem.size >= 2) g.copy(items = rem, reclaimableBytes = rem.drop(1).sumOf { it.sizeBytes }) else null
                                                        }
                                                    }) { Text("Remove") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (topFolders.isNotEmpty()) {
                            val maxSz = topFolders.maxOf { it.second }.coerceAtLeast(1L).toFloat()
                            item { Text("Largest Folders", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground) }
                            items(topFolders, key = { it.first.path }) { (entry, size) ->
                                GlassCard(cornerRadius = 14.dp) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(entry.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                            Text(Formatters.bytes(size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { (size.toFloat() / maxSz).coerceIn(0.02f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                        )
                                    }
                                }
                            }
                        }
                        if (emptyDirs.isNotEmpty()) {
                            item {
                                GlassCard(cornerRadius = 16.dp) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${emptyDirs.size} Empty Folders", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        OutlinedButton(onClick = {
                                            scope.launch {
                                                val n = fileRepo.deletePermanent(emptyDirs.map { it.absolutePath })
                                                Toast.makeText(context, "Removed $n folders", Toast.LENGTH_SHORT).show()
                                                emptyDirs = emptyList()
                                            }
                                        }, shape = CircleShape) { Text("Clean") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Solid non-overlapping One-Hand Bottom Explorer Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(visible = clipboardPaths.isNotEmpty() && activeTab == 0 && currentPath != null) {
                GlassCard(cornerRadius = 20.dp, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${clipboardPaths.size} to ${if (clipboardIsMove) "move" else "copy"}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        TextButton(onClick = { clipboardPaths = emptyList() }) { Text("Cancel") }
                        Button(onClick = {
                            val dest = currentPath ?: return@Button
                            scope.launch {
                                val done = if (clipboardIsMove) fileRepo.move(clipboardPaths, dest) else fileRepo.copy(clipboardPaths, dest)
                                Toast.makeText(context, "$done item(s) done", Toast.LENGTH_SHORT).show()
                                clipboardPaths = emptyList(); reloadDir(dest); onRefreshMedia()
                            }
                        }, shape = CircleShape, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Paste")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = selectedPaths.isNotEmpty() && activeTab == 0) {
                GlassCard(cornerRadius = 22.dp, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        IconButton(onClick = { clipboardPaths = selectedPaths.toList(); clipboardIsMove = false; selectedPaths = emptySet() }) {
                            Icon(Icons.Rounded.ContentCopy, "Copy", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = { clipboardPaths = selectedPaths.toList(); clipboardIsMove = true; selectedPaths = emptySet() }) {
                            Icon(Icons.Rounded.ContentCut, "Move", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        if (selectedPaths.size == 1) {
                            IconButton(onClick = { renameTarget = entries.firstOrNull { it.path == selectedPaths.first() }; selectedPaths = emptySet() }) {
                                Icon(Icons.Rounded.DriveFileRenameOutline, "Rename", tint = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        IconButton(onClick = {
                            val paths = selectedPaths.toList(); val dir = currentPath ?: rootPath
                            scope.launch {
                                val ok = fileRepo.zipFiles(paths, File(dir, "YouExplore_${Formatters.fileStamp()}.zip").absolutePath)
                                Toast.makeText(context, if (ok) "ZIP created" else "ZIP failed", Toast.LENGTH_SHORT).show()
                                selectedPaths = emptySet(); reloadDir(dir)
                            }
                        }) { Icon(Icons.Rounded.Archive, "Zip", tint = MaterialTheme.colorScheme.onSurface) }
                        IconButton(onClick = {
                            val paths = selectedPaths.toList()
                            scope.launch {
                                paths.forEach { p -> if (File(p).isFile) trashRepo.moveToTrash(p) else fileRepo.deletePermanent(listOf(p)) }
                                Toast.makeText(context, "Removed ${paths.size}", Toast.LENGTH_SHORT).show()
                                selectedPaths = emptySet(); reloadDir(currentPath); onRefreshMedia()
                            }
                        }) { Icon(Icons.Rounded.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.onSurface) }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if ((activeTab == 0 && currentPath != null) || (activeTab == 1 && selectedCat != null)) {
                    ThumbIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", {
                        if (activeTab == 1) selectedCat = null
                        else {
                            val parent = File(currentPath!!).parentFile
                            currentPath = if (parent != null && parent.absolutePath.startsWith(rootPath) && currentPath != rootPath) parent.absolutePath else null
                            selectedPaths = emptySet()
                        }
                    }, size = 40.dp)
                }
                SegmentedPillBar(listOf("Local", "Library", "Clean"), activeTab, { activeTab = it }, modifier = Modifier.weight(1f))
                if (activeTab == 0 && currentPath != null) {
                    ThumbIconButton(Icons.AutoMirrored.Rounded.Sort, "View & Sort", { showViewSortSheet = true }, size = 40.dp)
                    ThumbIconButton(Icons.Rounded.CreateNewFolder, "New Folder", { showNewFolderDialog = true }, size = 40.dp)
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
                Text("View & Sort Files", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                SegmentedPillBar(
                    options = listOf("List", "Grid"),
                    selectedIndex = if (viewMode == MediaViewMode.LIST) 0 else 1,
                    onSelect = { onChangeViewMode(if (it == 0) MediaViewMode.LIST else MediaViewMode.GRID) },
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("SORT BY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FileSortBy.entries.forEach { s ->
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

    if (showNewFolderDialog && currentPath != null) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("New Folder") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Folder name") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    val dir = currentPath ?: return@Button
                    scope.launch { fileRepo.createFolder(dir, name); reloadDir(dir) }
                    showNewFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        var newName by remember { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = { scope.launch { fileRepo.rename(target.path, newName); reloadDir(currentPath) }; renameTarget = null }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    if (showTrashSheet) {
        AlertDialog(
            onDismissRequest = { showTrashSheet = false },
            title = { Text("Recycle Bin (${trashItems.size})") },
            text = {
                if (trashItems.isEmpty()) Text("Recycle bin is empty.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    trashItems.take(8).forEach { entry ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                Text(Formatters.bytes(entry.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { scope.launch { trashRepo.restore(entry); trashItems = trashRepo.listTrash(); onRefreshMedia() } }) {
                                Icon(Icons.Rounded.RestoreFromTrash, "Restore")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (trashItems.isNotEmpty()) TextButton(onClick = { scope.launch { trashRepo.emptyTrash(); trashItems = emptyList() } }) { Text("Empty Bin") }
            },
            dismissButton = { TextButton(onClick = { showTrashSheet = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun StorageHeroCard(storage: StorageBreakdown, onCleanClick: () -> Unit) {
    GlassCard(cornerRadius = 24.dp) {
        Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            SegmentedStorageRing(
                usedFraction = storage.usedFraction,
                segments = listOf(
                    storage.imagesBytes.toFloat() to MaterialTheme.colorScheme.onSurface,
                    storage.videosBytes.toFloat() to MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    storage.audioBytes.toFloat() to MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    (storage.docsBytes + storage.apkBytes).toFloat() to MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                ),
                centerPrimary = "${(storage.usedFraction * 100).toInt()}%",
                centerSecondary = "${Formatters.bytes(storage.usedBytes)} / ${Formatters.bytes(storage.totalBytes)}",
                modifier = Modifier.size(116.dp),
                strokeWidth = 9.dp
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StorageLegendRow("Images", Formatters.bytes(storage.imagesBytes), MaterialTheme.colorScheme.onSurface)
                StorageLegendRow("Videos", Formatters.bytes(storage.videosBytes), MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                StorageLegendRow("Audio", Formatters.bytes(storage.audioBytes), MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
                StorageLegendRow("Docs/APK", Formatters.bytes(storage.docsBytes + storage.apkBytes), MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                Spacer(Modifier.height(4.dp))
                Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape, modifier = Modifier.fillMaxWidth().clickable(onClick = onCleanClick)) {
                    Text("CLEAN", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(vertical = 8.dp), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun StorageLegendRow(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(7.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun QuickPlaceTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).border(0.8.dp, MaterialTheme.colorScheme.outline, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun FileEntryRow(entry: FileEntry, selected: Boolean, onClick: () -> Unit) {
    val icon = fileIcon(entry)
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val sub = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg)
            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (entry.isDirectory) "${entry.childCount} items" else Formatters.bytes(entry.sizeBytes), style = MaterialTheme.typography.bodySmall, color = sub)
        }
        if (selected) Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun FileGridCard(entry: FileEntry, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier.aspectRatio(0.95f).clip(RoundedCornerShape(14.dp)).background(bg)
            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(fileIcon(entry), null, tint = fg, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(6.dp))
        Text(entry.name, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

private fun fileIcon(entry: FileEntry): ImageVector = when {
    entry.isDirectory -> Icons.Rounded.Folder
    entry.mimeType.startsWith("image/") -> Icons.Rounded.Image
    entry.mimeType.startsWith("video/") -> Icons.Rounded.VideoFile
    entry.mimeType.startsWith("audio/") -> Icons.Rounded.AudioFile
    entry.extension == "apk" -> Icons.Rounded.Android
    entry.extension in setOf("zip", "rar", "7z", "tar") -> Icons.Rounded.Archive
    else -> Icons.Rounded.Description
}

private fun openFileSmart(
    context: android.content.Context,
    entry: FileEntry,
    visual: List<MediaItem>,
    audio: List<MediaItem>,
    onOpenMedia: (MediaItem, List<MediaItem>) -> Unit,
    onEditAudio: (MediaItem) -> Unit
) {
    visual.firstOrNull { it.path == entry.path }?.let { onOpenMedia(it, visual); return }
    audio.firstOrNull { it.path == entry.path }?.let { onEditAudio(it); return }
    runCatching {
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(entry.path))
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, entry.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    }.onFailure { Toast.makeText(context, "No app available for .${entry.extension}", Toast.LENGTH_SHORT).show() }
}
