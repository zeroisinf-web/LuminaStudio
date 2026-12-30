package com.lumina.media.core.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream

enum class ExportSaveMode(val label: String) {
    COPY_NEAR_ORIGINAL("Save as Copy"),
    OVERWRITE_ORIGINAL("Overwrite Original")
}

enum class OverwriteResult {
    SUCCESS,
    NEEDS_WRITE_PERMISSION,
    FAILED
}

data class SourceLocationInfo(
    val displayName: String,
    val folderLabel: String,
    val relativePath: String?,
    val absoluteFile: File?
) {
    val canDirectOverwrite: Boolean
        get() = absoluteFile != null && absoluteFile.exists() && absoluteFile.canWrite() && absoluteFile.parentFile?.canWrite() == true
}

object MediaSaver {

    /**
     * Resolve the exact folder & filename of [uri] so "Save as Copy" lands RIGHT next to the original
     * clip/photo (e.g., `DCIM/Camera/`, `Movies/Reels/`, `Download/`, `Music/Recordings/`).
     */
    fun resolveSourceLocation(context: Context, uri: Uri, fallbackMime: String = "*/*"): SourceLocationInfo {
        val rootPath = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
        val defaultDir = when {
            fallbackMime.startsWith("video/") -> "${Environment.DIRECTORY_MOVIES}/YouExplore"
            fallbackMime.startsWith("audio/") -> "${Environment.DIRECTORY_MUSIC}/YouExplore"
            fallbackMime.startsWith("image/") -> "${Environment.DIRECTORY_PICTURES}/YouExplore"
            else -> "${Environment.DIRECTORY_DOWNLOADS}/YouExplore"
        }

        if (uri.scheme == "file" && uri.path != null) {
            val f = File(uri.path!!)
            val rel = f.parentFile?.absolutePath?.removePrefix(rootPath)?.trim('/')
            return SourceLocationInfo(
                displayName = f.name,
                folderLabel = rel?.ifEmpty { "Main Storage" } ?: defaultDir,
                relativePath = if (!rel.isNullOrEmpty()) "$rel/" else null,
                absoluteFile = f
            )
        }

        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "media"
        var relPath: String? = null
        var dataPath: String? = null

        runCatching {
            val cols = buildList {
                add(MediaStore.MediaColumns.DISPLAY_NAME)
                add(MediaStore.MediaColumns.DATA)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(MediaStore.MediaColumns.RELATIVE_PATH)
            }.toTypedArray()
            context.contentResolver.query(uri, cols, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val dIdx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                    val rIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1
                    if (nIdx >= 0) c.getString(nIdx)?.let { if (it.isNotBlank()) name = it }
                    if (dIdx >= 0) c.getString(dIdx)?.let { if (it.isNotBlank()) dataPath = it }
                    if (rIdx >= 0) c.getString(rIdx)?.let { if (it.isNotBlank()) relPath = it }
                }
            }
        }

        val absFile = dataPath?.let { File(it) }
        val derivedRel = relPath?.trim('/')?.ifEmpty { null }
            ?: absFile?.parentFile?.absolutePath?.removePrefix(rootPath)?.trim('/')?.ifEmpty { null }
        val label = derivedRel ?: defaultDir

