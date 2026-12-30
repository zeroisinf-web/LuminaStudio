package com.lumina.media.engine.collage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import com.lumina.media.core.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class CollageMode(val label: String) {
    AUTO_PERFECT_FIT("Perfect Fit"),
    AUTO_EDITORIAL("Magazine"),
    AUTO_GRID("Smart Grid"),
    STITCH_VERTICAL("Stitch V"),
    STITCH_HORIZONTAL("Stitch H"),
    FREESTYLE("Freestyle")
}

enum class AspectPreset(val label: String, val ratio: Float?) {
    AUTO("Auto", null),
    SQUARE("1:1", 1f),
    IG_PORTRAIT("4:5", 0.8f),
    PORTRAIT("3:4", 0.75f),
    STORY("9:16", 9f / 16f),
    WIDE("16:9", 16f / 9f),
    LANDSCAPE("4:3", 4f / 3f),
    CINEMA("21:9", 21f / 9f)
}

/** Normalized cell rectangle in [0, 1] x [0, 1] canvas coordinates. */
data class CollageCell(
    val photoIndex: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val zIndex: Int = 0,
    val rotationDeg: Float = 0f
) {
    val width: Float get() = (right - left).coerceAtLeast(0.001f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.001f)
}

data class CollagePhotoTransform(
    val zoom: Float = 1f,
    val panX: Float = 0f, // normalized -1..1
    val panY: Float = 0f,
    val rotateQuarter: Int = 0, // 0..3
    val flipH: Boolean = false,
    val fitInside: Boolean = false // false = smart cover fill, true = letterbox full view
)

data class CollageLayout(
    val cells: List<CollageCell>,
    val canvasAspectRatio: Float, // width / height
    val fitScorePercent: Int,     // 0..100, 100 = zero crop distortion across every photo
    val modeLabel: String
)

data class CollageTextLayer(
    val id: String,
    val text: String,
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.85f,
    val colorInt: Int = Color.WHITE,
    val sizeSp: Float = 26f
)

enum class CollageExportQuality(val label: String, val maxWidthPx: Int?) {
    Q_2K("2K", 2048),
    Q_4K("4K", 3840),
    ORIGINAL("Original", null)
}

data class CollageRenderConfig(
    val quality: CollageExportQuality = CollageExportQuality.ORIGINAL,
    val mode: CollageMode = CollageMode.AUTO_PERFECT_FIT,
    val spacingDp: Float = 4f,
    val outerPaddingDp: Float = 6f,
    val cornerRadiusDp: Float = 10f,
    val backgroundColor: Int = 0xFF000000.toInt(),
    val gradientColors: Pair<Int, Int>? = null,
    val useBlurredFirstPhoto: Boolean = false,
    val transforms: Map<Int, CollagePhotoTransform> = emptyMap(),
    val textLayers: List<CollageTextLayer> = emptyList()
)

/**
 * Automatic Perfect-Fit Collage Solver.
 *
 * Uses three complementary algorithms to pack ANY mix of portrait/landscape/square photos
 * with 0% wasted canvas area and minimal aspect-ratio crop distortion:
 *  1. Justified Row DP (Knuth–Plass style partition optimizing total log-ratio error).
 *  2. Guillotine BSP Binary Tree Packer (recursively splits proportional to group aspect sums).
 *  3. Smart Orientation-Matched Grid (automatically picks optimal rows/cols and orders photos).
 */
object AutoCollageEngine {

    /**
     * Compute the optimal collage layout for the given photo aspect ratios.
     * [variant] cycles through the top-K distinct high-scoring layouts so users can tap Shuffle.
     */
    fun solve(
        ratios: List<Float>,
        mode: CollageMode = CollageMode.AUTO_PERFECT_FIT,
        requestedCanvasRatio: Float? = null,
        variant: Int = 0
    ): CollageLayout {
        if (ratios.isEmpty()) {
            return CollageLayout(emptyList(), 1f, 100, "Empty")
        }
        val clean = ratios.map { it.coerceIn(0.25f, 4.0f) }
        if (clean.size == 1) {
            val r = requestedCanvasRatio ?: clean[0]
            return CollageLayout(
                cells = listOf(CollageCell(0, 0f, 0f, 1f, 1f)),
                canvasAspectRatio = r,
                fitScorePercent = computeFitScore(listOf(CollageCell(0, 0f, 0f, 1f, 1f)), clean, r),
                modeLabel = "Single"
            )
        }

        return when (mode) {
            CollageMode.STITCH_VERTICAL -> solveVerticalStitch(clean)
            CollageMode.STITCH_HORIZONTAL -> solveHorizontalStitch(clean)
            CollageMode.FREESTYLE -> solveFreestyle(clean, requestedCanvasRatio ?: 0.8f, variant)
            CollageMode.AUTO_GRID -> solveSmartGrid(clean, requestedCanvasRatio, variant)
            CollageMode.AUTO_EDITORIAL -> solveEditorialBest(clean, requestedCanvasRatio, variant)
            CollageMode.AUTO_PERFECT_FIT -> solvePerfectFit(clean, requestedCanvasRatio, variant)
        }
    }

