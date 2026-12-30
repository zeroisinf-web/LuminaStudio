package com.lumina.media.data.repo

import android.os.Environment
import android.webkit.MimeTypeMap
import com.lumina.media.data.model.FileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileExplorerRepository {

    val rootDir: File
        get() = Environment.getExternalStorageDirectory()

    suspend fun listDirectory(path: String, showHidden: Boolean = false): List<FileEntry> =
        withContext(Dispatchers.IO) {
            val dir = File(path)
            if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
            val files = dir.listFiles() ?: return@withContext emptyList()
            files.asSequence()
                .filter { showHidden || !it.name.startsWith(".") }
                .map { f ->
                    val ext = f.extension.lowercase()
                    FileEntry(
                        path = f.absolutePath,
                        name = f.name,
                        isDirectory = f.isDirectory,
                        sizeBytes = if (f.isFile) f.length() else 0L,
                        lastModifiedMs = f.lastModified(),
                        childCount = if (f.isDirectory) f.list()?.size ?: 0 else 0,
                        mimeType = if (f.isFile) {
                            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
                        } else "",
                        extension = ext
                    )
                }
                .sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
                .toList()
        }

    suspend fun createFolder(parentPath: String, name: String): Boolean = withContext(Dispatchers.IO) {
        val clean = name.trim().replace("/", "")
        if (clean.isEmpty()) return@withContext false
        val target = File(parentPath, clean)
        !target.exists() && target.mkdirs()
    }

    suspend fun rename(path: String, newName: String): Boolean = withContext(Dispatchers.IO) {
        val clean = newName.trim().replace("/", "")
        if (clean.isEmpty()) return@withContext false
        val src = File(path)
        if (!src.exists()) return@withContext false
        val dst = File(src.parentFile ?: return@withContext false, clean)
        if (dst.exists()) return@withContext false
        src.renameTo(dst)
    }

    /** Two-phase safe batch rename (handles cycles like A->B, B->A cleanly!). */
    suspend fun renameBatch(pathToNewName: List<Pair<String, String>>): Int = withContext(Dispatchers.IO) {
        val staged = mutableListOf<Triple<File, File, File>>() // (orig, temp, final)
        for ((idx, pair) in pathToNewName.withIndex()) {
            val (path, newName) = pair
            val clean = newName.trim().replace("/", "")
            if (clean.isEmpty()) continue
            val src = File(path)
            if (!src.exists() || src.name == clean) continue
            val parent = src.parentFile ?: continue
            val dst = File(parent, clean)
            val tmp = File(parent, ".youexplore_ren_${System.nanoTime()}_$idx")
            if (src.renameTo(tmp)) {
                staged.add(Triple(src, tmp, dst))
            }
        }
        var renamed = 0
        for ((orig, tmp, dst) in staged) {
            val target = if (dst.exists()) uniqueDest(dst.parentFile ?: continue, dst.name) else dst
            if (tmp.renameTo(target)) {
                renamed++
            } else {
                tmp.renameTo(orig) // rollback cleanly on failure
            }
        }
        renamed
    }

    suspend fun copy(paths: List<String>, targetDir: String): Int = withContext(Dispatchers.IO) {
        val destFolder = File(targetDir)
        if (!destFolder.exists() && !destFolder.mkdirs()) return@withContext 0
        var count = 0
        for (p in paths) {
            val src = File(p)
            if (!src.exists()) continue
            val dst = uniqueDest(destFolder, src.name)
            runCatching {
                if (src.isDirectory) {
                    src.copyRecursively(dst, overwrite = false)
                } else {
                    src.copyTo(dst, overwrite = false)
                }
                count++
            }
        }
        count
    }

    suspend fun move(paths: List<String>, targetDir: String): Int = withContext(Dispatchers.IO) {
        val destFolder = File(targetDir)
        if (!destFolder.exists() && !destFolder.mkdirs()) return@withContext 0
        var count = 0
        for (p in paths) {
            val src = File(p)
            if (!src.exists()) continue
            val dst = uniqueDest(destFolder, src.name)
            if (src.renameTo(dst)) {
                count++
            } else {
                val ok = runCatching {
                    if (src.isDirectory) {
                        src.copyRecursively(dst, overwrite = false) && src.deleteRecursively()
                    } else {
                        src.copyTo(dst, overwrite = false)
                        src.delete()
                    }
                }.getOrDefault(false)
                if (ok) count++
            }
        }
        count
    }

    suspend fun deletePermanent(paths: List<String>): Int = withContext(Dispatchers.IO) {
        var count = 0
        for (p in paths) {
            val f = File(p)
            if (f.exists() && f.deleteRecursively()) count++
        }
        count
    }

    suspend fun zipFiles(paths: List<String>, outputZipPath: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(outputZipPath)
            ZipOutputStream(outFile.outputStream().buffered()).use { zos ->
                for (p in paths) {
                    val file = File(p)
                    if (!file.exists()) continue
                    if (file.isFile) {
                        addToZip(zos, file, file.name)
                    } else {
                        file.walkTopDown().filter { it.isFile }.forEach { child ->
                            val rel = child.relativeTo(file.parentFile ?: file).path
                            addToZip(zos, child, rel)
                        }
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun addToZip(zos: ZipOutputStream, file: File, entryName: String) {
        zos.putNextEntry(ZipEntry(entryName))
        file.inputStream().buffered().use { it.copyTo(zos, 32 * 1024) }
        zos.closeEntry()
    }

    suspend fun analyzeTopFolders(rootPath: String, limit: Int = 8): List<Pair<FileEntry, Long>> =
        withContext(Dispatchers.IO) {
            val root = File(rootPath)
            val children = root.listFiles()?.filter { !it.name.startsWith(".") }.orEmpty()
            children.map { child ->
                val size = if (child.isFile) child.length() else computeDirSizeShallow(child, maxDepth = 4)
                FileEntry(
                    path = child.absolutePath,
                    name = child.name,
                    isDirectory = child.isDirectory,
                    sizeBytes = size,
                    lastModifiedMs = child.lastModified()
                ) to size
            }.sortedByDescending { it.second }.take(limit)
        }

    private fun computeDirSizeShallow(dir: File, maxDepth: Int, depth: Int = 0): Long {
        if (depth > maxDepth) return 0L
        var sum = 0L
        dir.listFiles()?.forEach { f ->
            sum += if (f.isFile) f.length() else computeDirSizeShallow(f, maxDepth, depth + 1)
        }
        return sum
    }

    suspend fun findEmptyFolders(rootPath: String, maxResults: Int = 60): List<File> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<File>()
            val root = File(rootPath)
            if (!root.exists()) return@withContext emptyList()
            fun scan(dir: File, depth: Int) {
                if (results.size >= maxResults || depth > 4) return
                val children = dir.listFiles() ?: return
                if (children.isEmpty() && dir != root && !dir.name.startsWith(".")) {
                    results.add(dir)
                    return
                }
                for (c in children) {
                    if (c.isDirectory && !c.name.startsWith(".") && c.name != "Android") {
                        scan(c, depth + 1)
                    }
                }
            }
            scan(root, 0)
            results
        }

    private fun uniqueDest(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.')) ".${name.substringAfterLast('.')}" else ""
        var i = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_($i)$ext")
            i++
        }
        return candidate
    }
}
