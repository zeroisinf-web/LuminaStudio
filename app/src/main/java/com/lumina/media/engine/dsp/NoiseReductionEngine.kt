package com.lumina.media.engine.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class DenoiseMode(val label: String, val hpfHz: Float, val overSub: Float, val floor: Float, val voiceBoostDb: Float) {
    AUTO_VOICE("Voice Clean", 85f, 1.35f, 0.08f, 2.5f),
    WIND_RUMBLE("Wind / Traffic", 140f, 1.55f, 0.06f, 1.5f),
    STUDIO_HISS("Hiss / Fan", 60f, 1.25f, 0.10f, 1.0f),
    DEEP_CLEAN("Aggressive", 110f, 2.05f, 0.03f, 3.0f)
}

data class DenoiseConfig(
    val strength: Float = 0.65f, // 0f..1f
    val mode: DenoiseMode = DenoiseMode.AUTO_VOICE,
    val normalizePeak: Boolean = false
)

/**
 * Pure-Kotlin real-time STFT Overlap-Add Spectral Noise Suppressor.
 *
 * Implements:
 *  - High-pass biquad filter to eliminate wind/handling/traffic rumble
 *  - Radix-2 Cooley-Tukey FFT (512-sample Hann window, 50% overlap-add)
 *  - Adaptive minimum-statistics noise floor estimation per frequency bin
 *  - Over-subtracted soft Wiener gain masking with temporal smoothing (avoids musical noise!)
 *  - Optional presence EQ lift (2–4 kHz) for crisp speech clarity
 */
