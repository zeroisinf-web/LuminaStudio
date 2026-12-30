package com.lumina.media.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

object ImageUtils {

    suspend fun decodeSampledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1600
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            val largest = max(bounds.outWidth, bounds.outHeight)
            while (largest / sample > maxDimension * 1.6f) {
                sample *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null

            val rotation = readExifRotation(context, uri)
            val oriented = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                if (rotated !== raw) raw.recycle()
                rotated
            } else raw

            val scale = maxDimension.toFloat() / max(oriented.width, oriented.height).toFloat()
            if (scale < 1f) {
                val scaled = Bitmap.createScaledBitmap(
                    oriented,
                    (oriented.width * scale).toInt().coerceAtLeast(1),
                    (oriented.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== oriented) oriented.recycle()
                scaled
            } else oriented
        }.getOrNull()
    }

    suspend fun readDimensions(context: Context, uri: Uri): Pair<Int, Int> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching 1080 to 1080
            val rot = readExifRotation(context, uri)
            if (rot == 90 || rot == 270) bounds.outHeight to bounds.outWidth
            else bounds.outWidth to bounds.outHeight
        }.getOrDefault(1080 to 1080)
    }

    suspend fun readAspectRatio(context: Context, uri: Uri): Float = withContext(Dispatchers.IO) {
        val (w, h) = readDimensions(context, uri)
        if (w <= 0 || h <= 0) 1f else (w.toFloat() / h.toFloat()).coerceIn(0.05f, 20.0f)
    }

    fun readExifRotation(context: Context, uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
    }

    fun readExifSummary(context: Context, uri: Uri): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                exif.getAttribute(ExifInterface.TAG_MAKE)?.let { make ->
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL).orEmpty()
                    list.add("Device" to "$make $model".trim())
                }
                exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { f ->
                    val exp = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)
                    val iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                    val focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
                    val parts = buildList {
                        add("f/$f")
                        if (!exp.isNullOrBlank()) add("${exp}s")
                        if (!iso.isNullOrBlank()) add("ISO $iso")
                        if (!focal.isNullOrBlank()) add("${focal.substringBefore('/')}mm")
                    }
                    list.add("Exposure" to parts.joinToString(" · "))
                }
                exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.let {
                    list.add("Captured" to it)
                }
                val latLong = FloatArray(2)
                if (exif.getLatLong(latLong)) {
                    list.add("Location" to String.format("%.4f, %.4f", latLong[0], latLong[1]))
                }
            }
        }
        return list
    }

    /** Extract a harmonious dark palette color from a bitmap for adaptive collage backgrounds. */
    fun extractDominantPalette(bitmap: Bitmap): List<Int> {
        val small = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        val counts = mutableMapOf<Int, Int>()
        for (y in 0 until small.height) {
            for (x in 0 until small.width) {
                val p = small.getPixel(x, y)
                val r = (android.graphics.Color.red(p) / 24) * 24
                val g = (android.graphics.Color.green(p) / 24) * 24
                val b = (android.graphics.Color.blue(p) / 24) * 24
                val key = android.graphics.Color.rgb(r, g, b)
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        if (small !== bitmap) small.recycle()
        return counts.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key }
    }
}
