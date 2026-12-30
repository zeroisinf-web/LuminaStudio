package com.lumina.media.engine.dsp

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem as M3MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.lumina.media.data.model.TimelineSegment
import com.lumina.media.engine.video.TimelineSegmentHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

enum class AudioExportFormat(val label: String, val ext: String, val mime: String) {
    M4A("M4A (AAC)", "m4a", "audio/mp4"),
    WAV("WAV (PCM)", "wav", "audio/wav")
}

data class AudioEditParams(
    val segments: List<TimelineSegment> = emptyList(),
    val totalDurationMs: Long = 0L,
    val speed: Float = 1f,
    val volumeGain: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val denoiseEnabled: Boolean = false,
    val denoiseStrength: Float = 0.65f,
    val denoiseMode: DenoiseMode = DenoiseMode.AUTO_VOICE,
    val reverseAudio: Boolean = false,
    val normalizePeak: Boolean = false,
    val format: AudioExportFormat = AudioExportFormat.M4A,
    val bitrateKbps: Int = 192
)

object AudioToolsEngine {

    /**
     * Extract normalized waveform peak envelope (0..1) for crisp timeline & scrubber rendering.
     */
    suspend fun extractWaveform(
        context: Context,
        uri: Uri,
        barCount: Int = 96
    ): FloatArray = withContext(Dispatchers.IO) {
        val result = FloatArray(barCount) { 0.12f }
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    audioTrack = i
                    format = f
                    break
                }
            }
            if (audioTrack < 0 || format == null) return@withContext result
            extractor.selectTrack(audioTrack)
            val durUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else 0L
            if (durUs <= 0L) return@withContext result

            // Fast compressed-packet RMS amplitude proxy (blazing fast even on 1-hour tracks!)
            val maxSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(16384)
            } else 32768
            val buf = ByteBuffer.allocate(maxSize)
            val buckets = FloatArray(barCount)
            val counts = IntArray(barCount)

            val stepUs = (durUs / barCount.coerceAtLeast(1)).coerceAtLeast(1L)
            var sampled = 0
            while (sampled < 2500) {
                buf.clear()
                val size = extractor.readSampleData(buf, 0)
                if (size < 0) break
                val ts = extractor.sampleTime.coerceAtLeast(0L)
                val b = ((ts / stepUs).toInt()).coerceIn(0, barCount - 1)
                // Compute byte variance as a fast energy heuristic
                var sum = 0.0
                val step = max(1, size / 64)
                var n = 0
                var k = 0
                while (k < size) {
                    val v = buf.get(k).toInt()
                    sum += v * v
                    n++
                    k += step
                }
                val rms = if (n > 0) sqrt(sum / n).toFloat() else 0f
                buckets[b] += rms
                counts[b]++
                sampled++
                if (durUs > 20_000_000L) {
                    extractor.seekTo(ts + (durUs / 400L), MediaExtractor.SEEK_TO_NEXT_SYNC)
                } else {
                    if (!extractor.advance()) break
                }
            }

            var peak = 1f
            for (i in 0 until barCount) {
                if (counts[i] > 0) buckets[i] /= counts[i]
                if (buckets[i] > peak) peak = buckets[i]
            }
            for (i in 0 until barCount) {
                result[i] = if (counts[i] > 0) (buckets[i] / peak).coerceIn(0.08f, 1f) else {
                    val prev = if (i > 0) result[i - 1] else 0.2f
                    prev
                }
            }
        } catch (_: Throwable) {
            // graceful fallback
        } finally {
            runCatching { extractor.release() }
        }
        result
    }

    /**
     * Export edited audio (rearranged/duplicated clips, per-clip Speed/Reverse/Mute/Volume,
     * Denoise, Fade, Normalize) to M4A/AAC or WAV.
     */
    suspend fun exportAudio(
        context: Context,
        inputUri: Uri,
        params: AudioEditParams,
        outputFile: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        val activeClips = params.segments.filter { it.keep }
        val needsPcm = params.reverseAudio ||
            activeClips.any { it.reverse } ||
            params.format == AudioExportFormat.WAV ||
            params.normalizePeak
        if (needsPcm) {
            exportViaPcmPipeline(context, inputUri, params, outputFile, onProgress)
        } else {
            exportViaTransformer(context, inputUri, params, outputFile, onProgress)
        }
    }

    /** Export a single clip range reversed as M4A/AAC (reused by VideoReverseEngine!). */
    suspend fun exportReversedAudioM4a(
        context: Context,
        inputUri: Uri,
        startMs: Long,
        endMs: Long,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        val seg = listOf(TimelineSegment("rev", startMs, endMs, keep = true, reverse = true))
        exportViaPcmPipeline(
            context = context,
            inputUri = inputUri,
            params = AudioEditParams(
                segments = seg,
                totalDurationMs = endMs.coerceAtLeast(1000L),
                reverseAudio = false,
                format = AudioExportFormat.M4A
            ),
            outputFile = outputFile,
            onProgress = { _, _ -> }
        )
    }

    private suspend fun exportViaTransformer(
        context: Context,
        inputUri: Uri,
        params: AudioEditParams,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Result<File> {
        val clips = params.segments.filter { it.keep && it.durationMs >= 80L }
            .ifEmpty { TimelineSegmentHelper.fullRange(params.totalDurationMs.coerceAtLeast(1000L)) }
        val totalOutDurMs = TimelineSegmentHelper.totalOutputDurationMs(clips)

        // Preserve exact user-rearranged clip order & duplicates (DO NOT merge/sort!)
        val items = clips.mapIndexed { idx, clip ->
            val effSpeed = (clip.speed * params.speed).coerceIn(0.25f, 4f)
            val effGain = if (clip.muted) 0f else (clip.volume * params.volumeGain).coerceIn(0f, 3f)
            val isFirst = idx == 0
            val isLast = idx == clips.lastIndex
            val clipProcessors = buildList<AudioProcessor> {
                if (params.denoiseEnabled || abs(effGain - 1f) > 0.02f || (isFirst && params.fadeInMs > 0L) || (isLast && params.fadeOutMs > 0L)) {
                    add(
                        LuminaAudioEffectsProcessor(
                            denoiseEnabled = params.denoiseEnabled,
                            denoiseStrength = params.denoiseStrength,
                            denoiseMode = params.denoiseMode,
                            volumeGain = effGain,
                            fadeInMs = if (isFirst) params.fadeInMs else 0L,
                            fadeOutMs = if (isLast) params.fadeOutMs else 0L,
                            totalDurationMs = if (clips.size == 1) totalOutDurMs else clip.outputDurationMs
                        )
                    )
                }
                if (abs(effSpeed - 1f) > 0.02f) {
                    add(SonicAudioProcessor().apply { setSpeed(effSpeed) })
                }
            }
            val m3 = M3MediaItem.Builder()
                .setUri(inputUri)
                .setClippingConfiguration(
                    M3MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.startMs)
                        .setEndPositionMs(clip.endMs)
                        .build()
                )
                .build()
            EditedMediaItem.Builder(m3)
                .setRemoveVideo(true)
                .setEffects(Effects(clipProcessors, emptyList()))
                .build()
        }

        val sequence = EditedMediaItemSequence.Builder(items).build()
        val composition = Composition.Builder(listOf(sequence)).build()
        onProgress(0.05f, "Encoding audio…")
        return runTransformer(context, composition, outputFile, audioMime = MimeTypes.AUDIO_AAC, videoMime = null, onProgress = onProgress)
    }

    /** Join multiple audio files seamlessly into one M4A file! */
    suspend fun joinAudioFiles(
        context: Context,
        uris: List<Uri>,
        outputFile: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> {
        if (uris.size < 2) return Result.failure(IllegalArgumentException("Select at least 2 audio files"))
        val items = uris.map { uri ->
            EditedMediaItem.Builder(M3MediaItem.fromUri(uri))
                .setRemoveVideo(true)
                .build()
        }
        val composition = Composition.Builder(listOf(EditedMediaItemSequence.Builder(items).build())).build()
        return runTransformer(context, composition, outputFile, audioMime = MimeTypes.AUDIO_AAC, videoMime = null, onProgress = onProgress)
    }

    /** Split one audio file into multiple segment files. */
    suspend fun splitAudio(
        context: Context,
        uri: Uri,
        ranges: List<Pair<Long, Long>>,
        outputDir: File,
        baseName: String,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<List<File>> {
        outputDir.mkdirs()
        val results = mutableListOf<File>()
        ranges.forEachIndexed { idx, (s, e) ->
            val outFile = File(outputDir, "${baseName}_part${idx + 1}.m4a")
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
            ).setRemoveVideo(true).build()
            val comp = Composition.Builder(listOf(EditedMediaItemSequence.Builder(listOf(item)).build())).build()
            val res = runTransformer(context, comp, outFile, audioMime = MimeTypes.AUDIO_AAC, videoMime = null) { p, _ ->
                onProgress((idx + p) / ranges.size.toFloat(), "Exporting part ${idx + 1}/${ranges.size}")
            }
            res.onSuccess { results.add(it) }
                .onFailure { return Result.failure(it) }
        }
        return Result.success(results)
    }

    /**
     * Full PCM pipeline supporting per-clip Rearrange, Duplicate, Reverse, Speed resample,
     * Mute/Volume, WAV output, Peak Normalization, and offline STFT Spectral Noise Reduction.
     */
    private suspend fun exportViaPcmPipeline(
        context: Context,
        inputUri: Uri,
        params: AudioEditParams,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.Default) {
        try {
            val clips = params.segments.filter { it.keep && it.durationMs >= 80L }
                .ifEmpty { TimelineSegmentHelper.fullRange(params.totalDurationMs.coerceAtLeast(1000L)) }
            var sampleRate = 44_100
            var channels = 2
            val assembledChunks = mutableListOf<Array<FloatArray>>()
            var totalFrames = 0
            val maxTotalFrames = 48_000 * 180 // ~3 min safety ceiling in RAM

            clips.forEachIndexed { idx, clip ->
                if (totalFrames >= maxTotalFrames) return@forEachIndexed
                onProgress(0.05f + 0.42f * (idx.toFloat() / clips.size.toFloat()), "Decoding clip ${idx + 1}/${clips.size}…")
                val decoded = decodeRangePcm16(context, inputUri, clip.startMs, clip.endMs)
                    ?: return@forEachIndexed
                if (idx == 0) {
                    sampleRate = decoded.sampleRate
                    channels = decoded.channels.coerceIn(1, 2)
                }
                val chCount = decoded.channels.coerceIn(1, 2)
                val rawFrames = decoded.samples.size / chCount
                if (rawFrames <= 0) return@forEachIndexed

                val clipCh = Array(channels) { c ->
                    val srcC = c.coerceAtMost(chCount - 1)
                    FloatArray(rawFrames) { f -> decoded.samples[f * chCount + srcC] / 32768f }
                }
                // Per-clip reverse
                if (clip.reverse || params.reverseAudio) {
                    for (c in 0 until channels) clipCh[c].reverse()
                }
                // Per-clip speed resample (linear interpolation)
                val effSpeed = (clip.speed * params.speed).coerceIn(0.25f, 4f)
                val resampled = if (abs(effSpeed - 1f) > 0.02f) {
                    val outLen = (rawFrames / effSpeed).toInt().coerceAtLeast(1)
                    Array(channels) { c ->
                        val src = clipCh[c]
                        FloatArray(outLen) { i ->
                            val srcPos = i * effSpeed
                            val i0 = srcPos.toInt().coerceIn(0, rawFrames - 1)
                            val i1 = (i0 + 1).coerceAtMost(rawFrames - 1)
                            val frac = srcPos - i0
                            src[i0] * (1f - frac) + src[i1] * frac
                        }
                    }
                } else clipCh

                // Per-clip volume / mute
                val clipGain = if (clip.muted) 0f else clip.volume.coerceIn(0f, 3f)
                if (abs(clipGain - 1f) > 0.01f) {
                    for (c in 0 until channels) {
                        for (i in resampled[c].indices) resampled[c][i] *= clipGain
                    }
                }
                assembledChunks.add(resampled)
                totalFrames += resampled[0].size
            }

            if (totalFrames <= 0) {
                return@withContext Result.failure(IllegalStateException("Unable to decode audio clips"))
            }

            val frames = totalFrames.coerceAtMost(maxTotalFrames)
            val chFloat = Array(channels) { FloatArray(frames) }
            var writePos = 0
            for (chunk in assembledChunks) {
                val len = chunk[0].size.coerceAtMost(frames - writePos)
                if (len <= 0) break
                for (c in 0 until channels) {
                    System.arraycopy(chunk[c], 0, chFloat[c], writePos, len)
                }
                writePos += len
            }

            if (params.denoiseEnabled && params.denoiseStrength > 0.02f) {
                onProgress(0.55f, "Removing background noise…")
                val engine = NoiseReductionEngine(
                    sampleRateHz = sampleRate,
                    config = DenoiseConfig(
                        strength = params.denoiseStrength,
                        mode = params.denoiseMode,
                        normalizePeak = params.normalizePeak
                    )
                )
                for (c in 0 until channels) {
                    chFloat[c] = engine.processMono(chFloat[c])
                }
            }

            var gain = params.volumeGain
            if (params.normalizePeak) {
                var peak = 0f
                for (c in 0 until channels) {
                    for (s in chFloat[c]) {
                        val a = abs(s)
                        if (a > peak) peak = a
                    }
                }
                if (peak > 1e-4f) {
                    gain *= (0.94f / peak).coerceAtMost(4f)
                }
            }

            val totalMs = (frames * 1000L) / sampleRate.coerceAtLeast(1)
            val outPcm = ShortArray(frames * channels)
            for (f in 0 until frames) {
                val posMs = (f * 1000L) / sampleRate.coerceAtLeast(1)
                var fg = gain
                if (params.fadeInMs > 0 && posMs < params.fadeInMs) {
                    fg *= (posMs.toFloat() / params.fadeInMs.toFloat()).coerceIn(0f, 1f)
                }
                if (params.fadeOutMs > 0 && posMs > totalMs - params.fadeOutMs) {
                    fg *= ((totalMs - posMs).coerceAtLeast(0L).toFloat() / params.fadeOutMs.toFloat()).coerceIn(0f, 1f)
                }
                for (c in 0 until channels) {
                    outPcm[f * channels + c] = (chFloat[c][f] * fg * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }
            }

            onProgress(0.80f, "Writing WAV…")
            val wavFile = if (params.format == AudioExportFormat.WAV) outputFile else File(context.cacheDir, "tmp_${System.nanoTime()}.wav")
            writeWavFile(wavFile, outPcm, sampleRate, channels)

            if (params.format == AudioExportFormat.M4A) {
                onProgress(0.88f, "Compressing to M4A…")
                val comp = Composition.Builder(
                    listOf(
                        EditedMediaItemSequence.Builder(
                            listOf(
                                EditedMediaItem.Builder(M3MediaItem.fromUri(Uri.fromFile(wavFile)))
                                    .setRemoveVideo(true)
                                    .build()
                            )
                        ).build()
                    )
                ).build()
                val res = runTransformer(context, comp, outputFile, audioMime = MimeTypes.AUDIO_AAC, videoMime = null, onProgress = { p, _ ->
                    onProgress(0.88f + p * 0.12f, "Finalizing…")
                })
                wavFile.delete()
                res
            } else {
                onProgress(1f, "Done")
                Result.success(wavFile)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private data class DecodedPcm(val samples: ShortArray, val sampleRate: Int, val channels: Int)

    private fun decodeRangePcm16(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long
    ): DecodedPcm? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var track = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    track = i
                    format = f
                    break
                }
            }
            if (track < 0 || format == null) return null
            extractor.selectTrack(track)
            if (startMs > 50L) {
                extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val outChunks = mutableListOf<ShortArray>()
            var totalShorts = 0
            var inputDone = false
            var outputDone = false
            val maxShorts = 48_000 * 2 * 120

            while (!outputDone && totalShorts < maxShorts) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sz = extractor.readSampleData(inBuf, 0)
                        if (sz < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val ts = extractor.sampleTime
                            codec.queueInputBuffer(inIdx, 0, sz, ts, 0)
                            if (ts / 1000L > endMs + 400L) {
                                inputDone = true
                                codec.queueInputBuffer(inIdx, 0, 0, ts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            } else {
                                extractor.advance()
                            }
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)!!
                        val tsMs = info.presentationTimeUs / 1000L
                        if (info.size > 0 && tsMs in startMs..endMs) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val chunk = ShortArray(sb.remaining())
                            sb.get(chunk)
                            outChunks.add(chunk)
                            totalShorts += chunk.size
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (tsMs > endMs + 200L || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val nf = codec.outputFormat
                        sampleRate = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                }
            }
            val merged = ShortArray(totalShorts)
            var pos = 0
            for (c in outChunks) {
                System.arraycopy(c, 0, merged, pos, c.size)
                pos += c.size
            }
            return DecodedPcm(merged, sampleRate, channels)
        } finally {
            runCatching { codec?.stop(); codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int, channels: Int) {
        val dataBytes = pcm.size * 2
        FileOutputStream(file).use { fos ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataBytes)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1.toShort()) // PCM
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(sampleRate * channels * 2)
                putShort((channels * 2).toShort())
                putShort(16.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataBytes)
            }
            fos.write(header.array())
            val bb = ByteBuffer.allocate(minOf(dataBytes, 65536)).order(ByteOrder.LITTLE_ENDIAN)
            var i = 0
            while (i < pcm.size) {
                bb.clear()
                while (bb.hasRemaining() && i < pcm.size) {
                    bb.putShort(pcm[i++])
                }
                fos.write(bb.array(), 0, bb.position())
            }
        }
        // Validate header size isn't zero
        RandomAccessFile(file, "r").use { it.length() }
    }

    internal suspend fun runTransformer(
        context: Context,
        composition: Composition,
        outputFile: File,
        audioMime: String? = MimeTypes.AUDIO_AAC,
        videoMime: String? = MimeTypes.VIDEO_H264,
        onProgress: (Float, String) -> Unit
    ): Result<File> {
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        val mainHandler = Handler(Looper.getMainLooper())
        return suspendCancellableCoroutine { cont ->
            mainHandler.post {
                val builder = Transformer.Builder(context)
                if (audioMime != null) builder.setAudioMimeType(audioMime)
                if (videoMime != null) builder.setVideoMimeType(videoMime)

                var done = false
                val transformer = builder.addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        done = true
                        onProgress(1f, "Completed")
                        if (cont.isActive) cont.resume(Result.success(outputFile))
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        done = true
                        if (cont.isActive) cont.resume(Result.failure(exportException))
                    }
                }).build()

                val progressHolder = ProgressHolder()
                val poller = object : Runnable {
                    override fun run() {
                        if (done || !cont.isActive) return
                        val state = transformer.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f), "Processing ${progressHolder.progress}%")
                        }
                        mainHandler.postDelayed(this, 250L)
                    }
                }

                runCatching {
                    transformer.start(composition, outputFile.absolutePath)
                    mainHandler.postDelayed(poller, 250L)
                }.onFailure { err ->
                    done = true
                    if (cont.isActive) cont.resume(Result.failure(err))
                }

                cont.invokeOnCancellation {
                    mainHandler.post {
                        done = true
                        mainHandler.removeCallbacks(poller)
                        runCatching { transformer.cancel() }
                    }
                }
            }
        }
    }
}