class NoiseReductionEngine(
    private val sampleRateHz: Int = 44100,
    private val config: DenoiseConfig = DenoiseConfig(),
    private val fftSize: Int = 512
) {
    private val hopSize = fftSize / 2
    private val numBins = fftSize / 2 + 1
    private val window = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / fftSize))).toFloat()
    }

    // Per-channel state allocated lazily
    private var inBuf = FloatArray(fftSize)
    private var outAccum = FloatArray(fftSize)
    private var noiseMag = FloatArray(numBins)
    private var prevGain = FloatArray(numBins) { 1f }
    private var frameCount = 0

    // Biquad HPF state (2nd order Butterworth)
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var x1 = 0f
    private var x2 = 0f
    private var y1 = 0f
    private var y2 = 0f

    init {
        configureHpf(config.mode.hpfHz * (0.5f + 0.5f * config.strength))
    }

    private fun configureHpf(cutoffHz: Float) {
        val fc = cutoffHz.coerceIn(20f, sampleRateHz * 0.4f)
        val w0 = (2.0 * PI * fc / sampleRateHz).toFloat()
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val q = 0.70710677f
        val alpha = sinW0 / (2f * q)
        val a0 = 1f + alpha
        b0 = ((1f + cosW0) / 2f) / a0
        b1 = (-(1f + cosW0)) / a0
        b2 = ((1f + cosW0) / 2f) / a0
        a1 = (-2f * cosW0) / a0
        a2 = (1f - alpha) / a0
    }

    fun reset() {
        inBuf.fill(0f)
        outAccum.fill(0f)
        noiseMag.fill(0f)
        prevGain.fill(1f)
        frameCount = 0
        x1 = 0f; x2 = 0f; y1 = 0f; y2 = 0f
    }

    /**
     * Process a full mono PCM buffer in [-1, 1] range (used by unit tests, waveform preview,
     * and offline audio processing).
     */
    fun processMono(samples: FloatArray): FloatArray {
        reset()
        if (samples.isEmpty() || config.strength <= 0.01f) return samples.copyOf()

        // Step 1: High-pass filter removes low rumble / wind
        val filtered = FloatArray(samples.size)
        for (i in samples.indices) {
            val x = samples[i]
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x
            y2 = y1; y1 = y
            filtered[i] = y
        }

        // Step 2: Estimate initial noise floor from quietest 15% of frames
        val frameEnergies = mutableListOf<Pair<Int, Float>>()
        var pos = 0
        while (pos + fftSize <= filtered.size) {
            var e = 0f
            for (i in 0 until fftSize) {
                val s = filtered[pos + i]
                e += s * s
            }
            frameEnergies.add(pos to e)
            pos += hopSize
        }

        if (frameEnergies.isNotEmpty()) {
            val sorted = frameEnergies.sortedBy { it.second }
            val noiseCount = max(1, (sorted.size * 0.18f).toInt())
            val real = FloatArray(fftSize)
            val imag = FloatArray(fftSize)
            noiseMag.fill(0f)
            for (k in 0 until noiseCount) {
                val start = sorted[k].first
                for (i in 0 until fftSize) {
                    real[i] = filtered[start + i] * window[i]
                    imag[i] = 0f
                }
                fft(real, imag, inverse = false)
                for (b in 0 until numBins) {
                    noiseMag[b] += sqrt(real[b] * real[b] + imag[b] * imag[b])
                }
            }
            for (b in 0 until numBins) {
                noiseMag[b] /= noiseCount.toFloat()
            }
            frameCount = 10
        }

        // Step 3: Overlap-add STFT Wiener/Spectral-Subtraction denoising
        val out = FloatArray(filtered.size)
        val winNorm = FloatArray(filtered.size)
        val real = FloatArray(fftSize)
        val imag = FloatArray(fftSize)

        pos = 0
        while (pos + fftSize <= filtered.size) {
            for (i in 0 until fftSize) {
                real[i] = filtered[pos + i] * window[i]
                imag[i] = 0f
            }
            fft(real, imag, inverse = false)
            applySpectralMask(real, imag)
            fft(real, imag, inverse = true)
            for (i in 0 until fftSize) {
                val w = window[i]
                out[pos + i] += real[i] * w
                winNorm[pos + i] += w * w
            }
            pos += hopSize
        }

        // Normalize overlap-add window energy & copy tail
        for (i in out.indices) {
            out[i] = if (winNorm[i] > 1e-4f) {
                (out[i] / winNorm[i]).coerceIn(-1f, 1f)
            } else {
                filtered[i].coerceIn(-1f, 1f)
            }
        }

        // Step 4: Optional peak normalization (safe -0.5 dBFS ceiling)
        if (config.normalizePeak) {
            var peak = 0f
            for (s in out) {
                val a = kotlin.math.abs(s)
                if (a > peak) peak = a
            }
            if (peak > 1e-4f) {
                val gain = (0.94f / peak).coerceAtMost(4.0f)
                for (i in out.indices) out[i] = (out[i] * gain).coerceIn(-1f, 1f)
            }
        }
        return out
    }

    /** Process a single interleaved chunk of samples (streaming mode for Media3 AudioProcessor). */
    fun processBlock(block: FloatArray, start: Int, count: Int, out: FloatArray) {
        val real = FloatArray(fftSize)
        val imag = FloatArray(fftSize)
        var offset = 0
        while (offset < count) {
            val copy = min(hopSize, count - offset)
            // Slide input window left by hopSize
            System.arraycopy(inBuf, hopSize, inBuf, 0, hopSize)
            inBuf.fill(0f, hopSize, fftSize)
            for (i in 0 until copy) {
                val x = block[start + offset + i]
                val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
                x2 = x1; x1 = x
                y2 = y1; y1 = y
                inBuf[hopSize + i] = y
            }

            for (i in 0 until fftSize) {
                real[i] = inBuf[i] * window[i]
                imag[i] = 0f
            }
            fft(real, imag, inverse = false)
            applySpectralMask(real, imag)
            fft(real, imag, inverse = true)

            // Overlap-add: Hann^2 at 50% hop sums to 1.0 (approx 0.75 * 1.333)
            for (i in 0 until hopSize) {
                val s = (outAccum[i] + real[i] * window[i]).coerceIn(-1f, 1f)
                if (offset + i < count) {
                    out[start + offset + i] = s
                }
            }
            for (i in 0 until hopSize) {
                outAccum[i] = real[hopSize + i] * window[hopSize + i]
            }
            offset += copy
        }
    }

    private fun applySpectralMask(real: FloatArray, imag: FloatArray) {
        val strength = config.strength.coerceIn(0f, 1f)
        val alpha = 1f + (config.mode.overSub - 0.3f) * strength
        val floor = 1f - strength * (1f - config.mode.floor)
        val presenceStart = (1800f * fftSize / sampleRateHz).toInt().coerceIn(2, numBins - 1)
        val presenceEnd = (4200f * fftSize / sampleRateHz).toInt().coerceIn(presenceStart, numBins - 1)
        val voiceGain = 1f + (config.mode.voiceBoostDb * 0.04f * strength)

        frameCount++

        for (b in 0 until numBins) {
            val mag = sqrt(real[b] * real[b] + imag[b] * imag[b])

            // Online minimum-tracking noise profile adaptation
            if (frameCount <= 8) {
                noiseMag[b] = if (frameCount == 1) mag else min(noiseMag[b], mag) * 0.85f + mag * 0.15f
            } else if (mag < noiseMag[b] * 1.45f) {
                noiseMag[b] = noiseMag[b] * 0.96f + mag * 0.04f
            } else {
                // Very slow upward drift so abrupt permanent noise floor rises adapt eventually
                noiseMag[b] = noiseMag[b] * 0.9992f + mag * 0.0008f
            }

            val noisePow = (noiseMag[b] * alpha) * (noiseMag[b] * alpha)
            val sigPow = mag * mag
            // Soft Wiener gain estimate
            val wiener = if (sigPow > 1e-10f) {
                ((sigPow - noisePow) / sigPow).coerceIn(floor, 1f)
            } else floor

            // Smooth gain across time to suppress watery "musical noise" artifacts
            val attack = if (wiener > prevGain[b]) 0.55f else 0.28f
            var g = prevGain[b] * (1f - attack) + wiener * attack
            prevGain[b] = g

            // Subtle speech clarity presence lift when signal is above noise floor
            if (b in presenceStart..presenceEnd && g > 0.5f) {
                g = (g * voiceGain).coerceAtMost(1.35f)
            }

            real[b] *= g
            imag[b] *= g
            if (b > 0 && b < fftSize / 2) {
                val sym = fftSize - b
                real[sym] *= g
                imag[sym] *= g
            }
        }
    }

    companion object {
        /** Iterative radix-2 Cooley-Tukey FFT in-place. [real.size] must be a power of 2. */
        fun fft(real: FloatArray, imag: FloatArray, inverse: Boolean) {
            val n = real.size
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j xor bit
                if (i < j) {
                    val tr = real[i]; real[i] = real[j]; real[j] = tr
                    val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
                }
            }
            var len = 2
            val sign = if (inverse) 2.0 * PI else -2.0 * PI
            while (len <= n) {
                val ang = sign / len
                val wLenR = cos(ang).toFloat()
                val wLenI = sin(ang).toFloat()
                var i = 0
                while (i < n) {
                    var wR = 1f
                    var wI = 0f
                    for (k in 0 until len / 2) {
                        val uR = real[i + k]
                        val uI = imag[i + k]
                        val vR = real[i + k + len / 2] * wR - imag[i + k + len / 2] * wI
                        val vI = real[i + k + len / 2] * wI + imag[i + k + len / 2] * wR
                        real[i + k] = uR + vR
                        imag[i + k] = uI + vI
                        real[i + k + len / 2] = uR - vR
                        imag[i + k + len / 2] = uI - vI
                        val nextWR = wR * wLenR - wI * wLenI
                        wI = wR * wLenI + wI * wLenR
                        wR = nextWR
                    }
                    i += len
                }
                len = len shl 1
            }
            if (inverse) {
                val invN = 1f / n
                for (i in 0 until n) {
                    real[i] *= invN
                    imag[i] *= invN
                }
            }
        }
    }
}

