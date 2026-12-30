package com.lumina.media

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lumina.media.core.theme.LuminaTheme
import com.lumina.media.core.ui.ExportProgressBanner
import com.lumina.media.core.ui.PermissionHelper
import com.lumina.media.data.model.AlbumBucket
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.model.MediaKind
import com.lumina.media.data.model.StorageBreakdown
import com.lumina.media.data.repo.UserPrefs
import com.lumina.media.engine.collage.CollageMode
import com.lumina.media.ui.files.FilesScreen
import com.lumina.media.ui.music.MusicScreen
import com.lumina.media.ui.photos.MediaViewerScreen
import com.lumina.media.ui.photos.PhotosScreen
import com.lumina.media.ui.settings.SettingsScreen
import com.lumina.media.ui.studio.BatchJoinScreen
import com.lumina.media.ui.studio.CollageEditorScreen
import com.lumina.media.ui.studio.EditorInitialTab
import com.lumina.media.ui.studio.MediaEditorScreen
import com.lumina.media.ui.studio.PhotoEditorScreen
import com.lumina.media.ui.studio.StudioHubScreen
import com.lumina.media.ui.studio.StudioToolAction
import kotlinx.coroutines.launch

private sealed class OverlayRoute {
    data object None : OverlayRoute()
    data class Viewer(val items: List<MediaItem>, val index: Int) : OverlayRoute()
    data class Collage(val uris: List<Uri>, val mode: CollageMode) : OverlayRoute()
    data class PhotoEdit(val uri: Uri) : OverlayRoute()
    data class MediaEdit(val uri: Uri, val isVideo: Boolean, val name: String, val tab: EditorInitialTab) : OverlayRoute()
    data class BatchJoin(val isVideo: Boolean) : OverlayRoute()
    data object Settings : OverlayRoute()
}

class MainActivity : ComponentActivity() {

    private var pendingExternalUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.action == Intent.ACTION_VIEW) {
            pendingExternalUri = intent.data
        }
        val app = application as LuminaApp
        setContent {
            val prefs by app.preferencesRepository.prefs.collectAsState(initial = UserPrefs())
            LuminaTheme(darkTheme = prefs.darkTheme, dynamicColor = prefs.dynamicColors) {
                LuminaRootApp(
                    app = app,
                    prefs = prefs,
                    externalUri = pendingExternalUri,
                    onConsumeExternalUri = { pendingExternalUri = null }
                )
            }
        }
    }
}