        return SourceLocationInfo(
            displayName = name,
            folderLabel = label,
            relativePath = derivedRel?.let { "$it/" },
            absoluteFile = absFile
        )
    }

    /** Generate a clean unique filename right next to the original (e.g. `VID_123_edit.mp4`). */
    fun buildCopyName(originalDisplayName: String, ext: String, suffix: String = "_edit"): String {
        val base = originalDisplayName.substringBeforeLast('.', originalDisplayName)
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .ifBlank { "YouExplore" }
        val cleanExt = ext.trimStart('.').ifBlank { "mp4" }
        return "$base$suffix.$cleanExt"
    }

    /**
     * Save [sourceFile] as a COPY right inside the original file's folder (or safe YouExplore fallback).
     */
    suspend fun saveFileNearOriginal(
        context: Context,
        sourceFile: File,
        originalUri: Uri,
        mimeType: String,
        outputExt: String,
        suffix: String = "_edit"
    ): Uri? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return@withContext null
        val loc = resolveSourceLocation(context, originalUri, mimeType)
        val fileName = buildCopyName(loc.displayName, outputExt, suffix)

        // Direct sibling file write if parent directory is writable (works everywhere including Downloads/Telegram!)
        val parentDir = loc.absoluteFile?.parentFile
        if (parentDir != null && parentDir.exists() && parentDir.canWrite()) {
            val dest = uniqueSiblingFile(parentDir, fileName)
            val copied = runCatching {
                sourceFile.copyTo(dest, overwrite = false)
                true
            }.getOrDefault(false)
            if (copied && dest.length() > 0L) {
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mimeType), null)
                return@withContext Uri.fromFile(dest)
            }
        }

        // Scoped Storage MediaStore insert using exact RELATIVE_PATH of original file!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val isVideo = mimeType.startsWith("video/")
            val isAudio = mimeType.startsWith("audio/")
            val isImage = mimeType.startsWith("image/")
            val (collection, allowedRoots, fallbackRel) = when {
                isVideo -> Triple(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, setOf("DCIM", "Movies", "Download"), "${Environment.DIRECTORY_MOVIES}/YouExplore/")
                isAudio -> Triple(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, setOf("Music", "Recordings", "Podcasts", "Download", "Alarms", "Notifications", "Ringtones"), "${Environment.DIRECTORY_MUSIC}/YouExplore/")
                isImage -> Triple(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, setOf("DCIM", "Pictures", "Download"), "${Environment.DIRECTORY_PICTURES}/YouExplore/")
                else -> Triple(MediaStore.Downloads.EXTERNAL_CONTENT_URI, setOf("Download", "Documents"), "${Environment.DIRECTORY_DOWNLOADS}/YouExplore/")
            }
            val topDir = loc.relativePath?.substringBefore('/')?.trim()
            val targetRel = if (topDir != null && allowedRoots.any { it.equals(topDir, ignoreCase = true) }) {
                loc.relativePath
            } else fallbackRel

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, targetRel)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val inserted = runCatching { resolver.insert(collection, values) }.getOrNull()
            if (inserted != null) {
                val ok = runCatching {
                    resolver.openOutputStream(inserted)?.use { out ->
                        FileInputStream(sourceFile).use { input -> input.copyTo(out, 64 * 1024) }
                    }
                    true
                }.getOrDefault(false)
                if (ok) {
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(inserted, values, null, null)
                    return@withContext inserted
                } else {
                    runCatching { resolver.delete(inserted, null, null) }
                }
            }
        }

        // Final guaranteed fallback
        saveFileToMediaStore(context, sourceFile, fileName, mimeType, subFolder = "YouExplore")
    }

    /**
     * Save [bitmap] as a COPY right beside [originalUri] (or Pictures/YouExplore fallback).
     */
    suspend fun saveBitmapNearOriginal(
        context: Context,
        bitmap: Bitmap,
        originalUri: Uri,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
        quality: Int = 96,
        suffix: String = "_edit"
    ): Uri? = withContext(Dispatchers.IO) {
        val ext = when (format) {
            Bitmap.CompressFormat.PNG -> "png"
            Bitmap.CompressFormat.WEBP_LOSSY, Bitmap.CompressFormat.WEBP_LOSSLESS -> "webp"
            else -> "jpg"
        }
        val mime = when (ext) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
        val tmp = File(context.cacheDir, "tmp_bmp_${System.nanoTime()}.$ext")
        return@withContext try {
            tmp.outputStream().use { out -> bitmap.compress(format, quality, out) }
            saveFileNearOriginal(context, tmp, originalUri, mime, ext, suffix)
        } finally {
            tmp.delete()
        }
    }

    /**
     * Safely overwrite [originalUri] in place with [newContentFile].
     * Uses atomic temp+rename when directly writable; otherwise writes via ContentResolver `"wt"`
     * and returns [OverwriteResult.NEEDS_WRITE_PERMISSION] if Android 10–15 requires user approval.
     */
    suspend fun overwriteOriginal(
        context: Context,
        originalUri: Uri,
        newContentFile: File,
        mimeType: String
    ): OverwriteResult = withContext(Dispatchers.IO) {
        if (!newContentFile.exists() || newContentFile.length() == 0L) return@withContext OverwriteResult.FAILED
        val loc = resolveSourceLocation(context, originalUri, mimeType)

        // Path A: atomic direct file swap (never corrupts original on crash/error)
        val abs = loc.absoluteFile
        if (abs != null && abs.exists() && abs.canWrite() && abs.parentFile?.canWrite() == true) {
            val tmp = File(abs.parentFile, ".youexplore_overwrite_${System.nanoTime()}")
            val ok = runCatching {
                newContentFile.copyTo(tmp, overwrite = true)
                if (tmp.length() > 0L) {
                    if (!tmp.renameTo(abs)) {
                        tmp.copyTo(abs, overwrite = true)
                        tmp.delete()
                    }
                    MediaScannerConnection.scanFile(context, arrayOf(abs.absolutePath), arrayOf(mimeType), null)
                    true
                } else {
                    tmp.delete()
                    false
                }
            }.getOrDefault(false)
            if (ok) return@withContext OverwriteResult.SUCCESS
        }

        // Path B: Scoped-Storage ContentResolver truncate-write
        return@withContext try {
            context.contentResolver.openOutputStream(originalUri, "wt")?.use { out ->
                FileInputStream(newContentFile).use { input -> input.copyTo(out, 64 * 1024) }
            } ?: return@withContext OverwriteResult.FAILED
            if (abs != null) {
                MediaScannerConnection.scanFile(context, arrayOf(abs.absolutePath), arrayOf(mimeType), null)
            }
            OverwriteResult.SUCCESS
        } catch (_: SecurityException) {
            OverwriteResult.NEEDS_WRITE_PERMISSION
        } catch (_: Throwable) {
            OverwriteResult.FAILED
        }
    }

    suspend fun overwriteOriginalBitmap(
        context: Context,
        originalUri: Uri,
        bitmap: Bitmap,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
        quality: Int = 96
    ): OverwriteResult = withContext(Dispatchers.IO) {
        val ext = when (format) {
            Bitmap.CompressFormat.PNG -> "png"
            Bitmap.CompressFormat.WEBP_LOSSY, Bitmap.CompressFormat.WEBP_LOSSLESS -> "webp"
            else -> "jpg"
        }
        val mime = when (ext) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
        val tmp = File(context.cacheDir, "tmp_ow_${System.nanoTime()}.$ext")
        return@withContext try {
            tmp.outputStream().use { out -> bitmap.compress(format, quality, out) }
            overwriteOriginal(context, originalUri, tmp, mime)
        } finally {
            tmp.delete()
        }
    }

    private fun uniqueSiblingFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.')) ".${name.substringAfterLast('.')}" else ""
        var i = 2
        while (candidate.exists()) {
            candidate = File(dir, "${base}_$i$ext")
            i++
        }
        return candidate
    }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
        subFolder: String = "YouExplore",
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
        quality: Int = 95
    ): Uri? = withContext(Dispatchers.IO) {
        val ext = when (format) {
            Bitmap.CompressFormat.PNG -> "png"
            Bitmap.CompressFormat.WEBP_LOSSY, Bitmap.CompressFormat.WEBP_LOSSLESS -> "webp"
            else -> "jpg"
        }
        val mime = when (ext) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
        val finalName = if (displayName.endsWith(".$ext", true)) displayName else "$displayName.$ext"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, finalName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$subFolder")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(format, quality, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (_: Throwable) {
                resolver.delete(uri, null, null)
                null
            }
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), subFolder)
            dir.mkdirs()
            val file = File(dir, finalName)
            file.outputStream().use { out -> bitmap.compress(format, quality, out) }
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime), null)
            Uri.fromFile(file)
        }
    }

    suspend fun saveFileToMediaStore(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
        subFolder: String = "YouExplore"
    ): Uri? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return@withContext null
        val isVideo = mimeType.startsWith("video/")
        val isAudio = mimeType.startsWith("audio/")
        val isImage = mimeType.startsWith("image/")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val (collection, baseDir) = when {
                isVideo -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to Environment.DIRECTORY_MOVIES
                isAudio -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to Environment.DIRECTORY_MUSIC
                isImage -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to Environment.DIRECTORY_PICTURES
                else -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to Environment.DIRECTORY_DOWNLOADS
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$baseDir/$subFolder")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(collection, values) ?: return@withContext null
            try {
                resolver.openOutputStream(uri)?.use { out: OutputStream ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, 64 * 1024)
                    }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (_: Throwable) {
                resolver.delete(uri, null, null)
                null
            }
        } else {
            val baseDir = when {
                isVideo -> Environment.DIRECTORY_MOVIES
                isAudio -> Environment.DIRECTORY_MUSIC
                isImage -> Environment.DIRECTORY_PICTURES
                else -> Environment.DIRECTORY_DOWNLOADS
            }
            val dir = File(Environment.getExternalStoragePublicDirectory(baseDir), subFolder)
            dir.mkdirs()
            val dest = File(dir, displayName)
            sourceFile.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mimeType), null)
            Uri.fromFile(dest)
        }
    }

    fun shareUri(context: Context, uri: Uri, mimeType: String = "*/*") {
        val shareableUri = if (uri.scheme == "file" && uri.path != null) {
            runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(uri.path!!))
            }.getOrDefault(uri)
        } else uri

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, shareableUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }

    fun shareMultiple(context: Context, uris: List<Uri>, mimeType: String = "*/*") {
        if (uris.isEmpty()) return
        if (uris.size == 1) {
            shareUri(context, uris.first(), mimeType)
            return
        }
        val list = ArrayList(uris)
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, list)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${uris.size} items"))
    }
}
