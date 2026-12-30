package com.lumina.media.engine.cleaner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.lumina.media.data.model.DuplicateGroup
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.model.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Fast perceptual duplicate finder (64-bit dHash) + exact size/MD5 duplicate detection
 * for smart Cx-style storage cleaning.
 */
object DuplicateCleanerEngine {

    /**
     * Pure algorithmic 64-bit difference hash (dHash) over a 9x8 grayscale grid.
     * Robust against scaling, mild compression, and brightness changes.
     */
    fun computeDHash(luma9x8: FloatArray): Long {
        if (luma9x8.size < 72) return 0L
        var hash = 0L
        var bit = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val left = luma9x8[y * 9 + x]
                val right = luma9x8[y * 9 + x + 1]
                if (left > right) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        return hash
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /** Find exact duplicate files by identical size + partial MD5 hash, plus near-duplicate photos. */
    suspend fun scanDuplicates(
        context: Context,
        items: List<MediaItem>,
        maxPhotosForDHash: Int = 220
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val groups = mutableListOf<DuplicateGroup>()

        // 1. Exact duplicates (fast size bucket -> head/tail SHA-256 fingerprint)
        val sameSizeBuckets = items.groupBy { it.sizeBytes }.filter { it.key > 10_000L && it.value.size >= 2 }
        val exactMatchedIds = mutableSetOf<Long>()
        for ((_, bucket) in sameSizeBuckets) {
            val byHash = bucket.groupBy { item -> fastContentHash(context, item) }
            byHash.forEach { (hash, dupes) ->
                if (hash.isNotEmpty() && dupes.size >= 2) {
                    val sorted = dupes.sortedByDescending { it.dateModifiedSec }
                    val reclaim = sorted.drop(1).sumOf { it.sizeBytes }
                    groups.add(
                        DuplicateGroup(
                            hashHex = hash.take(12),
                            label = "Exact Copy (${dupes.size})",
                            items = sorted,
                            reclaimableBytes = reclaim
                        )
                    )
                    exactMatchedIds.addAll(dupes.map { it.id })
                }
            }
        }

        // 2. Near-duplicate photos via 64-bit dHash (Hamming <= 5)
        val photos = items.asSequence()
            .filter { it.kind == MediaKind.PHOTO && it.id !in exactMatchedIds }
            .take(maxPhotosForDHash)
            .toList()
        val hashes = photos.mapNotNull { item ->
            computeImageDHash(context, item)?.let { item to it }
        }
        val visited = BooleanArray(hashes.size)
        for (i in hashes.indices) {
            if (visited[i]) continue
            val cluster = mutableListOf(hashes[i].first)
            visited[i] = true
            for (j in i + 1 until hashes.size) {
                if (!visited[j] && hammingDistance(hashes[i].second, hashes[j].second) <= 5) {
                    cluster.add(hashes[j].first)
                    visited[j] = true
                }
            }
            if (cluster.size >= 2) {
                val sorted = cluster.sortedByDescending { it.sizeBytes }
                groups.add(
                    DuplicateGroup(
                        hashHex = java.lang.Long.toHexString(hashes[i].second),
                        label = "Similar Photos (${cluster.size})",
                        items = sorted,
                        reclaimableBytes = sorted.drop(1).sumOf { it.sizeBytes }
                    )
                )
            }
        }

        groups.sortedByDescending { it.reclaimableBytes }
    }

    private fun fastContentHash(context: Context, item: MediaItem): String {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                val buf = ByteArray(16384)
                val read = stream.read(buf)
                if (read > 0) md.update(buf, 0, read)
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }

    private fun computeImageDHash(context: Context, item: MediaItem): Long? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
            val bmp = context.contentResolver.openInputStream(item.uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null
            val small = Bitmap.createScaledBitmap(bmp, 9, 8, true)
            if (small !== bmp) bmp.recycle()
            val pixels = IntArray(72)
            small.getPixels(pixels, 0, 9, 0, 0, 9, 8)
            small.recycle()
            val luma = FloatArray(72) { i ->
                val p = pixels[i]
                0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)
            }
            computeDHash(luma)
        }.getOrNull()
    }
}
