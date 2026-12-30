package com.lumina.media.data.repo

import android.content.Context
import android.webkit.MimeTypeMap
import com.lumina.media.data.model.TrashEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class TrashRepository(private val context: Context) {

    private val trashDir: File
        get() = File(context.filesDir, "recycle_bin").apply { mkdirs() }

    private val metaFile: File
        get() = File(trashDir, "index.json")

    suspend fun listTrash(): List<TrashEntry> = withContext(Dispatchers.IO) {
        if (!metaFile.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(metaFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val trashPath = o.getString("trashPath")
                    if (File(trashPath).exists()) {
                        add(
                            TrashEntry(
                                id = o.getString("id"),
                                originalPath = o.getString("originalPath"),
                                trashPath = trashPath,
                                displayName = o.getString("displayName"),
                                sizeBytes = o.getLong("sizeBytes"),
                                deletedAtMs = o.getLong("deletedAtMs"),
                                mimeType = o.optString("mimeType", "application/octet-stream")
                            )
                        )
                    }
                }
            }.sortedByDescending { it.deletedAtMs }
        }.getOrDefault(emptyList())
    }

    suspend fun moveToTrash(sourcePath: String): Boolean = withContext(Dispatchers.IO) {
        val src = File(sourcePath)
        if (!src.exists() || !src.isFile) return@withContext false
        val id = UUID.randomUUID().toString()
        val dst = File(trashDir, "${id}_${src.name}")
        val ok = src.renameTo(dst) || runCatching {
            src.copyTo(dst, overwrite = true)
            src.delete()
        }.getOrDefault(false)
        if (!ok) return@withContext false

        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(src.extension.lowercase())
            ?: "application/octet-stream"
        val current = listTrash().toMutableList()
        current.add(
            TrashEntry(
                id = id,
                originalPath = sourcePath,
                trashPath = dst.absolutePath,
                displayName = src.name,
                sizeBytes = dst.length(),
                deletedAtMs = System.currentTimeMillis(),
                mimeType = mime
            )
        )
        saveIndex(current)
        true
    }

    suspend fun restore(entry: TrashEntry): Boolean = withContext(Dispatchers.IO) {
        val trashFile = File(entry.trashPath)
        if (!trashFile.exists()) return@withContext false
        val orig = File(entry.originalPath)
        orig.parentFile?.mkdirs()
        val ok = trashFile.renameTo(orig) || runCatching {
            trashFile.copyTo(orig, overwrite = true)
            trashFile.delete()
        }.getOrDefault(false)
        if (ok) {
            saveIndex(listTrash().filterNot { it.id == entry.id })
        }
        ok
    }

    suspend fun deleteForever(entry: TrashEntry): Boolean = withContext(Dispatchers.IO) {
        File(entry.trashPath).delete()
        saveIndex(listTrash().filterNot { it.id == entry.id })
        true
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val items = listTrash()
        items.forEach { File(it.trashPath).delete() }
        saveIndex(emptyList())
        items.size
    }

    private fun saveIndex(entries: List<TrashEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("originalPath", e.originalPath)
                    put("trashPath", e.trashPath)
                    put("displayName", e.displayName)
                    put("sizeBytes", e.sizeBytes)
                    put("deletedAtMs", e.deletedAtMs)
                    put("mimeType", e.mimeType)
                }
            )
        }
        metaFile.writeText(arr.toString())
    }
}
