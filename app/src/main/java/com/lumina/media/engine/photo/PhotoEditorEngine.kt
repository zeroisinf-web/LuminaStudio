package com.lumina.media.engine.photo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.max
import kotlin.math.min

enum class PhotoFilter(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    NOIR("Noir"),
    FILM("Film"),
    MATTE("Matte"),
    GOLDEN("Golden"),
    CINEMA("Cinema"),
    CRISP("Crisp"),
    CYBER("Cyber")
}

data class PhotoAdjustments(
    val brightness: Float = 0f,    // -1f..1f
    val contrast: Float = 0f,      // -1f..1f
    val saturation: Float = 0f,    // -1f..1f
    val warmth: Float = 0f,        // -1f..1f
    val fade: Float = 0f,          // 0f..1f
    val vignette: Float = 0f,      // 0f..1f
    val filter: PhotoFilter = PhotoFilter.ORIGINAL,
    val rotateQuarter: Int = 0,    // 0..3
    val straightenDeg: Float = 0f, // -15..15
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val cropRatio: Float? = null   // null = free/full
)

data class DrawStroke(
    val pointsNorm: List<Pair<Float, Float>>,
    val colorInt: Int,
    val widthNorm: Float = 0.012f
)

data class TextAnnotation(
    val text: String,
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.5f,
    val colorInt: Int = Color.WHITE,
    val sizeSp: Float = 28f
)

object PhotoEditorEngine {

