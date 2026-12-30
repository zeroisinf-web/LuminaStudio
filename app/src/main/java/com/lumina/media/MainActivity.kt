package com.lumina.media

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumina.media.core.theme.LuminaTheme
import com.lumina.media.core.ui.ExportProgressBanner
import com.lumina.media.core.ui.LocalHazeState
import com.lumina.media.core.ui.PermissionHelper
import com.lumina.media.core.ui.liquidGlass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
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

private data class IncomingShare(
    val uris: List<Uri>,
    val mimeHint: String,
    val fromViewAction: Boolean = false
)

private sealed class OverlayRoute {
    data object None : OverlayRoute()
    data class Viewer(val items: List<MediaItem>, val index: Int) : OverlayRoute()
    data class Collage(val uris: List<Uri>, val mode: CollageMode) : OverlayRoute()
    data class PhotoEdit(val uri: Uri) : OverlayRoute()
    data class MediaEdit(val uri: Uri, val isVideo: Boolean, val name: String, val tab: EditorInitialTab) : OverlayRoute()
    data class BatchJoin(val isVideo: Boolean, val initialUris: List<Uri> = emptyList()) : OverlayRoute()
    data object Settings : OverlayRoute()
}

class MainActivity : ComponentActivity() {

    private var pendingIncoming by mutableStateOf<IncomingShare?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingIncoming = parseIncomingIntent(intent)
        val app = application as LuminaApp
        setContent {
            val prefs by app.preferencesRepository.prefs.collectAsState(initial = UserPrefs())
            LuminaTheme(
                darkTheme = prefs.darkTheme,
                dynamicColor = false,
                appFont = prefs.appFont,
                fontScale = prefs.fontScale.factor
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    LuminaRootApp(
                        app = app,
                        prefs = prefs,
                        incomingShare = pendingIncoming,
                        onConsumeIncoming = { pendingIncoming = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIncomingIntent(intent)?.let { pendingIncoming = it }
    }

    private fun parseIncomingIntent(intent: Intent?): IncomingShare? {
        intent ?: return null
        val mime = intent.type.orEmpty()
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let { IncomingShare(listOf(it), mime, fromViewAction = true) }
            Intent.ACTION_SEND -> {
                val uri = extractSingleStreamUri(intent) ?: extractClipUris(intent).firstOrNull()
                uri?.let { IncomingShare(listOf(it), mime) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = extractMultipleStreamUris(intent).ifEmpty { extractClipUris(intent) }.distinct()
                if (list.isNotEmpty()) IncomingShare(list, mime) else null
            }
            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private fun extractSingleStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
    }

    @Suppress("DEPRECATION")
    private fun extractMultipleStreamUris(intent: Intent): List<Uri> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        }
    }

    private fun extractClipUris(intent: Intent): List<Uri> {
        val clip = intent.clipData ?: return emptyList()
        return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
    }
}

@Composable
private fun LuminaRootApp(
    app: LuminaApp,
    prefs: UserPrefs,
    incomingShare: IncomingShare?,
    onConsumeIncoming: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val jobs by app.exportJobs.jobs.collectAsState()

    var hasMediaPerm by remember { mutableStateOf(PermissionHelper.hasMediaAccess(context)) }
    var activeTab by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }

    var visualMedia by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var audioMedia by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var albums by remember { mutableStateOf<List<AlbumBucket>>(emptyList()) }
    var storage by remember { mutableStateOf<StorageBreakdown?>(null) }

    var pendingCollageMode by remember { mutableStateOf(CollageMode.AUTO_PERFECT_FIT) }
    var pendingVideoTab by remember { mutableStateOf(EditorInitialTab.TRIM) }
    var pendingAudioTab by remember { mutableStateOf(EditorInitialTab.TRIM) }
    var activeShareSheet by remember { mutableStateOf<Pair<IncomingShare, List<MediaItem>>?>(null) }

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

    // Real Android 11+ system delete confirmation sheet!
    val deleteRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            Toast.makeText(context, "Done", Toast.LENGTH_SHORT).show()
            refreshLibrary()
            if (overlay is OverlayRoute.Viewer) overlay = OverlayRoute.None
        }
    }

    // Real Android 11+ system write-access sheet for Overwrite Original!
    var pendingWriteCallback by remember { mutableStateOf<(() -> Unit)?>(null) }
    val writeRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val cb = pendingWriteCallback
        pendingWriteCallback = null
        if (result.resultCode == Activity.RESULT_OK) {
            cb?.invoke()
        } else {
            Toast.makeText(context, "Write permission denied — use Save as Copy instead", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestWriteAccess(targetUri: Uri, onGranted: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(targetUri))
                pendingWriteCallback = onGranted
                writeRequestLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            }.onFailure {
                onGranted()
            }
        } else {
            onGranted()
        }
    }

    fun requestDelete(itemsToDelete: List<MediaItem>) {
        if (itemsToDelete.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val pi = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    itemsToDelete.map { it.uri }
                )
                deleteRequestLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            }.onFailure {
                scope.launch {
                    itemsToDelete.forEach { app.mediaRepository.deleteMediaItem(it) }
                    refreshLibrary()
                }
            }
        } else {
            scope.launch {
                itemsToDelete.forEach { app.mediaRepository.deleteMediaItem(it) }
                refreshLibrary()
                if (overlay is OverlayRoute.Viewer) overlay = OverlayRoute.None
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasMediaPerm = PermissionHelper.hasMediaAccess(context)
        if (hasMediaPerm) refreshLibrary()
    }

    val collagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { picked ->
        if (picked.isNotEmpty()) overlay = OverlayRoute.Collage(picked, pendingCollageMode)
    }
    val photoEditPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) overlay = OverlayRoute.PhotoEdit(uri)
    }
    val videoEditPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val info = app.mediaRepository.findByUri(uri)
            overlay = OverlayRoute.MediaEdit(uri, true, info?.displayName ?: "Video", pendingVideoTab)
        }
    }
    val audioEditPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val info = app.mediaRepository.findByUri(uri)
            overlay = OverlayRoute.MediaEdit(uri, false, info?.displayName ?: "Audio", pendingAudioTab)
        }
    }

    LaunchedEffect(Unit) {
        if (!hasMediaPerm) permLauncher.launch(PermissionHelper.requiredMediaPermissions())
        else refreshLibrary()
    }

    // Handle ACTION_VIEW (open directly) and ACTION_SEND / ACTION_SEND_MULTIPLE (smart target chooser!)
    LaunchedEffect(incomingShare) {
        if (incomingShare != null) {
            val resolved = incomingShare.uris.mapNotNull { u -> app.mediaRepository.findByUri(u, incomingShare.mimeHint) }
            if (resolved.isNotEmpty()) {
                if (incomingShare.fromViewAction && resolved.size == 1) {
                    val info = resolved.first()
                    overlay = when (info.kind) {
                        MediaKind.VIDEO -> OverlayRoute.MediaEdit(info.uri, true, info.displayName, EditorInitialTab.TRIM)
                        MediaKind.AUDIO -> OverlayRoute.MediaEdit(info.uri, false, info.displayName, EditorInitialTab.TRIM)
                        MediaKind.PHOTO -> OverlayRoute.PhotoEdit(info.uri)
                    }
                } else {
                    activeShareSheet = incomingShare to resolved
                }
            }
            onConsumeIncoming()
        }
    }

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
                    } else OverlayRoute.PhotoEdit(media.uri)
                },
                onDelete = { media -> requestDelete(listOf(media)) }
            )
            return
        }
        is OverlayRoute.Collage -> {
            CollageEditorScreen(r.uris, r.mode, { overlay = OverlayRoute.None }) {
                refreshLibrary(); overlay = OverlayRoute.None
            }
            return
        }
        is OverlayRoute.PhotoEdit -> {
            PhotoEditorScreen(
                uri = r.uri,
                onRequestWritePermission = { u, cb -> requestWriteAccess(u, cb) },
                onBack = { overlay = OverlayRoute.None },
                onExported = { refreshLibrary(); overlay = OverlayRoute.None }
            )
            return
        }
        is OverlayRoute.MediaEdit -> {
            MediaEditorScreen(
                uri = r.uri, isVideo = r.isVideo, displayName = r.name,
                initialTab = r.tab, exportJobs = app.exportJobs, appScope = scope,
                onRequestWritePermission = { u, cb -> requestWriteAccess(u, cb) },
                onBack = { overlay = OverlayRoute.None; refreshLibrary() }
            )
            return
        }
        is OverlayRoute.BatchJoin -> {
            BatchJoinScreen(r.isVideo, app.exportJobs, scope, initialUris = r.initialUris) {
                overlay = OverlayRoute.None; refreshLibrary()
            }
            return
        }
        OverlayRoute.Settings -> {
            SettingsScreen(
                prefs = prefs,
                onToggleDark = { scope.launch { app.preferencesRepository.setDarkTheme(it) } },
                onToggleDynamic = { scope.launch { app.preferencesRepository.setDynamicColors(it) } },
                onSelectFont = { f -> scope.launch { app.preferencesRepository.setAppFont(f) } },
                onSelectFontScale = { sc -> scope.launch { app.preferencesRepository.setFontScale(sc) } },
                onToggleHidden = { scope.launch { app.preferencesRepository.setShowHidden(it) } },
                onToggleHighQuality = { scope.launch { app.preferencesRepository.setHighQualityExport(it) } },
                onBack = { overlay = OverlayRoute.None }
            )
            return
        }
        OverlayRoute.None -> Unit
    }

    val rootHazeState = remember { HazeState() }
    val isDarkBg = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val bgBase = MaterialTheme.colorScheme.background

    // Edge-to-edge layered Liquid Glass architecture:
    //  Layer 1 (rootHazeState source): subtle monochrome ambient depth + full-bleed scrollable tabs
    //  Layer 2 (floating sibling, real GPU RenderEffect blur): top ExportProgressBanner + bottom Liquid Glass nav capsule!
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBase)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .haze(rootHazeState)
                .drawBehind {
                    // Subtle monochrome liquid silver mist so real glass refracts depth even on empty OLED areas
                    val mistA = if (isDarkBg) Color.White.copy(alpha = 0.085f) else Color.Black.copy(alpha = 0.055f)
                    val mistB = if (isDarkBg) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.035f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(mistA, Color.Transparent),
                            center = Offset(size.width * 0.16f, size.height * 0.14f),
                            radius = size.width * 0.72f
                        ),
                        radius = size.width * 0.72f,
                        center = Offset(size.width * 0.16f, size.height * 0.14f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(mistB, Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.76f),
                            radius = size.width * 0.82f
                        ),
                        radius = size.width * 0.82f,
                        center = Offset(size.width * 0.88f, size.height * 0.76f)
                    )
                }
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
                        viewMode = prefs.photoViewMode,
                        sortBy = prefs.photoSort,
                        hasPermission = hasMediaPerm,
                        onRequestPermission = { permLauncher.launch(PermissionHelper.requiredMediaPermissions()) },
                        onChangeColumns = { c -> scope.launch { app.preferencesRepository.setGalleryColumns(c) } },
                        onChangeViewMode = { m -> scope.launch { app.preferencesRepository.setPhotoViewMode(m) } },
                        onChangeSort = { s -> scope.launch { app.preferencesRepository.setPhotoSort(s) } },
                        onOpenSettings = { overlay = OverlayRoute.Settings },
                        onOpenItem = { item, list ->
                            val idx = list.indexOfFirst { it.id == item.id && it.kind == item.kind }.coerceAtLeast(0)
                            overlay = OverlayRoute.Viewer(list, idx)
                        },
                        onMakeCollage = { uris -> overlay = OverlayRoute.Collage(uris, CollageMode.AUTO_PERFECT_FIT) },
                        onDeleteItems = { list -> requestDelete(list) },
                        onEditPhoto = { item -> overlay = OverlayRoute.PhotoEdit(item.uri) },
                        onTransferToAlbum = { selected, targetDir, albumName, isMove ->
                            scope.launch {
                                val res = app.mediaRepository.copyOrMoveToAlbum(selected, targetDir, albumName, isMove)
                                val verb = if (isMove) "Moved" else "Copied"
                                Toast.makeText(context, "$verb ${res.succeeded} item(s) to $albumName", Toast.LENGTH_SHORT).show()
                                if (res.pendingDeleteSources.isNotEmpty()) {
                                    requestDelete(res.pendingDeleteSources)
                                } else {
                                    refreshLibrary()
                                }
                            }
                        }
                    )

                    1 -> FilesScreen(
                        storage = storage,
                        visualMedia = visualMedia,
                        audioMedia = audioMedia,
                        showHidden = prefs.showHiddenFiles,
                        viewMode = prefs.fileViewMode,
                        sortBy = prefs.fileSort,
                        onChangeViewMode = { m -> scope.launch { app.preferencesRepository.setFileViewMode(m) } },
                        onChangeSort = { s -> scope.launch { app.preferencesRepository.setFileSort(s) } },
                        fileRepo = app.fileRepository,
                        trashRepo = app.trashRepository,
                        onOpenMediaItem = { item, list ->
                            val idx = list.indexOfFirst { it.id == item.id && it.kind == item.kind }.coerceAtLeast(0)
                            overlay = OverlayRoute.Viewer(list, idx)
                        },
                        onEditAudio = { item -> overlay = OverlayRoute.MediaEdit(item.uri, false, item.displayName, EditorInitialTab.TRIM) },
                        onDeleteMedia = { item -> requestDelete(listOf(item)) },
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
                                StudioToolAction.VIDEO_TRIM, StudioToolAction.VIDEO_OMIT, StudioToolAction.VIDEO_SPLIT -> {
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
                                StudioToolAction.VIDEO_TO_AUDIO, StudioToolAction.VIDEO_MUTE, StudioToolAction.VIDEO_SPEED, StudioToolAction.VIDEO_VOLUME -> {
                                    pendingVideoTab = EditorInitialTab.AUDIO
                                    videoEditPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                }
                                StudioToolAction.VIDEO_RESIZE, StudioToolAction.VIDEO_GIF, StudioToolAction.VIDEO_ROTATE,
                                StudioToolAction.VIDEO_MIRROR, StudioToolAction.VIDEO_WATERMARK, StudioToolAction.VIDEO_FRAME, StudioToolAction.VIDEO_COLOR -> {
                                    pendingVideoTab = EditorInitialTab.VIDEO
                                    videoEditPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                }
                                StudioToolAction.AUDIO_CUT, StudioToolAction.AUDIO_OMIT, StudioToolAction.AUDIO_SPLIT -> {
                                    pendingAudioTab = EditorInitialTab.TRIM
                                    audioEditPicker.launch(arrayOf("audio/*"))
                                }
                                StudioToolAction.AUDIO_DENOISE -> {
                                    pendingAudioTab = EditorInitialTab.DENOISE
                                    audioEditPicker.launch(arrayOf("audio/*"))
                                }
                                StudioToolAction.AUDIO_VOLUME, StudioToolAction.AUDIO_SPEED, StudioToolAction.AUDIO_REVERSE, StudioToolAction.AUDIO_CONVERT -> {
                                    pendingAudioTab = EditorInitialTab.AUDIO
                                    audioEditPicker.launch(arrayOf("audio/*"))
                                }
                            }
                        }
                    )

                    else -> MusicScreen(
                        tracks = audioMedia,
                        playerController = app.audioPlayer,
                        viewMode = prefs.musicViewMode,
                        sortBy = prefs.musicSort,
                        onChangeViewMode = { m -> scope.launch { app.preferencesRepository.setMusicViewMode(m) } },
                        onChangeSort = { s -> scope.launch { app.preferencesRepository.setMusicSort(s) } },
                        onEditAudio = { track -> overlay = OverlayRoute.MediaEdit(track.uri, false, track.displayName, EditorInitialTab.TRIM) }
                    )
                }
            }
        }

        // Top floating Export Progress Banner (above haze source!)
        CompositionLocalProvider(LocalHazeState provides rootHazeState) {
            Box(modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().fillMaxWidth()) {
                ExportProgressBanner(
                    job = jobs.firstOrNull(),
                    onDismiss = { app.exportJobs.dismiss(it) }
                )
            }

            // REAL GPU-Blurred Liquid Glass Floating Bottom Navigation Capsule
            FloatingBottomNav(
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                hazeState = rootHazeState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }

    // Smart Share-to-YouExplore Action Sheet (routes shared photo/video/audio to the right feature!)
    activeShareSheet?.let { (_, resolved) ->
        ShareTargetSheet(
            items = resolved,
            onDismiss = { activeShareSheet = null },
            onSelect = { route ->
                activeShareSheet = null
                if (route != null) overlay = route
                else {
                    val first = resolved.firstOrNull()
                    if (first != null && first.kind == MediaKind.AUDIO) {
                        app.audioPlayer.playQueue(resolved, 0)
                        activeTab = 3
                    }
                }
            }
        )
    }
}

