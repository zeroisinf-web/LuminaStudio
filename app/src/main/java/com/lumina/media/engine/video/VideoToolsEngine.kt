package com.lumina.media.engine.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem as M3MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.google.common.collect.ImmutableList
import com.lumina.media.data.model.TimelineSegment
import com.lumina.media.engine.dsp.AudioToolsEngine
import com.lumina.media.engine.dsp.DenoiseMode
import com.lumina.media.engine.dsp.LuminaAudioEffectsProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

enum class VideoResolution(val label: String, val heightPx: Int?) {
    ORIGINAL("Original", null),
    UHD_4K("4K", 2160),
    FHD_1080("1080p", 1080),
    HD_720("720p", 720),
    SD_480("480p", 480)
}

enum class VideoCodecChoice(val label: String, val mime: String) {
    H264("MP4 (H.264)", MimeTypes.VIDEO_H264),
    HEVC("HEVC (H.265)", MimeTypes.VIDEO_H265)
}

data class VideoEditParams(
    val segments: List<TimelineSegment> = emptyList(),
    val totalDurationMs: Long = 0L,
    val muteAudio: Boolean = false,
    val volumeGain: Float = 1f,
    val speed: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val denoiseEnabled: Boolean = false,
    val denoiseStrength: Float = 0.65f,
    val denoiseMode: DenoiseMode = DenoiseMode.AUTO_VOICE,
    val stabilizeEnabled: Boolean = false,
    val stabilizeStrength: Float = 0.65f,
    val rotationDeg: Int = 0, // 0, 90, 180, 270
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val resolution: VideoResolution = VideoResolution.ORIGINAL,
    val codec: VideoCodecChoice = VideoCodecChoice.H264,
    val brightness: Float = 0f, // -0.5..0.5
    val contrast: Float = 0f,   // -0.5..0.5
    val saturation: Float = 0f, // -100..100
    val watermarkText: String = "",
    val extractAudioOnly: Boolean = false
)

object VideoToolsEngine {

