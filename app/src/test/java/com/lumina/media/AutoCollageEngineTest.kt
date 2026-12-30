package com.lumina.media

import com.lumina.media.engine.collage.AutoCollageEngine
import com.lumina.media.engine.collage.CollageExportQuality
import com.lumina.media.engine.collage.CollageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AutoCollageEngineTest {

    @Test
    fun perfectFitMixedPhotosCoversFullCanvasWithHighScore() {
        val mixed = listOf(0.56f, 1.78f, 0.75f, 1.33f, 1.0f, 0.67f)
        val layout = AutoCollageEngine.solve(mixed, CollageMode.AUTO_PERFECT_FIT, null, variant = 0)

        assertEquals(mixed.size, layout.cells.size)
        assertEquals(mixed.indices.toSet(), layout.cells.map { it.photoIndex }.toSet())
        val area = layout.cells.sumOf { (it.width * it.height).toDouble() }
        assertTrue("Expected full area 1.0, got $area", abs(area - 1.0) < 0.02)
        assertTrue("Expected fit score >= 75, got ${layout.fitScorePercent}", layout.fitScorePercent >= 75)
    }

    @Test
    fun stitchVerticalPreserves100PercentFitAndOriginalLongDimensions() {
        val dims = List(5) { 1080 to 2400 }
        val ratios = dims.map { it.first.toFloat() / it.second.toFloat() }
        val layout = AutoCollageEngine.solve(ratios, CollageMode.STITCH_VERTICAL)
        assertEquals(100, layout.fitScorePercent)
        assertEquals(5, layout.cells.size)

        val (outW, outH) = AutoCollageEngine.computeCanvasDimensions(
            photoDims = dims,
            layout = layout,
            mode = CollageMode.STITCH_VERTICAL,
            quality = CollageExportQuality.ORIGINAL
        )
        assertEquals(1080, outW)
        assertEquals(12000, outH)
    }

    @Test
    fun stitchHorizontalExceeds4KAtOriginalResolution() {
        val dims = List(4) { 1920 to 1080 }
        val ratios = dims.map { it.first.toFloat() / it.second.toFloat() }
        val layout = AutoCollageEngine.solve(ratios, CollageMode.STITCH_HORIZONTAL)
        val (outW, outH) = AutoCollageEngine.computeCanvasDimensions(
            photoDims = dims,
            layout = layout,
            mode = CollageMode.STITCH_HORIZONTAL,
            quality = CollageExportQuality.ORIGINAL
        )
        assertEquals(7680, outW)
        assertEquals(1080, outH)
    }

    @Test
    fun originalCollageExceeds2KForHighResPhotos() {
        val dims = List(4) { 3000 to 4000 }
        val ratios = dims.map { it.first.toFloat() / it.second.toFloat() }
        val layout = AutoCollageEngine.solve(ratios, CollageMode.AUTO_GRID)
        val (outW, outH) = AutoCollageEngine.computeCanvasDimensions(
            photoDims = dims,
            layout = layout,
            mode = CollageMode.AUTO_GRID,
            quality = CollageExportQuality.ORIGINAL
        )
        assertTrue("Expected Original collage width > 3840 (4K), got ${outW}x${outH}", outW > 3840)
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

    @Test
    fun dragBoundaryResizesAdjacentCellsWithoutGaps() {
        val ratios = listOf(1f, 1f, 1f, 1f)
        val layout = AutoCollageEngine.solve(ratios, CollageMode.AUTO_GRID, requestedCanvasRatio = 1f)
        val boundaries = AutoCollageEngine.findInternalBoundaries(layout)
        assertTrue("Expected internal boundaries for 2x2 grid", boundaries.isNotEmpty())
        val vBound = boundaries.first { it.isVertical }
        val dragged = AutoCollageEngine.dragBoundary(layout, vBound, deltaNorm = 0.14f, photoRatios = ratios)
        val area = dragged.cells.sumOf { (it.width * it.height).toDouble() }
        assertTrue("Expected full area 1.0 after boundary drag, got $area", abs(area - 1.0) < 0.01)
        assertTrue("Expected cells on left side expanded past 0.60", dragged.cells[vBound.sideAIndices.first()].right > 0.60f)
    }
}
