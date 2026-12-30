package com.lumina.media.ui.studio

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as M3MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.ui.PlayerView
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.util.ExportSaveMode
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.core.util.OverwriteResult
import com.lumina.media.data.export.ExportJobManager
import com.lumina.media.data.model.TimelineSegment
import com.lumina.media.engine.dsp.AudioEditParams
import com.lumina.media.engine.dsp.AudioExportFormat
import com.lumina.media.engine.dsp.AudioToolsEngine
import com.lumina.media.engine.dsp.DenoiseMode
import com.lumina.media.engine.dsp.LuminaAudioEffectsProcessor
import com.lumina.media.engine.video.TimelineSegmentHelper
import com.lumina.media.engine.video.VideoCodecChoice
import com.lumina.media.engine.video.VideoEditParams
import com.lumina.media.engine.video.VideoResolution
import com.lumina.media.engine.video.VideoToolsEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class EditorInitialTab {
    TRIM,
    DENOISE,
    STABILIZE,
    AUDIO,
    VIDEO
}

private enum class EditorDrawer {
    NONE,
    SPEED,
    VOLUME,
    DENOISE,
    STABILIZE,
    MORE
}

/**
 * YouExplore v5.0 CapCut-inspired Pure B&W OLED Video & Audio Clip Editor:
 *  - Large centered preview stage with expand toggle
 *  - Transport row: Play/Pause · Split · Reverse · Undo · Redo
 *  - Fixed CENTER vertical playhead line over a scrollable, two-finger pinch-to-zoom timeline
 *  - Sequential NLE clip blocks: break anywhere (Split), Delete, Duplicate, Rearrange (◀ / ▶)
 *  - Hold & drag thick white LEFT/RIGHT clip edges to resize start/end with live frame scrubbing
 *  - Per-clip Speed (0.25×–4×), true Reverse (video frames + audio!), Volume/Mute, STFT Denoise, Stabilization
 */
