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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.lumina.media.core.theme.AmberAccent
import com.lumina.media.core.theme.CyanAccent
import com.lumina.media.core.theme.EmeraldAccent
import com.lumina.media.core.theme.IndigoPrimary
import com.lumina.media.core.theme.PurpleAccent
import com.lumina.media.core.theme.RoseAccent
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.SegmentedPillBar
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
import java.util.UUID

enum class EditorInitialTab {
    TRIM,
    DENOISE,
    STABILIZE,
    AUDIO,
    VIDEO
}

/**
 * Unified Pro Audio & Video Studio Editor.
 *
 * Features:
 *  - Multi-segment visual Trim / Split / Omit timeline (remove unlimited middle ranges!)
 *  - Real STFT Spectral Noise Removal with LIVE A/B ExoPlayer preview!
 *  - True 2-Pass Video Stabilization (motion analysis + Gaussian smoothing + auto-zoom)
 *  - Full Timbre toolset: Video->Audio, Mute, Split clips, Volume boost, Fade, Speed,
 *    Reverse (audio), Convert (M4A/WAV, H.264/HEVC), Resize, Rotate, Mirror, Frame Extract,
 *    Animated GIF89a export, Watermark, Color Grade!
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

    // Live audio processor wired directly into ExoPlayer so users can A/B hear Noise Removal!
    val liveProcessor = remember { LuminaAudioEffectsProcessor() }
    val player = remember(uri) {
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(liveProcessor))
                    .build()
            }
        }
        ExoPlayer.Builder(context, renderersFactory).build().apply {
            setMediaItem(M3MediaItem.fromUri(uri))
            prepare()
        }
    }

    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }

    // Timeline segments
    var segments by remember { mutableStateOf<List<TimelineSegment>>(emptyList()) }
    var selectedSegIdx by remember { mutableIntStateOf(0) }
    var filmstrip by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var waveform by remember { mutableStateOf(FloatArray(0)) }

    // Edit parameters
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

    // Sync live ExoPlayer A/B preview parameters
    LaunchedEffect(denoiseEnabled, denoiseStrength, denoiseMode, volumeGain) {
        liveProcessor.denoiseEnabled = denoiseEnabled
        liveProcessor.denoiseStrength = denoiseStrength
        liveProcessor.denoiseMode = denoiseMode
        liveProcessor.volumeGain = if (muteAudio) 0f else volumeGain
    }
    LaunchedEffect(muteAudio) {
        player.volume = if (muteAudio) 0f else 1f
    }

    // Track duration & playback position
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
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(isPlaying) {
        while (isActive && isPlaying) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            delay(120L)
        }
    }

    // Load filmstrip or waveform asynchronously
    LaunchedEffect(uri, isVideo) {
        if (isVideo) {
            filmstrip = VideoToolsEngine.extractFilmstrip(context, uri, frameCount = 12)
        }
        waveform = AudioToolsEngine.extractWaveform(context, uri, barCount = 80)
    }

    val keptRanges = remember(durationMs, segments) {
        TimelineSegmentHelper.resolveKeptRanges(durationMs, segments)
    }
    val outputDurMs = remember(keptRanges, speed) {
        (keptRanges.sumOf { it.second - it.first } / speed.coerceAtLeast(0.25f)).toLong()
    }

    fun startMainExport(extractAudioOnly: Boolean = false) {
        val base = displayName.substringBeforeLast('.').ifBlank { "Lumina" }
        val stamps = Formatters.fileStamp()
        val jobTitle = when {
            extractAudioOnly -> "Extracting audio"
            isVideo && stabilizeEnabled && denoiseEnabled -> "Stabilizing + Denoising"
            isVideo && stabilizeEnabled -> "Stabilizing video"
            denoiseEnabled -> "Removing noise"
            else -> if (isVideo) "Exporting video" else "Exporting audio"
        }
        val jobId = exportJobs.startJob(jobTitle, "Preparing…")
        Toast.makeText(context, "$jobTitle in background…", Toast.LENGTH_SHORT).show()
        onBack()

        appScope.launch(Dispatchers.IO) {
            val res = if (isVideo && !extractAudioOnly) {
                val outFile = File(context.cacheDir, "${base}_edited_$stamps.mp4")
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
                    val saved = MediaSaver.saveFileToMediaStore(context, file, file.name, "video/mp4", "Lumina")
                    file.delete()
                    saved
                }
            } else {
                val ext = if (extractAudioOnly) "m4a" else audioFormat.ext
                val mime = if (extractAudioOnly) "audio/mp4" else audioFormat.mime
                val outFile = File(context.cacheDir, "${base}_edited_$stamps.$ext")
                if (extractAudioOnly) {
                    VideoToolsEngine.exportVideo(
                        context = context,
                        inputUri = uri,
                        params = VideoEditParams(
                            segments = segments,
                            totalDurationMs = durationMs,
                            denoiseEnabled = denoiseEnabled,
                            denoiseStrength = denoiseStrength,
                            denoiseMode = denoiseMode,
                            volumeGain = volumeGain,
                            extractAudioOnly = true
                        ),
                        outputFile = outFile,
                        onProgress = { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                    ).map { file ->
                        val saved = MediaSaver.saveFileToMediaStore(context, file, file.name, mime, "Lumina")
                        file.delete()
                        saved
                    }
                } else {
                    AudioToolsEngine.exportAudio(
                        context = context,
                        inputUri = uri,
                        params = AudioEditParams(
                            segments = segments,
                            totalDurationMs = durationMs,
                            speed = speed,
                            volumeGain = volumeGain,
                            fadeInMs = fadeInMs,
                            fadeOutMs = fadeOutMs,
                            denoiseEnabled = denoiseEnabled,
                            denoiseStrength = denoiseStrength,
                            denoiseMode = denoiseMode,
                            reverseAudio = reverseAudio,
                            normalizePeak = normalizePeak,
                            format = audioFormat
                        ),
                        outputFile = outFile,
                        onProgress = { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                    ).map { file ->
                        val saved = MediaSaver.saveFileToMediaStore(context, file, file.name, mime, "Lumina")
                        file.delete()
                        saved
                    }
                }
            }

            res.onSuccess { savedUri ->
                if (savedUri != null) {
                    exportJobs.completeJob(jobId, outputUri = savedUri, subtitle = "Saved to Lumina folder!")
                } else {
                    exportJobs.failJob(jobId, "Could not save output to gallery")
                }
            }.onFailure { err ->
                exportJobs.failJob(jobId, err.message ?: "Export failed")
            }
        }
    }

    fun startSplitExport() {
        if (keptRanges.size < 2) {
            Toast.makeText(context, "Split timeline into 2+ kept segments first", Toast.LENGTH_SHORT).show()
            return
        }
        val base = displayName.substringBeforeLast('.').ifBlank { "Clip" }
        val jobId = exportJobs.startJob("Splitting into ${keptRanges.size} files", "Starting…")
        Toast.makeText(context, "Exporting ${keptRanges.size} split files…", Toast.LENGTH_SHORT).show()
        appScope.launch(Dispatchers.IO) {
            val outDir = File(context.cacheDir, "splits_${System.currentTimeMillis()}")
            val res = if (isVideo) {
                VideoToolsEngine.splitVideo(context, uri, keptRanges, outDir, base) { p, msg ->
                    exportJobs.updateProgress(jobId, p, msg)
                }
            } else {
                AudioToolsEngine.splitAudio(context, uri, keptRanges, outDir, base) { p, msg ->
                    exportJobs.updateProgress(jobId, p, msg)
                }
            }
            res.onSuccess { files ->
                var lastUri: Uri? = null
                val mime = if (isVideo) "video/mp4" else "audio/mp4"
                files.forEach { f ->
                    lastUri = MediaSaver.saveFileToMediaStore(context, f, f.name, mime, "Lumina")
                    f.delete()
                }
                exportJobs.completeJob(jobId, outputUri = lastUri, subtitle = "Saved ${files.size} clips!")
            }.onFailure { err ->
                exportJobs.failJob(jobId, err.message ?: "Split failed")
            }
        }
    }

    val tabs = if (isVideo) listOf("Trim", "Denoise", "Stabilize", "Audio", "Video")
    else listOf("Trim", "Denoise", "Audio")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF08080B))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White) }
                Column {
                    Text(
                        displayName.substringBeforeLast('.'),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${Formatters.durationPrecise(durationMs)} → ${Formatters.durationPrecise(outputDurMs)} (${keptRanges.size} seg)",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAccent
                    )
                }
            }
            Button(
                onClick = { startMainExport(extractAudioOnly = false) },
                shape = CircleShape
            ) {
                Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export")
            }
        }

        // Media Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isVideo) 220.dp else 135.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF111118))
                .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (isVideo) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = false
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Gorgeous live waveform stage for audio!
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                        .pointerInput(durationMs) {
                            detectTapGestures { offset ->
                                if (durationMs > 0) {
                                    val frac = (offset.x / size.width).coerceIn(0f, 1f)
                                    val target = (frac * durationMs).toLong()
                                    player.seekTo(target)
                                    positionMs = target
                                }
                            }
                        }
                ) {
                    val bars = if (waveform.isNotEmpty()) waveform else FloatArray(48) { 0.3f }
                    val wStep = size.width / bars.size
                    val progFrac = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                    bars.forEachIndexed { idx, amp ->
                        val frac = idx.toFloat() / bars.size
                        val h = (size.height * amp * (if (denoiseEnabled) 0.85f else 1f)).coerceAtLeast(6f)
                        val barColor = if (frac <= progFrac) CyanAccent else Color.White.copy(alpha = 0.25f)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(idx * wStep + 2f, (size.height - h) / 2f),
                            size = Size((wStep - 4f).coerceAtLeast(2f), h),
                            cornerRadius = CornerRadius(4f)
                        )
                    }
                }
            }

            // Floating Play/Pause badge + live A/B Denoise indicator
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp).clickable {
                        if (player.isPlaying) player.pause() else player.play()
                    }
                )
                Text(
                    Formatters.durationPrecise(positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                if (denoiseEnabled) {
                    Text(
                        "DENOISE LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = EmeraldAccent
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Multi-Segment Timeline Strip (Keep = Cyan, Omit = Rose!)
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF171721))
                    .border(0.75.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                    .pointerInput(durationMs) {
                        detectTapGestures { offset ->
                            if (durationMs > 0) {
                                val frac = (offset.x / size.width).coerceIn(0f, 1f)
                                val target = (frac * durationMs).toLong()
                                player.seekTo(target)
                                positionMs = target
                            }
                        }
                    }
            ) {
                // Background filmstrip or waveform
                if (isVideo && filmstrip.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        filmstrip.forEach { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                } else {
                    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 10.dp)) {
                        val bars = if (waveform.isNotEmpty()) waveform else FloatArray(56) { 0.35f }
                        val step = size.width / bars.size
                        bars.forEachIndexed { i, amp ->
                            val h = (size.height * amp).coerceAtLeast(4f)
                            drawRect(
                                color = Color.White.copy(alpha = 0.22f),
                                topLeft = Offset(i * step + 1f, (size.height - h) / 2f),
                                size = Size((step - 2f).coerceAtLeast(1.5f), h)
                            )
                        }
                    }
                }

                // Segment overlays
                if (durationMs > 0) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        segments.forEachIndexed { idx, seg ->
                            val x0 = (seg.startMs.toFloat() / durationMs) * size.width
                            val x1 = (seg.endMs.toFloat() / durationMs) * size.width
                            val isSel = idx == selectedSegIdx
                            if (!seg.keep) {
                                drawRect(
                                    color = RoseAccent.copy(alpha = 0.52f),
                                    topLeft = Offset(x0, 0f),
                                    size = Size((x1 - x0).coerceAtLeast(2f), size.height)
                                )
                            } else if (isSel) {
                                drawRect(
                                    color = CyanAccent.copy(alpha = 0.20f),
                                    topLeft = Offset(x0, 0f),
                                    size = Size((x1 - x0).coerceAtLeast(2f), size.height)
                                )
                            }
                            // Split boundary bar
                            drawLine(
                                color = if (seg.keep) CyanAccent else RoseAccent,
                                start = Offset(x0, 0f),
                                end = Offset(x0, size.height),
                                strokeWidth = if (isSel) 5f else 3f
                            )
                        }
                        // Live Playhead
                        val px = ((positionMs.toFloat() / durationMs) * size.width).coerceIn(0f, size.width)
                        drawLine(
                            color = Color.White,
                            start = Offset(px, 0f),
                            end = Offset(px, size.height),
                            strokeWidth = 4f
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Tab Switcher
        SegmentedPillBar(
            options = tabs,
            selectedIndex = activeTab.coerceIn(tabs.indices),
            onSelect = { activeTab = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )

        // Active Panel Content
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val activeLabel = tabs.getOrElse(activeTab) { "Trim" }
            when (activeLabel) {
                "Trim" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                segments = TimelineSegmentHelper.splitAt(segments, positionMs)
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CallSplit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Split Here", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                if (durationMs > 600L) {
                                    val cStart = (positionMs - 1500L).coerceAtLeast(0L)
                                    val cEnd = (positionMs + 1500L).coerceAtMost(durationMs)
                                    segments = TimelineSegmentHelper.createOmitTimeline(durationMs, cStart, cEnd)
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.RemoveCircleOutline, null, tint = RoseAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Omit 3s", color = RoseAccent, maxLines = 1)
                        }
                        IconButton(onClick = {
                            segments = TimelineSegmentHelper.fullRange(durationMs)
                            selectedSegIdx = 0
                        }) {
                            Icon(Icons.Rounded.Refresh, "Reset", tint = Color.White)
                        }
                    }

                    // Segments chips — tap to toggle Keep / Omit!
                    if (segments.isNotEmpty()) {
                        Text(
                            "Tap any segment to toggle KEEP vs OMIT (remove):",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            segments.forEachIndexed { idx, seg ->
                                val bg = if (seg.keep) CyanAccent.copy(alpha = 0.16f) else RoseAccent.copy(alpha = 0.22f)
                                val borderC = if (idx == selectedSegIdx) Color.White else if (seg.keep) CyanAccent else RoseAccent
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(bg)
                                        .border(if (idx == selectedSegIdx) 1.5.dp else 0.75.dp, borderC, RoundedCornerShape(14.dp))
                                        .clickable {
                                            selectedSegIdx = idx
                                            segments = TimelineSegmentHelper.toggleKeep(segments, idx)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        if (seg.keep) "KEEP #${idx + 1}" else "OMIT #${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (seg.keep) CyanAccent else RoseAccent
                                    )
                                    Text(
                                        "${Formatters.durationPrecise(seg.startMs)} – ${Formatters.durationPrecise(seg.endMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Fine trim sliders for selected segment
                        val sel = segments.getOrNull(selectedSegIdx)
                        if (sel != null && durationMs > 0) {
                            GlassCard(cornerRadius = 16.dp) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Fine-Tune Segment #${selectedSegIdx + 1}", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    EditorSlider("Start", sel.startMs.toFloat() / durationMs, 0f..0.99f, Formatters.durationPrecise(sel.startMs)) { frac ->
                                        val newStart = (frac * durationMs).toLong().coerceAtMost(sel.endMs - 200L)
                                        segments = segments.mapIndexed { i, s -> if (i == selectedSegIdx) s.copy(startMs = newStart) else s }
                                    }
                                    EditorSlider("End", sel.endMs.toFloat() / durationMs, 0.01f..1f, Formatters.durationPrecise(sel.endMs)) { frac ->
                                        val newEnd = (frac * durationMs).toLong().coerceAtLeast(sel.startMs + 200L)
                                        segments = segments.mapIndexed { i, s -> if (i == selectedSegIdx) s.copy(endMs = newEnd) else s }
                                    }
                                }
                            }
                        }
                    }

                    if (keptRanges.size >= 2) {
                        OutlinedButton(onClick = { startSplitExport() }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.ContentCut, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export ${keptRanges.size} Separate Files")
                        }
                    }
                }

                "Denoise" -> {
                    GlassCard(cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.NoiseAware, null, tint = CyanAccent)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("STFT Spectral Noise Removal", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                        Text("Toggle ON & hit Play to A/B listen live!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Switch(checked = denoiseEnabled, onCheckedChange = { denoiseEnabled = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DenoiseMode.entries.forEach { m ->
                                    FilterChipPill(m.label, denoiseMode == m, { denoiseMode = m })
                                }
                            }
                            EditorSlider("Strength", denoiseStrength, 0f..1f, "${(denoiseStrength * 100).toInt()}%") {
                                denoiseStrength = it
                            }
                            if (!isVideo) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Peak Normalize (-0.5 dB)", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    Switch(checked = normalizePeak, onCheckedChange = { normalizePeak = it })
                                }
                            }
                        }
                    }
                }

                "Stabilize" -> {
                    GlassCard(cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AutoFixHigh, null, tint = EmeraldAccent)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("2-Pass Optical Stabilization", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                        Text("Smooths handheld shake + zero black edges", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Switch(checked = stabilizeEnabled, onCheckedChange = { stabilizeEnabled = it })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChipPill("Light", stabilizeStrength < 0.45f, { stabilizeStrength = 0.35f; stabilizeEnabled = true })
                                FilterChipPill("Balanced", stabilizeStrength in 0.45f..0.78f, { stabilizeStrength = 0.65f; stabilizeEnabled = true })
                                FilterChipPill("Tripod", stabilizeStrength > 0.78f, { stabilizeStrength = 0.92f; stabilizeEnabled = true })
                            }
                            EditorSlider("Smoothing", stabilizeStrength, 0.1f..1f, "${(stabilizeStrength * 100).toInt()}%") {
                                stabilizeStrength = it
                                stabilizeEnabled = true
                            }
                        }
                    }
                }

                "Audio" -> {
                    GlassCard(cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isVideo) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.VolumeOff, null, tint = AmberAccent)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Mute Video Audio", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    }
                                    Switch(checked = muteAudio, onCheckedChange = { muteAudio = it })
                                }
                            }
                            EditorSlider("Volume", volumeGain, 0f..3f, "${(volumeGain * 100).toInt()}%") { volumeGain = it }
                            EditorSlider("Speed", speed, 0.25f..4f, String.format("%.2f×", speed)) { speed = it }
                            EditorSlider("Fade In", fadeInMs.toFloat(), 0f..5000f, "${fadeInMs / 1000f}s") { fadeInMs = it.toLong() }
                            EditorSlider("Fade Out", fadeOutMs.toFloat(), 0f..5000f, "${fadeOutMs / 1000f}s") { fadeOutMs = it.toLong() }
                            if (!isVideo) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Reverse Audio", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    Switch(checked = reverseAudio, onCheckedChange = { reverseAudio = it })
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AudioExportFormat.entries.forEach { fmt ->
                                        FilterChipPill(fmt.label, audioFormat == fmt, { audioFormat = fmt })
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { startMainExport(extractAudioOnly = true) },
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.LibraryMusic, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Extract Audio Track (M4A)")
                                }
                            }
                        }
                    }
                }

                "Video" -> {
                    GlassCard(cornerRadius = 20.dp) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Resolution", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VideoResolution.entries.forEach { r ->
                                    FilterChipPill(r.label, resolution == r, { resolution = r })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VideoCodecChoice.entries.forEach { c ->
                                    FilterChipPill(c.label, codec == c, { codec = c })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChipPill("Rotate ${rotationDeg}°", rotationDeg != 0, { rotationDeg = (rotationDeg + 90) % 360 }, Icons.Rounded.RotateRight)
                                FilterChipPill("Mirror H", flipH, { flipH = !flipH })
                            }
                            EditorSlider("Brightness", brightness, -0.5f..0.5f, "${(brightness * 100).toInt()}") { brightness = it }
                            EditorSlider("Contrast", contrast, -0.5f..0.5f, "${(contrast * 100).toInt()}") { contrast = it }
                            EditorSlider("Saturation", saturation, -100f..100f, "${saturation.toInt()}") { saturation = it }
                            OutlinedTextField(
                                value = watermarkText,
                                onValueChange = { watermarkText = it },
                                label = { Text("Watermark text (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val bmp = VideoToolsEngine.extractFrame(context, uri, positionMs)
                                            if (bmp != null) {
                                                val saved = MediaSaver.saveBitmapToGallery(context, bmp, "Frame_${Formatters.fileStamp()}", "Lumina", Bitmap.CompressFormat.PNG)
                                                bmp.recycle()
                                                Toast.makeText(context, if (saved != null) "Frame saved!" else "Save failed", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PhotoCamera, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Frame", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val start = positionMs
                                        val end = (positionMs + 4000L).coerceAtMost(durationMs.coerceAtLeast(start + 1000L))
                                        val jobId = exportJobs.startJob("Creating animated GIF", "Sampling frames…")
                                        Toast.makeText(context, "Building GIF in background…", Toast.LENGTH_SHORT).show()
                                        appScope.launch(Dispatchers.IO) {
                                            val f = File(context.cacheDir, "Lumina_${Formatters.fileStamp()}.gif")
                                            VideoToolsEngine.exportVideoToGif(context, uri, start, end, fps = 8, widthPx = 360, outputFile = f) { p, msg ->
                                                exportJobs.updateProgress(jobId, p, msg)
                                            }.onSuccess { gif ->
                                                val saved = MediaSaver.saveFileToMediaStore(context, gif, gif.name, "image/gif", "Lumina")
                                                gif.delete()
                                                exportJobs.completeJob(jobId, outputUri = saved, subtitle = "GIF saved to gallery!")
                                            }.onFailure { err ->
                                                exportJobs.failJob(jobId, err.message ?: "GIF failed")
                                            }
                                        }
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.GifBox, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Make GIF", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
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
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.width(72.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = CyanAccent, activeTrackColor = CyanAccent),
            modifier = Modifier.weight(1f)
        )
        Text(readout, style = MaterialTheme.typography.labelSmall, color = CyanAccent, modifier = Modifier.width(52.dp), maxLines = 1)
    }
}
