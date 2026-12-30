package com.lumina.media

import com.lumina.media.engine.dsp.DenoiseConfig
import com.lumina.media.engine.dsp.DenoiseMode
import com.lumina.media.engine.dsp.NoiseReductionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class NoiseReductionEngineTest {

    @Test
    fun fftRoundTripMatchesInput() {
        val n = 256
        val orig = FloatArray(n) { i -> sin(2.0 * PI * 5 * i / n).toFloat() }
        val real = orig.copyOf()
        val imag = FloatArray(n)
        NoiseReductionEngine.fft(real, imag, inverse = false)
        NoiseReductionEngine.fft(real, imag, inverse = true)
        for (i in 0 until n) {
            assertEquals(orig[i], real[i], 1e-4f)
            assertEquals(0f, imag[i], 1e-4f)
        }
    }

    @Test
    fun noiseReductionReducesQuietHissWhilePreservingTone() {
        val sr = 16000
        val total = sr * 2
        val rng = Random(42)
        val input = FloatArray(total) { i ->
            val noise = (rng.nextFloat() * 2f - 1f) * 0.08f
            // Speech-like 600Hz tone burst only in second half
            val tone = if (i in (sr / 2) until (sr + sr / 2)) {
                sin(2.0 * PI * 600.0 * i / sr).toFloat() * 0.45f
            } else 0f
            (noise + tone).coerceIn(-1f, 1f)
        }

        val engine = NoiseReductionEngine(
            sampleRateHz = sr,
            config = DenoiseConfig(strength = 0.85f, mode = DenoiseMode.DEEP_CLEAN)
        )
        val out = engine.processMono(input)

        val inNoiseRms = rms(input, 512, sr / 3)
        val outNoiseRms = rms(out, 512, sr / 3)
        val outToneRms = rms(out, sr, sr + sr / 3)

        assertTrue(
            "Expected noise floor attenuation (in=$inNoiseRms, out=$outNoiseRms)",
            outNoiseRms < inNoiseRms * 0.65f
        )
        assertTrue(
            "Expected speech tone preserved (outTone=$outToneRms)",
            outToneRms > 0.15f
        )
    }

    private fun rms(arr: FloatArray, start: Int, end: Int): Float {
        var s = 0.0
        for (i in start until end) s += arr[i] * arr[i]
        return sqrt(s / (end - start).coerceAtLeast(1)).toFloat()
    }
}