    /**
     * Core automatic perfect-fit engine: evaluates Justified Row DP, Dual-Column DP,
     * and Orientation-Grouped Guillotine BSP across candidate permutations & canvas ratios,
     * returning the [variant]-th best distinct layout.
     */
    private fun solvePerfectFit(
        ratios: List<Float>,
        requestedCanvasRatio: Float?,
        variant: Int
    ): CollageLayout {
        val n = ratios.size
        val targetRatio = requestedCanvasRatio ?: inferIdealCanvasRatio(ratios)
        val candidates = mutableListOf<CollageLayout>()

        val naturalOrder = (0 until n).toList()
        val sortedByAspect = naturalOrder.sortedBy { ratios[it] }
        val interleaved = interleavePortraitsLandscapes(ratios)
        val orders = listOf(naturalOrder, sortedByAspect, interleaved, naturalOrder.reversed())
            .distinct()

        for (order in orders) {
            val orderedRatios = order.map { ratios[it] }
            // 1. Justified Row DP (optimal exact-fit rows)
            for (rowCount in 1..min(n, 6)) {
                val cells = justifiedRowsDp(order, orderedRatios, rowCount, targetRatio)
                val finalRatio = if (requestedCanvasRatio == null) {
                    computeExactNaturalRowCanvasRatio(cells, orderedRatios, order).coerceIn(0.45f, 2.2f)
                } else requestedCanvasRatio
                val score = computeFitScore(cells, ratios, finalRatio)
                candidates.add(CollageLayout(cells, finalRatio, score, "Perfect Rows"))
            }

            // 2. Justified Column DP (transpose — awesome for tall portraits!)
            val invRatios = orderedRatios.map { 1f / it }
            for (colCount in 1..min(n, 5)) {
                val tCells = justifiedRowsDp(order, invRatios, colCount, 1f / targetRatio)
                val cells = tCells.map { c ->
                    CollageCell(c.photoIndex, c.top, c.left, c.bottom, c.right)
                }
                val finalRatio = requestedCanvasRatio ?: (1f / computeExactNaturalRowCanvasRatio(tCells, invRatios, order)).coerceIn(0.45f, 2.2f)
                val score = computeFitScore(cells, ratios, finalRatio)
                candidates.add(CollageLayout(cells, finalRatio, score, "Perfect Cols"))
            }

            // 3. Guillotine BSP magazine packing
            if (n <= 12) {
                val bspCells = buildGuillotineTree(order, ratios, BoxF(0f, 0f, targetRatio, 1f))
                val normCells = bspCells.map { c ->
                    CollageCell(c.photoIndex, c.left / targetRatio, c.top, c.right / targetRatio, c.bottom)
                }
                val score = computeFitScore(normCells, ratios, targetRatio)
                candidates.add(CollageLayout(normCells, targetRatio, score, "Perfect Split"))
            }
        }

        // Deduplicate nearly identical signatures and rank by Fit Score (then balance preferring pleasing canvas ratio)
        val ranked = candidates
            .distinctBy { layoutSignature(it) }
            .sortedWith(
                compareByDescending<CollageLayout> { it.fitScorePercent }
                    .thenBy { abs(ln(it.canvasAspectRatio / targetRatio)) }
            )

        val topPool = ranked.take(max(1, min(10, ranked.size)))
        return topPool[abs(variant) % topPool.size]
    }

    private fun solveEditorialBest(
        ratios: List<Float>,
        requestedCanvasRatio: Float?,
        variant: Int
    ): CollageLayout {
        val targetRatio = requestedCanvasRatio ?: inferIdealCanvasRatio(ratios)
        val n = ratios.size
        val orders = listOf(
            (0 until n).toList(),
            (0 until n).sortedByDescending { ratios[it] },
            (0 until n).sortedBy { ratios[it] },
            interleavePortraitsLandscapes(ratios)
        ).distinct()

        val candidates = mutableListOf<CollageLayout>()
        for (order in orders) {
            for (bias in listOf(0, 1)) {
                val raw = buildGuillotineTree(order, ratios, BoxF(0f, 0f, targetRatio, 1f), forceFirstHorizontal = (bias == 0))
                val norm = raw.map {
                    CollageCell(it.photoIndex, it.left / targetRatio, it.top, it.right / targetRatio, it.bottom)
                }
                candidates.add(
                    CollageLayout(
                        norm,
                        targetRatio,
                        computeFitScore(norm, ratios, targetRatio),
                        "Magazine"
                    )
                )
            }
        }
        val ranked = candidates.distinctBy { layoutSignature(it) }
            .sortedByDescending { it.fitScorePercent }
        return ranked[abs(variant) % ranked.size]
    }