@Composable
private fun LuminaRootApp(
    app: LuminaApp,
    prefs: UserPrefs,
    externalUri: Uri?,
    onConsumeExternalUri: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val jobs by app.exportJobs.jobs.collectAsState()

    var hasMediaPerm by remember { mutableStateOf(PermissionHelper.hasMediaAccess(context)) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 Photos, 1 Files, 2 Studio, 3 Music
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }

    var visualMedia by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var audioMedia by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var albums by remember { mutableStateOf<List<AlbumBucket>>(emptyList()) }
    var storage by remember { mutableStateOf<StorageBreakdown?>(null) }

    // Pending picker context for Studio Hub actions
    var pendingCollageMode by remember { mutableStateOf(CollageMode.AUTO_PERFECT_FIT) }
    var pendingVideoTab by remember { mutableStateOf(EditorInitialTab.TRIM) }
    var pendingAudioTab by remember { mutableStateOf(EditorInitialTab.TRIM) }

    fun refreshLibrary() {
        if (!PermissionHelper.hasMediaAccess(context)) return
        scope.launch {
            val vis = app.mediaRepository.loadPhotosAndVideos()
            val aud = app.mediaRepository.loadAudio()
            visualMedia = vis
            audioMedia = aud
            albums = app.mediaRepository.groupAlbums(vis)
            storage = app.mediaRepository.computeStorageBreakdown(vis, aud)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasMediaPerm = PermissionHelper.hasMediaAccess(context)
        if (hasMediaPerm) refreshLibrary()
    }

    val collagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { picked ->
        if (picked.isNotEmpty()) {
            overlay = OverlayRoute.Collage(picked, pendingCollageMode)
        }
    }

    val photoEditPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) overlay = OverlayRoute.PhotoEdit(uri)
    }

    val videoEditPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val info = app.mediaRepository.findByUri(uri)
                overlay = OverlayRoute.MediaEdit(
                    uri = uri,
                    isVideo = true,
                    name = info?.displayName ?: "Video",
                    tab = pendingVideoTab
                )
            }
        }
    }

    val audioEditPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val info = app.mediaRepository.findByUri(uri)
                overlay = OverlayRoute.MediaEdit(
                    uri = uri,
                    isVideo = false,
                    name = info?.displayName ?: "Audio",
                    tab = pendingAudioTab
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasMediaPerm) {
            permLauncher.launch(PermissionHelper.requiredMediaPermissions())
        } else {
            refreshLibrary()
        }
    }

    LaunchedEffect(externalUri) {
        if (externalUri != null) {
            val info = app.mediaRepository.findByUri(externalUri)
            when (info?.kind) {
                MediaKind.VIDEO -> overlay = OverlayRoute.MediaEdit(externalUri, true, info.displayName, EditorInitialTab.TRIM)
                MediaKind.AUDIO -> overlay = OverlayRoute.MediaEdit(externalUri, false, info.displayName, EditorInitialTab.TRIM)
                else -> overlay = OverlayRoute.PhotoEdit(externalUri)
            }
            onConsumeExternalUri()
        }
    }

    // Handle full-screen overlays cleanly
    when (val r = overlay) {
        is OverlayRoute.Viewer -> {
            MediaViewerScreen(
                items = r.items,
                initialIndex = r.index,
                favorites = prefs.favoriteUris,
                onBack = { overlay = OverlayRoute.None },
                onToggleFavorite = { u -> scope.launch { app.preferencesRepository.toggleFavorite(u) } },
                onEdit = { media ->
                    overlay = if (media.kind == MediaKind.VIDEO) {
                        OverlayRoute.MediaEdit(media.uri, true, media.displayName, EditorInitialTab.TRIM)
                    } else {
                        OverlayRoute.PhotoEdit(media.uri)
                    }
                },
                onDelete = { media ->
                    scope.launch {
                        val ok = app.mediaRepository.deleteMediaItem(media)
                        Toast.makeText(context, if (ok) "Deleted" else "Delete requires system approval", Toast.LENGTH_SHORT).show()
                        refreshLibrary()
                        overlay = OverlayRoute.None
                    }
                }
            )
            return
        }

        is OverlayRoute.Collage -> {
            CollageEditorScreen(
                initialUris = r.uris,
                initialMode = r.mode,
                onBack = { overlay = OverlayRoute.None },
                onExported = {
                    refreshLibrary()
                    overlay = OverlayRoute.None
                }
            )
            return
        }

        is OverlayRoute.PhotoEdit -> {
            PhotoEditorScreen(
                uri = r.uri,
                onBack = { overlay = OverlayRoute.None },
                onExported = {
                    refreshLibrary()
                    overlay = OverlayRoute.None
                }
            )
            return
        }

        is OverlayRoute.MediaEdit -> {
            MediaEditorScreen(
                uri = r.uri,
                isVideo = r.isVideo,
                displayName = r.name,
                initialTab = r.tab,
                exportJobs = app.exportJobs,
                appScope = scope,
                onBack = {
                    overlay = OverlayRoute.None
                    refreshLibrary()
                }
            )
            return
        }

        is OverlayRoute.BatchJoin -> {
            BatchJoinScreen(
                isVideo = r.isVideo,
                exportJobs = app.exportJobs,
                appScope = scope,
                onBack = {
                    overlay = OverlayRoute.None
                    refreshLibrary()
                }
            )
            return
        }

        OverlayRoute.Settings -> {
            SettingsScreen(
                prefs = prefs,
                onToggleDark = { scope.launch { app.preferencesRepository.setDarkTheme(it) } },
                onToggleDynamic = { scope.launch { app.preferencesRepository.setDynamicColors(it) } },
                onToggleHidden = { scope.launch { app.preferencesRepository.setShowHidden(it) } },
                onToggleHighQuality = { scope.launch { app.preferencesRepository.setHighQualityExport(it) } },
                onBack = { overlay = OverlayRoute.None }
            )
            return
        }

        OverlayRoute.None -> Unit
    }

    // Main 4-tab shell with sleek floating glass bottom navigation pill
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        AnimatedContent(
            targetState = activeTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "mainTab",
            modifier = Modifier.fillMaxSize()
        ) { tab ->
            when (tab) {
                0 -> PhotosScreen(
                    items = visualMedia,
                    albums = albums,
                    favorites = prefs.favoriteUris,
                    columns = prefs.galleryColumns,
                    hasPermission = hasMediaPerm,
                    onRequestPermission = { permLauncher.launch(PermissionHelper.requiredMediaPermissions()) },
                    onCycleColumns = {
                        val next = when (prefs.galleryColumns) {
                            2 -> 3
                            3 -> 4
                            4 -> 5
                            else -> 2
                        }
                        scope.launch { app.preferencesRepository.setGalleryColumns(next) }
                    },
                    onOpenSettings = { overlay = OverlayRoute.Settings },
                    onOpenItem = { item, list ->
                        val idx = list.indexOfFirst { it.id == item.id && it.kind == item.kind }.coerceAtLeast(0)
                        overlay = OverlayRoute.Viewer(list, idx)
                    },
                    onMakeCollage = { uris ->
                        overlay = OverlayRoute.Collage(uris, CollageMode.AUTO_PERFECT_FIT)
                    },
                    onDeleteItems = { delList ->
                        scope.launch {
                            delList.forEach { app.mediaRepository.deleteMediaItem(it) }
                            refreshLibrary()
                        }
                    },
                    onEditPhoto = { item -> overlay = OverlayRoute.PhotoEdit(item.uri) }
                )

                1 -> FilesScreen(
                    storage = storage,
                    visualMedia = visualMedia,
                    audioMedia = audioMedia,
                    showHidden = prefs.showHiddenFiles,
                    fileRepo = app.fileRepository,
                    trashRepo = app.trashRepository,
                    onOpenMediaItem = { item, list ->
                        val idx = list.indexOfFirst { it.id == item.id && it.kind == item.kind }.coerceAtLeast(0)
                        overlay = OverlayRoute.Viewer(list, idx)
                    },
                    onEditAudio = { item ->
                        overlay = OverlayRoute.MediaEdit(item.uri, false, item.displayName, EditorInitialTab.TRIM)
                    },
                    onDeleteMedia = { item ->
                        scope.launch {
                            app.mediaRepository.deleteMediaItem(item)
                            refreshLibrary()
                        }
                    },
                    onRefreshMedia = { refreshLibrary() }
                )

                2 -> StudioHubScreen(
                    onLaunchCollage = { mode ->
                        pendingCollageMode = mode
                        collagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onLaunchPhotoEdit = {
                        photoEditPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onToolSelected = { tool ->
                        when (tool) {
                            StudioToolAction.VIDEO_JOIN -> overlay = OverlayRoute.BatchJoin(isVideo = true)
                            StudioToolAction.AUDIO_JOIN -> overlay = OverlayRoute.BatchJoin(isVideo = false)
                            StudioToolAction.VIDEO_TRIM,
                            StudioToolAction.VIDEO_OMIT,
                            StudioToolAction.VIDEO_SPLIT -> {
                                pendingVideoTab = EditorInitialTab.TRIM
                                videoEditPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                            StudioToolAction.VIDEO_STABILIZE -> {
                                pendingVideoTab = EditorInitialTab.STABILIZE
                                videoEditPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                            StudioToolAction.VIDEO_DENOISE -> {
                                pendingVideoTab = EditorInitialTab.DENOISE
                                videoEditPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                            StudioToolAction.VIDEO_TO_AUDIO,
                            StudioToolAction.VIDEO_MUTE,
                            StudioToolAction.VIDEO_SPEED,
                            StudioToolAction.VIDEO_VOLUME -> {
                                pendingVideoTab = EditorInitialTab.AUDIO
                                videoEditPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                            StudioToolAction.VIDEO_RESIZE,
                            StudioToolAction.VIDEO_GIF,
                            StudioToolAction.VIDEO_ROTATE,
                            StudioToolAction.VIDEO_MIRROR,
                            StudioToolAction.VIDEO_WATERMARK,
                            StudioToolAction.VIDEO_FRAME,
                            StudioToolAction.VIDEO_COLOR -> {
                                pendingVideoTab = EditorInitialTab.VIDEO
                                videoEditPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                            StudioToolAction.AUDIO_CUT,
                            StudioToolAction.AUDIO_OMIT,
                            StudioToolAction.AUDIO_SPLIT -> {
                                pendingAudioTab = EditorInitialTab.TRIM
                                audioEditPicker.launch(arrayOf("audio/*"))
                            }
                            StudioToolAction.AUDIO_DENOISE -> {
                                pendingAudioTab = EditorInitialTab.DENOISE
                                audioEditPicker.launch(arrayOf("audio/*"))
                            }
                            StudioToolAction.AUDIO_VOLUME,
                            StudioToolAction.AUDIO_SPEED,
                            StudioToolAction.AUDIO_REVERSE,
                            StudioToolAction.AUDIO_CONVERT -> {
                                pendingAudioTab = EditorInitialTab.AUDIO
                                audioEditPicker.launch(arrayOf("audio/*"))
                            }
                        }
                    }
                )

                else -> MusicScreen(
                    tracks = audioMedia,
                    playerController = app.audioPlayer,
                    onEditAudio = { track ->
                        overlay = OverlayRoute.MediaEdit(track.uri, false, track.displayName, EditorInitialTab.DENOISE)
                    }
                )
            }
        }

        // Background Export Progress Banner + Floating Glass Bottom Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            ExportProgressBanner(
                job = jobs.firstOrNull(),
                onDismiss = { app.exportJobs.dismiss(it) }
            )
            FloatingBottomNav(
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun FloatingBottomNav(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple("Photos", Icons.Rounded.PhotoLibrary, 0),
        Triple("Files", Icons.Rounded.Folder, 1),
        Triple("Studio", Icons.Rounded.AutoAwesome, 2),
        Triple("Music", Icons.Rounded.MusicNote, 3)
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (label, icon, idx) ->
            val selected = idx == selectedIndex
            val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(idx) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon as ImageVector, contentDescription = label, tint = fg, modifier = Modifier.size(21.dp))
                Spacer(Modifier.height(2.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
            }
        }
    }
}
