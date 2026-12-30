package com.lumina.media.ui.files

import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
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
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.lumina.media.core.theme.AmberAccent
import com.lumina.media.core.theme.CyanAccent
import com.lumina.media.core.theme.EmeraldAccent
import com.lumina.media.core.theme.IndigoPrimary
import com.lumina.media.core.theme.PurpleAccent
import com.lumina.media.core.theme.RoseAccent
import com.lumina.media.core.ui.EmptyStateView
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.PermissionHelper
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.ui.SegmentedStorageRing
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.data.model.DuplicateGroup
import com.lumina.media.data.model.FileEntry
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.model.MediaKind
import com.lumina.media.data.model.StorageBreakdown
import com.lumina.media.data.model.TrashEntry
import com.lumina.media.data.repo.FileExplorerRepository
import com.lumina.media.data.repo.TrashRepository
import com.lumina.media.engine.cleaner.DuplicateCleanerEngine
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun FilesScreen(
    storage: StorageBreakdown?,
    visualMedia: List<MediaItem>,
    audioMedia: List<MediaItem>,
    showHidden: Boolean,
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
    var activeTab by remember { mutableIntStateOf(0) } // 0 Local, 1 Library, 2 Clean
    val rootPath = remember { fileRepo.rootDir.absolutePath }
    var currentPath by remember { mutableStateOf<String?>(null) } // null = Cx-style dashboard!
    var entries by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var clipboardPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var clipboardIsMove by remember { mutableStateOf(false) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var trashItems by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }

    // Cleaner state
    var scanning by remember { mutableStateOf(false) }
    var duplicates by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var topFolders by remember { mutableStateOf<List<Pair<FileEntry, Long>>>(emptyList()) }
    var emptyDirs by remember { mutableStateOf<List<File>>(emptyList()) }

    val hasAllFiles = PermissionHelper.hasAllFilesAccess()

    fun reloadDir(path: String?) {
        if (path == null) return
        scope.launch {
            entries = fileRepo.listDirectory(path, showHidden)
        }
    }

    LaunchedEffect(currentPath, showHidden) {
        reloadDir(currentPath)
    }

    LaunchedEffect(showTrashSheet) {
        if (showTrashSheet) trashItems = trashRepo.listTrash()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (currentPath != null && activeTab == 0) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = {
                        val parent = File(currentPath!!).parentFile
                        currentPath = if (parent != null && parent.absolutePath.startsWith(rootPath) && currentPath != rootPath) {
                            parent.absolutePath
                        } else null
                        selectedPaths = emptySet()
                    }) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Up")
                    }
                    Column {
                        Text(
                            text = if (currentPath == rootPath) "Main Storage" else File(currentPath!!).name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entries.size} items",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { showNewFolderDialog = true }) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New folder")
                }
            } else {
                Column {
                    Text(
                        text = "Explorer",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Files, storage & smart cleaner",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Segmented tabs (Cx File Explorer evolved!)
        SegmentedPillBar(
            options = listOf("Local", "Library", "Clean"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp)
        )

        // Floating clipboard paste banner
        AnimatedVisibility(visible = clipboardPaths.isNotEmpty() && activeTab == 0 && currentPath != null) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                cornerRadius = 14.dp,
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${clipboardPaths.size} item(s) ready to ${if (clipboardIsMove) "move" else "copy"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { clipboardPaths = emptyList() }) { Text("Cancel") }
                    Button(
                        onClick = {
                            val dest = currentPath ?: return@Button
                            scope.launch {
                                val done = if (clipboardIsMove) {
                                    fileRepo.move(clipboardPaths, dest)
                                } else {
                                    fileRepo.copy(clipboardPaths, dest)
                                }
                                Toast.makeText(context, "$done item(s) done", Toast.LENGTH_SHORT).show()
                                clipboardPaths = emptyList()
                                reloadDir(dest)
                                onRefreshMedia()
                            }
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Paste")
                    }
                }
            }
        }

        // Batch selection bar inside directory browser
        AnimatedVisibility(visible = selectedPaths.isNotEmpty() && activeTab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    clipboardPaths = selectedPaths.toList()
                    clipboardIsMove = false
                    selectedPaths = emptySet()
                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                }) { Icon(Icons.Rounded.ContentCopy, "Copy") }
                IconButton(onClick = {
                    clipboardPaths = selectedPaths.toList()
                    clipboardIsMove = true
                    selectedPaths = emptySet()
                    Toast.makeText(context, "Ready to move", Toast.LENGTH_SHORT).show()
                }) { Icon(Icons.Rounded.ContentCut, "Move") }
                if (selectedPaths.size == 1) {
                    IconButton(onClick = {
                        renameTarget = entries.firstOrNull { it.path == selectedPaths.first() }
                        selectedPaths = emptySet()
                    }) { Icon(Icons.Rounded.DriveFileRenameOutline, "Rename") }
                }
                IconButton(onClick = {
                    val paths = selectedPaths.toList()
                    val dir = currentPath ?: rootPath
                    scope.launch {
                        val zipPath = File(dir, "Archive_${Formatters.fileStamp()}.zip").absolutePath
                        val ok = fileRepo.zipFiles(paths, zipPath)
                        Toast.makeText(context, if (ok) "ZIP created" else "ZIP failed", Toast.LENGTH_SHORT).show()
                        selectedPaths = emptySet()
                        reloadDir(dir)
                    }
                }) { Icon(Icons.Rounded.Archive, "Zip") }
                IconButton(onClick = {
                    val paths = selectedPaths.toList()
                    scope.launch {
                        var trashed = 0
                        paths.forEach { p ->
                            if (File(p).isFile && trashRepo.moveToTrash(p)) trashed++
                            else fileRepo.deletePermanent(listOf(p))
                        }
                        Toast.makeText(context, "Removed ${paths.size} item(s)", Toast.LENGTH_SHORT).show()
                        selectedPaths = emptySet()
                        reloadDir(currentPath)
                        onRefreshMedia()
                    }
                }) { Icon(Icons.Rounded.DeleteOutline, "Delete", tint = RoseAccent) }
            }
        }

        when (activeTab) {
            0 -> {
                if (currentPath == null) {
                    // Modernized Cx File Explorer Overview Dashboard
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (storage != null) {
                            item {
                                StorageHeroCard(
                                    storage = storage,
                                    onCleanClick = { activeTab = 2 }
                                )
                            }
                        }

                        if (!hasAllFiles) {
                            item {
                                GlassCard(
                                    cornerRadius = 18.dp,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Unlock Full File Explorer", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "Allow All Files Access to browse, move, rename & zip any folder.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Button(
                                            onClick = { PermissionHelper.openAllFilesSettings(context) },
                                            shape = CircleShape
                                        ) {
                                            Text("Allow")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            GlassCard(cornerRadius = 22.dp) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp, horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    QuickPlaceTile(Icons.Rounded.Smartphone, "Main", AmberAccent) {
                                        currentPath = rootPath
                                    }
                                    QuickPlaceTile(Icons.Rounded.Download, "Downloads", CyanAccent) {
                                        currentPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
                                    }
                                    QuickPlaceTile(Icons.Rounded.PhotoCamera, "Camera", IndigoPrimary) {
                                        currentPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).absolutePath
                                    }
                                    QuickPlaceTile(Icons.Rounded.DeleteOutline, "Trash", RoseAccent) {
                                        showTrashSheet = true
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                "Quick Folders",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        val quickDirs = listOf(
                            Triple("Pictures", Environment.DIRECTORY_PICTURES, IndigoPrimary),
                            Triple("Movies", Environment.DIRECTORY_MOVIES, CyanAccent),
                            Triple("Music", Environment.DIRECTORY_MUSIC, PurpleAccent),
                            Triple("Documents", Environment.DIRECTORY_DOCUMENTS, EmeraldAccent)
                        )
                        items(quickDirs) { (label, envDir, color) ->
                            val dir = Environment.getExternalStoragePublicDirectory(envDir)
                            GlassCard(
                                cornerRadius = 16.dp,
                                onClick = { currentPath = dir.absolutePath }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(color.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Folder, null, tint = color)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            dir.absolutePath.removePrefix(rootPath),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Breadcrumb chips
                    val crumbs = remember(currentPath) {
                        val rel = currentPath!!.removePrefix(rootPath).trim('/')
                        if (rel.isEmpty()) listOf("Main" to rootPath)
                        else {
                            val acc = mutableListOf("Main" to rootPath)
                            var cur = rootPath
                            rel.split('/').forEach { part ->
                                cur = "$cur/$part"
                                acc.add(part to cur)
                            }
                            acc
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        crumbs.forEachIndexed { idx, (label, path) ->
                            Text(
                                text = if (idx < crumbs.lastIndex) "$label  ›" else label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (idx == crumbs.lastIndex) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { currentPath = path; selectedPaths = emptySet() }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (entries.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.Folder,
                            title = "Folder is empty",
                            subtitle = if (hasAllFiles) "Create a folder or paste items here." else "Grant All Files Access in Local overview to view system folders.",
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 130.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(entries, key = { it.path }) { entry ->
                                val isSel = entry.path in selectedPaths
                                FileEntryRow(
                                    entry = entry,
                                    selected = isSel,
                                    onClick = {
                                        if (selectedPaths.isNotEmpty()) {
                                            selectedPaths = if (isSel) selectedPaths - entry.path else selectedPaths + entry.path
                                        } else if (entry.isDirectory) {
                                            currentPath = entry.path
                                        } else {
                                            openFileSmart(context, entry, visualMedia, audioMedia, onOpenMediaItem, onEditAudio)
                                        }
                                    },
                                    onLongClick = {
                                        selectedPaths = if (isSel) selectedPaths - entry.path else selectedPaths + entry.path
                                    }
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                // Library view (smart media buckets!)
                val photos = visualMedia.filter { it.kind == MediaKind.PHOTO }
                val videos = visualMedia.filter { it.kind == MediaKind.VIDEO }
                val large = (visualMedia + audioMedia).filter { it.sizeBytes > 25_000_000L }.sortedByDescending { it.sizeBytes }
                var selectedCat by remember { mutableStateOf<String?>(null) }

                if (selectedCat == null) {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        val cats = listOf(
                            Quad("Images", "${photos.size} photos · ${Formatters.bytes(photos.sumOf { it.sizeBytes })}", Icons.Rounded.Image, IndigoPrimary),
                            Quad("Videos", "${videos.size} clips · ${Formatters.bytes(videos.sumOf { it.sizeBytes })}", Icons.Rounded.VideoLibrary, CyanAccent),
                            Quad("Audio & Music", "${audioMedia.size} tracks · ${Formatters.bytes(audioMedia.sumOf { it.sizeBytes })}", Icons.Rounded.LibraryMusic, PurpleAccent),
                            Quad("Large Files (>25 MB)", "${large.size} items · ${Formatters.bytes(large.sumOf { it.sizeBytes })}", Icons.Rounded.InsertDriveFile, AmberAccent)
                        )
                        items(cats) { cat ->
                            GlassCard(cornerRadius = 18.dp, onClick = { selectedCat = cat.title }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(cat.color.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(cat.icon, null, tint = cat.color, modifier = Modifier.size(24.dp))
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.title, style = MaterialTheme.typography.titleMedium)
                                        Text(cat.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val list = when (selectedCat) {
                        "Images" -> photos
                        "Videos" -> videos
                        "Audio & Music" -> audioMedia
                        else -> large
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { selectedCat = null }) {
                                Icon(Icons.Rounded.ArrowBack, "Back")
                            }
                            Text(selectedCat!!, style = MaterialTheme.typography.titleMedium)
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 130.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(list, key = { "${it.kind}_${it.id}" }) { item ->
                                GlassCard(
                                    cornerRadius = 14.dp,
                                    onClick = {
                                        if (item.kind == MediaKind.AUDIO) onEditAudio(item)
                                        else onOpenMediaItem(item, list)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (item.kind != MediaKind.AUDIO) {
                                            AsyncImage(
                                                model = item.uri,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(PurpleAccent.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.AudioFile, null, tint = PurpleAccent)
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            }

            2 -> {
                // Smart Cleaner & Storage Analyzer tab
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item {
                        GlassCard(cornerRadius = 22.dp) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CleaningServices, null, tint = CyanAccent, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Smart Cleaner", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            "Perceptual duplicate photos, empty folders & size hotspots",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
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
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Scanning storage…")
                                    } else {
                                        Text("Run Deep Scan")
                                    }
                                }
                            }
                        }
                    }

                    if (duplicates.isNotEmpty()) {
                        val totalReclaim = duplicates.sumOf { it.reclaimableBytes }
                        item {
                            Text(
                                "Duplicates (${duplicates.size} groups · Save ${Formatters.bytes(totalReclaim)})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(duplicates, key = { it.hashHex }) { group ->
                            GlassCard(cornerRadius = 18.dp) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(group.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Save ${Formatters.bytes(group.reclaimableBytes)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = EmeraldAccent
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    group.items.forEachIndexed { idx, item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = item.uri,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${if (idx == 0) "Keep · " else ""}${Formatters.bytes(item.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = if (idx == 0) EmeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (idx > 0) {
                                                TextButton(onClick = {
                                                    onDeleteMedia(item)
                                                    duplicates = duplicates.mapNotNull { g ->
                                                        val rem = g.items.filterNot { it.id == item.id }
                                                        if (rem.size >= 2) g.copy(items = rem, reclaimableBytes = rem.drop(1).sumOf { it.sizeBytes }) else null
                                                    }
                                                }) {
                                                    Text("Remove", color = RoseAccent)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (topFolders.isNotEmpty()) {
                        val maxSz = topFolders.maxOf { it.second }.coerceAtLeast(1L).toFloat()
                        item { Text("Largest Folders", style = MaterialTheme.typography.titleMedium) }
                        items(topFolders, key = { it.first.path }) { (entry, size) ->
                            GlassCard(cornerRadius = 16.dp) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                        Text(Formatters.bytes(size), style = MaterialTheme.typography.labelLarge, color = CyanAccent)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (size.toFloat() / maxSz).coerceIn(0.02f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                        color = IndigoPrimary,
                                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                    )
                                }
                            }
                        }
                    }

                    if (emptyDirs.isNotEmpty()) {
                        item {
                            GlassCard(cornerRadius = 18.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("${emptyDirs.size} Empty Folders", style = MaterialTheme.typography.titleSmall)
                                        Text("Safe to remove clutter", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val removed = fileRepo.deletePermanent(emptyDirs.map { it.absolutePath })
                                                Toast.makeText(context, "Cleaned $removed empty folders", Toast.LENGTH_SHORT).show()
                                                emptyDirs = emptyList()
                                            }
                                        },
                                        shape = CircleShape
                                    ) {
                                        Text("Clean")
                                    }
                                }
                            }
                        }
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
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Folder name") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    val dir = currentPath ?: return@Button
                    scope.launch {
                        fileRepo.createFolder(dir, name)
                        reloadDir(dir)
                    }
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
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        fileRepo.rename(target.path, newName)
                        reloadDir(currentPath)
                    }
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    if (showTrashSheet) {
        AlertDialog(
            onDismissRequest = { showTrashSheet = false },
            title = { Text("Recycle Bin (${trashItems.size})") },
            text = {
                if (trashItems.isEmpty()) {
                    Text("Your recycle bin is empty.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        trashItems.take(8).forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                    Text(Formatters.bytes(entry.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        trashRepo.restore(entry)
                                        trashItems = trashRepo.listTrash()
                                        onRefreshMedia()
                                    }
                                }) {
                                    Icon(Icons.Rounded.RestoreFromTrash, "Restore", tint = EmeraldAccent)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (trashItems.isNotEmpty()) {
                    TextButton(onClick = {
                        scope.launch {
                            trashRepo.emptyTrash()
                            trashItems = emptyList()
                        }
                    }) { Text("Empty Bin", color = RoseAccent) }
                }
            },
            dismissButton = { TextButton(onClick = { showTrashSheet = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun StorageHeroCard(storage: StorageBreakdown, onCleanClick: () -> Unit) {
    GlassCard(cornerRadius = 26.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SegmentedStorageRing(
                usedFraction = storage.usedFraction,
                segments = listOf(
                    storage.imagesBytes.toFloat() to IndigoPrimary,
                    storage.videosBytes.toFloat() to CyanAccent,
                    storage.audioBytes.toFloat() to PurpleAccent,
                    (storage.docsBytes + storage.apkBytes).toFloat() to AmberAccent
                ),
                centerPrimary = "${(storage.usedFraction * 100).toInt()}%",
                centerSecondary = "${Formatters.bytes(storage.usedBytes)} / ${Formatters.bytes(storage.totalBytes)}",
                modifier = Modifier.size(126.dp),
                strokeWidth = 11.dp
            )
            Spacer(Modifier.width(20.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                StorageLegendRow("Images", Formatters.bytes(storage.imagesBytes), IndigoPrimary)
                StorageLegendRow("Videos", Formatters.bytes(storage.videosBytes), CyanAccent)
                StorageLegendRow("Audio", Formatters.bytes(storage.audioBytes), PurpleAccent)
                StorageLegendRow("Docs/APK", Formatters.bytes(storage.docsBytes + storage.apkBytes), AmberAccent)
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape)
                        .clickable(onClick = onCleanClick)
                ) {
                    Text(
                        text = "CLEAN & ANALYZE",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageLegendRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(7.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun QuickPlaceTile(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun FileEntryRow(
    entry: FileEntry,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val (icon, tint) = when {
        entry.isDirectory -> Icons.Rounded.Folder to AmberAccent
        entry.mimeType.startsWith("image/") -> Icons.Rounded.Image to IndigoPrimary
        entry.mimeType.startsWith("video/") -> Icons.Rounded.VideoFile to CyanAccent
        entry.mimeType.startsWith("audio/") -> Icons.Rounded.AudioFile to PurpleAccent
        entry.extension == "apk" -> Icons.Rounded.Android to EmeraldAccent
        entry.extension in setOf("zip", "rar", "7z", "tar") -> Icons.Rounded.Archive to RoseAccent
        else -> Icons.Rounded.Description to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .border(
                0.75.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(14.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = if (entry.isDirectory) "${entry.childCount} items" else Formatters.bytes(entry.sizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class Quad(val title: String, val sub: String, val icon: ImageVector, val color: Color)

private fun openFileSmart(
    context: android.content.Context,
    entry: FileEntry,
    visual: List<MediaItem>,
    audio: List<MediaItem>,
    onOpenMedia: (MediaItem, List<MediaItem>) -> Unit,
    onEditAudio: (MediaItem) -> Unit
) {
    val foundVisual = visual.firstOrNull { it.path == entry.path }
    if (foundVisual != null) {
        onOpenMedia(foundVisual, visual)
        return
    }
    val foundAudio = audio.firstOrNull { it.path == entry.path }
    if (foundAudio != null) {
        onEditAudio(foundAudio)
        return
    }
    runCatching {
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            File(entry.path)
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, entry.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "No app available to open ${entry.extension}", Toast.LENGTH_SHORT).show()
    }
}