    private fun solveSmartGrid(
        ratios: List<Float>,
        requestedCanvasRatio: Float?,
        variant: Int
    ): CollageLayout {
        val n = ratios.size
        val targetRatio = requestedCanvasRatio ?: inferIdealCanvasRatio(ratios)
        val candidates = mutableListOf<CollageLayout>()
        val order = (0 until n).toList()

        for (rows in 1..n) {
            val cols = (n + rows - 1) / rows
            val cells = mutableListOf<CollageCell>()
            var idx = 0
            for (r in 0 until rows) {
                val remaining = n - idx
                val rowsLeft = rows - r
                val inThisRow = if (r == rows - 1) remaining else min(cols, remaining - (rowsLeft - 1)).coerceAtLeast(1)
                val y0 = r.toFloat() / rows
                val y1 = (r + 1).toFloat() / rows
                for (c in 0 until inThisRow) {
                    val x0 = c.toFloat() / inThisRow
                    val x1 = (c + 1).toFloat() / inThisRow
                    cells.add(CollageCell(order[idx++], x0, y0, x1, y1))
                }
            }
            val score = computeFitScore(cells, ratios, targetRatio)
            candidates.add(CollageLayout(cells, targetRatio, score, "${rows}×$cols Grid"))
        }

        val ranked = candidates.distinctBy { layoutSignature(it) }
            .sortedByDescending { it.fitScorePercent }
        return ranked[abs(variant) % ranked.size]
    }

    private fun solveVerticalStitch(ratios: List<Float>): CollageLayout {
        val heights = ratios.map { 1f / it }
        val totalH = heights.sum().coerceAtLeast(0.001f)
        var y = 0f
        val cells = ratios.indices.map { i ->
            val h = heights[i] / totalH
            val cell = CollageCell(i, 0f, y, 1f, y + h)
            y += h
            cell
        }
        val canvasR = (1f / totalH).coerceIn(0.02f, 50f)
        return CollageLayout(cells, canvasR, 100, "Vertical Stitch")
    }

    private fun solveHorizontalStitch(ratios: List<Float>): CollageLayout {
        val totalW = ratios.sum().coerceAtLeast(0.001f)
        var x = 0f
        val cells = ratios.indices.map { i ->
            val w = ratios[i] / totalW
            val cell = CollageCell(i, x, 0f, x + w, 1f)
            x += w
            cell
        }
        val canvasR = totalW.coerceIn(0.02f, 50f)
        return CollageLayout(cells, canvasR, 100, "Horizontal Stitch")
    }

    private fun solveFreestyle(ratios: List<Float>, canvasRatio: Float, variant: Int): CollageLayout {
        val n = ratios.size
        val cols = max(2, kotlin.math.ceil(sqrt(n.toDouble())).toInt())
        val rows = (n + cols - 1) / cols
        val cells = ratios.mapIndexed { i, r ->
            val row = i / cols
            val col = i % cols
            val cx = (col + 0.5f) / cols
            val cy = (row + 0.5f) / rows
            val cellW = (0.86f / cols).coerceIn(0.22f, 0.55f)
            val cellH = (cellW * canvasRatio / r).coerceIn(0.18f, 0.52f)
            val angle = (((i * 37 + variant * 19) % 17) - 8).toFloat()
            CollageCell(
                photoIndex = i,
                left = (cx - cellW / 2f).coerceIn(0.02f, 0.98f - cellW),
                top = (cy - cellH / 2f).coerceIn(0.02f, 0.98f - cellH),
                right = (cx + cellW / 2f).coerceAtMost(0.98f),
                bottom = (cy + cellH / 2f).coerceAtMost(0.98f),
                zIndex = i,
                rotationDeg = angle
            )
        }
        return CollageLayout(cells, canvasRatio, 100, "Freestyle")
    }