    fun buildColorMatrix(adj: PhotoAdjustments): ColorMatrix {
        val matrix = ColorMatrix()

        // Filter preset first
        val preset = filterMatrix(adj.filter)
        matrix.postConcat(preset)

        // Contrast & Brightness
        val c = (1f + adj.contrast * 0.85f).coerceIn(0.2f, 2.2f)
        val b = adj.brightness * 90f
        val fadeLift = adj.fade * 42f
        val fadeScale = 1f - adj.fade * 0.22f
        val t = (1f - c) * 128f + b + fadeLift
        val cs = c * fadeScale
        matrix.postConcat(
            ColorMatrix(
                floatArrayOf(
                    cs, 0f, 0f, 0f, t,
                    0f, cs, 0f, 0f, t,
                    0f, 0f, cs, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )

        // Saturation
        val sat = (1f + adj.saturation).coerceIn(0f, 2.4f)
        val satMatrix = ColorMatrix().apply { setSaturation(sat) }
        matrix.postConcat(satMatrix)

        // Warmth (red/blue balance)
        if (kotlin.math.abs(adj.warmth) > 0.01f) {
            val w = adj.warmth * 26f
            matrix.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, w,
                        0f, 1f, 0f, 0f, w * 0.2f,
                        0f, 0f, 1f, 0f, -w,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        return matrix
    }

    private fun filterMatrix(filter: PhotoFilter): ColorMatrix = when (filter) {
        PhotoFilter.ORIGINAL -> ColorMatrix()
        PhotoFilter.VIVID -> ColorMatrix().apply {
            setSaturation(1.38f)
            postConcat(contrastOffset(1.08f, 4f))
        }
        PhotoFilter.WARM -> ColorMatrix(
            floatArrayOf(
                1.08f, 0f, 0f, 0f, 10f,
                0f, 1.02f, 0f, 0f, 4f,
                0f, 0f, 0.88f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        PhotoFilter.COOL -> ColorMatrix(
            floatArrayOf(
                0.90f, 0f, 0f, 0f, -6f,
                0f, 1.00f, 0f, 0f, 2f,
                0f, 0f, 1.12f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        PhotoFilter.NOIR -> ColorMatrix().apply {
            setSaturation(0f)
            postConcat(contrastOffset(1.26f, -8f))
        }
        PhotoFilter.FILM -> ColorMatrix(
            floatArrayOf(
                1.04f, 0.06f, 0f, 0f, 8f,
                0.02f, 0.98f, 0.04f, 0f, 6f,
                0f, 0.04f, 0.92f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        PhotoFilter.MATTE -> ColorMatrix(
            floatArrayOf(
                0.88f, 0f, 0f, 0f, 22f,
                0f, 0.88f, 0f, 0f, 20f,
                0f, 0f, 0.86f, 0f, 26f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        PhotoFilter.GOLDEN -> ColorMatrix(
            floatArrayOf(
                1.14f, 0.05f, 0f, 0f, 12f,
                0.03f, 1.04f, 0f, 0f, 4f,
                0f, 0f, 0.78f, 0f, -14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        PhotoFilter.CINEMA -> ColorMatrix(
            floatArrayOf(
                1.10f, -0.02f, 0f, 0f, -4f,
                0f, 1.02f, 0.04f, 0f, 0f,
                -0.02f, 0.08f, 1.12f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        PhotoFilter.CRISP -> ColorMatrix().apply {
            setSaturation(1.12f)
            postConcat(contrastOffset(1.18f, -6f))
        }
        PhotoFilter.CYBER -> ColorMatrix(
            floatArrayOf(
                1.08f, 0f, 0.12f, 0f, 6f,
                0f, 0.94f, 0.10f, 0f, -4f,
                0.10f, 0.12f, 1.24f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    private fun contrastOffset(scale: Float, offset: Float): ColorMatrix {
        val t = (1f - scale) * 128f + offset
        return ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, t,
                0f, scale, 0f, 0f, t,
                0f, 0f, scale, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    fun renderEditedBitmap(
        source: Bitmap,
        adjustments: PhotoAdjustments,
        strokes: List<DrawStroke> = emptyList(),
        annotations: List<TextAnnotation> = emptyList()
    ): Bitmap {
        // 1. Rotate & Flip
        val transform = Matrix()
        val quarter = ((adjustments.rotateQuarter % 4) + 4) % 4
        val totalAngle = quarter * 90f + adjustments.straightenDeg
        transform.postScale(if (adjustments.flipH) -1f else 1f, if (adjustments.flipV) -1f else 1f)
        if (totalAngle != 0f) transform.postRotate(totalAngle)
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, transform, true)

        // 2. Center crop to requested aspect ratio if set
        val cropped = if (adjustments.cropRatio != null && adjustments.cropRatio > 0f) {
            val targetR = adjustments.cropRatio
            val curR = rotated.width.toFloat() / rotated.height.toFloat()
            val rect = if (curR > targetR) {
                val newW = (rotated.height * targetR).toInt().coerceIn(1, rotated.width)
                val x = (rotated.width - newW) / 2
                RectF(x.toFloat(), 0f, (x + newW).toFloat(), rotated.height.toFloat())
            } else {
                val newH = (rotated.width / targetR).toInt().coerceIn(1, rotated.height)
                val y = (rotated.height - newH) / 2
                RectF(0f, y.toFloat(), rotated.width.toFloat(), (y + newH).toFloat())
            }
            val c = Bitmap.createBitmap(
                rotated,
                rect.left.toInt(),
                rect.top.toInt(),
                rect.width().toInt().coerceAtLeast(1),
                rect.height().toInt().coerceAtLeast(1)
            )
            if (c !== rotated && rotated !== source) rotated.recycle()
            c
        } else rotated

        // 3. Apply ColorMatrix
        val out = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(adjustments))
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)
        if (cropped !== source) cropped.recycle()

        // 4. Vignette
        if (adjustments.vignette > 0.02f) {
            val radius = max(out.width, out.height) * 0.72f
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    out.width / 2f,
                    out.height / 2f,
                    radius,
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb((adjustments.vignette * 195).toInt(), 0, 0, 0)),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), vigPaint)
        }

        // 5. Draw strokes
        val baseDim = min(out.width, out.height).toFloat()
        strokes.forEach { stroke ->
            if (stroke.pointsNorm.size < 2) return@forEach
            val path = Path()
            stroke.pointsNorm.forEachIndexed { idx, (px, py) ->
                val x = px * out.width
                val y = py * out.height
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stroke.colorInt
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = (stroke.widthNorm * baseDim).coerceAtLeast(3f)
            }
            canvas.drawPath(path, sp)
        }

        // 6. Text annotations
        val scaleFactor = out.width / 360f
        annotations.forEach { a ->
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = a.colorInt
                textSize = a.sizeSp * scaleFactor
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                setShadowLayer(6f * scaleFactor * 0.5f, 0f, 2f * scaleFactor * 0.5f, Color.argb(150, 0, 0, 0))
            }
            canvas.drawText(a.text, a.xNorm * out.width, a.yNorm * out.height, tp)
        }

        return out
    }
}