/**
 * Media3 AudioProcessor wrapper so NoiseReductionEngine runs directly inside
 * Media3 Transformer (exporting denoised audio & videos!) AND ExoPlayer (live preview).
 */
class LuminaAudioEffectsProcessor(
    @Volatile var denoiseEnabled: Boolean = false,
    @Volatile var denoiseStrength: Float = 0.65f,
    @Volatile var denoiseMode: DenoiseMode = DenoiseMode.AUTO_VOICE,
    @Volatile var volumeGain: Float = 1.0f,
    @Volatile var fadeInMs: Long = 0L,
    @Volatile var fadeOutMs: Long = 0L,
    @Volatile var totalDurationMs: Long = 0L
) : BaseAudioProcessor() {

    private var engines: Array<NoiseReductionEngine> = emptyArray()
    private var processedFrames: Long = 0L
    private var sampleRate: Int = 44100
    private var channels: Int = 2

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        sampleRate = inputAudioFormat.sampleRate
        channels = inputAudioFormat.channelCount
        engines = Array(channels) {
            NoiseReductionEngine(
                sampleRateHz = sampleRate,
                config = DenoiseConfig(strength = denoiseStrength, mode = denoiseMode)
            )
        }
        processedFrames = 0L
        return inputAudioFormat
    }

    override fun onFlush() {
        engines.forEach { it.reset() }
        processedFrames = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val bytesPerFrame = channels * 2
        val frameCount = remaining / bytesPerFrame
        if (frameCount == 0) return

        val outBuf = replaceOutputBuffer(remaining).order(ByteOrder.LITTLE_ENDIAN)
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        // Short-circuit copy if neutral
        if (!denoiseEnabled && kotlin.math.abs(volumeGain - 1f) < 0.01f && fadeInMs == 0L && fadeOutMs == 0L) {
            outBuf.put(inputBuffer)
            outBuf.flip()
            processedFrames += frameCount
            return
        }

        val chData = Array(channels) { FloatArray(frameCount) }
        for (f in 0 until frameCount) {
            for (c in 0 until channels) {
                chData[c][f] = inputBuffer.short / 32768f
            }
        }

        if (denoiseEnabled && denoiseStrength > 0.02f) {
            for (c in 0 until channels) {
                val outCh = FloatArray(frameCount)
                engines[c].processBlock(chData[c], 0, frameCount, outCh)
                chData[c] = outCh
            }
        }

        for (f in 0 until frameCount) {
            val frameIndex = processedFrames + f
            val posMs = (frameIndex * 1000L) / sampleRate.coerceAtLeast(1)
            var gain = volumeGain
            if (fadeInMs > 0L && posMs < fadeInMs) {
                gain *= (posMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
            }
            if (fadeOutMs > 0L && totalDurationMs > 0L && posMs > totalDurationMs - fadeOutMs) {
                val rem = (totalDurationMs - posMs).coerceAtLeast(0L)
                gain *= (rem.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f)
            }
            for (c in 0 until channels) {
                val s = (chData[c][f] * gain * 32767f).toInt().coerceIn(-32768, 32767)
                outBuf.putShort(s.toShort())
            }
        }

        processedFrames += frameCount
        outBuf.flip()
    }
}