    /**
     * Exact Knuth–Plass / Justified-Row Dynamic Programming partition.
     * Splits [order] into exactly [numRows] non-empty contiguous rows to minimize
     * squared log aspect-ratio distortion against [targetCanvasRatio].
     */
    private fun justifiedRowsDp(
        order: List<Int>,
        orderedRatios: List<Float>,
        numRows: Int,
        targetCanvasRatio: Float
    ): List<CollageCell> {
        val n = order.size
        val prefix = FloatArray(n + 1)
        for (i in 0 until n) prefix[i + 1] = prefix[i] + orderedRatios[i]

        val inf = Double.POSITIVE_INFINITY
        val dp = Array(numRows + 1) { DoubleArray(n + 1) { inf } }
        val parent = Array(numRows + 1) { IntArray(n + 1) { -1 } }
        dp[0][0] = 0.0

        // Compute ideal per-row ratio sum for target canvas ratio
        val idealRowSum = (prefix[n] / numRows).coerceAtLeast(0.5f)
        for (r in 1..numRows) {
            for (end in r..n) {
                for (start in (r - 1) until end) {
                    if (!dp[r - 1][start].isFinite()) continue
                    val rowSum = prefix[end] - prefix[start]
                    // Natural aspect ratio of row when width = 1 is rowSum
                    val estRowH = 1.0 / rowSum
                    val rowShareErr = abs(ln(rowSum / idealRowSum))
                    // Penalize extreme height imbalance across rows
                    val expectedH = (1.0 / targetCanvasRatio) / numRows
                    val hErr = abs(ln(estRowH / expectedH))
                    val cost = dp[r - 1][start] + hErr * hErr + 0.15 * rowShareErr * rowShareErr
                    if (cost < dp[r][end]) {
                        dp[r][end] = cost
                        parent[r][end] = start
                    }
                }
            }
        }

        // Reconstruct row ranges
        val ranges = mutableListOf<IntRange>()
        var cur = n
        for (r in numRows downTo 1) {
            val prev = parent[r][cur].coerceAtLeast(0)
            ranges.add(prev until cur)
            cur = prev
        }
        ranges.reverse()

        // Compute exact zero-gap justified heights proportional to 1 / sum(ratios_in_row)
        val rawHeights = ranges.map { range ->
            val sumR = (prefix[range.last + 1] - prefix[range.first]).coerceAtLeast(0.1f)
            1f / sumR
        }
        val totalH = rawHeights.sum().coerceAtLeast(0.0001f)

        val cells = mutableListOf<CollageCell>()
        var y = 0f
        ranges.forEachIndexed { rIdx, range ->
            val h = rawHeights[rIdx] / totalH
            val rowSum = (prefix[range.last + 1] - prefix[range.first]).coerceAtLeast(0.0001f)
            var x = 0f
            for (k in range) {
                val w = orderedRatios[k] / rowSum
                cells.add(CollageCell(order[k], x, y, (x + w).coerceAtMost(1f), (y + h).coerceAtMost(1f)))
                x += w
            }
            y += h
        }
        return cells
    }

    private fun computeExactNaturalRowCanvasRatio(
        cells: List<CollageCell>,
        orderedRatios: List<Float>,
        order: List<Int>
    ): Float {
        if (cells.isEmpty()) return 1f
        val idxToRatio = order.indices.associate { order[it] to orderedRatios[it] }
        val rows = cells.groupBy { (it.top * 1000f).roundToInt() }
        val totalInvSum = rows.values.sumOf { row ->
            val rowSum = row.sumOf { (idxToRatio[it.photoIndex] ?: 1f).toDouble() }
            if (rowSum > 0.0) 1.0 / rowSum else 1.0
        }
        return if (totalInvSum > 0.0) (1.0 / totalInvSum).toFloat() else 1f
    }

    private data class BoxF(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        fun width(): Float = (right - left).coerceAtLeast(0.001f)
        fun height(): Float = (bottom - top).coerceAtLeast(0.001f)
    }

    /** Recursive Guillotine Binary Space Partition packing photos proportionally to natural aspect ratios. */
    private fun buildGuillotineTree(
        indices: List<Int>,
        ratios: List<Float>,
        bounds: BoxF,
        forceFirstHorizontal: Boolean? = null
    ): List<CollageCell> {
        if (indices.size == 1) {
            return listOf(CollageCell(indices[0], bounds.left, bounds.top, bounds.right, bounds.bottom))
        }
        if (indices.size == 2) {
            val r0 = ratios[indices[0]]
            val r1 = ratios[indices[1]]
            val rectR = bounds.width() / bounds.height().coerceAtLeast(0.001f)
            val errSideBySide = abs(ln((rectR * r0 / (r0 + r1)) / r0)) + abs(ln((rectR * r1 / (r0 + r1)) / r1))
            val errStacked = abs(ln((rectR * (1f / r0 + 1f / r1) / (1f / r0)) / r0)) +
                abs(ln((rectR * (1f / r0 + 1f / r1) / (1f / r1)) / r1))
            val splitVertical = forceFirstHorizontal?.not() ?: (errSideBySide <= errStacked)
            return if (splitVertical) {
                val frac = (r0 / (r0 + r1)).coerceIn(0.25f, 0.75f)
                val midX = bounds.left + bounds.width() * frac
                listOf(
                    CollageCell(indices[0], bounds.left, bounds.top, midX, bounds.bottom),
                    CollageCell(indices[1], midX, bounds.top, bounds.right, bounds.bottom)
                )
            } else {
                val inv0 = 1f / r0
                val inv1 = 1f / r1
                val frac = (inv0 / (inv0 + inv1)).coerceIn(0.25f, 0.75f)
                val midY = bounds.top + bounds.height() * frac
                listOf(
                    CollageCell(indices[0], bounds.left, bounds.top, bounds.right, midY),
                    CollageCell(indices[1], bounds.left, midY, bounds.right, bounds.bottom)
                )
            }
        }

        // Split group at best ratio-preserving midpoint
        val rectR = bounds.width() / bounds.height().coerceAtLeast(0.001f)
        val splitVertically = forceFirstHorizontal?.not() ?: (rectR >= 1.0f)

        var bestSplit = indices.size / 2
        var bestBalance = Float.MAX_VALUE
        for (k in 1 until indices.size) {
            val left = indices.subList(0, k)
            val right = indices.subList(k, indices.size)
            val leftWeight = if (splitVertically) left.sumOf { ratios[it].toDouble() }.toFloat()
            else left.sumOf { (1.0 / ratios[it]) }.toFloat()
            val rightWeight = if (splitVertically) right.sumOf { ratios[it].toDouble() }.toFloat()
            else right.sumOf { (1.0 / ratios[it]) }.toFloat()
            val balance = abs(ln(leftWeight.coerceAtLeast(0.01f) / rightWeight.coerceAtLeast(0.01f)))
            if (balance < bestBalance) {
                bestBalance = balance
                bestSplit = k
            }
        }

        val first = indices.subList(0, bestSplit)
        val second = indices.subList(bestSplit, indices.size)

        return if (splitVertically) {
            // Optimal width share minimizing harmonic aspect mismatch
            val w1 = first.sumOf { ratios[it].toDouble() }.toFloat() / first.size.coerceAtLeast(1)
            val w2 = second.sumOf { ratios[it].toDouble() }.toFloat() / second.size.coerceAtLeast(1)
            val frac = ((w1 * first.size) / (w1 * first.size + w2 * second.size)).coerceIn(0.28f, 0.72f)
            val midX = bounds.left + bounds.width() * frac
            buildGuillotineTree(first, ratios, BoxF(bounds.left, bounds.top, midX, bounds.bottom)) +
                buildGuillotineTree(second, ratios, BoxF(midX, bounds.top, bounds.right, bounds.bottom))
        } else {
            val h1 = first.sumOf { (1.0 / ratios[it]) }.toFloat()
            val h2 = second.sumOf { (1.0 / ratios[it]) }.toFloat()
            val frac = (h1 / (h1 + h2)).coerceIn(0.28f, 0.72f)
            val midY = bounds.top + bounds.height() * frac
            buildGuillotineTree(first, ratios, BoxF(bounds.left, bounds.top, bounds.right, midY)) +
                buildGuillotineTree(second, ratios, BoxF(bounds.left, midY, bounds.right, bounds.bottom))
        }
    }

