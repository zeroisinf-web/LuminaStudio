package com.lumina.media

import com.lumina.media.engine.collage.AutoCollageEngine
import com.lumina.media.engine.collage.CollageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AutoCollageEngineTest {

    @Test
    fun perfectFitMixedPhotosCoversFullCanvasWithHighScore() {
        val mixed = listOf(0.56f, 1.78f, 0.75f, 1.33f, 1.0f, 0.67f)
        val layout = AutoCollageEngine.solve(
            ratios = mixed,
            mode = CollageMode.AUTO_PERFECT_FIT,
            requestedCanvasRatio = null,
            variant = 0
        )

        assertEquals(mixed.size, layout.cells.size)
        // Every photo index 0..n-1 appears exactly once
        assertEquals(mixed.indices.toSet(), layout.cells.map { it.photoIndex }.toSet())
        // Total cell area must equal 1.0 (zero wasted canvas gap!)
        val area = layout.cells.sumOf { (it.width * it.height).toDouble() }
        assertTrue("Expected full area 1.0, got $area", abs(area - 1.0) < 0.02)
        // Mixed aspect ratios should still achieve a high Fit Score!
        assertTrue("Expected fit score >= 75, got ${layout.fitScorePercent}", layout.fitScorePercent >= 75)
    }

    @Test
    fun stitchVerticalPreserves100PercentFit() {
        val ratios = listOf(0.5f, 1.5f, 1.0f)
        val layout = AutoCollageEngine.solve(ratios, CollageMode.STITCH_VERTICAL)
        assertEquals(100, layout.fitScorePercent)
        assertEquals(3, layout.cells.size)
        assertTrue(abs(layout.cells.sumOf { it.height.toDouble() } - 1.0) < 0.005)
    }

    @Test
    fun shuffleVariantCyclesDistinctLayouts() {
        val ratios = listOf(0.75f, 1.78f, 0.66f, 1.33f, 1.0f)
        val l0 = AutoCollageEngine.solve(ratios, CollageMode.AUTO_PERFECT_FIT, null, variant = 0)
        val l1 = AutoCollageEngine.solve(ratios, CollageMode.AUTO_PERFECT_FIT, null, variant = 1)
        val sig0 = l0.cells.sortedBy { it.photoIndex }.map { "${it.left}:${it.top}" }
        val sig1 = l1.cells.sortedBy { it.photoIndex }.map { "${it.left}:${it.top}" }
        assertTrue("Expected variant 0 and 1 to differ", sig0 != sig1 || l0.modeLabel != l1.modeLabel)
    }

    @Test
    fun swapPhotosExchangesIndicesCleanly() {
        val ratios = listOf(0.8f, 1.2f, 1.0f)
        val layout = AutoCollageEngine.solve(ratios, CollageMode.AUTO_GRID)
        val orig0 = layout.cells[0].photoIndex
        val orig1 = layout.cells[1].photoIndex
        val swapped = AutoCollageEngine.swapPhotos(layout, 0, 1)
        assertEquals(orig1, swapped.cells[0].photoIndex)
        assertEquals(orig0, swapped.cells[1].photoIndex)
    }
}
