package com.lumina.media.core.util

import com.lumina.media.data.model.FileEntry
import com.lumina.media.data.model.MediaItem
import com.lumina.media.data.repo.FileSortBy
import com.lumina.media.data.repo.MediaSortBy

/** Shared deterministic sorters for Photos, Videos, Audio, and Local Files. */
object MediaSorter {

    fun sortMedia(items: List<MediaItem>, sortBy: MediaSortBy): List<MediaItem> = when (sortBy) {
        MediaSortBy.DATE_DESC -> items.sortedByDescending { it.dateModifiedSec }
        MediaSortBy.DATE_ASC -> items.sortedBy { it.dateModifiedSec }
        MediaSortBy.NAME_ASC -> items.sortedBy { it.displayName.lowercase() }
        MediaSortBy.NAME_DESC -> items.sortedByDescending { it.displayName.lowercase() }
        MediaSortBy.SIZE_DESC -> items.sortedByDescending { it.sizeBytes }
        MediaSortBy.SIZE_ASC -> items.sortedBy { it.sizeBytes }
        MediaSortBy.DURATION_DESC -> items.sortedByDescending { it.durationMs }
    }

    fun sortFiles(entries: List<FileEntry>, sortBy: FileSortBy): List<FileEntry> {
        val comparator = compareByDescending<FileEntry> { it.isDirectory }.then(
            when (sortBy) {
                FileSortBy.NAME_ASC -> compareBy { it.name.lowercase() }
                FileSortBy.NAME_DESC -> compareByDescending { it.name.lowercase() }
                FileSortBy.DATE_DESC -> compareByDescending { it.lastModifiedMs }
                FileSortBy.DATE_ASC -> compareBy { it.lastModifiedMs }
                FileSortBy.SIZE_DESC -> compareByDescending { it.sizeBytes }
                FileSortBy.SIZE_ASC -> compareBy { it.sizeBytes }
                FileSortBy.TYPE -> compareBy<FileEntry> { it.extension.lowercase() }.thenBy { it.name.lowercase() }
            }
        )
        return entries.sortedWith(comparator)
    }
}