    /** Compute a mathematically sound 0–100 Perfect Fit score from mean log aspect-ratio distortion. */
    fun computeFitScore(
        cells: List<CollageCell>,
        photoRatios: List<Float>,
        canvasAspectRatio: Float
    ): Int {
        if (cells.isEmpty()) return 100
        var totalError = 0.0
        for (cell in cells) {
            val photoR = photoRatios.getOrNull(cell.photoIndex)?.coerceIn(0.2f, 5f) ?: 1f
            val cellR = ((cell.width * canvasAspectRatio) / cell.height).coerceIn(0.1f, 10f)
            totalError += abs(ln((cellR / photoR).toDouble()))
        }
        val meanError = totalError / cells.size
        // exp(-1.6 * meanError): 0 error -> 100%, 0.15 error (~16% crop) -> 79%, 0.5 -> 45%
        return (100.0 * exp(-1.4 * meanError)).roundToInt().coerceIn(10, 100)
    }

    fun inferIdealCanvasRatio(ratios: List<Float>): Float {
        if (ratios.isEmpty()) return 1f
        val avg = ratios.sum() / ratios.size
        val count = ratios.size
        return when {
            count == 2 -> {
                val bothPortrait = ratios.all { it < 0.9f }
                val bothLandscape = ratios.all { it > 1.1f }
                when {
                    bothPortrait -> (ratios[0] + ratios[1]).coerceIn(0.8f, 1.8f)
                    bothLandscape -> (1f / (1f / ratios[0] + 1f / ratios[1])).coerceIn(0.65f, 1.4f)
                    else -> avg.coerceIn(0.75f, 1.35f)
                }
            }
            count <= 4 -> avg.coerceIn(0.72f, 1.45f)
            else -> avg.coerceIn(0.68f, 1.35f)
        }
    }

    private fun interleavePortraitsLandscapes(ratios: List<Float>): List<Int> {
        val portraits = ratios.indices.filter { ratios[it] < 1f }.toMutableList()
        val landscapes = ratios.indices.filter { ratios[it] >= 1f }.toMutableList()
        val out = mutableListOf<Int>()
        while (portraits.isNotEmpty() || landscapes.isNotEmpty()) {
            if (portraits.isNotEmpty()) out.add(portraits.removeAt(0))
            if (landscapes.isNotEmpty()) out.add(landscapes.removeAt(0))
        }
        return out
    }

    private fun layoutSignature(layout: CollageLayout): String {
        return layout.cells.sortedBy { it.photoIndex }.joinToString("|") {
            "${it.photoIndex}:${(it.left * 20).roundToInt()},${(it.top * 20).roundToInt()},${(it.right * 20).roundToInt()},${(it.bottom * 20).roundToInt()}"
        }
    }

