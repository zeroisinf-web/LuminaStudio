package com.lumina.media

import com.lumina.media.core.util.BatchRenameMode
import com.lumina.media.core.util.BatchRenameSpec
import com.lumina.media.core.util.FileRenameHelper
import com.lumina.media.core.util.RenameCase
import org.junit.Assert.assertEquals
import org.junit.Test

class FileRenameHelperTest {

    @Test
    fun patternRenameNumbersAndPreservesExtensions() {
        val input = listOf("IMG_99.jpg", "DSC_01.png", "photo.webp")
        val out = FileRenameHelper.preview(
            input,
            BatchRenameSpec(mode = BatchRenameMode.PATTERN, patternBase = "Trip_", startIndex = 1, padDigits = 2)
        ).map { it.second }
        assertEquals(listOf("Trip_01.jpg", "Trip_02.png", "Trip_03.webp"), out)
    }

    @Test
    fun findAndReplacePreservesUniqueNamesAndExtensions() {
        val input = listOf("vacation_day1.jpg", "Vacation_day2.jpg")
        val out = FileRenameHelper.preview(
            input,
            BatchRenameSpec(mode = BatchRenameMode.FIND_REPLACE, findText = "vacation", replaceText = "Goa", ignoreCase = true)
        ).map { it.second }
        assertEquals(listOf("Goa_day1.jpg", "Goa_day2.jpg"), out)
    }

    @Test
    fun prefixSuffixAndCaseWorkCleanly() {
        val prefixed = FileRenameHelper.preview(
            listOf("a.mp4", "b.mp4"),
            BatchRenameSpec(mode = BatchRenameMode.PREFIX_SUFFIX, prefix = "2026_", suffix = "_cut")
        ).map { it.second }
        assertEquals(listOf("2026_a_cut.mp4", "2026_b_cut.mp4"), prefixed)

        val titled = FileRenameHelper.preview(
            listOf("summer_trip.jpg"),
            BatchRenameSpec(mode = BatchRenameMode.CASE, renameCase = RenameCase.TITLE)
        ).map { it.second }
        assertEquals(listOf("Summer Trip.jpg"), titled)
    }
}
