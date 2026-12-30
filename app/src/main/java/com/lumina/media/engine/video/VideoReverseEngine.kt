package com.lumina.media.engine.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.view.Surface
import com.lumina.media.engine.dsp.AudioToolsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure-Android video + audio clip frame reverser (zero FFmpeg dependency).
 * Reverses frames from [endMs] back to [startMs] using hardware AVC Surface encoding,
 * keeping peak RAM minimal (only 1 frame decoded at a time) and optionally muxing
 * reversed audio from [AudioToolsEngine.exportReversedAudioM4a].
 */
object VideoReverseEngine {

    suspend fun reverseVideoClip(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
        outputFile: File,
        includeAudio: Boolean = true,
        maxDimension: Int = 960,
        maxFrames: Int = 420,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        val clipDurMs = (endMs - startMs).coerceAtLeast(100L)
        val targetFps = when {
            clipDurMs <= 12_000L -> 24
            clipDurMs <= 25_000L -> 18
            else -> 15
        }
        val frameCount = ((clipDurMs * targetFps) / 1000L).toInt().coerceIn(2, maxFrames)
        val stepMs = clipDurMs.toDouble() / frameCount.toDouble()
        val frameDurationUs = (stepMs * 1000.0).toLong().coerceAtLeast(16_666L)
        val encodedFps = (1_000_000.0 / frameDurationUs.toDouble()).roundToInt().coerceIn(8, 30)

        val videoOnlyFile = File(context.cacheDir, "rev_vid_${System.nanoTime()}.mp4")
        val reversedAudioFile = File(context.cacheDir, "rev_aud_${System.nanoTime()}.m4a")
        val retriever = MediaMetadataRetriever()
        var encoder: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1

        try {
            retriever.setDataSource(context, uri)
            val probeBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    endMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    maxDimension,
                    maxDimension
                )
            } else {
                retriever.getFrameAtTime(endMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read video frames"))

            val rawW = probeBmp.width.coerceAtLeast(16)
            val rawH = probeBmp.height.coerceAtLeast(16)
            val scale = if (max(rawW, rawH) > maxDimension) maxDimension.toFloat() / max(rawW, rawH).toFloat() else 1f
            val outW = ((rawW * scale).roundToInt().coerceAtLeast(16)) and 1.inv()
            val outH = ((rawH * scale).roundToInt().coerceAtLeast(16)) and 1.inv()
            probeBmp.recycle()

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, (outW * outH * 4).coerceIn(1_200_000, 6_000_000))
                setInteger(MediaFormat.KEY_FRAME_RATE, encodedFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            videoOnlyFile.parentFile?.mkdirs()
            if (videoOnlyFile.exists()) videoOnlyFile.delete()
            muxer = MediaMuxer(videoOnlyFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val info = MediaCodec.BufferInfo()

            fun drainEncoder(endOfStream: Boolean) {
                val enc = encoder ?: return
                val mx = muxer ?: return
                if (endOfStream) enc.signalEndOfInputStream()
                while (true) {
                    val outIdx = enc.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = mx.addTrack(enc.outputFormat)
                                mx.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val data = enc.getOutputBuffer(outIdx)
                            if (data != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && muxerStarted) {
                                data.position(info.offset)
                                data.limit(info.offset + info.size)
                                mx.writeSampleData(trackIndex, data, info)
                            }
                            enc.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            val dstRect = Rect(0, 0, outW, outH)
            for (i in 0 until frameCount) {
                val tsMs = (endMs - (i * stepMs)).toLong().coerceIn(startMs, endMs)
                val bmp: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        tsMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        outW,
                        outH
                    )
                } else {
                    retriever.getFrameAtTime(tsMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                }
                if (bmp != null) {
                    val canvas: Canvas = inputSurface.lockCanvas(null)
                    try {
                        canvas.drawColor(Color.BLACK)
                        canvas.drawBitmap(bmp, null, dstRect, null)
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    bmp.recycle()
                }
                drainEncoder(endOfStream = false)
                onProgress(((i + 1).toFloat() / frameCount.toFloat()) * 0.78f, "Reversing frames ${i + 1}/$frameCount")
            }

            drainEncoder(endOfStream = true)
            runCatching { encoder.stop(); encoder.release() }; encoder = null
            runCatching { inputSurface.release() }; inputSurface = null
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }; muxer = null; muxerStarted = false

            if (!videoOnlyFile.exists() || videoOnlyFile.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Reversed video encoding failed"))
            }

            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            if (includeAudio) {
                onProgress(0.84f, "Reversing audio…")
                val audRes = AudioToolsEngine.exportReversedAudioM4a(context, uri, startMs, endMs, reversedAudioFile)
                if (audRes.isSuccess && reversedAudioFile.exists() && reversedAudioFile.length() > 0L) {
                    onProgress(0.94f, "Muxing reversed clip…")
                    val muxOk = muxVideoAndAudio(videoOnlyFile, reversedAudioFile, outputFile)
                    if (muxOk) {
                        videoOnlyFile.delete()
                        reversedAudioFile.delete()
                        onProgress(1f, "Reversed")
                        return@withContext Result.success(outputFile)
                    }
                }
            }

            // Fallback cleanly to reversed video-only file
            if (!videoOnlyFile.renameTo(outputFile)) {
                videoOnlyFile.copyTo(outputFile, overwrite = true)
                videoOnlyFile.delete()
            }
            reversedAudioFile.delete()
            onProgress(1f, "Reversed")
            Result.success(outputFile)
        } catch (t: Throwable) {
            videoOnlyFile.delete()
            reversedAudioFile.delete()
            Result.failure(t)
        } finally {
            runCatching { encoder?.stop(); encoder?.release() }
            runCatching { inputSurface?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { retriever.release() }
        }
    }

    private fun muxVideoAndAudio(videoFile: File, audioFile: File, outputFile: File): Boolean {
        val vExt = MediaExtractor()
        val aExt = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        return try {
            vExt.setDataSource(videoFile.absolutePath)
            aExt.setDataSource(audioFile.absolutePath)
            val vTrack = (0 until vExt.trackCount).firstOrNull {
                vExt.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return false
            val aTrack = (0 until aExt.trackCount).firstOrNull {
                aExt.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return false
            vExt.selectTrack(vTrack)
            aExt.selectTrack(aTrack)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outV = muxer.addTrack(vExt.getTrackFormat(vTrack))
            val outA = muxer.addTrack(aExt.getTrackFormat(aTrack))
            muxer.start()
            started = true

            val buf = ByteBuffer.allocate(256 * 1024)
            val info = MediaCodec.BufferInfo()
            fun copyTrack(ext: MediaExtractor, outTrack: Int) {
                while (true) {
                    buf.clear()
                    val size = ext.readSampleData(buf, 0)
                    if (size < 0) break
                    info.offset = 0
                    info.size = size
                    info.presentationTimeUs = ext.sampleTime.coerceAtLeast(0L)
                    info.flags = ext.sampleFlags
                    muxer.writeSampleData(outTrack, buf, info)
                    if (!ext.advance()) break
                }
            }
            copyTrack(vExt, outV)
            copyTrack(aExt, outA)
            true
        } catch (_: Throwable) {
            false
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { vExt.release() }
            runCatching { aExt.release() }
        }
    }
}