    /** Swap two photos inside an existing layout cleanly. */
    fun swapPhotos(layout: CollageLayout, cellIdxA: Int, cellIdxB: Int): CollageLayout {
        if (cellIdxA == cellIdxB || cellIdxA !in layout.cells.indices || cellIdxB !in layout.cells.indices) {
            return layout
        }
        val list = layout.cells.toMutableList()
        val a = list[cellIdxA]
        val b = list[cellIdxB]
        list[cellIdxA] = a.copy(photoIndex = b.photoIndex)
        list[cellIdxB] = b.copy(photoIndex = a.photoIndex)
        return layout.copy(cells = list)
    }

    /** A shared internal seam between adjacent collage cells that can be dragged live. */
    data class CollageBoundary(
        val id: String,
        val isVertical: Boolean,       // true = vertical seam (drag left/right), false = horizontal seam (drag up/down)
        val position: Float,           // normalized x (if vertical) or y (if horizontal) in (0, 1)
        val spanStart: Float,          // normalized start along perpendicular axis
        val spanEnd: Float,            // normalized end along perpendicular axis
        val sideAIndices: List<Int>,   // cells on left (vertical) or top (horizontal)
        val sideBIndices: List<Int>    // cells on right (vertical) or bottom (horizontal)
    )

    /** Detect all draggable shared internal boundaries in a grid / DP / magazine collage layout. */
    fun findInternalBoundaries(layout: CollageLayout, eps: Float = 0.012f): List<CollageBoundary> {
        val cells = layout.cells
        if (cells.size < 2 || layout.modeLabel == "Freestyle") return emptyList()
        val out = mutableListOf<CollageBoundary>()

        // Vertical seams (between left.right and right.left)
        val vCoords = mutableListOf<Float>()
        for (i in cells.indices) {
            val x = cells[i].right
            if (x > eps && x < 1f - eps && vCoords.none { abs(it - x) < eps }) vCoords.add(x)
        }
        vCoords.forEachIndexed { k, x ->
            val leftAll = cells.indices.filter { abs(cells[it].right - x) < eps }
            val rightAll = cells.indices.filter { abs(cells[it].left - x) < eps }
            if (leftAll.isNotEmpty() && rightAll.isNotEmpty()) {
                // Find overlapping span intervals
                val spanStart = max(leftAll.minOf { cells[it].top }, rightAll.minOf { cells[it].top })
                val spanEnd = min(leftAll.maxOf { cells[it].bottom }, rightAll.maxOf { cells[it].bottom })
                if (spanEnd - spanStart > 0.05f) {
                    val touchingLeft = leftAll.filter { cells[it].bottom > spanStart + eps && cells[it].top < spanEnd - eps }
                    val touchingRight = rightAll.filter { cells[it].bottom > spanStart + eps && cells[it].top < spanEnd - eps }
                    if (touchingLeft.isNotEmpty() && touchingRight.isNotEmpty()) {
                        out.add(CollageBoundary("v_$k", true, x, spanStart, spanEnd, touchingLeft, touchingRight))
                    }
                }
            }
        }

        // Horizontal seams (between top.bottom and bottom.top)
        val hCoords = mutableListOf<Float>()
        for (i in cells.indices) {
            val y = cells[i].bottom
            if (y > eps && y < 1f - eps && hCoords.none { abs(it - y) < eps }) hCoords.add(y)
        }
        hCoords.forEachIndexed { k, y ->
            val topAll = cells.indices.filter { abs(cells[it].bottom - y) < eps }
            val botAll = cells.indices.filter { abs(cells[it].top - y) < eps }
            if (topAll.isNotEmpty() && botAll.isNotEmpty()) {
                val spanStart = max(topAll.minOf { cells[it].left }, botAll.minOf { cells[it].left })
                val spanEnd = min(topAll.maxOf { cells[it].right }, botAll.maxOf { cells[it].right })
                if (spanEnd - spanStart > 0.05f) {
                    val touchingTop = topAll.filter { cells[it].right > spanStart + eps && cells[it].left < spanEnd - eps }
                    val touchingBot = botAll.filter { cells[it].right > spanStart + eps && cells[it].left < spanEnd - eps }
                    if (touchingTop.isNotEmpty() && touchingBot.isNotEmpty()) {
                        out.add(CollageBoundary("h_$k", false, y, spanStart, spanEnd, touchingTop, touchingBot))
                    }
                }
            }
        }
        return out
    }

