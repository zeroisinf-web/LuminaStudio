package com.lumina.media.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable

enum class MediaKind {
    PHOTO,
    VIDEO,
    AUDIO
}

@Immutable
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val path: String,
    val displayName: String,
    val bucketName: String,
    val mimeType: String,
    val kind: MediaKind,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val artist: String = "",
    val album: String = "",
    val albumArtUri: Uri? = null,
    val orientation: Int = 0
) {
    val effectiveWidth: Int
        get() = if (orientation == 90 || orientation == 270) height else width

    val effectiveHeight: Int
        get() = if (orientation == 90 || orientation == 270) width else height

    val aspectRatio: Float
        get() {
            val w = effectiveWidth
            val h = effectiveHeight
            return if (w > 0 && h > 0) (w.toFloat() / h.toFloat()).coerceIn(0.25f, 4.0f) else 1f
        }
}

@Immutable
data class AlbumBucket(
    val name: String,
    val path: String,
    val coverUri: Uri,
    val count: Int,
    val totalBytes: Long,
    val kind: MediaKind? = null
)

@Immutable
data class StorageBreakdown(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val imagesBytes: Long,
    val imagesCount: Int,
    val videosBytes: Long,
    val videosCount: Int,
    val audioBytes: Long,
    val audioCount: Int,
    val docsBytes: Long,
    val apkBytes: Long
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class FileEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val childCount: Int = 0,
    val mimeType: String = "",
    val extension: String = ""
)

@Immutable
data class TrashEntry(
    val id: String,
    val originalPath: String,
    val trashPath: String,
    val displayName: String,
    val sizeBytes: Long,
    val deletedAtMs: Long,
    val mimeType: String
)

@Immutable
data class TimelineSegment(
    val id: String,
    val startMs: Long,
    val endMs: Long,
    val keep: Boolean = true,
    val speed: Float = 1f,
    val reverse: Boolean = false,
    val muted: Boolean = false,
    val volume: Float = 1f
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
    val outputDurationMs: Long
        get() = (durationMs.toFloat() / speed.coerceIn(0.25f, 4f)).toLong().coerceAtLeast(1L)
}

@Immutable
data class DuplicateGroup(
    val hashHex: String,
    val label: String,
    val items: List<MediaItem>,
    val reclaimableBytes: Long
)

@Immutable
data class ExportJob(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val progress: Float = 0f,
    val isIndeterminate: Boolean = false,
    val status: ExportStatus = ExportStatus.RUNNING,
    val outputPath: String? = null,
    val outputUri: Uri? = null,
    val errorMessage: String? = null
)

enum class ExportStatus {
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class SortOrder(val label: String) {
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    NAME_ASC("Name A–Z"),
    SIZE_DESC("Largest"),
    DURATION_DESC("Longest")
}