@Composable
private fun ShareTargetSheet(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onSelect: (OverlayRoute?) -> Unit
) {
    val allImages = items.all { it.kind == MediaKind.PHOTO }
    val allVideos = items.all { it.kind == MediaKind.VIDEO }
    val allAudio = items.all { it.kind == MediaKind.AUDIO }
    val first = items.first()
    val uris = items.map { it.uri }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Open in YouExplore",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (items.size == 1) first.displayName else "${items.size} shared items",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            when {
                allImages && items.size >= 2 -> {
                    ShareOptionRow(Icons.Rounded.AutoAwesomeMosaic, "Auto Perfect-Fit Collage", "Zero-gap smart layout") {
                        onSelect(OverlayRoute.Collage(uris, CollageMode.AUTO_PERFECT_FIT))
                    }
                    ShareOptionRow(Icons.Rounded.ViewAgenda, "Stitch Vertically (Original)", "Full native resolution") {
                        onSelect(OverlayRoute.Collage(uris, CollageMode.STITCH_VERTICAL))
                    }
                    ShareOptionRow(Icons.Rounded.ViewWeek, "Stitch Horizontally (Original)", "Full native resolution") {
                        onSelect(OverlayRoute.Collage(uris, CollageMode.STITCH_HORIZONTAL))
                    }
                    ShareOptionRow(Icons.Rounded.PhotoLibrary, "Open in Viewer", "Swipe & inspect") {
                        onSelect(OverlayRoute.Viewer(items, 0))
                    }
                }
                allImages -> {
                    ShareOptionRow(Icons.Rounded.Tune, "Edit Photo", "Crop, adjust, filters & text") {
                        onSelect(OverlayRoute.PhotoEdit(first.uri))
                    }
                    ShareOptionRow(Icons.Rounded.AutoAwesomeMosaic, "Start Collage", "Add more photos inside") {
                        onSelect(OverlayRoute.Collage(uris, CollageMode.AUTO_PERFECT_FIT))
                    }
                    ShareOptionRow(Icons.Rounded.PhotoLibrary, "Open in Viewer", "Full-screen view") {
                        onSelect(OverlayRoute.Viewer(items, 0))
                    }
                }
                allVideos && items.size >= 2 -> {
                    ShareOptionRow(Icons.AutoMirrored.Rounded.MergeType, "Join Videos", "Merge ${items.size} clips into one MP4") {
                        onSelect(OverlayRoute.BatchJoin(isVideo = true, initialUris = uris))
                    }
                    ShareOptionRow(Icons.Rounded.ContentCut, "Edit First Video", "Split, rearrange, speed, reverse") {
                        onSelect(OverlayRoute.MediaEdit(first.uri, true, first.displayName, EditorInitialTab.TRIM))
                    }
                }
                allVideos -> {
                    ShareOptionRow(Icons.Rounded.ContentCut, "Edit Video", "Multi-cut, rearrange, speed & reverse") {
                        onSelect(OverlayRoute.MediaEdit(first.uri, true, first.displayName, EditorInitialTab.TRIM))
                    }
                    ShareOptionRow(Icons.Rounded.NoiseAware, "Remove Noise", "STFT spectral denoise") {
                        onSelect(OverlayRoute.MediaEdit(first.uri, true, first.displayName, EditorInitialTab.DENOISE))
                    }
                    ShareOptionRow(Icons.Rounded.AutoFixHigh, "Stabilize Video", "2-pass camera shake removal") {
                        onSelect(OverlayRoute.MediaEdit(first.uri, true, first.displayName, EditorInitialTab.STABILIZE))
                    }
                    ShareOptionRow(Icons.Rounded.LibraryMusic, "Extract Audio / Speed", "Volume, speed or M4A extract") {
                        onSelect(OverlayRoute.MediaEdit(first.uri, true, first.displayName, EditorInitialTab.AUDIO))
                    }
                    ShareOptionRow(Icons.Rounded.PlayArrow, "Play in Viewer", "Watch full-screen") {
                        onSelect(OverlayRoute.Viewer(items, 0))
                    }
                }
                allAudio && items.size >= 2 -> {
                    ShareOptionRow(Icons.AutoMirrored.Rounded.MergeType, "Join Audio Tracks", "Merge ${items.size} files into one M4A") {
                        onSelect(OverlayRoute.BatchJoin(isVideo = false, initialUris = uris))
                    }
                    ShareOptionRow(Icons.Rounded.ContentCut, "Edit First Track", "Split, rearrange, speed, reverse") {
                        onSelect(OverlayRoute.MediaEdit(first.uri, false, first.displayName, EditorInitialTab.TRIM))
                    }
                }
                allAudio -> {
                    ShareOptionRow(Icons.Rounded.ContentCut, "Edit Audio", "Multi-cut, rearrange, speed & reverse") {
                        onSelect(OverlayRoute.MediaEdit(first.uri, false, first.displayName, EditorInitialTab.TRIM))
                    }
                    ShareOptionRow(Icons.Rounded.NoiseAware, "Remove Noise", "Clean background hiss & hum") {
                        onSelect(OverlayRoute.MediaEdit(first.uri, false, first.displayName, EditorInitialTab.DENOISE))
                    }
                    ShareOptionRow(Icons.Rounded.Speed, "Speed / Volume / Format", "M4A, WAV & Normalize") {
                        onSelect(OverlayRoute.MediaEdit(first.uri, false, first.displayName, EditorInitialTab.AUDIO))
                    }
                    ShareOptionRow(Icons.Rounded.MusicNote, "Play Now", "Listen in YouExplore Music") {
                        onSelect(null)
                    }
                }
                else -> {
                    ShareOptionRow(Icons.Rounded.PhotoLibrary, "Open First Item", first.displayName) {
                        onSelect(
                            when (first.kind) {
                                MediaKind.VIDEO -> OverlayRoute.MediaEdit(first.uri, true, first.displayName, EditorInitialTab.TRIM)
                                MediaKind.AUDIO -> OverlayRoute.MediaEdit(first.uri, false, first.displayName, EditorInitialTab.TRIM)
                                MediaKind.PHOTO -> OverlayRoute.PhotoEdit(first.uri)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * REAL ColorOS 17 / iOS 26 Liquid Glass Floating Bottom Nav Capsule:
 *  - Live GPU `RenderEffect` backdrop blur of photos/videos/lists scrolling behind it!
 *  - Spring-animated sliding liquid-glass lens indicator pill!
 *  - Crisp Fresnel diagonal specular rim + frosted grain!
 */
@Composable
private fun FloatingBottomNav(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple("Photos", Icons.Rounded.PhotoLibrary, 0),
        Triple("Files", Icons.Rounded.Folder, 1),
        Triple("Studio", Icons.Rounded.AutoAwesome, 2),
        Triple("Music", Icons.Rounded.MusicNote, 3)
    )
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .liquidGlass(
                shape = CircleShape,
                hazeState = hazeState,
                blurRadius = 30.dp,
                tintColor = if (isDark) Color(0xFF0E0E0E).copy(alpha = 0.42f) else Color.White.copy(alpha = 0.54f),
                isDark = isDark,
                useBackdropBlur = true
            )
            .padding(5.dp)
    ) {
        val slotW = maxWidth / items.size
        val indicatorX by animateDpAsState(
            targetValue = slotW * selectedIndex,
            animationSpec = spring(
                stiffness = Spring.StiffnessMediumLow,
                dampingRatio = 0.72f
            ),
            label = "glassNavPill"
        )

        // Sliding Liquid Glass active lens capsule
        Box(
            modifier = Modifier
                .offset(x = indicatorX)
                .width(slotW)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        if (isDark) listOf(
                            Color.White.copy(alpha = 0.96f),
                            Color(0xFFE6E6E6)
                        ) else listOf(
                            Color(0xFF1A1A1A),
                            Color.Black
                        )
                    )
                )
                .border(
                    0.8.dp,
                    if (isDark) Color.White else Color.Black.copy(alpha = 0.7f),
                    CircleShape
                )
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (label, icon, idx) ->
                val selected = selectedIndex == idx
                val fg = if (selected) {
                    if (isDark) Color.Black else Color.White
                } else {
                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(idx) }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                    if (selected) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = fg,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