    /**
     * Move a shared internal [boundary] by [deltaNorm] while keeping every adjacent cell tightly packed
     * with zero gaps/overlaps and recomputing the live Fit Score.
     */
    fun dragBoundary(
        layout: CollageLayout,
        boundary: CollageBoundary,
        deltaNorm: Float,
        photoRatios: List<Float>,
        minSize: Float = 0.12f
    ): CollageLayout {
        val cells = layout.cells.toMutableList()
        if (boundary.sideAIndices.isEmpty() || boundary.sideBIndices.isEmpty()) return layout

        if (boundary.isVertical) {
            val minX = boundary.sideAIndices.maxOf { cells[it].left + minSize }
            val maxX = boundary.sideBIndices.minOf { cells[it].right - minSize }
            if (minX > maxX) return layout
            val newX = (boundary.position + deltaNorm).coerceIn(minX, maxX)
            boundary.sideAIndices.forEach { i -> cells[i] = cells[i].copy(right = newX) }
            boundary.sideBIndices.forEach { i -> cells[i] = cells[i].copy(left = newX) }
        } else {
            val minY = boundary.sideAIndices.maxOf { cells[it].top + minSize }
            val maxY = boundary.sideBIndices.minOf { cells[it].bottom - minSize }
            if (minY > maxY) return layout
            val newY = (boundary.position + deltaNorm).coerceIn(minY, maxY)
            boundary.sideAIndices.forEach { i -> cells[i] = cells[i].copy(bottom = newY) }
            boundary.sideBIndices.forEach { i -> cells[i] = cells[i].copy(top = newY) }
        }

        val score = if (photoRatios.isNotEmpty()) computeFitScore(cells, photoRatios, layout.canvasAspectRatio) else layout.fitScorePercent
        return layout.copy(cells = cells, fitScorePercent = score)
    }

    /**
     * Pure JVM calculator for exact canvas export dimensions.
     * - [CollageExportQuality.ORIGINAL]:
     *   - Vertical Stitch uses the full native width of the sharpest photo and full natural sum height.
     *   - Horizontal Stitch uses the full native height of the sharpest photo and full natural sum width.
     *   - Collages solve exact canvas dimensions so every cell keeps >= native source resolution!
     * - Clamps proportionally ONLY if raw pixel count exceeds [maxPixelBudget] so huge stitches stay as sharp as RAM allows without OOM.
     */
    fun computeCanvasDimensions(
        photoDims: List<Pair<Int, Int>>,
        layout: CollageLayout,
        mode: CollageMode,
        quality: CollageExportQuality,
        maxPixelBudget: Long = 48_000_000L
    ): Pair<Int, Int> {
        val safeRatio = layout.canvasAspectRatio.coerceIn(0.02f, 50f)
        val (rawW, rawH) = when {
            quality.maxWidthPx != null -> {
                val w = quality.maxWidthPx.toDouble()
                val h = w / safeRatio.toDouble()
                w to h
            }
            mode == CollageMode.STITCH_VERTICAL -> {
                val maxW = photoDims.maxOfOrNull { it.first }?.coerceAtLeast(640) ?: 2048
                val h = maxW.toDouble() / safeRatio.toDouble()
                maxW.toDouble() to h
            }
            mode == CollageMode.STITCH_HORIZONTAL -> {
                val maxH = photoDims.maxOfOrNull { it.second }?.coerceAtLeast(640) ?: 2048
                val w = maxH.toDouble() * safeRatio.toDouble()
                w to maxH.toDouble()
            }
            else -> {
                // Exact native-density canvas: every cell matches its sharpest photo width & height!
                var neededW = 1080.0
                for (cell in layout.cells) {
                    val (pw, ph) = photoDims.getOrNull(cell.photoIndex) ?: continue
                    val reqWFromWidth = pw.toDouble() / cell.width.coerceAtLeast(0.05f)
                    val reqWFromHeight = (ph.toDouble() / cell.height.coerceAtLeast(0.05f)) * safeRatio
                    neededW = max(neededW, max(reqWFromWidth, reqWFromHeight))
                }
                neededW to (neededW / safeRatio.toDouble())
            }
        }

        val pixels = rawW * rawH
        val scale = if (pixels > maxPixelBudget.toDouble()) {
            sqrt(maxPixelBudget.toDouble() / pixels)
        } else 1.0

        val finalW = (rawW * scale).roundToInt().coerceAtLeast(320)
        val finalH = (rawH * scale).roundToInt().coerceAtLeast(320)
        return finalW to finalH
    }

    /** High-resolution Android Bitmap renderer supporting FULL ORIGINAL resolution beyond 2K/4K! */
    suspend fun renderToBitmap(
        context: Context,
        uris: List<Uri>,
        layout: CollageLayout,
        config: CollageRenderConfig
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (uris.isEmpty() || layout.cells.isEmpty()) return@withContext null

        val dims = uris.map { ImageUtils.readDimensions(context, it) }
        // Allocate safely against live heap headroom (up to 48 MP on large-heap devices!)
        val runtime = Runtime.getRuntime()
        val maxHeap = runtime.maxMemory()
        val usedHeap = runtime.totalMemory() - runtime.freeMemory()
        val freeBytes = (maxHeap - usedHeap).coerceAtLeast(64L * 1024L * 1024L)
        val dynamicBudgetPx = ((freeBytes * 0.48) / 4.0).toLong().coerceIn(8_000_000L, 48_000_000L)

        var (outW, outH) = computeCanvasDimensions(dims, layout, config.mode, config.quality, dynamicBudgetPx)

        // Create bitmap with automatic single OOM step-down safety net
        val result: Bitmap = try {
            Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        } catch (_: OutOfMemoryError) {
            System.gc()
            outW = (outW * 0.72f).roundToInt().coerceAtLeast(640)
            outH = (outH * 0.72f).roundToInt().coerceAtLeast(640)
            Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        }

        val canvas = Canvas(result)
        // Reference short edge so gaps, borders, corners & text scale naturally even on 1080x20000 stitches!
        val refPxScale = min(outW, outH) / 360f

        // 1. Background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (config.gradientColors != null) {
            bgPaint.shader = LinearGradient(
                0f, 0f, outW.toFloat(), outH.toFloat(),
                config.gradientColors.first,
                config.gradientColors.second,
                Shader.TileMode.CLAMP
            )
        } else {
            bgPaint.color = config.backgroundColor
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bgPaint)