@Composable
fun MediaEditorScreen(
    uri: Uri,
    isVideo: Boolean,
    displayName: String,
    initialTab: EditorInitialTab = EditorInitialTab.TRIM,
    exportJobs: ExportJobManager,
    appScope: CoroutineScope,
    onRequestWritePermission: (Uri, () -> Unit) -> Unit = { _, onOk -> onOk() },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val sourceLoc = remember(uri, isVideo) {
        MediaSaver.resolveSourceLocation(context, uri, if (isVideo) "video/mp4" else "audio/mp4")
    }
    var showExportSheet by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val liveProcessor = remember { LuminaAudioEffectsProcessor() }
    val player = remember(uri) {
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf(liveProcessor))
                .build()
        }
        ExoPlayer.Builder(context, renderersFactory).build().apply {
            setMediaItem(M3MediaItem.fromUri(uri))
            prepare()
        }
    }

    var sourceDurationMs by remember { mutableLongStateOf(0L) }
    var outputPosMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var previewExpanded by remember { mutableStateOf(false) }

    // True NLE clip list (sequential, supports split, delete, dup, reorder, per-clip speed/reverse/mute!)
    var clips by remember { mutableStateOf<List<TimelineSegment>>(emptyList()) }
    var undoStack by remember { mutableStateOf<List<List<TimelineSegment>>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<List<TimelineSegment>>>(emptyList()) }
    var selectedClipIdx by remember { mutableIntStateOf(0) }

    // Timeline zoom (pixels per second, pinch 2 fingers or +/- buttons)
    var pxPerSec by remember { mutableFloatStateOf(72f) }
    val timelineScroll = rememberScrollState()
    val isUserScrolling by timelineScroll.interactionSource.collectIsDraggedAsState()
    var suppressScrollSeek by remember { mutableStateOf(false) }
    var isDraggingEdge by remember { mutableStateOf(false) }
    var edgeTooltip by remember { mutableStateOf<String?>(null) }

    var filmstrip by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var waveform by remember { mutableStateOf(FloatArray(0)) }

    var activeDrawer by remember {
        mutableStateOf(
            when (initialTab) {
                EditorInitialTab.DENOISE -> EditorDrawer.DENOISE
                EditorInitialTab.STABILIZE -> if (isVideo) EditorDrawer.STABILIZE else EditorDrawer.NONE
                EditorInitialTab.AUDIO -> EditorDrawer.VOLUME
                EditorInitialTab.VIDEO -> if (isVideo) EditorDrawer.MORE else EditorDrawer.NONE
                EditorInitialTab.TRIM -> EditorDrawer.NONE
            }
        )
    }

    // Audio / DSP / Export options
    var denoiseEnabled by remember { mutableStateOf(initialTab == EditorInitialTab.DENOISE) }
    var denoiseStrength by remember { mutableFloatStateOf(0.68f) }
    var denoiseMode by remember { mutableStateOf(DenoiseMode.AUTO_VOICE) }
    var normalizePeak by remember { mutableStateOf(false) }
    var fadeInMs by remember { mutableLongStateOf(0L) }
    var fadeOutMs by remember { mutableLongStateOf(0L) }
    var audioFormat by remember { mutableStateOf(AudioExportFormat.M4A) }
    var muteMaster by remember { mutableStateOf(false) }
    var masterVolume by remember { mutableFloatStateOf(1f) }

    // Video options
    var stabilizeEnabled by remember { mutableStateOf(isVideo && initialTab == EditorInitialTab.STABILIZE) }
    var stabilizeStrength by remember { mutableFloatStateOf(0.65f) }
    var resolution by remember { mutableStateOf(VideoResolution.ORIGINAL) }
    var codec by remember { mutableStateOf(VideoCodecChoice.H264) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }

    val totalOutDurMs = remember(clips) { TimelineSegmentHelper.totalOutputDurationMs(clips) }
    val selectedClip = clips.getOrNull(selectedClipIdx)
    val latestClips by rememberUpdatedState(clips)
    val latestSourceDur by rememberUpdatedState(sourceDurationMs)
    val latestUndo by rememberUpdatedState(undoStack)

    val pxPerMs = with(density) { pxPerSec.dp.toPx() } / 1000f

    fun pushClips(next: List<TimelineSegment>, newSelectedIdx: Int = selectedClipIdx) {
        if (next == clips) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        undoStack = (undoStack + listOf(clips)).takeLast(40)
        redoStack = emptyList()
        clips = next
        selectedClipIdx = newSelectedIdx.coerceIn(0, (next.size - 1).coerceAtLeast(0))
    }

    fun seekToOutputMs(targetMs: Long, scrollTimeline: Boolean = true) {
        val clamped = targetMs.coerceIn(0L, totalOutDurMs.coerceAtLeast(0L))
        outputPosMs = clamped
        val mapped = TimelineSegmentHelper.mapOutputToSource(clips, clamped)
        if (mapped != null) {
            selectedClipIdx = mapped.clipIndex
            player.seekTo(mapped.sourceMs)
        }
        if (scrollTimeline && pxPerMs > 0f && !isUserScrolling) {
            val targetPx = (clamped * pxPerMs).roundToInt().coerceIn(0, timelineScroll.maxValue)
            scope.launch {
                suppressScrollSeek = true
                timelineScroll.scrollTo(targetPx)
                suppressScrollSeek = false
            }
        }
    }

    // Keep audio processor synced with active clip & master controls
    LaunchedEffect(denoiseEnabled, denoiseStrength, denoiseMode, masterVolume, muteMaster, selectedClip) {
        liveProcessor.denoiseEnabled = denoiseEnabled
        liveProcessor.denoiseStrength = denoiseStrength
        liveProcessor.denoiseMode = denoiseMode
        val clipVol = if (selectedClip?.muted == true) 0f else (selectedClip?.volume ?: 1f)
        liveProcessor.volumeGain = if (muteMaster) 0f else (masterVolume * clipVol).coerceIn(0f, 3f)
    }
    LaunchedEffect(muteMaster, selectedClip?.muted) {
        player.volume = if (muteMaster || selectedClip?.muted == true) 0f else 1f
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val d = player.duration.coerceAtLeast(0L)
                    if (d > 0L && sourceDurationMs == 0L) {
                        sourceDurationMs = d
                        clips = TimelineSegmentHelper.fullRange(d)
                        // Fit short clips generously & long clips readably
                        pxPerSec = (280f / (d / 1000f).coerceAtLeast(1f)).coerceIn(28f, 180f)
                    }
                }
            }
            override fun onIsPlayingChanged(playing: Boolean) {
                if (!playing && latestClips.getOrNull(selectedClipIdx)?.reverse == true) return
                isPlaying = playing
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }

    LaunchedEffect(uri, isVideo) {
        if (isVideo) filmstrip = VideoToolsEngine.extractFilmstrip(context, uri, frameCount = 24)
        waveform = AudioToolsEngine.extractWaveform(context, uri, barCount = 140)
    }

    // Timeline manual scroll -> scrub center playhead live!
    LaunchedEffect(timelineScroll.value, isUserScrolling, isDraggingEdge, pxPerMs, clips) {
        if (isDraggingEdge || suppressScrollSeek) return@LaunchedEffect
        if (isUserScrolling && pxPerMs > 0f && clips.isNotEmpty()) {
            if (isPlaying) { isPlaying = false; player.pause() }
            val outMs = (timelineScroll.value / pxPerMs).toLong().coerceIn(0L, totalOutDurMs)
            outputPosMs = outMs
            val mapped = TimelineSegmentHelper.mapOutputToSource(clips, outMs)
            if (mapped != null) {
                selectedClipIdx = mapped.clipIndex
                player.seekTo(mapped.sourceMs)
            }
        }
    }

    // Playback engine driving center playhead across rearranged clips, per-clip speed & reverse!
    LaunchedEffect(isPlaying, clips, muteMaster) {
        if (!isPlaying || clips.isEmpty()) return@LaunchedEffect
        var lastTick = System.currentTimeMillis()
        while (isActive && isPlaying) {
            val now = System.currentTimeMillis()
            val dt = (now - lastTick).coerceIn(16L, 120L)
            lastTick = now

            val curOut = (outputPosMs + dt)
            if (curOut >= totalOutDurMs) {
                player.pause()
                isPlaying = false
                seekToOutputMs(0L, scrollTimeline = true)
                break
            }

            val mapped = TimelineSegmentHelper.mapOutputToSource(clips, curOut) ?: break
            val clipChanged = mapped.clipIndex != selectedClipIdx
            selectedClipIdx = mapped.clipIndex
            outputPosMs = curOut
            player.volume = if (muteMaster || mapped.clip.muted) 0f else mapped.clip.volume.coerceIn(0f, 1f)

            if (mapped.clip.reverse) {
                // Step frames smoothly backwards on reversed clips during preview
                if (player.isPlaying) player.pause()
                player.seekTo(mapped.sourceMs)
            } else {
                player.setPlaybackSpeed(mapped.clip.speed.coerceIn(0.25f, 4f))
                if (clipChanged || abs(player.currentPosition - mapped.sourceMs) > 220L) {
                    player.seekTo(mapped.sourceMs)
                }
                if (!player.isPlaying) player.play()
            }

            if (pxPerMs > 0f && !isUserScrolling && !isDraggingEdge) {
                suppressScrollSeek = true
                timelineScroll.scrollTo((curOut * pxPerMs).roundToInt().coerceIn(0, timelineScroll.maxValue))
                suppressScrollSeek = false
            }
            delay(50L)
        }
    }

    fun startExport(
        extractAudioOnly: Boolean = false,
        saveMode: ExportSaveMode = ExportSaveMode.COPY_NEAR_ORIGINAL
    ) {
        if (clips.isEmpty()) return
        val base = displayName.substringBeforeLast('.').ifBlank { "YouExplore" }
        val stamps = Formatters.fileStamp()
        val hasReverse = clips.any { it.reverse }
        val jobTitle = when {
            extractAudioOnly -> "Extracting audio"
            saveMode == ExportSaveMode.OVERWRITE_ORIGINAL -> "Overwriting original"
            hasReverse && isVideo -> "Reversing + Exporting"
            isVideo && stabilizeEnabled -> "Stabilizing video"
            denoiseEnabled -> "Removing noise"
            else -> if (isVideo) "Exporting video" else "Exporting audio"
        }
        val jobId = exportJobs.startJob(jobTitle, "${clips.size} clip(s) · Preparing…")
        Toast.makeText(context, "$jobTitle in background…", Toast.LENGTH_SHORT).show()
        onBack()
        appScope.launch(Dispatchers.IO) {
            val isVidOut = isVideo && !extractAudioOnly
            val ext = if (isVidOut) "mp4" else if (extractAudioOnly) "m4a" else audioFormat.ext
            val mime = if (isVidOut) "video/mp4" else if (extractAudioOnly) "audio/mp4" else audioFormat.mime
            val tmpFile = File(context.cacheDir, "${base}_youexplore_$stamps.$ext")

            val renderRes = if (isVidOut) {
                VideoToolsEngine.exportVideo(
                    context = context,
                    inputUri = uri,
                    params = VideoEditParams(
                        segments = clips,
                        totalDurationMs = sourceDurationMs,
                        muteAudio = muteMaster,
                        volumeGain = masterVolume,
                        speed = 1f,
                        fadeInMs = fadeInMs,
                        fadeOutMs = fadeOutMs,
                        denoiseEnabled = denoiseEnabled,
                        denoiseStrength = denoiseStrength,
                        denoiseMode = denoiseMode,
                        stabilizeEnabled = stabilizeEnabled,
                        stabilizeStrength = stabilizeStrength,
                        rotationDeg = rotationDeg,
                        flipH = flipH,
                        resolution = resolution,
                        codec = codec
                    ),
                    outputFile = tmpFile,
                    onProgress = { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                )
            } else if (extractAudioOnly) {
                VideoToolsEngine.exportVideo(
                    context = context,
                    inputUri = uri,
                    params = VideoEditParams(
                        segments = clips,
                        totalDurationMs = sourceDurationMs,
                        denoiseEnabled = denoiseEnabled,
                        denoiseStrength = denoiseStrength,
                        denoiseMode = denoiseMode,
                        volumeGain = masterVolume,
                        extractAudioOnly = true
                    ),
                    outputFile = tmpFile,
                    onProgress = { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                )
            } else {
                AudioToolsEngine.exportAudio(
                    context = context,
                    inputUri = uri,
                    params = AudioEditParams(
                        segments = clips,
                        totalDurationMs = sourceDurationMs,
                        speed = 1f,
                        volumeGain = masterVolume,
                        fadeInMs = fadeInMs,
                        fadeOutMs = fadeOutMs,
                        denoiseEnabled = denoiseEnabled,
                        denoiseStrength = denoiseStrength,
                        denoiseMode = denoiseMode,
                        normalizePeak = normalizePeak,
                        format = audioFormat
                    ),
                    outputFile = tmpFile,
                    onProgress = { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                )
            }

            renderRes.onSuccess { rendered ->
                if (!extractAudioOnly && saveMode == ExportSaveMode.OVERWRITE_ORIGINAL) {
                    val ow = MediaSaver.overwriteOriginal(context, uri, rendered, mime)
                    rendered.delete()
                    when (ow) {
                        OverwriteResult.SUCCESS -> exportJobs.completeJob(jobId, outputUri = uri, subtitle = "Replaced ${sourceLoc.displayName}")
                        OverwriteResult.NEEDS_WRITE_PERMISSION -> exportJobs.failJob(jobId, "Write permission denied")
                        OverwriteResult.FAILED -> exportJobs.failJob(jobId, "Overwrite failed")
                    }
                } else {
                    val suffix = if (extractAudioOnly) "_audio" else "_edit"
                    val saved = MediaSaver.saveFileNearOriginal(context, rendered, uri, mime, ext, suffix)
                    rendered.delete()
                    if (saved != null) exportJobs.completeJob(jobId, outputUri = saved, subtitle = "Saved to ${sourceLoc.folderLabel}")
                    else exportJobs.failJob(jobId, "Save failed")
                }
            }.onFailure { err ->
                tmpFile.delete()
                exportJobs.failJob(jobId, err.message ?: "Export failed")
            }
        }
    }

    // Pure Black & White OLED Studio Surface
    Surface(modifier = Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Minimal Top Bar (Back · Title · Export!)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        displayName.substringBeforeLast('.'),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${clips.size} clip${if (clips.size == 1) "" else "s"} · ${Formatters.durationPrecise(totalOutDurMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF999999),
                        maxLines = 1
                    )
                }
                Button(
                    onClick = { showExportSheet = true },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Large Centered Preview Stage (like reference screenshot!)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = if (previewExpanded) 8.dp else 20.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0B0B0B))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                    .clickable {
                        if (isPlaying) {
                            isPlaying = false; player.pause()
                        } else {
                            if (outputPosMs >= totalOutDurMs - 60L) seekToOutputMs(0L)
                            isPlaying = true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isVideo) {
                    AndroidView(
                        factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = false } },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Clean high-contrast audio stage showing active clip waveform slice
                    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp)) {
                        val bars = if (waveform.isNotEmpty()) waveform else FloatArray(72) { 0.35f }
                        val step = size.width / bars.size
                        val mapped = TimelineSegmentHelper.mapOutputToSource(clips, outputPosMs)
                        val srcProg = if (sourceDurationMs > 0 && mapped != null) (mapped.sourceMs.toFloat() / sourceDurationMs).coerceIn(0f, 1f) else 0f
                        bars.forEachIndexed { idx, amp ->
                            val frac = idx.toFloat() / bars.size
                            val h = (size.height * amp).coerceAtLeast(6f)
                            drawRoundRect(
                                color = if (abs(frac - srcProg) < 0.015f) Color.White else if (frac <= srcProg) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f),
                                topLeft = Offset(idx * step + 1.5f, (size.height - h) / 2f),
                                size = Size((step - 3f).coerceAtLeast(2f), h),
                                cornerRadius = CornerRadius(4f)
                            )
                        }
                    }
                }

                // Active clip status micro-badges (REV / Speed / Muted)
                if (selectedClip != null && (selectedClip.reverse || abs(selectedClip.speed - 1f) > 0.02f || selectedClip.muted)) {
                    Row(
                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (selectedClip.reverse) {
                            Surface(color = Color.White, contentColor = Color.Black, shape = CircleShape) {
                                Text("REV", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        if (abs(selectedClip.speed - 1f) > 0.02f) {
                            Surface(color = Color.Black.copy(alpha = 0.78f), contentColor = Color.White, shape = CircleShape, modifier = Modifier.border(0.8.dp, Color.White.copy(alpha = 0.5f), CircleShape)) {
                                Text(String.format(Locale.US, "%.2f×", selectedClip.speed), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        if (selectedClip.muted) {
                            Surface(color = Color.Black.copy(alpha = 0.78f), contentColor = Color.White, shape = CircleShape, modifier = Modifier.border(0.8.dp, Color.White.copy(alpha = 0.5f), CircleShape)) {
                                Text("MUTE", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                    }
                }

                // Edge drag IN/OUT tooltip
                if (edgeTooltip != null) {
                    Surface(
                        color = Color.White,
                        contentColor = Color.Black,
                        shape = CircleShape,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
                    ) {
                        Text(
                            edgeTooltip!!,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                // Expand / Shrink preview icon (bottom-right like screenshot!)
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).size(34.dp).clickable { previewExpanded = !previewExpanded }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (previewExpanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull, "Expand", modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Transport Row: Play/Pause · Split · Reverse  |  Undo · Redo  (just like screenshot!)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = {
                        if (isPlaying) { isPlaying = false; player.pause() }
                        else {
                            if (outputPosMs >= totalOutDurMs - 60L) seekToOutputMs(0L)
                            isPlaying = true
                        }
                    }) {
                        Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    IconButton(onClick = {
                        val (next, sel) = TimelineSegmentHelper.splitClipAtOutputMs(clips, outputPosMs)
                        if (next.size > clips.size) pushClips(next, sel)
                        else Toast.makeText(context, "Move playhead inside a clip to split", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.CallSplit, "Split", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    IconButton(onClick = {
                        if (selectedClip != null) pushClips(TimelineSegmentHelper.toggleClipReverse(clips, selectedClipIdx))
                    }) {
                        Icon(
                            Icons.Rounded.FastRewind,
                            "Reverse Clip",
                            tint = if (selectedClip?.reverse == true) Color.Black else Color.White,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selectedClip?.reverse == true) Color.White else Color.Transparent)
                                .padding(4.dp)
                                .size(20.dp)
                        )
                    }
                }

                // Quick Zoom Pills (− / 1× / +) so one-hand zoom works alongside 2-finger pinch!
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(color = Color(0xFF1A1A1A), shape = CircleShape, modifier = Modifier.size(26.dp).clickable { pxPerSec = (pxPerSec * 0.72f).coerceIn(22f, 360f) }) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Remove, "Zoom Out", tint = Color.White, modifier = Modifier.size(14.dp)) }
                    }
                    Text(
                        "${((pxPerSec / 72f) * 10).roundToInt() / 10f}×",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB3B3B3)
                    )
                    Surface(color = Color(0xFF1A1A1A), shape = CircleShape, modifier = Modifier.size(26.dp).clickable { pxPerSec = (pxPerSec * 1.4f).coerceIn(22f, 360f) }) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, "Zoom In", tint = Color.White, modifier = Modifier.size(14.dp)) }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        enabled = undoStack.isNotEmpty(),
                        onClick = {
                            redoStack = redoStack + listOf(clips)
                            clips = undoStack.last()
                            undoStack = undoStack.dropLast(1)
                            selectedClipIdx = selectedClipIdx.coerceIn(0, (clips.size - 1).coerceAtLeast(0))
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, "Undo", tint = if (undoStack.isNotEmpty()) Color.White else Color(0xFF4A4A4A))
                    }
                    IconButton(
                        enabled = redoStack.isNotEmpty(),
                        onClick = {
                            undoStack = undoStack + listOf(clips)
                            clips = redoStack.last()
                            redoStack = redoStack.dropLast(1)
                            selectedClipIdx = selectedClipIdx.coerceIn(0, (clips.size - 1).coerceAtLeast(0))
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, "Redo", tint = if (redoStack.isNotEmpty()) Color.White else Color(0xFF4A4A4A))
                    }
                }
            }

            // Center Timecode Pill (matches screenshot!)
            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
                Surface(color = Color(0xFF1A1A1A), shape = CircleShape) {
                    Text(
                        "${Formatters.duration(outputPosMs)} / ${Formatters.duration(totalOutDurMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            // CENTER-LOCKED PLAYHEAD + PINCH-TO-ZOOM + SEQUENTIAL MULTI-CLIP TIMELINE!
            if (!previewExpanded) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp)
                        .background(Color(0xFF0A0A0A))
                        // Multi-touch pinch zoom ONLY consumes when 2+ fingers are down!
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                do {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } >= 2) {
                                        val zoom = event.calculateZoom()
                                        if (zoom != 1f && abs(zoom - 1f) > 0.005f) {
                                            pxPerSec = (pxPerSec * zoom).coerceIn(22f, 360f)
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                ) {
                    val halfViewportDp = maxWidth / 2f

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(timelineScroll, enabled = !isDraggingEdge),
                        verticalAlignment = Alignment.Top
                    ) {
                        Spacer(Modifier.width(halfViewportDp))

                        Column(modifier = Modifier.fillMaxHeight()) {
                            // Time Ruler Ticks
                            val rulerWidthDp = ((totalOutDurMs / 1000f) * pxPerSec).dp.coerceAtLeast(1.dp)
                            val majorSec = when {
                                pxPerSec >= 130f -> 1
                                pxPerSec >= 60f -> 2
                                pxPerSec >= 32f -> 5
                                else -> 10
                            }
                            Canvas(modifier = Modifier.width(rulerWidthDp).height(18.dp)) {
                                val totalSec = (totalOutDurMs / 1000L).toInt().coerceAtLeast(1)
                                for (s in 0..totalSec) {
                                    val x = s * 1000f * pxPerMs
                                    val isMajor = s % majorSec == 0
                                    drawLine(
                                        color = if (isMajor) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.25f),
                                        start = Offset(x, if (isMajor) 4f else 9f),
                                        end = Offset(x, size.height),
                                        strokeWidth = if (isMajor) 2f else 1.2f
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            // Sequential Clip Blocks (end-to-end in exact user-rearranged order!)
                            Row(
                                modifier = Modifier.height(68.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                clips.forEachIndexed { idx, clip ->
                                    key(clip.id) {
                                        val isSel = idx == selectedClipIdx
                                        val clipWidthDp = ((clip.outputDurationMs / 1000f) * pxPerSec).dp.coerceAtLeast(4.dp)
                                        val startSnap by rememberUpdatedState(clip)
                                        val selIdx = idx
                                        val clipFrameSubset = remember(filmstrip, sourceDurationMs, clip.startMs, clip.endMs, clip.reverse) {
                                            if (filmstrip.isEmpty() || sourceDurationMs <= 0L) emptyList()
                                            else {
                                                val sFrac = (clip.startMs.toFloat() / sourceDurationMs).coerceIn(0f, 1f)
                                                val eFrac = (clip.endMs.toFloat() / sourceDurationMs).coerceIn(sFrac, 1f)
                                                val i0 = (sFrac * filmstrip.lastIndex).toInt().coerceIn(0, filmstrip.lastIndex)
                                                val i1 = (eFrac * filmstrip.lastIndex).toInt().coerceIn(i0, filmstrip.lastIndex)
                                                val sub = filmstrip.subList(i0, i1 + 1)
                                                if (clip.reverse) sub.reversed() else sub
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .width(clipWidthDp)
                                                .fillMaxHeight()
                                                .padding(horizontal = 1.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF1A1A1A))
                                                .border(
                                                    width = if (isSel) 2.2.dp else 0.8.dp,
                                                    color = if (isSel) Color.White else Color.White.copy(alpha = 0.28f),
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .pointerInput(clip.id) {
                                                    detectTapGestures {
                                                        selectedClipIdx = selIdx
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        val startOut = TimelineSegmentHelper.clipOutputStartMs(latestClips, selIdx)
                                                        seekToOutputMs(startOut + clip.outputDurationMs / 2L, scrollTimeline = false)
                                                    }
                                                }
                                        ) {
                                            // Clip Filmstrip / Waveform
                                            if (isVideo && clipFrameSubset.isNotEmpty()) {
                                                val shown = clipFrameSubset.take(10)
                                                Row(modifier = Modifier.fillMaxSize()) {
                                                    shown.forEach { bmp ->
                                                        Image(
                                                            bitmap = bmp.asImageBitmap(),
                                                            contentDescription = null,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                                        )
                                                    }
                                                }
                                            } else {
                                                Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
                                                    val bars = if (waveform.isNotEmpty()) waveform else FloatArray(40) { 0.3f }
                                                    val sFrac = if (sourceDurationMs > 0) (clip.startMs.toFloat() / sourceDurationMs).coerceIn(0f, 1f) else 0f
                                                    val eFrac = if (sourceDurationMs > 0) (clip.endMs.toFloat() / sourceDurationMs).coerceIn(sFrac, 1f) else 1f
                                                    val i0 = (sFrac * bars.lastIndex).toInt().coerceIn(0, bars.lastIndex)
                                                    val i1 = (eFrac * bars.lastIndex).toInt().coerceIn(i0, bars.lastIndex)
                                                    val slice = bars.copyOfRange(i0, i1 + 1).let { if (clip.reverse) it.reversedArray() else it }
                                                    val step = size.width / slice.size.coerceAtLeast(1)
                                                    slice.forEachIndexed { bi, amp ->
                                                        val h = (size.height * amp).coerceAtLeast(4f)
                                                        drawRect(
                                                            color = if (clip.muted) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.55f),
                                                            topLeft = Offset(bi * step + 1f, (size.height - h) / 2f),
                                                            size = Size((step - 1.5f).coerceAtLeast(1f), h)
                                                        )
                                                    }
                                                }
                                            }

                                            // Compact clip label pill inside clip
                                            if (clipWidthDp >= 44.dp) {
                                                Surface(
                                                    color = Color.Black.copy(alpha = 0.72f),
                                                    shape = RoundedCornerShape(4.dp),
                                                    modifier = Modifier.align(Alignment.TopStart).padding(start = if (isSel) 15.dp else 4.dp, top = 4.dp)
                                                ) {
                                                    val tag = buildString {
                                                        append(Formatters.duration(clip.outputDurationMs))
                                                        if (clip.reverse) append(" · R")
                                                        if (abs(clip.speed - 1f) > 0.02f) append(String.format(Locale.US, " · %.1f×", clip.speed))
                                                    }
                                                    Text(tag, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = Color.White, maxLines = 1, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                                }
                                            }

                                            // Hold & Slide LEFT Edge Handle (resizes startMs/endMs!)
                                            if (isSel) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.CenterStart)
                                                        .width(20.dp)
                                                        .fillMaxHeight()
                                                        .pointerInput(clip.id, pxPerMs, latestSourceDur) {
                                                            var snapshot: List<TimelineSegment> = emptyList()
                                                            var startVal = 0L
                                                            var dragAccumMs = 0f
                                                            detectHorizontalDragGestures(
                                                                onDragStart = {
                                                                    snapshot = latestClips
                                                                    startVal = if (startSnap.reverse) startSnap.endMs else startSnap.startMs
                                                                    dragAccumMs = 0f
                                                                    isDraggingEdge = true
                                                                    if (isPlaying) { isPlaying = false; player.pause() }
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                },
                                                                onDragEnd = {
                                                                    isDraggingEdge = false
                                                                    edgeTooltip = null
                                                                    if (latestClips != snapshot) {
                                                                        undoStack = (latestUndo + listOf(snapshot)).takeLast(40)
                                                                        redoStack = emptyList()
                                                                    }
                                                                },
                                                                onDragCancel = { isDraggingEdge = false; edgeTooltip = null },
                                                                onHorizontalDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    if (pxPerMs <= 0f) return@detectHorizontalDragGestures
                                                                    val spd = startSnap.speed.coerceIn(0.25f, 4f)
                                                                    dragAccumMs += (dragAmount / pxPerMs) * spd
                                                                    val updated = if (startSnap.reverse) {
                                                                        val targetEnd = (startVal - dragAccumMs).toLong()
                                                                        player.seekTo(targetEnd.coerceIn(0L, latestSourceDur))
                                                                        edgeTooltip = "IN ${Formatters.durationPrecise(targetEnd.coerceIn(0L, latestSourceDur))}"
                                                                        TimelineSegmentHelper.resizeClipEnd(latestClips, selIdx, targetEnd, latestSourceDur)
                                                                    } else {
                                                                        val targetStart = (startVal + dragAccumMs).toLong()
                                                                        player.seekTo(targetStart.coerceIn(0L, latestSourceDur))
                                                                        edgeTooltip = "IN ${Formatters.durationPrecise(targetStart.coerceIn(0L, latestSourceDur))}"
                                                                        TimelineSegmentHelper.resizeClipStart(latestClips, selIdx, targetStart)
                                                                    }
                                                                    clips = updated
                                                                }
                                                            )
                                                        },
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    Box(
                                                        modifier = Modifier.width(11.dp).fillMaxHeight().background(Color.White),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Box(modifier = Modifier.width(2.dp).height(20.dp).background(Color.Black))
                                                    }
                                                }

                                                // Hold & Slide RIGHT Edge Handle (resizes endMs/startMs!)
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.CenterEnd)
                                                        .width(20.dp)
                                                        .fillMaxHeight()
                                                        .pointerInput(clip.id, pxPerMs, latestSourceDur) {
                                                            var snapshot: List<TimelineSegment> = emptyList()
                                                            var endVal = 0L
                                                            var dragAccumMs = 0f
                                                            detectHorizontalDragGestures(
                                                                onDragStart = {
                                                                    snapshot = latestClips
                                                                    endVal = if (startSnap.reverse) startSnap.startMs else startSnap.endMs
                                                                    dragAccumMs = 0f
                                                                    isDraggingEdge = true
                                                                    if (isPlaying) { isPlaying = false; player.pause() }
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                },
                                                                onDragEnd = {
                                                                    isDraggingEdge = false
                                                                    edgeTooltip = null
                                                                    if (latestClips != snapshot) {
                                                                        undoStack = (latestUndo + listOf(snapshot)).takeLast(40)
                                                                        redoStack = emptyList()
                                                                    }
                                                                },
                                                                onDragCancel = { isDraggingEdge = false; edgeTooltip = null },
                                                                onHorizontalDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    if (pxPerMs <= 0f) return@detectHorizontalDragGestures
                                                                    val spd = startSnap.speed.coerceIn(0.25f, 4f)
                                                                    dragAccumMs += (dragAmount / pxPerMs) * spd
                                                                    val updated = if (startSnap.reverse) {
                                                                        val targetStart = (endVal - dragAccumMs).toLong()
                                                                        player.seekTo(targetStart.coerceIn(0L, latestSourceDur))
                                                                        edgeTooltip = "OUT ${Formatters.durationPrecise(targetStart.coerceIn(0L, latestSourceDur))}"
                                                                        TimelineSegmentHelper.resizeClipStart(latestClips, selIdx, targetStart)
                                                                    } else {
                                                                        val targetEnd = (endVal + dragAccumMs).toLong()
                                                                        player.seekTo(targetEnd.coerceIn(0L, latestSourceDur))
                                                                        edgeTooltip = "OUT ${Formatters.durationPrecise(targetEnd.coerceIn(0L, latestSourceDur))}"
                                                                        TimelineSegmentHelper.resizeClipEnd(latestClips, selIdx, targetEnd, latestSourceDur)
                                                                    }
                                                                    clips = updated
                                                                }
                                                            )
                                                        },
                                                    contentAlignment = Alignment.CenterEnd
                                                ) {
                                                    Box(
                                                        modifier = Modifier.width(11.dp).fillMaxHeight().background(Color.White),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Box(modifier = Modifier.width(2.dp).height(20.dp).background(Color.Black))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.width(halfViewportDp))
                    }

                    // Fixed Center Vertical White Playhead Line (signature look from screenshot!)
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(2.5.dp)
                            .fillMaxHeight()
                            .background(Color.White)
                    )
                }
            }

            // Expandable Contextual Parameter Drawer (Speed / Volume / Denoise / Stab / More)
            AnimatedVisibility(visible = activeDrawer != EditorDrawer.NONE) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF111111))
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (activeDrawer) {
                        EditorDrawer.SPEED -> if (selectedClip != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("CLIP #${selectedClipIdx + 1} SPEED", style = MaterialTheme.typography.labelMedium, color = Color(0xFFB3B3B3))
                                Text(String.format(Locale.US, "%.2f×", selectedClip.speed), style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f).forEach { sp ->
                                    FilterChipPill(
                                        label = "${sp}×".replace(".0×", "×"),
                                        selected = abs(selectedClip.speed - sp) < 0.03f,
                                        onClick = { pushClips(TimelineSegmentHelper.updateClipSpeed(clips, selectedClipIdx, sp)) }
                                    )
                                }
                            }
                            EditorSlider("Speed", selectedClip.speed, 0.25f..4f, String.format(Locale.US, "%.2f×", selectedClip.speed)) {
                                clips = TimelineSegmentHelper.updateClipSpeed(clips, selectedClipIdx, it)
                            }
                            OutlinedButton(
                                onClick = { pushClips(TimelineSegmentHelper.applySpeedAll(clips, selectedClip.speed)) },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().height(34.dp)
                            ) {
                                Text("Apply ${String.format(Locale.US, "%.2f×", selectedClip.speed)} to All Clips", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            }
                        }
                        EditorDrawer.VOLUME -> if (selectedClip != null) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChipPill(
                                        label = if (selectedClip.muted) "Clip Muted" else "Mute Clip",
                                        selected = selectedClip.muted,
                                        leadingIcon = if (selectedClip.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        onClick = { pushClips(TimelineSegmentHelper.toggleClipMute(clips, selectedClipIdx)) }
                                    )
                                    FilterChipPill("Mute All", muteMaster, { muteMaster = !muteMaster })
                                }
                            }
                            EditorSlider("Clip Vol", selectedClip.volume, 0f..3f, "${(selectedClip.volume * 100).toInt()}%") {
                                clips = TimelineSegmentHelper.updateClipVolume(clips, selectedClipIdx, it)
                            }
                            EditorSlider("Fade In", fadeInMs.toFloat(), 0f..4000f, "${fadeInMs / 1000f}s") { fadeInMs = it.toLong() }
                            EditorSlider("Fade Out", fadeOutMs.toFloat(), 0f..4000f, "${fadeOutMs / 1000f}s") { fadeOutMs = it.toLong() }
                            if (!isVideo) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AudioExportFormat.entries.forEach { fmt -> FilterChipPill(fmt.label, audioFormat == fmt, { audioFormat = fmt }) }
                                    FilterChipPill("Normalize", normalizePeak, { normalizePeak = !normalizePeak })
                                }
                            }
                        }
                        EditorDrawer.DENOISE -> {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("STFT Noise Removal", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Switch(checked = denoiseEnabled, onCheckedChange = { denoiseEnabled = it })
                            }
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DenoiseMode.entries.forEach { m -> FilterChipPill(m.label, denoiseMode == m, { denoiseMode = m; denoiseEnabled = true }) }
                            }
                            EditorSlider("Strength", denoiseStrength, 0f..1f, "${(denoiseStrength * 100).toInt()}%") { denoiseStrength = it; denoiseEnabled = true }
                        }
                        EditorDrawer.STABILIZE -> {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("2-Pass Video Stabilization", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Switch(checked = stabilizeEnabled, onCheckedChange = { stabilizeEnabled = it })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChipPill("Light", stabilizeStrength < 0.45f, { stabilizeStrength = 0.35f; stabilizeEnabled = true })
                                FilterChipPill("Balanced", stabilizeStrength in 0.45f..0.78f, { stabilizeStrength = 0.65f; stabilizeEnabled = true })
                                FilterChipPill("Tripod", stabilizeStrength > 0.78f, { stabilizeStrength = 0.92f; stabilizeEnabled = true })
                            }
                            EditorSlider("Smooth", stabilizeStrength, 0.1f..1f, "${(stabilizeStrength * 100).toInt()}%") { stabilizeStrength = it; stabilizeEnabled = true }
                        }
                        EditorDrawer.MORE -> {
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VideoResolution.entries.forEach { r -> FilterChipPill(r.label, resolution == r, { resolution = r }) }
                            }
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VideoCodecChoice.entries.forEach { c -> FilterChipPill(c.label, codec == c, { codec = c }) }
                                FilterChipPill("Rot $rotationDeg°", rotationDeg != 0, { rotationDeg = (rotationDeg + 90) % 360 }, Icons.AutoMirrored.Rounded.RotateRight)
                                FilterChipPill("Mirror", flipH, { flipH = !flipH })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { startExport(extractAudioOnly = true) }, shape = CircleShape, modifier = Modifier.weight(1f).height(36.dp)) {
                                    Icon(Icons.Rounded.LibraryMusic, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Extract Audio", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = {
                                    val srcMs = TimelineSegmentHelper.mapOutputToSource(clips, outputPosMs)?.sourceMs ?: 0L
                                    scope.launch {
                                        val bmp = VideoToolsEngine.extractFrame(context, uri, srcMs)
                                        if (bmp != null) {
                                            val saved = MediaSaver.saveBitmapToGallery(context, bmp, "YouExplore_Frame_${Formatters.fileStamp()}", "YouExplore", Bitmap.CompressFormat.PNG)
                                            bmp.recycle()
                                            Toast.makeText(context, if (saved != null) "Frame saved" else "Failed", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }, shape = CircleShape, modifier = Modifier.weight(1f).height(36.dp)) {
                                    Icon(Icons.Rounded.PhotoCamera, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save Frame", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        EditorDrawer.NONE -> Unit
                    }
                }
            }

            // Bottom Icon-Above-Label Tool Strip (Clean B&W CapCut-style — ONLY essential power tools!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0A0A))
                    .border(0.6.dp, Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeDrawer != EditorDrawer.NONE) {
                    Surface(
                        color = Color(0xFF1F1F1F),
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.size(38.dp).clickable { activeDrawer = EditorDrawer.NONE }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.KeyboardArrowDown, "Collapse", modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolStripButton(Icons.AutoMirrored.Rounded.CallSplit, "Split") {
                        val (next, sel) = TimelineSegmentHelper.splitClipAtOutputMs(clips, outputPosMs)
                        if (next.size > clips.size) pushClips(next, sel)
                        else Toast.makeText(context, "Move playhead inside a clip", Toast.LENGTH_SHORT).show()
                    }
                    ToolStripButton(Icons.Rounded.DeleteOutline, "Delete") {
                        pushClips(TimelineSegmentHelper.deleteClip(clips, selectedClipIdx, sourceDurationMs))
                    }
                    ToolStripButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        label = "Left",
                        enabled = selectedClipIdx > 0
                    ) {
                        val dest = selectedClipIdx - 1
                        pushClips(TimelineSegmentHelper.moveClip(clips, selectedClipIdx, dest), dest)
                    }
                    ToolStripButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        label = "Right",
                        enabled = selectedClipIdx < clips.lastIndex
                    ) {
                        val dest = selectedClipIdx + 1
                        pushClips(TimelineSegmentHelper.moveClip(clips, selectedClipIdx, dest), dest)
                    }
                    ToolStripButton(Icons.Rounded.ContentCopy, "Dup") {
                        pushClips(TimelineSegmentHelper.duplicateClip(clips, selectedClipIdx), selectedClipIdx + 1)
                    }
                    ToolStripButton(Icons.Rounded.Speed, "Speed", active = activeDrawer == EditorDrawer.SPEED) {
                        activeDrawer = if (activeDrawer == EditorDrawer.SPEED) EditorDrawer.NONE else EditorDrawer.SPEED
                    }
                    ToolStripButton(Icons.Rounded.FastRewind, "Reverse", active = selectedClip?.reverse == true) {
                        if (selectedClip != null) pushClips(TimelineSegmentHelper.toggleClipReverse(clips, selectedClipIdx))
                    }
                    ToolStripButton(Icons.Rounded.Tune, "Audio", active = activeDrawer == EditorDrawer.VOLUME) {
                        activeDrawer = if (activeDrawer == EditorDrawer.VOLUME) EditorDrawer.NONE else EditorDrawer.VOLUME
                    }
                    ToolStripButton(Icons.Rounded.NoiseAware, "Denoise", active = activeDrawer == EditorDrawer.DENOISE || denoiseEnabled) {
                        activeDrawer = if (activeDrawer == EditorDrawer.DENOISE) EditorDrawer.NONE else EditorDrawer.DENOISE
                    }
                    if (isVideo) {
                        ToolStripButton(Icons.Rounded.AutoFixHigh, "Stab", active = activeDrawer == EditorDrawer.STABILIZE || stabilizeEnabled) {
                            activeDrawer = if (activeDrawer == EditorDrawer.STABILIZE) EditorDrawer.NONE else EditorDrawer.STABILIZE
                        }
                        ToolStripButton(Icons.Rounded.MoreHoriz, "More", active = activeDrawer == EditorDrawer.MORE) {
                            activeDrawer = if (activeDrawer == EditorDrawer.MORE) EditorDrawer.NONE else EditorDrawer.MORE
                        }
                    }
                }
            }
        }
    }

    if (showExportSheet) {
        val ext = if (isVideo) "mp4" else audioFormat.ext
        val copyName = MediaSaver.buildCopyName(sourceLoc.displayName, ext, "_edit")
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            containerColor = Color(0xFF141414),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Export ${if (isVideo) "Video" else "Audio"}", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(
                    "${clips.size} clip(s) · ${Formatters.durationPrecise(totalOutDurMs)} · Folder: ${sourceLoc.folderLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA3A3A3),
                    maxLines = 2
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                Button(
                    onClick = {
                        showExportSheet = false
                        startExport(extractAudioOnly = false, saveMode = ExportSaveMode.COPY_NEAR_ORIGINAL)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Save as Copy (Near Original)", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
                Text("Creates $copyName inside ${sourceLoc.folderLabel}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF999999))
                OutlinedButton(
                    onClick = {
                        showExportSheet = false
                        if (sourceLoc.canDirectOverwrite || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) {
                            startExport(extractAudioOnly = false, saveMode = ExportSaveMode.OVERWRITE_ORIGINAL)
                        } else {
                            onRequestWritePermission(uri) {
                                startExport(extractAudioOnly = false, saveMode = ExportSaveMode.OVERWRITE_ORIGINAL)
                            }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Overwrite Original", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                Text("Replaces ${sourceLoc.displayName} permanently in place.", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8C8C8C))
                if (isVideo) {
                    OutlinedButton(
                        onClick = {
                            showExportSheet = false
                            startExport(extractAudioOnly = true, saveMode = ExportSaveMode.COPY_NEAR_ORIGINAL)
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Extract Audio Only (M4A Copy)", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolStripButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val fg = when {
        !enabled -> Color(0xFF4D4D4D)
        active -> Color.Black
        else -> Color.White
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Color.White else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, label, tint = fg, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = fg, maxLines = 1)
    }
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(32.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.width(64.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            ),
            modifier = Modifier.weight(1f)
        )
        Text(readout, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(46.dp), maxLines = 1)
    }
}
