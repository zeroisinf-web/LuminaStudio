package com.lumina.media

import com.lumina.media.engine.video.FrameMotion
import com.lumina.media.engine.video.VideoStabilizerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VideoStabilizerEngineTest {

    @Test
    fun solveTrajectorySmoothsHandheldJitterAndZoomsSafely() {
        val motions = (0 until 40).map { i ->
            val shake = if (i % 2 == 0) 0.025f else -0.025f
            FrameMotion(timestampUs = i * 33_000L, dxNorm = shake, dyNorm = shake * 0.6f)
        }
        val traj = VideoStabilizerEngine.solveTrajectory(motions, strength = 0.85f)
        assertEquals(40, traj.samples.size)
        assertTrue("Auto-zoom must exceed 1.0 to avoid black edges", traj.autoZoom > 1.02f)
        assertTrue(
            "Expected substantial shake reduction, got ${traj.estimatedShakeReductionPercent}%",
            traj.estimatedShakeReductionPercent >= 50
        )
    }

    @Test
    fun estimateTranslationDetectsKnownHorizontalShift() {
        val w = 64
        val h = 36
        val prev = FloatArray(w * h)
        val curr = FloatArray(w * h)
        // Bright vertical stripe at x=24 in prev, shifted +4px to x=28 in curr
        for (y in 0 until h) {
            for (x in 0 until w) {
                prev[y * w + x] = if (abs(x - 24) <= 3) 220f else 20f
                curr[y * w + x] = if (abs(x - 28) <= 3) 220f else 20f
            }
        }
        val (dxNorm, dyNorm) = VideoStabilizerEngine.estimateTranslation(prev, curr, w, h, maxSearchPx = 10)
        assertEquals(4f / w, dxNorm, 0.02f)
        assertEquals(0f, dyNorm, 0.02f)
    }
}