        if (config.useBlurredFirstPhoto) {
            ImageUtils.decodeSampledBitmap(context, uris.first(), 160)?.let { tiny ->
                val scaled = Bitmap.createScaledBitmap(tiny, 36, (36 * outH / outW).coerceIn(16, 256), true)
                val up = Bitmap.createScaledBitmap(scaled, outW, outH, true)
                canvas.drawBitmap(up, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 150 })
                tiny.recycle(); scaled.recycle(); up.recycle()
                canvas.drawColor(Color.argb(90, 0, 0, 0))
            }
        }

        // 2. Decode per-photo bitmaps at full needed cell resolution (NO 2200px cap!)
        val pad = config.outerPaddingDp * refPxScale
        val halfGap = (config.spacingDp * refPxScale) / 2f
        val cornerPx = config.cornerRadiusDp * refPxScale
        val innerW = (outW - pad * 2f).coerceAtLeast(1f)
        val innerH = (outH - pad * 2f).coerceAtLeast(1f)
        val sortedCells = layout.cells.sortedBy { it.zIndex }

        val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val clipPath = Path()

        for (cell in sortedCells) {
            val uri = uris.getOrNull(cell.photoIndex) ?: continue
            val tx = config.transforms[cell.photoIndex] ?: CollagePhotoTransform()
            val left = pad + cell.left * innerW + if (cell.left > 0.001f) halfGap else 0f
            val top = pad + cell.top * innerH + if (cell.top > 0.001f) halfGap else 0f
            val right = pad + cell.right * innerW - if (cell.right < 0.999f) halfGap else 0f
            val bottom = pad + cell.bottom * innerH - if (cell.bottom < 0.999f) halfGap else 0f
            val rect = RectF(left, top, right, bottom)
            if (rect.width() <= 2f || rect.height() <= 2f) continue

            val neededCellPx = max(rect.width(), rect.height()).roundToInt().coerceAtLeast(512)
            val decodeMax = if (config.quality == CollageExportQuality.ORIGINAL) {
                neededCellPx.coerceAtMost(8192)
            } else {
                neededCellPx.coerceAtMost(4096)
            }
            val bmp = ImageUtils.decodeSampledBitmap(context, uri, decodeMax) ?: continue

            canvas.save()
            if (cell.rotationDeg != 0f) {
                canvas.rotate(cell.rotationDeg, rect.centerX(), rect.centerY())
            }

            clipPath.reset()
            clipPath.addRoundRect(rect, cornerPx, cornerPx, Path.Direction.CW)
            canvas.clipPath(clipPath)

            if (tx.fitInside) canvas.drawColor(Color.argb(110, 20, 20, 28))

            val matrix = Matrix()
            val bw = bmp.width.toFloat()
            val bh = bmp.height.toFloat()
            val quarter = ((tx.rotateQuarter % 4) + 4) % 4
            val effW = if (quarter % 2 == 1) bh else bw
            val effH = if (quarter % 2 == 1) bw else bh

            val baseScale = if (tx.fitInside) {
                min(rect.width() / effW, rect.height() / effH)
            } else {
                max(rect.width() / effW, rect.height() / effH)
            }
            val finalScale = baseScale * tx.zoom.coerceIn(0.6f, 4f)

            matrix.postTranslate(-bw / 2f, -bh / 2f)
            if (tx.flipH) matrix.postScale(-1f, 1f)
            if (quarter != 0) matrix.postRotate(quarter * 90f)
            matrix.postScale(finalScale, finalScale)
            matrix.postTranslate(
                rect.centerX() + tx.panX * rect.width() * 0.45f,
                rect.centerY() + tx.panY * rect.height() * 0.45f
            )

            canvas.drawBitmap(bmp, matrix, imagePaint)
            canvas.restore()
            bmp.recycle()
        }

        // 3. Text layers
        if (config.textLayers.isNotEmpty()) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                setShadowLayer(8f * refPxScale * 0.5f, 0f, 3f * refPxScale * 0.5f, Color.argb(160, 0, 0, 0))
            }
            config.textLayers.forEach { layer ->
                textPaint.color = layer.colorInt
                textPaint.textSize = layer.sizeSp * refPxScale
                canvas.drawText(layer.text, layer.xNorm * outW, layer.yNorm * outH, textPaint)
            }
        }

        result
    }
}
