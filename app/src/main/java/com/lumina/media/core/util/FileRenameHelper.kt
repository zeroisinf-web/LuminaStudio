package com.lumina.media.core.util

import java.util.Locale

enum class BatchRenameMode(val label: String) {
    PATTERN("Pattern"),
    PREFIX_SUFFIX("Add Text"),
    FIND_REPLACE("Replace"),
    CASE("Case")
}

enum class RenameCase(val label: String) {
    LOWER("lowercase"),
    UPPER("UPPERCASE"),
    TITLE("Title Case")
}

data class BatchRenameSpec(
    val mode: BatchRenameMode = BatchRenameMode.PATTERN,
    val patternBase: String = "File_",
    val startIndex: Int = 1,
    val padDigits: Int = 2,
    val prefix: String = "",
    val suffix: String = "",
    val findText: String = "",
    val replaceText: String = "",
    val ignoreCase: Boolean = true,
    val renameCase: RenameCase = RenameCase.LOWER,
    val keepExtension: Boolean = true
)

/**
 * Pure-Kotlin batch rename planner with live before->after preview,
 * extension preservation, and automatic collision deduplication.
 */
object FileRenameHelper {

    /**
     * Given an ordered list of original filenames (e.g. ["IMG_1.jpg", "IMG_2.jpg"]),
     * returns the paired list of `(originalName, proposedNewName)` with safe unique names.
     */
    fun preview(
        originalNames: List<String>,
        spec: BatchRenameSpec,
        isDirectoryFlags: List<Boolean> = List(originalNames.size) { false }
    ): List<Pair<String, String>> {
        val used = mutableSetOf<String>()
        return originalNames.mapIndexed { idx, orig ->
            val isDir = isDirectoryFlags.getOrElse(idx) { false }
            val hasExt = !isDir && spec.keepExtension && orig.contains('.') && !orig.startsWith('.')
            val base = if (hasExt) orig.substringBeforeLast('.') else orig
            val ext = if (hasExt) ".${orig.substringAfterLast('.')}" else ""

            val rawNewBase = when (spec.mode) {
                BatchRenameMode.PATTERN -> {
                    val num = (spec.startIndex + idx).toString().padStart(spec.padDigits.coerceIn(1, 5), '0')
                    val clean = sanitize(spec.patternBase)
                    if (clean.contains("{n}")) clean.replace("{n}", num) else "$clean$num"
                }
                BatchRenameMode.PREFIX_SUFFIX -> {
                    sanitize("${spec.prefix}$base${spec.suffix}")
                }
                BatchRenameMode.FIND_REPLACE -> {
                    if (spec.findText.isEmpty()) base
                    else sanitize(base.replace(spec.findText, spec.replaceText, ignoreCase = spec.ignoreCase))
                }
                BatchRenameMode.CASE -> when (spec.renameCase) {
                    RenameCase.LOWER -> base.lowercase(Locale.getDefault())
                    RenameCase.UPPER -> base.uppercase(Locale.getDefault())
                    RenameCase.TITLE -> base.split(' ', '_', '-').joinToString(" ") { w ->
                        w.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
                    }
                }
            }.ifBlank { base }

            val candidateBase = rawNewBase.trim()
            var finalName = "$candidateBase$ext"
            var counter = 1
            while (finalName.lowercase(Locale.US) in used) {
                finalName = "${candidateBase}_$counter$ext"
                counter++
            }
            used.add(finalName.lowercase(Locale.US))
            orig to finalName
        }
    }

    private fun sanitize(input: String): String {
        return input.replace(Regex("[/\\\\:*?\"<>|]"), "")
    }
}
