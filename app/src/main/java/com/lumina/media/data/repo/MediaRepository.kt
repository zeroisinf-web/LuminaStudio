package com.lumina.media.data.repo

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import com.lumina.media.data.model.AlbumBucket
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.model.MediaKind
import com.lumina.media.data.model.StorageBreakdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaRepository(private val context: Context) {

    suspend fun loadPhotosAndVideos(): List<MediaItem> = withContext(Dispatchers.IO) {
        val photos = queryVisual(
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            kind = MediaKind.PHOTO
        )
        val videos = queryVisual(
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            kind = MediaKind.VIDEO
        )
        (photos + videos).sortedByDescending { it.dateModifiedSec }
    }

    suspend fun loadPhotos(): List<MediaItem> = withContext(Dispatchers.IO) {
        queryVisual(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, MediaKind.PHOTO)
            .sortedByDescending { it.dateModifiedSec }
    }

    suspend fun loadVideos(): List<MediaItem> = withContext(Dispatchers.IO) {
        queryVisual(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, MediaKind.VIDEO)
            .sortedByDescending { it.dateModifiedSec }
    }

    suspend fun loadAudio(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.SIZE} > 0",
                null,
                "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val mimeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val addedIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val modIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val durIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val artistIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val dataIdx = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                val bucketIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else -1

                while (c.moveToNext()) {
                    val id = c.getLong(idIdx)
                    val path = if (dataIdx >= 0) c.getString(dataIdx).orEmpty() else ""
                    val albumId = c.getLong(albumIdIdx)
                    val artUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        )
                    } else null
                    val bucket = if (bucketIdx >= 0) c.getString(bucketIdx).orEmpty() else ""
                    val artist = c.getString(artistIdx).orEmpty()
                        .let { if (it.isBlank() || it == "<unknown>") "Unknown Artist" else it }
                    val album = c.getString(albumIdx).orEmpty()
                        .let { if (it.isBlank() || it == "<unknown>") "Unknown Album" else it }

                    items.add(
                        MediaItem(
                            id = id,
                            uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                            path = path,
                            displayName = c.getString(nameIdx) ?: "Audio_$id",
                            bucketName = bucket.ifBlank { path.substringBeforeLast('/').substringAfterLast('/').ifBlank { "Music" } },
                            mimeType = c.getString(mimeIdx) ?: "audio/*",
                            kind = MediaKind.AUDIO,
                            sizeBytes = c.getLong(sizeIdx),
                            dateAddedSec = c.getLong(addedIdx),
                            dateModifiedSec = c.getLong(modIdx),
                            durationMs = c.getLong(durIdx),
                            artist = artist,
                            album = album,
                            albumArtUri = artUri
                        )
                    )
                }
            }
        }
        items
    }

    private fun queryVisual(collection: Uri, kind: MediaKind): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        val isVideo = kind == MediaKind.VIDEO
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_ADDED)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.WIDTH)
            add(MediaStore.MediaColumns.HEIGHT)
            add(MediaStore.MediaColumns.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                add(MediaStore.MediaColumns.ORIENTATION)
            } else if (!isVideo) {
                add(MediaStore.Images.Media.ORIENTATION)
            }
            if (isVideo) {
                add(MediaStore.Video.Media.DURATION)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.MediaColumns.SIZE} > 0",
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val sizeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val addedIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val modIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val wIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
                val hIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
                val dataIdx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                val bucketIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                } else -1
                val orientIdx = c.getColumnIndex(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.MediaColumns.ORIENTATION
                    else MediaStore.Images.Media.ORIENTATION
                )
                val durIdx = if (isVideo) c.getColumnIndex(MediaStore.Video.Media.DURATION) else -1

                while (c.moveToNext()) {
                    val id = c.getLong(idIdx)
                    val path = if (dataIdx >= 0) c.getString(dataIdx).orEmpty() else ""
                    val rawBucket = if (bucketIdx >= 0) c.getString(bucketIdx).orEmpty() else ""
                    val bucket = rawBucket.ifBlank {
                        path.substringBeforeLast('/').substringAfterLast('/').ifBlank { "Gallery" }
                    }
                    items.add(
                        MediaItem(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id),
                            path = path,
                            displayName = c.getString(nameIdx) ?: "Media_$id",
                            bucketName = bucket,
                            mimeType = c.getString(mimeIdx) ?: if (isVideo) "video/*" else "image/*",
                            kind = kind,
                            sizeBytes = c.getLong(sizeIdx),
                            dateAddedSec = c.getLong(addedIdx),
                            dateModifiedSec = c.getLong(modIdx),
                            width = c.getInt(wIdx),
                            height = c.getInt(hIdx),
                            durationMs = if (durIdx >= 0) c.getLong(durIdx) else 0L,
                            orientation = if (orientIdx >= 0) c.getInt(orientIdx) else 0
                        )
                    )
                }
            }
        }
        return items
    }

    fun groupAlbums(items: List<MediaItem>): List<AlbumBucket> {
        return items.groupBy { it.bucketName }
            .map { (name, list) ->
                val sorted = list.sortedByDescending { it.dateModifiedSec }
                val first = sorted.first()
                AlbumBucket(
                    name = name,
                    path = first.path.substringBeforeLast('/', ""),
                    coverUri = first.uri,
                    count = list.size,
                    totalBytes = list.sumOf { it.sizeBytes },
                    kind = if (list.all { it.kind == MediaKind.VIDEO }) MediaKind.VIDEO
                    else if (list.all { it.kind == MediaKind.AUDIO }) MediaKind.AUDIO
                    else MediaKind.PHOTO
                )
            }
            .sortedByDescending { it.count }
    }

    suspend fun computeStorageBreakdown(
        visual: List<MediaItem>,
        audio: List<MediaItem>
    ): StorageBreakdown = withContext(Dispatchers.IO) {
        val stat = runCatching {
            StatFs(Environment.getExternalStorageDirectory().absolutePath)
        }.getOrNull()
        val total = stat?.totalBytes ?: 128_000_000_000L
        val free = stat?.availableBytes ?: 40_000_000_000L
        val used = (total - free).coerceAtLeast(0L)

        val photos = visual.filter { it.kind == MediaKind.PHOTO }
        val videos = visual.filter { it.kind == MediaKind.VIDEO }

        val (docsBytes, apkBytes) = queryFileBucketSizes()

        StorageBreakdown(
            totalBytes = total,
            usedBytes = used,
            freeBytes = free,
            imagesBytes = photos.sumOf { it.sizeBytes },
            imagesCount = photos.size,
            videosBytes = videos.sumOf { it.sizeBytes },
            videosCount = videos.size,
            audioBytes = audio.sumOf { it.sizeBytes },
            audioCount = audio.size,
            docsBytes = docsBytes,
            apkBytes = apkBytes
        )
    }

    private fun queryFileBucketSizes(): Pair<Long, Long> {
        var docs = 0L
        var apks = 0L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.contentResolver.query(
                    MediaStore.Files.getContentUri("external"),
                    arrayOf(MediaStore.Files.FileColumns.DISPLAY_NAME, MediaStore.Files.FileColumns.SIZE),
                    "${MediaStore.Files.FileColumns.SIZE} > 0",
                    null,
                    null
                )?.use { c ->
                    val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    while (c.moveToNext()) {
                        val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty().lowercase() else ""
                        val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                        when {
                            name.endsWith(".apk") -> apks += size
                            name.endsWith(".pdf") || name.endsWith(".doc") || name.endsWith(".docx") ||
                                name.endsWith(".xls") || name.endsWith(".xlsx") || name.endsWith(".ppt") ||
                                name.endsWith(".txt") || name.endsWith(".zip") -> docs += size
                        }
                    }
                }
            }
        }
        return docs to apks
    }

    suspend fun deleteMediaItem(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val rows = context.contentResolver.delete(item.uri, null, null)
            rows > 0
        }.getOrDefault(false)
    }

    suspend fun findByUri(uri: Uri): MediaItem? = withContext(Dispatchers.IO) {
        val type = context.contentResolver.getType(uri).orEmpty()
        val kind = when {
            type.startsWith("video/") -> MediaKind.VIDEO
            type.startsWith("audio/") -> MediaKind.AUDIO
            else -> MediaKind.PHOTO
        }
        var name = uri.lastPathSegment ?: "media"
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE),
                null, null, null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val s = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    if (n >= 0) name = c.getString(n) ?: name
                    if (s >= 0) size = c.getLong(s)
                }
            }
        }
        MediaItem(
            id = uri.hashCode().toLong(),
            uri = uri,
            path = "",
            displayName = name,
            bucketName = "Imported",
            mimeType = type.ifBlank {
                when (kind) {
                    MediaKind.VIDEO -> "video/*"
                    MediaKind.AUDIO -> "audio/*"
                    MediaKind.PHOTO -> "image/*"
                }
            },
            kind = kind,
            sizeBytes = size,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            dateModifiedSec = System.currentTimeMillis() / 1000L
        )
    }
}