    /** Extract evenly spaced filmstrip thumbnails for the timeline editor. */
    suspend fun extractFilmstrip(
        context: Context,
        uri: Uri,
        frameCount: Int = 12,
        thumbWidth: Int = 120,
        thumbHeight: Int = 80
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val frames = mutableListOf<Bitmap>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            if (durMs <= 0L) return@withContext emptyList()
            val stepUs = (durMs * 1000L) / frameCount.coerceAtLeast(1)
            for (i in 0 until frameCount) {
                val ts = i * stepUs
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        ts,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        thumbWidth,
                        thumbHeight
                    )
                } else {
                    retriever.getFrameAtTime(ts, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let {
                        val s = Bitmap.createScaledBitmap(it, thumbWidth, thumbHeight, true)
                        if (s !== it) it.recycle()
                        s
                    }
                }
                if (bmp != null) frames.add(bmp)
            }
        } catch (_: Throwable) {
            // graceful empty filmstrip
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    /** Extract a single crisp full-resolution frame at [positionMs]. */
    suspend fun extractFrame(context: Context, uri: Uri, positionMs: Long): Bitmap? =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.getFrameAtTime(positionMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    /** Convert a video segment to a real animated GIF file! */
    suspend fun exportVideoToGif(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
        fps: Int = 8,
        widthPx: Int = 360,
        outputFile: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val safeStart = startMs.coerceAtLeast(0L)
            val safeEnd = endMs.coerceAtLeast(safeStart + 200L)
            val durMs = (safeEnd - safeStart).coerceAtMost(15_000L)
            val safeFps = fps.coerceIn(4, 15)
            val frameCount = ((durMs * safeFps) / 1000L).toInt().coerceIn(2, 90)
            val stepMs = durMs.toFloat() / frameCount

            val frames = mutableListOf<IntArray>()
            var outW = widthPx
            var outH = (widthPx * 9) / 16

            for (i in 0 until frameCount) {
                val tsUs = ((safeStart + i * stepMs).toLong()) * 1000L
                val raw = retriever.getFrameAtTime(tsUs, MediaMetadataRetriever.OPTION_CLOSEST) ?: continue
                if (frames.isEmpty()) {
                    val ratio = raw.width.toFloat() / raw.height.toFloat().coerceAtLeast(1f)
                    outW = widthPx.coerceIn(160, 540)
                    outH = (outW / ratio).toInt().coerceIn(100, 640)
                }
                val scaled = Bitmap.createScaledBitmap(raw, outW, outH, true)
                val pixels = IntArray(outW * outH)
                scaled.getPixels(pixels, 0, outW, 0, 0, outW, outH)
                frames.add(pixels)
                if (scaled !== raw) scaled.recycle()
                raw.recycle()
                onProgress((i + 1).toFloat() / frameCount * 0.72f, "Sampling frame ${i + 1}/$frameCount")
            }

            if (frames.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Could not read frames"))
            }
            onProgress(0.8f, "Encoding GIF89a…")
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).buffered().use { out ->
                GifEncoderEngine.encodeFrames(
                    width = outW,
                    height = outH,
                    framesArgb = frames,
                    delayMs = (1000 / safeFps),
                    loopCount = 0,
                    out = out
                )
            }
            onProgress(1f, "GIF saved!")
            Result.success(outputFile)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Master hardware-accelerated Media3 Transformer video editor pipeline!
     * Combines ANY subset of:
     *  - Multi-segment Trim & Omit (cuts out unlimited middle ranges!)
     *  - True 2-pass Video Stabilization (motion estimation + Gaussian smoothing + auto-zoom)
     *  - Real STFT Spectral Noise Removal on video's audio track
     *  - Video → Audio extraction
     *  - Mute / Volume Boost / Fade In & Out
     *  - Speed (0.25x – 4.0x)
     *  - Resize (4K / 1080p / 720p / 480p)
     *  - Convert (H.264 / HEVC)
     *  - Rotate & Mirror (H/V Flip)
     *  - Color Adjustments (Brightness, Contrast, Saturation)
     *  - Text Watermark Overlay
     */
    suspend fun exportVideo(
        context: Context,
        inputUri: Uri,
        params: VideoEditParams,
        outputFile: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> {
        // Optional Pass 1: Video Stabilization motion analysis
        val trajectory = if (params.stabilizeEnabled && !params.extractAudioOnly) {
            onProgress(0.02f, "Analyzing camera shake…")
            VideoStabilizerEngine.analyzeVideo(
                context = context,
                uri = inputUri,
                strength = params.stabilizeStrength,
                onProgress = { p -> onProgress(0.02f + p * 0.30f, "Analyzing motion ${(p * 100).toInt()}%") }
            )
        } else null

        val clips = params.segments.filter { it.keep && it.durationMs >= 80L }
            .ifEmpty { TimelineSegmentHelper.fullRange(params.totalDurationMs.coerceAtLeast(500L)) }

        val baseVideoEffects = buildList<Effect> {
            if (!params.extractAudioOnly) {
                // 1. Stabilization transform
                if (trajectory != null && trajectory.samples.size >= 2) {
                    add(StabilizationMatrixTransform(trajectory))
                }
                // 2. Rotate & Mirror
                if (params.rotationDeg != 0 || params.flipH || params.flipV) {
                    add(
                        ScaleAndRotateTransformation.Builder()
                            .setRotationDegrees(params.rotationDeg.toFloat())
                            .setScale(if (params.flipH) -1f else 1f, if (params.flipV) -1f else 1f)
                            .build()
                    )
                }
                // 3. Resolution resize
                params.resolution.heightPx?.let { h ->
                    add(Presentation.createForHeight(h))
                }
                // 4. Color grade
                if (abs(params.brightness) > 0.02f) add(Brightness(params.brightness.coerceIn(-1f, 1f)))
                if (abs(params.contrast) > 0.02f) add(Contrast(params.contrast.coerceIn(-1f, 1f)))
                if (abs(params.saturation) > 1f) {
                    add(HslAdjustment.Builder().adjustSaturation(params.saturation.coerceIn(-100f, 100f)).build())
                }
                // 5. Watermark overlay
                if (params.watermarkText.isNotBlank()) {
                    val bmp = renderWatermarkBitmap(params.watermarkText.trim())
                    val overlay = BitmapOverlay.createStaticBitmapOverlay(bmp)
                    add(OverlayEffect(listOf<androidx.media3.effect.TextureOverlay>(overlay)))
                }
            }
        }

        // Pre-render any frame-reversed clips into temporary MP4s before Media3 concatenation
        val tempFiles = mutableListOf<File>()
        try {
            val reversedCount = clips.count { it.reverse && !params.extractAudioOnly }
            val prepShare = when {
                trajectory != null && reversedCount > 0 -> 0.25f
                reversedCount > 0 -> 0.40f
                else -> 0f
            }
            val stabEnd = if (trajectory != null) 0.30f else 0f
            var revDone = 0

            val items = clips.mapIndexed { idx, clip ->
                val isFirst = idx == 0
                val isLast = idx == clips.lastIndex
                val effSpeed = (clip.speed * params.speed).coerceIn(0.25f, 4f)
                val clipMuted = params.muteAudio || clip.muted
                val effGain = if (clipMuted && !params.extractAudioOnly) 0f else (clip.volume * params.volumeGain).coerceIn(0f, 3f)

                val clipAudioProcs = buildList<AudioProcessor> {
                    if (!params.muteAudio && (params.denoiseEnabled || abs(effGain - 1f) > 0.02f || (isFirst && params.fadeInMs > 0L) || (isLast && params.fadeOutMs > 0L))) {
                        add(
                            LuminaAudioEffectsProcessor(
                                denoiseEnabled = params.denoiseEnabled,
                                denoiseStrength = params.denoiseStrength,
                                denoiseMode = params.denoiseMode,
                                volumeGain = effGain,
                                fadeInMs = if (isFirst) params.fadeInMs else 0L,
                                fadeOutMs = if (isLast) params.fadeOutMs else 0L,
                                totalDurationMs = clip.outputDurationMs
                            )
                        )
                    }
                    if (!params.muteAudio && abs(effSpeed - 1f) > 0.02f) {
                        add(SonicAudioProcessor().apply { setSpeed(effSpeed) })
                    }
                }

                val clipVideoEffects = buildList<Effect> {
                    if (!params.extractAudioOnly) {
                        addAll(baseVideoEffects)
                        if (abs(effSpeed - 1f) > 0.02f) {
                            add(SpeedChangeEffect(effSpeed))
                        }
                    }
                }

                val mediaItem = if (clip.reverse && !params.extractAudioOnly) {
                    val tmpRev = File(context.cacheDir, "clip_rev_${System.nanoTime()}_$idx.mp4")
                    tempFiles.add(tmpRev)
                    val baseP = stabEnd + prepShare * (revDone.toFloat() / reversedCount.coerceAtLeast(1))
                    val revRes = VideoReverseEngine.reverseVideoClip(
                        context = context,
                        uri = inputUri,
                        startMs = clip.startMs,
                        endMs = clip.endMs,
                        outputFile = tmpRev,
                        includeAudio = !params.muteAudio,
                        onProgress = { p, msg ->
                            onProgress(baseP + p * (prepShare / reversedCount.coerceAtLeast(1)), msg)
                        }
                    )
                    revDone++
                    if (revRes.isSuccess && tmpRev.exists()) {
                        M3MediaItem.fromUri(Uri.fromFile(tmpRev))
                    } else {
                        M3MediaItem.Builder()
                            .setUri(inputUri)
                            .setClippingConfiguration(
                                M3MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(clip.startMs)
                                    .setEndPositionMs(clip.endMs)
                                    .build()
                            )
                            .build()
                    }
                } else {
                    M3MediaItem.Builder()
                        .setUri(inputUri)
                        .setClippingConfiguration(
                            M3MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(clip.startMs)
                                .setEndPositionMs(clip.endMs)
                                .build()
                        )
                        .build()
                }

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(params.muteAudio && !params.extractAudioOnly)
                    .setRemoveVideo(params.extractAudioOnly)
                    .setEffects(Effects(clipAudioProcs, clipVideoEffects))
                    .build()
            }

            val composition = Composition.Builder(listOf(EditedMediaItemSequence.Builder(items).build())).build()
            val baseProgress = stabEnd + prepShare
            val span = (1f - baseProgress).coerceAtLeast(0.1f)
            val statusPrefix = buildString {
                if (reversedCount > 0) append("Reversed + ")
                if (params.stabilizeEnabled) append("Stabilizing")
                if (params.denoiseEnabled) {
                    if (isNotEmpty() && !endsWith("+ ")) append(" + ")
                    append("Denoising")
                }
                if (isEmpty() || endsWith("+ ")) append("Rendering")
            }

            return AudioToolsEngine.runTransformer(
                context = context,
                composition = composition,
                outputFile = outputFile,
                audioMime = if (params.muteAudio && !params.extractAudioOnly) null else MimeTypes.AUDIO_AAC,
                videoMime = if (params.extractAudioOnly) null else params.codec.mime,
                onProgress = { p, _ ->
                    onProgress(baseProgress + p * span, "$statusPrefix ${(p * 100).toInt()}%")
                }
            )
        } finally {
            tempFiles.forEach { runCatching { it.delete() } }
        }
    }

    /** Concatenate multiple videos seamlessly into one MP4! */
    suspend fun joinVideos(
        context: Context,
        uris: List<Uri>,
        outputFile: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> {
        if (uris.size < 2) return Result.failure(IllegalArgumentException("Select at least 2 videos"))
        val items = uris.map { uri -> EditedMediaItem.Builder(M3MediaItem.fromUri(uri)).build() }
        val composition = Composition.Builder(listOf(EditedMediaItemSequence.Builder(items).build())).build()
        return AudioToolsEngine.runTransformer(
            context = context,
            composition = composition,
            outputFile = outputFile,
            audioMime = MimeTypes.AUDIO_AAC,
            videoMime = MimeTypes.VIDEO_H264,
            onProgress = onProgress
        )
    }

    /** Split one video into separate MP4 clips at each range. */
    suspend fun splitVideo(
        context: Context,
        uri: Uri,
        ranges: List<Pair<Long, Long>>,
        outputDir: File,
        baseName: String,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<List<File>> {
        outputDir.mkdirs()
        val files = mutableListOf<File>()
        ranges.forEachIndexed { idx, (s, e) ->
            val out = File(outputDir, "${baseName}_clip${idx + 1}.mp4")
            val item = EditedMediaItem.Builder(
                M3MediaItem.Builder()
                    .setUri(uri)
                    .setClippingConfiguration(
                        M3MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(s)
                            .setEndPositionMs(e)
                            .build()
                    )
                    .build()
            ).build()
            val comp = Composition.Builder(listOf(EditedMediaItemSequence.Builder(listOf(item)).build())).build()
            val res = AudioToolsEngine.runTransformer(
                context, comp, out,
                audioMime = MimeTypes.AUDIO_AAC,
                videoMime = MimeTypes.VIDEO_H264
            ) { p, _ ->
                onProgress((idx + p) / ranges.size.toFloat(), "Exporting clip ${idx + 1}/${ranges.size}")
            }
            res.onSuccess { files.add(it) }
                .onFailure { return Result.failure(it) }
        }
        return Result.success(files)
    }

    private fun renderWatermarkBitmap(text: String): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = 42f
            isFakeBoldText = true
            setShadowLayer(6f, 0f, 2f, Color.argb(180, 0, 0, 0))
        }
        val tw = paint.measureText(text).toInt().coerceAtLeast(120)
        val th = 68
        val bmp = Bitmap.createBitmap(tw + 40, th, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawRoundRect(
            0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(),
            20f, 20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 10, 10, 16) }
        )
        canvas.drawText(text, 20f, 48f, paint)
        return bmp
    }
}
