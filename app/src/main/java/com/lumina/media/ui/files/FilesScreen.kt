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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.lumina.media.core.ui.EmptyStateView
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.LocalHazeState
import com.lumina.media.core.ui.PermissionHelper
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.ui.SegmentedStorageRing
import com.lumina.media.core.ui.ThumbIconButton
import com.lumina.media.core.ui.liquidGlass
import com.lumina.media.core.util.BatchRenameMode
import com.lumina.media.core.util.BatchRenameSpec
import com.lumina.media.core.util.FileRenameHelper
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.core.util.MediaSorter
import com.lumina.media.core.util.RenameCase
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
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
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
    val gridState = rememberLazyGridState()
    val filesHaze = remember { HazeState() }

    var activeTab by remember { mutableIntStateOf(0) }
    val rootPath = remember { fileRepo.rootDir.absolutePath }
    var currentPath by remember { mutableStateOf<String?>(null) }
    var rawEntries by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var folderQuery by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var searchWholeStorage by remember { mutableStateOf(true) }
    var searchTypeFilter by remember { mutableStateOf("All") }
    var globalResults by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var globalSearching by remember { mutableStateOf(false) }

    var selectModeActive by remember { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectModeActive || selectedPaths.isNotEmpty()

    var clipboardPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var clipboardIsMove by remember { mutableStateOf(false) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showViewSortSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var showMultiRenameDialog by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var trashItems by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }

    var scanning by remember { mutableStateOf(false) }
    var duplicates by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var topFolders by remember { mutableStateOf<List<Pair<FileEntry, Long>>>(emptyList()) }
    var emptyDirs by remember { mutableStateOf<List<File>>(emptyList()) }
    var selectedCat by remember { mutableStateOf<String?>(null) }

    val isGlobalSearchActive = activeTab == 0 && searchOpen && searchWholeStorage && folderQuery.isNotBlank()

    LaunchedEffect(folderQuery, searchWholeStorage, searchOpen, showHidden) {
        if (!searchOpen || !searchWholeStorage || folderQuery.isBlank()) {
            globalResults = emptyList()
            globalSearching = false
            return@LaunchedEffect
        }
        globalSearching = true
        delay(220L)
        globalResults = fileRepo.searchWholeStorage(context, rootPath, folderQuery, showHidden)
        globalSearching = false
    }

    val entries = remember(rawEntries, globalResults, isGlobalSearchActive, searchTypeFilter, sortBy, folderQuery) {
        val base = if (isGlobalSearchActive) {
            when (searchTypeFilter) {
                "Photos" -> globalResults.filter { !it.isDirectory && it.mimeType.startsWith("image/") }
                "Videos" -> globalResults.filter { !it.isDirectory && it.mimeType.startsWith("video/") }
                "Audio" -> globalResults.filter { !it.isDirectory && it.mimeType.startsWith("audio/") }
                "Docs" -> globalResults.filter { !it.isDirectory && it.extension in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "zip", "rar", "7z") }
                "APK" -> globalResults.filter { !it.isDirectory && it.extension == "apk" }
                "Folders" -> globalResults.filter { it.isDirectory }
                else -> globalResults
            }
        } else {
            if (folderQuery.isBlank()) rawEntries else rawEntries.filter { it.name.contains(folderQuery, ignoreCase = true) }
        }
        MediaSorter.sortFiles(base, sortBy)
    }
    val hasAllFiles = PermissionHelper.hasAllFilesAccess()

    fun clearSelection() {
        selectedPaths = emptySet()
        selectModeActive = false
    }

    fun toggleSelect(path: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        selectedPaths = if (path in selectedPaths) selectedPaths - path else selectedPaths + path
        if (selectedPaths.isNotEmpty()) selectModeActive = true
    }

    fun reloadDir(path: String?) {
        if (path == null) return
        scope.launch { rawEntries = fileRepo.listDirectory(path, showHidden) }
    }

    LaunchedEffect(currentPath, showHidden) {
        reloadDir(currentPath)
        clearSelection()
    }
    LaunchedEffect(showTrashSheet) { if (showTrashSheet) trashItems = trashRepo.listTrash() }

    BackHandler(enabled = selectionMode || searchOpen || (activeTab == 0 && currentPath != null) || (activeTab == 1 && selectedCat != null)) {
        when {
            selectionMode -> clearSelection()
            searchOpen -> { searchOpen = false; folderQuery = ""; searchTypeFilter = "All" }
            activeTab == 1 && selectedCat != null -> selectedCat = null
            activeTab == 0 && currentPath != null -> {
                val parent = File(currentPath!!).parentFile
                currentPath = if (parent != null && parent.absolutePath.startsWith(rootPath) && currentPath != rootPath) parent.absolutePath else null
            }
        }
    }

    var autoScrollList by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(autoScrollList) {
        while (autoScrollList != 0f) { listState.scrollBy(autoScrollList); delay(16L) }
    }
    var autoScrollGrid by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(autoScrollGrid) {
        while (autoScrollGrid != 0f) { gridState.scrollBy(autoScrollGrid); delay(16L) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().haze(filesHaze)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(
                text = when {
                    selectionMode -> "${selectedPaths.size} Selected"
                    isGlobalSearchActive -> if (globalSearching) "Searching…" else "${entries.size} Found"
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
                    selectionMode -> "Tap or slide finger to select files"
                    isGlobalSearchActive -> "Whole storage · \"$folderQuery\" · $searchTypeFilter"
                    activeTab == 0 && currentPath != null -> "${entries.size} items · ${viewMode.label} · ${sortBy.label}"
                    activeTab == 1 -> "Smart media categories"
                    activeTab == 2 -> "Duplicates, folders & clutter"
                    else -> "Storage & local files"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                0 -> {
                    if (isGlobalSearchActive) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (globalSearching) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(2.dp).clip(CircleShape),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)
                                )
                            }
                            if (entries.isEmpty() && !globalSearching) {
                                EmptyStateView(
                                    icon = Icons.Rounded.Search,
                                    title = "No matches in storage",
                                    subtitle = "Try another filename, extension, or filter.",
                                    modifier = Modifier.weight(1f).padding(bottom = 140.dp)
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 220.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(entries, key = { it.path }) { entry ->
                                        val isSel = entry.path in selectedPaths
                                        val relParent = File(entry.path).parentFile?.absolutePath
                                            ?.removePrefix(rootPath)?.trim('/')
                                            ?.ifEmpty { "Main Storage" } ?: "Storage"
                                        FileEntryRow(
                                            entry = entry,
                                            selected = isSel,
                                            selectionMode = selectionMode,
                                            subtitleOverride = "$relParent · ${if (entry.isDirectory) "${entry.childCount} items" else Formatters.bytes(entry.sizeBytes)}",
                                            onClick = {
                                                if (selectionMode) toggleSelect(entry.path)
                                                else if (entry.isDirectory) {
                                                    currentPath = entry.path
                                                    searchOpen = false
                                                    folderQuery = ""
                                                } else openFileSmart(context, entry, visualMedia, audioMedia, onOpenMediaItem, onEditAudio)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else if (currentPath == null) {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (storage != null) item { StorageHeroCard(storage = storage, onCleanClick = { activeTab = 2 }) }
                            if (!hasAllFiles) {
                                item {
                                    GlassCard(cornerRadius = 18.dp) {
                                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("All Files Access", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                                Text("Enable to browse, select, multi-rename, move & zip anywhere.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                        Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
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
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { currentPath = path; clearSelection() }.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            if (entries.isEmpty()) {
                                EmptyStateView(
                                    icon = Icons.Rounded.Folder,
                                    title = "Empty folder",
                                    subtitle = if (hasAllFiles) "Tap + below to create a folder or paste." else "Enable All Files Access to read system folders.",
                                    modifier = Modifier.weight(1f).padding(bottom = 140.dp)
                                )
                            } else if (viewMode == MediaViewMode.GRID) {
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Fixed(3),
                                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 220.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .pointerInput(entries) {
                                            var dragAdds = true
                                            val touched = mutableSetOf<String>()
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { start ->
                                                    touched.clear()
                                                    val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                                        start.x >= info.offset.x && start.x <= info.offset.x + info.size.width &&
                                                            start.y >= info.offset.y && start.y <= info.offset.y + info.size.height
                                                    }?.key as? String
                                                    if (hit != null) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        selectModeActive = true
                                                        dragAdds = hit !in selectedPaths
                                                        selectedPaths = if (dragAdds) selectedPaths + hit else selectedPaths - hit
                                                        touched.add(hit)
                                                    }
                                                },
                                                onDragEnd = { autoScrollGrid = 0f; touched.clear() },
                                                onDragCancel = { autoScrollGrid = 0f; touched.clear() },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val y = change.position.y
                                                    autoScrollGrid = when {
                                                        y < 80f -> -16f
                                                        y > size.height - 80f -> 16f
                                                        else -> 0f
                                                    }
                                                    val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                                        change.position.x >= info.offset.x && change.position.x <= info.offset.x + info.size.width &&
                                                            change.position.y >= info.offset.y && change.position.y <= info.offset.y + info.size.height
                                                    }?.key as? String
                                                    if (hit != null && touched.add(hit)) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedPaths = if (dragAdds) selectedPaths + hit else selectedPaths - hit
                                                    }
                                                }
                                            )
                                        }
                                ) {
                                    items(entries, key = { it.path }) { entry ->
                                        val isSel = entry.path in selectedPaths
                                        FileGridCard(
                                            entry = entry,
                                            selected = isSel,
                                            selectionMode = selectionMode,
                                            onClick = {
                                                if (selectionMode) toggleSelect(entry.path)
                                                else if (entry.isDirectory) currentPath = entry.path
                                                else openFileSmart(context, entry, visualMedia, audioMedia, onOpenMediaItem, onEditAudio)
                                            }
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 220.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .pointerInput(entries) {
                                            var dragAdds = true
                                            val touched = mutableSetOf<String>()
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { start ->
                                                    touched.clear()
                                                    val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                                                        start.y >= it.offset && start.y <= it.offset + it.size
                                                    }?.key as? String
                                                    if (hit != null) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        selectModeActive = true
                                                        dragAdds = hit !in selectedPaths
                                                        selectedPaths = if (dragAdds) selectedPaths + hit else selectedPaths - hit
                                                        touched.add(hit)
                                                    }
                                                },
                                                onDragEnd = { autoScrollList = 0f; touched.clear() },
                                                onDragCancel = { autoScrollList = 0f; touched.clear() },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val y = change.position.y
                                                    autoScrollList = when {
                                                        y < 80f -> -16f
                                                        y > size.height - 80f -> 16f
                                                        else -> 0f
                                                    }
                                                    val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                                                        y >= it.offset && y <= it.offset + it.size
                                                    }?.key as? String
                                                    if (hit != null && touched.add(hit)) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedPaths = if (dragAdds) selectedPaths + hit else selectedPaths - hit
                                                    }
                                                }
                                            )
                                        }
                                ) {
                                    items(entries, key = { it.path }) { entry ->
                                        val isSel = entry.path in selectedPaths
                                        FileEntryRow(
                                            entry = entry,
                                            selected = isSel,
                                            selectionMode = selectionMode,
                                            onClick = {
                                                if (selectionMode) toggleSelect(entry.path)
                                                else if (entry.isDirectory) currentPath = entry.path
                                                else openFileSmart(context, entry, visualMedia, audioMedia, onOpenMediaItem, onEditAudio)
                                            }
                                        )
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
                        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 220.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                            val cats = listOf(
                                Triple("Images", "${photos.size} · ${Formatters.bytes(photos.sumOf { it.sizeBytes })}", Icons.Rounded.Image),
                                Triple("Videos", "${videos.size} · ${Formatters.bytes(videos.sumOf { it.sizeBytes })}", Icons.Rounded.VideoLibrary),
                                Triple("Audio", "${audioMedia.size} · ${Formatters.bytes(audioMedia.sumOf { it.sizeBytes })}", Icons.Rounded.LibraryMusic),
                                Triple("Large Files (>25 MB)", "${large.size} · ${Formatters.bytes(large.sumOf { it.sizeBytes })}", Icons.AutoMirrored.Rounded.InsertDriveFile)
                            )
                            items(cats) { (title, sub, icon) ->
                                GlassCard(cornerRadius = 18.dp, onClick = { selectedCat = title }) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(modifier = Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                                            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                                        }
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
                        LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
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
                    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 220.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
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
                                        shape = CircleShape, modifier = Modifier.fillMaxWidth()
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
                            item { Text("${duplicates.size} Duplicate Groups · Save ${Formatters.bytes(duplicates.sumOf { it.reclaimableBytes })}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground) }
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
                                            color = MaterialTheme.colorScheme.onSurface, trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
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

        } // end Column.haze(filesHaze)

        // Floating REAL GPU-blurred Liquid Glass Explorer Dock (clears FloatingBottomNav!)
        CompositionLocalProvider(LocalHazeState provides filesHaze) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, bottom = 82.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(visible = searchOpen && activeTab == 0 && !selectionMode) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (currentPath != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChipPill("All Storage", searchWholeStorage, { searchWholeStorage = true }, blurBackdrop = true)
                            FilterChipPill("This Folder", !searchWholeStorage, { searchWholeStorage = false; searchTypeFilter = "All" }, blurBackdrop = true)
                        }
                    }
                    if (searchWholeStorage || currentPath == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("All", "Photos", "Videos", "Audio", "Docs", "APK", "Folders").forEach { kind ->
                                FilterChipPill(kind, searchTypeFilter == kind, { searchTypeFilter = kind }, blurBackdrop = true)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = folderQuery,
                        onValueChange = { folderQuery = it },
                        placeholder = {
                            Text(
                                if (searchWholeStorage || currentPath == null) "Search whole storage…" else "Filter this folder…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.76f)
                        ),
                        trailingIcon = {
                            Icon(
                                Icons.Rounded.Close,
                                "Close",
                                modifier = Modifier.clickable {
                                    if (folderQuery.isNotEmpty()) folderQuery = ""
                                    else { searchOpen = false; searchTypeFilter = "All" }
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            AnimatedVisibility(visible = clipboardPaths.isNotEmpty() && activeTab == 0 && currentPath != null) {
                GlassCard(cornerRadius = 20.dp, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, blurBackdrop = true) {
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

            // Full Batch Action Bar (Copy, Move, Single/Multi-Rename, Share, Zip, Delete, Select All!)
            AnimatedVisibility(visible = selectionMode && activeTab == 0) {
                GlassCard(cornerRadius = 22.dp, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, blurBackdrop = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BatchActionChip(Icons.Rounded.Close, "Done") { clearSelection() }
                        BatchActionChip(Icons.Rounded.SelectAll, if (selectedPaths.size == entries.size && entries.isNotEmpty()) "None" else "All") {
                            selectedPaths = if (selectedPaths.size == entries.size) emptySet() else entries.map { it.path }.toSet()
                            selectModeActive = true
                        }
                        if (selectedPaths.isNotEmpty()) {
                            BatchActionChip(Icons.Rounded.DriveFileRenameOutline, if (selectedPaths.size >= 2) "Multi-Rename" else "Rename") {
                                if (selectedPaths.size == 1) {
                                    renameTarget = entries.firstOrNull { it.path == selectedPaths.first() }
                                } else {
                                    showMultiRenameDialog = true
                                }
                            }
                            BatchActionChip(Icons.Rounded.ContentCopy, "Copy") {
                                clipboardPaths = selectedPaths.toList(); clipboardIsMove = false; clearSelection()
                                Toast.makeText(context, "Copied — open target folder & Paste", Toast.LENGTH_SHORT).show()
                            }
                            BatchActionChip(Icons.Rounded.ContentCut, "Move") {
                                clipboardPaths = selectedPaths.toList(); clipboardIsMove = true; clearSelection()
                                Toast.makeText(context, "Ready to move — open target folder & Paste", Toast.LENGTH_SHORT).show()
                            }
                            BatchActionChip(Icons.Rounded.Share, "Share") {
                                val uris = selectedPaths.mapNotNull { p ->
                                    val f = File(p)
                                    if (f.isFile) runCatching { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f) }.getOrNull()
                                    else null
                                }
                                if (uris.isNotEmpty()) MediaSaver.shareMultiple(context, uris)
                                else Toast.makeText(context, "Select files to share", Toast.LENGTH_SHORT).show()
                            }
                            BatchActionChip(Icons.Rounded.Archive, "ZIP") {
                                val paths = selectedPaths.toList(); val dir = currentPath ?: rootPath
                                scope.launch {
                                    val ok = fileRepo.zipFiles(paths, File(dir, "YouExplore_${Formatters.fileStamp()}.zip").absolutePath)
                                    Toast.makeText(context, if (ok) "ZIP created" else "ZIP failed", Toast.LENGTH_SHORT).show()
                                    clearSelection(); reloadDir(dir)
                                }
                            }
                            BatchActionChip(Icons.Rounded.DeleteOutline, "Del") {
                                val paths = selectedPaths.toList()
                                scope.launch {
                                    paths.forEach { p -> if (File(p).isFile) trashRepo.moveToTrash(p) else fileRepo.deletePermanent(listOf(p)) }
                                    Toast.makeText(context, "Removed ${paths.size}", Toast.LENGTH_SHORT).show()
                                    clearSelection(); reloadDir(currentPath); onRefreshMedia()
                                }
                            }
                        }
                    }
                }
            }

            // Non-overlapping two-row dock inside folders/categories so narrow phones never clip tabs
            if ((activeTab == 0 && (currentPath != null || isGlobalSearchActive)) || (activeTab == 1 && selectedCat != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThumbIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", {
                        when {
                            isGlobalSearchActive -> { searchOpen = false; folderQuery = ""; searchTypeFilter = "All"; clearSelection() }
                            activeTab == 1 -> selectedCat = null
                            else -> {
                                val parent = File(currentPath!!).parentFile
                                currentPath = if (parent != null && parent.absolutePath.startsWith(rootPath) && currentPath != rootPath) parent.absolutePath else null
                                clearSelection()
                            }
                        }
                    }, size = 40.dp, blurBackdrop = true)
                    if (activeTab == 0) {
                        val pillFg = if (selectionMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        val pillMod = if (selectionMode) {
                            Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(0.8.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        } else {
                            Modifier
                                .height(40.dp)
                                .liquidGlass(shape = CircleShape, useBackdropBlur = true, blurRadius = 20.dp)
                        }
                        Box(
                            modifier = pillMod.clickable { if (selectionMode) clearSelection() else selectModeActive = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Checklist, null, tint = pillFg, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (selectionMode) "Done" else "Select",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = pillFg,
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        ThumbIconButton(Icons.Rounded.Search, "Search Storage", { searchOpen = !searchOpen; if (!searchOpen) { folderQuery = ""; searchTypeFilter = "All" } }, active = searchOpen, size = 40.dp, blurBackdrop = true)
                        ThumbIconButton(Icons.AutoMirrored.Rounded.Sort, "View & Sort", { showViewSortSheet = true }, size = 40.dp, blurBackdrop = true)
                        if (currentPath != null) {
                            ThumbIconButton(Icons.Rounded.CreateNewFolder, "New Folder", { showNewFolderDialog = true }, size = 40.dp, blurBackdrop = true)
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SegmentedPillBar(listOf("Local", "Library", "Clean"), activeTab, { activeTab = it }, blurBackdrop = true, modifier = Modifier.weight(1f))
                if (activeTab == 0 && currentPath == null && !isGlobalSearchActive) {
                    ThumbIconButton(Icons.Rounded.Search, "Search All Storage", {
                        searchWholeStorage = true
                        searchOpen = !searchOpen
                        if (!searchOpen) { folderQuery = ""; searchTypeFilter = "All" }
                    }, active = searchOpen, size = 42.dp, blurBackdrop = true)
                }
            }
        }
        } // end CompositionLocalProvider(LocalHazeState)
    }

    // Multi-Rename Studio Dialog with Live Before -> After Preview!
    if (showMultiRenameDialog) {
        val selectedEntries = remember(entries, selectedPaths) { entries.filter { it.path in selectedPaths } }
        MultiRenameDialog(
            entries = selectedEntries,
            onDismiss = { showMultiRenameDialog = false },
            onApply = { pairs ->
                showMultiRenameDialog = false
                scope.launch {
                    val count = fileRepo.renameBatch(pairs)
                    Toast.makeText(context, "Renamed $count item(s)", Toast.LENGTH_SHORT).show()
                    clearSelection()
                    reloadDir(currentPath)
                    onRefreshMedia()
                }
            }
        )
    }

    if (showViewSortSheet) {
        ModalBottomSheet(onDismissRequest = { showViewSortSheet = false }, containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("View & Sort Files", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                SegmentedPillBar(listOf("List", "Grid"), if (viewMode == MediaViewMode.LIST) 0 else 1, { onChangeViewMode(if (it == 0) MediaViewMode.LIST else MediaViewMode.GRID) }, modifier = Modifier.fillMaxWidth())
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("SORT BY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FileSortBy.entries.forEach { s ->
                    val active = sortBy == s
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { onChangeSort(s); showViewSortSheet = false }.padding(horizontal = 14.dp, vertical = 11.dp),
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
                Button(onClick = { val dir = currentPath ?: return@Button; scope.launch { fileRepo.createFolder(dir, name); reloadDir(dir) }; showNewFolderDialog = false }) { Text("Create") }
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
                Button(onClick = { scope.launch { fileRepo.rename(target.path, newName); clearSelection(); reloadDir(currentPath) }; renameTarget = null }) { Text("Save") }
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
            confirmButton = { if (trashItems.isNotEmpty()) TextButton(onClick = { scope.launch { trashRepo.emptyTrash(); trashItems = emptyList() } }) { Text("Empty Bin") } },
            dismissButton = { TextButton(onClick = { showTrashSheet = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun BatchActionChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun MultiRenameDialog(
    entries: List<FileEntry>,
    onDismiss: () -> Unit,
    onApply: (List<Pair<String, String>>) -> Unit
) {
    var spec by remember { mutableStateOf(BatchRenameSpec()) }
    val previews = remember(entries, spec) {
        FileRenameHelper.preview(
            originalNames = entries.map { it.name },
            spec = spec,
            isDirectoryFlags = entries.map { it.isDirectory }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Multi-Rename (${entries.size} items)") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BatchRenameMode.entries.forEach { m ->
                        FilterChipPill(m.label, spec.mode == m, { spec = spec.copy(mode = m) })
                    }
                }
                when (spec.mode) {
                    BatchRenameMode.PATTERN -> {
                        OutlinedTextField(value = spec.patternBase, onValueChange = { spec = spec.copy(patternBase = it) }, label = { Text("Name (use {n} for number)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChipPill("01", spec.padDigits == 2, { spec = spec.copy(padDigits = 2) })
                            FilterChipPill("001", spec.padDigits == 3, { spec = spec.copy(padDigits = 3) })
                            FilterChipPill("Start 0", spec.startIndex == 0, { spec = spec.copy(startIndex = 0) })
                            FilterChipPill("Start 1", spec.startIndex == 1, { spec = spec.copy(startIndex = 1) })
                        }
                    }
                    BatchRenameMode.PREFIX_SUFFIX -> {
                        OutlinedTextField(value = spec.prefix, onValueChange = { spec = spec.copy(prefix = it) }, label = { Text("Prefix (before name)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = spec.suffix, onValueChange = { spec = spec.copy(suffix = it) }, label = { Text("Suffix (before extension)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    BatchRenameMode.FIND_REPLACE -> {
                        OutlinedTextField(value = spec.findText, onValueChange = { spec = spec.copy(findText = it) }, label = { Text("Find text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = spec.replaceText, onValueChange = { spec = spec.copy(replaceText = it) }, label = { Text("Replace with") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ignore case", style = MaterialTheme.typography.labelLarge)
                            Switch(checked = spec.ignoreCase, onCheckedChange = { spec = spec.copy(ignoreCase = it) })
                        }
                    }
                    BatchRenameMode.CASE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RenameCase.entries.forEach { c ->
                                FilterChipPill(c.label, spec.renameCase == c, { spec = spec.copy(renameCase = c) })
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("PREVIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                previews.take(10).forEach { (old, new) ->
                    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(8.dp)) {
                        Text(old, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("→ $new", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (previews.size > 10) {
                    Text("+ ${previews.size - 10} more…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val mapped = entries.zip(previews).map { (e, pair) -> e.path to pair.second }
                onApply(mapped)
            }) { Text("Rename All") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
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
                modifier = Modifier.size(116.dp), strokeWidth = 9.dp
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
private fun FileEntryRow(
    entry: FileEntry,
    selected: Boolean,
    selectionMode: Boolean,
    subtitleOverride: String? = null,
    onClick: () -> Unit
) {
    val icon = fileIcon(entry)
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val sub = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg)
            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Box(
                modifier = Modifier.size(22.dp).clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.onPrimary else Color.Transparent)
                    .border(1.5.dp, fg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(10.dp))
        }
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(9.dp))
                .background(if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
            if (!entry.isDirectory && entry.mimeType.startsWith("image/")) {
                AsyncImage(
                    model = File(entry.path),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp))
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = subtitleOverride ?: if (entry.isDirectory) "${entry.childCount} items"
                else if (entry.extension.isNotBlank()) "${Formatters.bytes(entry.sizeBytes)} · .${entry.extension.uppercase()}"
                else Formatters.bytes(entry.sizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = sub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FileGridCard(
    entry: FileEntry,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val isImage = !entry.isDirectory && entry.mimeType.startsWith("image/")
    Box(
        modifier = Modifier.aspectRatio(0.95f).clip(RoundedCornerShape(14.dp)).background(bg)
            .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        if (isImage) {
            AsyncImage(
                model = File(entry.path),
                contentDescription = entry.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(if (selected) 3.dp else 0.dp).clip(RoundedCornerShape(12.dp))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(entry.name, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(fileIcon(entry), null, tint = fg, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(6.dp))
                Text(entry.name, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
        if (selectionMode) {
            val checkBg = if (selected) Color.White else Color.Black.copy(alpha = 0.45f)
            val checkBorder = if (selected) Color.White else if (isImage) Color.White else fg
            Box(
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape)
                    .background(checkBg)
                    .border(1.5.dp, checkBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(14.dp))
            }
        }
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
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(entry.path))
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, entry.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    }.onFailure { Toast.makeText(context, "No app available for .${entry.extension}", Toast.LENGTH_SHORT).show() }
}
