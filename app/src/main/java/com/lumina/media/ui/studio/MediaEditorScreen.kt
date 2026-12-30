package com.lumina.media.ui.studio

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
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
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.ui.ThumbIconButton
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.MediaSaver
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

enum class EditorInitialTab {
    TRIM,
    DENOISE,
    STABILIZE,
    AUDIO,
    VIDEO
}

/**
 * YouExplore Monochrome Pro Audio & Video Studio Editor.
 *
 * One-hand bottom architecture:
 *  - Unlimited Multiple Trims: Mark In [ / Mark Out ] -> +Keep or -Omit, plus 1-tap Split!
 *  - Interactive Multi-Trim Queue with ±0.5s frame nudges, Keep↔Omit toggle, Jump & Delete
 *  - Undo / Redo history for every trim
 *  - Live "Preview Cuts" mode (skips all omitted segments automatically during playback!)
 *  - Diagonal-hatched B&W timeline showing exact cuts with zero visual clutter
 *  - Live A/B STFT Spectral Noise Removal & 2-Pass Video Stabilization
 */
@Composable
fun MediaEditorScreen(
    uri: Uri,
    isVideo: Boolean,
    displayName: String,
    initialTab: EditorInitialTab = EditorInitialTab.TRIM,
    exportJobs: ExportJobManager,
    appScope: CoroutineScope,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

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

    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }

    // Multi-trim state + Undo/Redo stacks
    var segments by remember { mutableStateOf<List<TimelineSegment>>(emptyList()) }
    var undoStack by remember { mutableStateOf<List<List<TimelineSegment>>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<List<TimelineSegment>>>(emptyList()) }
    var selectedSegIdx by remember { mutableIntStateOf(0) }
    var markInMs by remember { mutableStateOf<Long?>(null) }
    var markOutMs by remember { mutableStateOf<Long?>(null) }
    var previewCutsOnly by remember { mutableStateOf(true) }

    var filmstrip by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var waveform by remember { mutableStateOf(FloatArray(0)) }

    var activeTab by remember {
        mutableIntStateOf(
            when (initialTab) {
                EditorInitialTab.TRIM -> 0
                EditorInitialTab.DENOISE -> 1
                EditorInitialTab.STABILIZE -> if (isVideo) 2 else 0
                EditorInitialTab.AUDIO -> if (isVideo) 3 else 2
                EditorInitialTab.VIDEO -> if (isVideo) 4 else 0
            }
        )
    }

    var denoiseEnabled by remember { mutableStateOf(initialTab == EditorInitialTab.DENOISE) }
    var denoiseStrength by remember { mutableFloatStateOf(0.68f) }
    var denoiseMode by remember { mutableStateOf(DenoiseMode.AUTO_VOICE) }
    var normalizePeak by remember { mutableStateOf(false) }

    var stabilizeEnabled by remember { mutableStateOf(isVideo && initialTab == EditorInitialTab.STABILIZE) }
    var stabilizeStrength by remember { mutableFloatStateOf(0.65f) }

    var muteAudio by remember { mutableStateOf(false) }
    var volumeGain by remember { mutableFloatStateOf(1f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var fadeInMs by remember { mutableLongStateOf(0L) }
    var fadeOutMs by remember { mutableLongStateOf(0L) }
    var reverseAudio by remember { mutableStateOf(false) }
    var audioFormat by remember { mutableStateOf(AudioExportFormat.M4A) }

    var resolution by remember { mutableStateOf(VideoResolution.ORIGINAL) }
    var codec by remember { mutableStateOf(VideoCodecChoice.H264) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(0f) }
    var saturation by remember { mutableFloatStateOf(0f) }
    var watermarkText by remember { mutableStateOf("") }

    fun pushSegments(next: List<TimelineSegment>) {
        if (next == segments) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        undoStack = (undoStack + listOf(segments)).takeLast(25)
        redoStack = emptyList()
        segments = next
        selectedSegIdx = selectedSegIdx.coerceIn(0, (next.size - 1).coerceAtLeast(0))
    }

    LaunchedEffect(denoiseEnabled, denoiseStrength, denoiseMode, volumeGain) {
        liveProcessor.denoiseEnabled = denoiseEnabled
        liveProcessor.denoiseStrength = denoiseStrength
        liveProcessor.denoiseMode = denoiseMode
        liveProcessor.volumeGain = if (muteAudio) 0f else volumeGain
    }
    LaunchedEffect(muteAudio) { player.volume = if (muteAudio) 0f else 1f }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val d = player.duration.coerceAtLeast(0L)
                    if (d > 0L && durationMs == 0L) {
                        durationMs = d
                        segments = TimelineSegmentHelper.fullRange(d)
                    }
                }
            }
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }

    // Live playback loop with automatic skip-cuts preview!
    LaunchedEffect(isPlaying, previewCutsOnly, segments) {
        while (isActive && isPlaying) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            positionMs = pos
            if (previewCutsOnly && durationMs > 0L && (segments.any { !it.keep } || segments.size > 1)) {
                val jumpTo = TimelineSegmentHelper.nextKeptPositionIfOmitted(pos, durationMs, segments)
                if (jumpTo != null) {
                    if (jumpTo >= durationMs - 80L) {
                        player.pause()
                    } else {
                        player.seekTo(jumpTo)
                        positionMs = jumpTo
                    }
                }
            }
            delay(90L)
        }
    }

    LaunchedEffect(uri, isVideo) {
        if (isVideo) filmstrip = VideoToolsEngine.extractFilmstrip(context, uri, frameCount = 14)
        waveform = AudioToolsEngine.extractWaveform(context, uri, barCount = 88)
    }

    val keptRanges = remember(durationMs, segments) {
        TimelineSegmentHelper.resolveKeptRanges(durationMs, segments)
    }
    val outputDurMs = remember(keptRanges, speed) {
        (keptRanges.sumOf { it.second - it.first } / speed.coerceAtLeast(0.25f)).toLong()
    }

    fun startMainExport(extractAudioOnly: Boolean = false) {
        val base = displayName.substringBeforeLast('.').ifBlank { "YouExplore" }
        val stamps = Formatters.fileStamp()
        val jobTitle = when {
            extractAudioOnly -> "Extracting audio"
            isVideo && stabilizeEnabled && denoiseEnabled -> "Stabilizing + Denoising"
            isVideo && stabilizeEnabled -> "Stabilizing video"
            denoiseEnabled -> "Removing noise"
            else -> if (isVideo) "Exporting video" else "Exporting audio"
        }
        val jobId = exportJobs.startJob(jobTitle, "${keptRanges.size} trim(s) · Preparing…")
        Toast.makeText(context, "$jobTitle in background…", Toast.LENGTH_SHORT).show()
        onBack()

        appScope.launch(Dispatchers.IO) {
            val res = if (isVideo && !extractAudioOnly) {
                val outFile = File(context.cacheDir, "${base}_youexplore_$stamps.mp4")
                VideoToolsEngine.exportVideo(
                    context = context,
                    inputUri = uri,
                    params = VideoEditParams(
                        segments = segments,
                        totalDurationMs = durationMs,
                        muteAudio = muteAudio,
                        volumeGain = volumeGain,
                        speed = speed,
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
                        codec = codec,
                        brightness = brightness,
                        contrast = contrast,
                        saturation = saturation,
                        watermarkText = watermarkText
                    ),
                    outputFile = outFile,
                    onProgress = { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                ).map { file ->
                    val saved = MediaSaver.saveFileToMediaStore(context, file, file.name, "video/mp4", "YouExplore")
                    file.delete(); saved
                }
            } else {
                val ext = if (extractAudioOnly) "m4a" else audioFormat.ext
                val mime = if (extractAudioOnly) "audio/mp4" else audioFormat.mime
                val outFile = File(context.cacheDir, "${base}_youexplore_$stamps.$ext")
                if (extractAudioOnly) {
                    VideoToolsEngine.exportVideo(
                        context, uri,
                        VideoEditParams(
                            segments = segments, totalDurationMs = durationMs,
                            denoiseEnabled = denoiseEnabled, denoiseStrength = denoiseStrength,
                            denoiseMode = denoiseMode, volumeGain = volumeGain, extractAudioOnly = true
                        ), outFile, { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                    ).map { f -> val s = MediaSaver.saveFileToMediaStore(context, f, f.name, mime, "YouExplore"); f.delete(); s }
                } else {
                    AudioToolsEngine.exportAudio(
                        context, uri,
                        AudioEditParams(
                            segments = segments, totalDurationMs = durationMs,
                            speed = speed, volumeGain = volumeGain, fadeInMs = fadeInMs, fadeOutMs = fadeOutMs,
                            denoiseEnabled = denoiseEnabled, denoiseStrength = denoiseStrength, denoiseMode = denoiseMode,
                            reverseAudio = reverseAudio, normalizePeak = normalizePeak, format = audioFormat
                        ), outFile, { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                    ).map { f -> val s = MediaSaver.saveFileToMediaStore(context, f, f.name, mime, "YouExplore"); f.delete(); s }
                }
            }
            res.onSuccess { savedUri ->
                if (savedUri != null) exportJobs.completeJob(jobId, outputUri = savedUri, subtitle = "Saved to YouExplore folder")
                else exportJobs.failJob(jobId, "Could not save output")
            }.onFailure { err -> exportJobs.failJob(jobId, err.message ?: "Export failed") }
        }
    }

    fun startSplitExport() {
        if (keptRanges.size < 2) {
            Toast.makeText(context, "Keep 2+ trims first to export separate clips", Toast.LENGTH_SHORT).show()
            return
        }
        val base = displayName.substringBeforeLast('.').ifBlank { "Clip" }
        val jobId = exportJobs.startJob("Exporting ${keptRanges.size} clips", "Starting…")
        Toast.makeText(context, "Splitting ${keptRanges.size} clips in background…", Toast.LENGTH_SHORT).show()
        appScope.launch(Dispatchers.IO) {
            val outDir = File(context.cacheDir, "splits_${System.currentTimeMillis()}")
            val res = if (isVideo) {
                VideoToolsEngine.splitVideo(context, uri, keptRanges, outDir, base) { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
            } else {
                AudioToolsEngine.splitAudio(context, uri, keptRanges, outDir, base) { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
            }
            res.onSuccess { files ->
                var lastUri: Uri? = null
                val mime = if (isVideo) "video/mp4" else "audio/mp4"
                files.forEach { f ->
                    lastUri = MediaSaver.saveFileToMediaStore(context, f, f.name, mime, "YouExplore")
                    f.delete()
                }
                exportJobs.completeJob(jobId, outputUri = lastUri, subtitle = "Saved ${files.size} separate clips")
            }.onFailure { err -> exportJobs.failJob(jobId, err.message ?: "Split failed") }
        }
    }

    val tabs = if (isVideo) listOf("Trims", "Denoise", "Stabilize", "Audio", "Video")
    else listOf("Trims", "Denoise", "Audio")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Minimal read-only header (no hard-to-reach top buttons!)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    displayName.substringBeforeLast('.'),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${Formatters.durationPrecise(durationMs)} → ${Formatters.durationPrecise(outputDurMs)}  ·  ${keptRanges.size} kept",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA3A3A3)
                )
            }
            if (denoiseEnabled) {
                Surface(color = Color.White, shape = CircleShape) {
                    Text(
                        "DENOISE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Media Preview Stage (upper display region)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isVideo) 205.dp else 115.dp)
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0D0D0D))
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                .clickable { if (player.isPlaying) player.pause() else player.play() },
            contentAlignment = Alignment.Center
        ) {
            if (isVideo) {
                AndroidView(
                    factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = false } },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 18.dp)
                        .pointerInput(durationMs) {
                            detectTapGestures { offset ->
                                if (durationMs > 0) {
                                    val t = ((offset.x / size.width).coerceIn(0f, 1f) * durationMs).toLong()
                                    player.seekTo(t); positionMs = t
                                }
                            }
                        }
                ) {
                    val bars = if (waveform.isNotEmpty()) waveform else FloatArray(52) { 0.3f }
                    val wStep = size.width / bars.size
                    val progFrac = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                    bars.forEachIndexed { idx, amp ->
                        val frac = idx.toFloat() / bars.size
                        val h = (size.height * amp * (if (denoiseEnabled) 0.85f else 1f)).coerceAtLeast(5f)
                        drawRoundRect(
                            color = if (frac <= progFrac) Color.White else Color.White.copy(alpha = 0.22f),
                            topLeft = Offset(idx * wStep + 2f, (size.height - h) / 2f),
                            size = Size((wStep - 4f).coerceAtLeast(2f), h),
                            cornerRadius = CornerRadius(3f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Scrollable Tool Panel (sits directly above timeline + thumb dock!)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activeLabel = tabs.getOrElse(activeTab) { "Trims" }
            when (activeLabel) {
                "Trims" -> {
                    // Quick Mark In/Out summary banner if user is creating a new trim range
                    if (markInMs != null || markOutMs != null) {
                        val s = markInMs ?: 0L
                        val e = markOutMs ?: durationMs
                        val lo = minOf(s, e)
                        val hi = maxOf(s, e)
                        GlassCard(cornerRadius = 16.dp, containerColor = Color(0xFF1A1A1A)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "[ ${Formatters.durationPrecise(lo)} → ${Formatters.durationPrecise(hi)} ]",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        color = Color.White, shape = CircleShape,
                                        modifier = Modifier.clickable {
                                            pushSegments(TimelineSegmentHelper.addKeepRange(segments, lo, hi, durationMs))
                                            markInMs = null; markOutMs = null
                                        }
                                    ) {
                                        Text("+ KEEP", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.Black, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                    }
                                    Surface(
                                        color = Color(0xFF2B2B2B), shape = CircleShape,
                                        modifier = Modifier.border(0.8.dp, Color.White.copy(alpha = 0.4f), CircleShape).clickable {
                                            pushSegments(TimelineSegmentHelper.addOmitRange(segments, lo, hi, durationMs))
                                            markInMs = null; markOutMs = null
                                        }
                                    ) {
                                        Text("− OMIT", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Interactive Multi-Trim Queue List
                    segments.forEachIndexed { idx, seg ->
                        val isSel = idx == selectedSegIdx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        !seg.keep -> Color(0xFF0E0E0E)
                                        isSel -> Color(0xFF1F1F1F)
                                        else -> Color(0xFF141414)
                                    }
                                )
                                .border(
                                    if (isSel) 1.5.dp else 0.8.dp,
                                    if (seg.keep) Color.White.copy(alpha = if (isSel) 0.9f else 0.25f) else Color.White.copy(alpha = 0.14f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    selectedSegIdx = idx
                                    player.seekTo(seg.startMs)
                                    positionMs = seg.startMs
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Keep / Omit toggle badge
                            Surface(
                                color = if (seg.keep) Color.White else Color.Transparent,
                                shape = CircleShape,
                                modifier = Modifier
                                    .border(0.9.dp, Color.White.copy(alpha = if (seg.keep) 1f else 0.4f), CircleShape)
                                    .clickable { pushSegments(TimelineSegmentHelper.toggleKeep(segments, idx)) }
                            ) {
                                Text(
                                    if (seg.keep) "KEEP" else "OMIT",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                                    color = if (seg.keep) Color.Black else Color.Gray,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "#${idx + 1}  ${Formatters.durationPrecise(seg.startMs)} – ${Formatters.durationPrecise(seg.endMs)}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        textDecoration = if (!seg.keep) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (seg.keep) Color.White else Color.Gray
                                )
                                Text(
                                    "${Formatters.durationPrecise(seg.durationMs)} duration",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF737373)
                                )
                            }
                            // Frame-accurate nudge buttons for selected segment!
                            if (isSel && durationMs > 0L) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    MiniNudgeBtn("−") { pushSegments(TimelineSegmentHelper.nudgeStart(segments, idx, -500L, durationMs)) }
                                    MiniNudgeBtn("+") { pushSegments(TimelineSegmentHelper.nudgeEnd(segments, idx, +500L, durationMs)) }
                                }
                            }
                            if (segments.size > 1) {
                                IconButton(
                                    onClick = { pushSegments(TimelineSegmentHelper.removeSegment(segments, idx, durationMs)) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, "Delete trim", tint = Color(0xFF888888), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (keptRanges.size >= 2) {
                        OutlinedButton(onClick = { startSplitExport() }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.ContentCut, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export ${keptRanges.size} Separate Clips")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                "Denoise" -> {
                    GlassCard(cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.NoiseAware, null, tint = Color.White)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("STFT Noise Removal", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                        Text("Hear live A/B difference on Play", style = MaterialTheme.typography.bodySmall, color = Color(0xFFA3A3A3))
                                    }
                                }
                                Switch(checked = denoiseEnabled, onCheckedChange = { denoiseEnabled = it })
                            }
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DenoiseMode.entries.forEach { m -> FilterChipPill(m.label, denoiseMode == m, { denoiseMode = m }) }
                            }
                            EditorSlider("Strength", denoiseStrength, 0f..1f, "${(denoiseStrength * 100).toInt()}%") { denoiseStrength = it }
                            if (!isVideo) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Peak Normalize (-0.5 dB)", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    Switch(checked = normalizePeak, onCheckedChange = { normalizePeak = it })
                                }
                            }
                        }
                    }
                }

                "Stabilize" -> {
                    GlassCard(cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AutoFixHigh, null, tint = Color.White)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("2-Pass Stabilization", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                        Text("Auto-crops shake edges cleanly", style = MaterialTheme.typography.bodySmall, color = Color(0xFFA3A3A3))
                                    }
                                }
                                Switch(checked = stabilizeEnabled, onCheckedChange = { stabilizeEnabled = it })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChipPill("Light", stabilizeStrength < 0.45f, { stabilizeStrength = 0.35f; stabilizeEnabled = true })
                                FilterChipPill("Balanced", stabilizeStrength in 0.45f..0.78f, { stabilizeStrength = 0.65f; stabilizeEnabled = true })
                                FilterChipPill("Tripod", stabilizeStrength > 0.78f, { stabilizeStrength = 0.92f; stabilizeEnabled = true })
                            }
                            EditorSlider("Smooth", stabilizeStrength, 0.1f..1f, "${(stabilizeStrength * 100).toInt()}%") { stabilizeStrength = it; stabilizeEnabled = true }
                        }
                    }
                }

                "Audio" -> {
                    GlassCard(cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isVideo) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeOff, null, tint = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Mute Audio", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    }
                                    Switch(checked = muteAudio, onCheckedChange = { muteAudio = it })
                                }
                            }
                            EditorSlider("Volume", volumeGain, 0f..3f, "${(volumeGain * 100).toInt()}%") { volumeGain = it }
                            EditorSlider("Speed", speed, 0.25f..4f, String.format("%.2f×", speed)) { speed = it }
                            EditorSlider("Fade In", fadeInMs.toFloat(), 0f..5000f, "${fadeInMs / 1000f}s") { fadeInMs = it.toLong() }
                            EditorSlider("Fade Out", fadeOutMs.toFloat(), 0f..5000f, "${fadeOutMs / 1000f}s") { fadeOutMs = it.toLong() }
                            if (!isVideo) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Reverse Audio", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    Switch(checked = reverseAudio, onCheckedChange = { reverseAudio = it })
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AudioExportFormat.entries.forEach { fmt -> FilterChipPill(fmt.label, audioFormat == fmt, { audioFormat = fmt }) }
                                }
                            } else {
                                OutlinedButton(onClick = { startMainExport(extractAudioOnly = true) }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.LibraryMusic, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Extract Audio Track (M4A)")
                                }
                            }
                        }
                    }
                }

                "Video" -> {
                    GlassCard(cornerRadius = 18.dp) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VideoResolution.entries.forEach { r -> FilterChipPill(r.label, resolution == r, { resolution = r }) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VideoCodecChoice.entries.forEach { c -> FilterChipPill(c.label, codec == c, { codec = c }) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChipPill("Rotate ${rotationDeg}°", rotationDeg != 0, { rotationDeg = (rotationDeg + 90) % 360 }, Icons.AutoMirrored.Rounded.RotateRight)
                                FilterChipPill("Mirror H", flipH, { flipH = !flipH })
                            }
                            EditorSlider("Bright", brightness, -0.5f..0.5f, "${(brightness * 100).toInt()}") { brightness = it }
                            EditorSlider("Contrast", contrast, -0.5f..0.5f, "${(contrast * 100).toInt()}") { contrast = it }
                            EditorSlider("Sat", saturation, -100f..100f, "${saturation.toInt()}") { saturation = it }
                            OutlinedTextField(value = watermarkText, onValueChange = { watermarkText = it }, label = { Text("Watermark text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val bmp = VideoToolsEngine.extractFrame(context, uri, positionMs)
                                            if (bmp != null) {
                                                val saved = MediaSaver.saveBitmapToGallery(context, bmp, "YouExplore_Frame_${Formatters.fileStamp()}", "YouExplore", Bitmap.CompressFormat.PNG)
                                                bmp.recycle()
                                                Toast.makeText(context, if (saved != null) "Frame saved" else "Save failed", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }, shape = CircleShape, modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PhotoCamera, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Frame")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val start = positionMs
                                        val end = (positionMs + 4000L).coerceAtMost(durationMs.coerceAtLeast(start + 1000L))
                                        val jobId = exportJobs.startJob("Creating GIF", "Sampling frames…")
                                        Toast.makeText(context, "Building GIF…", Toast.LENGTH_SHORT).show()
                                        appScope.launch(Dispatchers.IO) {
                                            val f = File(context.cacheDir, "YouExplore_${Formatters.fileStamp()}.gif")
                                            VideoToolsEngine.exportVideoToGif(context, uri, start, end, 8, 360, f) { p, msg ->
                                                exportJobs.updateProgress(jobId, p, msg)
                                            }.onSuccess { gif ->
                                                val saved = MediaSaver.saveFileToMediaStore(context, gif, gif.name, "image/gif", "YouExplore")
                                                gif.delete()
                                                exportJobs.completeJob(jobId, outputUri = saved, subtitle = "GIF saved")
                                            }.onFailure { err -> exportJobs.failJob(jobId, err.message ?: "GIF failed") }
                                        }
                                    }, shape = CircleShape, modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.GifBox, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("GIF")
                                }
                            }
                        }
                    }
                }
            }
        }

        // ============ ONE-HAND BOTTOM DOCK (Timeline + Multi-Trim Controls + Tabs + Export!) ============
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0A0A))
                .border(0.8.dp, Color.White.copy(alpha = 0.12f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // High-contrast monochrome filmstrip / waveform timeline with hatched OMIT zones!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF141414))
                    .border(0.8.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                    .pointerInput(durationMs) {
                        detectTapGestures { offset ->
                            if (durationMs > 0) {
                                val t = ((offset.x / size.width).coerceIn(0f, 1f) * durationMs).toLong()
                                player.seekTo(t); positionMs = t
                            }
                        }
                    }
            ) {
                if (isVideo && filmstrip.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        filmstrip.forEach { bmp ->
                            Image(bitmap = bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                } else {
                    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 10.dp)) {
                        val bars = if (waveform.isNotEmpty()) waveform else FloatArray(56) { 0.35f }
                        val step = size.width / bars.size
                        bars.forEachIndexed { i, amp ->
                            val h = (size.height * amp).coerceAtLeast(3f)
                            drawRect(Color.White.copy(alpha = 0.28f), Offset(i * step + 1f, (size.height - h) / 2f), Size((step - 2f).coerceAtLeast(1.5f), h))
                        }
                    }
                }

                if (durationMs > 0L) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        segments.forEachIndexed { idx, seg ->
                            val x0 = (seg.startMs.toFloat() / durationMs) * size.width
                            val x1 = (seg.endMs.toFloat() / durationMs) * size.width
                            val w = (x1 - x0).coerceAtLeast(2f)
                            if (!seg.keep) {
                                // Iconic B&W diagonal hatched overlay for OMIT sections!
                                drawRect(Color.Black.copy(alpha = 0.72f), Offset(x0, 0f), Size(w, size.height))
                                var hx = x0
                                while (hx < x1) {
                                    drawLine(Color.White.copy(alpha = 0.35f), Offset(hx, size.height), Offset((hx + 18f).coerceAtMost(x1), 0f), strokeWidth = 2f)
                                    hx += 12f
                                }
                            } else if (idx == selectedSegIdx) {
                                drawRect(Color.White.copy(alpha = 0.14f), Offset(x0, 0f), Size(w, size.height))
                            }
                            drawLine(Color.White, Offset(x0, 0f), Offset(x0, size.height), strokeWidth = if (idx == selectedSegIdx) 5f else 2.5f)
                        }
                        // Mark In / Out brackets
                        markInMs?.let { m ->
                            val mx = (m.toFloat() / durationMs) * size.width
                            drawLine(Color.White, Offset(mx, 0f), Offset(mx, size.height), strokeWidth = 6f)
                            drawRect(Color.White, Offset(mx, 0f), Size(14f, 6f))
                            drawRect(Color.White, Offset(mx, size.height - 6f), Size(14f, 6f))
                        }
                        markOutMs?.let { m ->
                            val mx = (m.toFloat() / durationMs) * size.width
                            drawLine(Color.White, Offset(mx, 0f), Offset(mx, size.height), strokeWidth = 6f)
                            drawRect(Color.White, Offset((mx - 14f).coerceAtLeast(0f), 0f), Size(14f, 6f))
                            drawRect(Color.White, Offset((mx - 14f).coerceAtLeast(0f), size.height - 6f), Size(14f, 6f))
                        }
                        // Playhead
                        val px = ((positionMs.toFloat() / durationMs) * size.width).coerceIn(0f, size.width)
                        drawLine(Color.White, Offset(px, 0f), Offset(px, size.height), strokeWidth = 4f)
                        drawCircle(Color.White, radius = 6f, center = Offset(px, 6f))
                    }
                }
            }

            // One-hand multi-trim button strip (right under your thumb!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrimActionChip("[ In", markInMs != null) { markInMs = positionMs }
                TrimActionChip("] Out", markOutMs != null) { markOutMs = positionMs }
                TrimActionChip("Split", false, Icons.AutoMirrored.Rounded.CallSplit) {
                    pushSegments(TimelineSegmentHelper.splitAt(segments, positionMs))
                }
                TrimActionChip("Cut 3s", false, Icons.Rounded.Remove) {
                    if (durationMs > 500L) {
                        val s = (positionMs - 1500L).coerceAtLeast(0L)
                        val e = (positionMs + 1500L).coerceAtMost(durationMs)
                        pushSegments(TimelineSegmentHelper.addOmitRange(segments, s, e, durationMs))
                    }
                }
                TrimActionChip(if (previewCutsOnly) "Skip" else "Raw", previewCutsOnly, Icons.Rounded.Visibility) {
                    previewCutsOnly = !previewCutsOnly
                }
            }

            // Studio tool tabs
            SegmentedPillBar(
                options = tabs,
                selectedIndex = activeTab.coerceIn(tabs.indices),
                onSelect = { activeTab = it },
                modifier = Modifier.fillMaxWidth()
            )

            // Bottom Thumb Action Bar: Back · Play/Pause · Undo · Redo · Export
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ThumbIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, size = 42.dp)
                ThumbIconButton(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    "Play/Pause",
                    { if (player.isPlaying) player.pause() else player.play() },
                    active = isPlaying,
                    size = 42.dp
                )
                Text(
                    Formatters.durationPrecise(positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.width(56.dp)
                )
                if (undoStack.isNotEmpty()) {
                    ThumbIconButton(Icons.AutoMirrored.Rounded.Undo, "Undo", {
                        redoStack = redoStack + listOf(segments)
                        segments = undoStack.last()
                        undoStack = undoStack.dropLast(1)
                    }, size = 38.dp)
                }
                if (redoStack.isNotEmpty()) {
                    ThumbIconButton(Icons.AutoMirrored.Rounded.Redo, "Redo", {
                        undoStack = undoStack + listOf(segments)
                        segments = redoStack.last()
                        redoStack = redoStack.dropLast(1)
                    }, size = 38.dp)
                }
                if (segments.size > 1) {
                    ThumbIconButton(Icons.Rounded.Refresh, "Reset", {
                        pushSegments(TimelineSegmentHelper.fullRange(durationMs))
                        markInMs = null; markOutMs = null
                    }, size = 38.dp)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { startMainExport(extractAudioOnly = false) },
                    shape = CircleShape,
                    modifier = Modifier.height(42.dp)
                ) {
                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export")
                }
            }
        }
    }
}

@Composable
private fun TrimActionChip(
    label: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    val bg = if (active) Color.White else Color(0xFF1A1A1A)
    val fg = if (active) Color.Black else Color.White
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(0.8.dp, if (active) Color.White else Color.White.copy(alpha = 0.22f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(13.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1)
    }
}

@Composable
private fun MiniNudgeBtn(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color(0xFF2B2B2B))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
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
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(34.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.width(68.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.weight(1f)
        )
        Text(readout, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(50.dp), maxLines = 1)
    }
}
