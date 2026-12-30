package com.lumina.media

import com.lumina.media.data.model.TimelineSegment
import com.lumina.media.engine.video.TimelineSegmentHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimelineSegmentHelperTest {

    @Test
    fun omitMiddleSegmentProducesTwoKeptRanges() {
        val timeline = TimelineSegmentHelper.createOmitTimeline(
            totalDurationMs = 10_000L,
            cutStartMs = 3_000L,
            cutEndMs = 6_000L
        )
        val kept = TimelineSegmentHelper.resolveKeptRanges(10_000L, timeline)
        assertEquals(listOf(0L to 3_000L, 6_000L to 10_000L), kept)
        assertEquals(7_000L, TimelineSegmentHelper.totalKeptDurationMs(10_000L, timeline))
    }

    @Test
    fun stackedMultipleKeepRangesReplacesUntouchedFullRange() {
        var segs = TimelineSegmentHelper.fullRange(30_000L)
        segs = TimelineSegmentHelper.addKeepRange(segs, 2_000L, 5_000L, 30_000L)
        segs = TimelineSegmentHelper.addKeepRange(segs, 10_000L, 14_000L, 30_000L)
        segs = TimelineSegmentHelper.addKeepRange(segs, 20_000L, 25_000L, 30_000L)

        val kept = TimelineSegmentHelper.resolveKeptRanges(30_000L, segs)
        assertEquals(listOf(2_000L to 5_000L, 10_000L to 14_000L, 20_000L to 25_000L), kept)
        assertEquals(12_000L, TimelineSegmentHelper.totalKeptDurationMs(30_000L, segs))
    }

    @Test
    fun stackedMultipleOmitRangesSplitCleanly() {
        var segs = TimelineSegmentHelper.fullRange(20_000L)
        segs = TimelineSegmentHelper.addOmitRange(segs, 2_000L, 4_000L, 20_000L)
        segs = TimelineSegmentHelper.addOmitRange(segs, 10_000L, 13_000L, 20_000L)
        segs = TimelineSegmentHelper.addOmitRange(segs, 16_000L, 18_000L, 20_000L)

        val kept = TimelineSegmentHelper.resolveKeptRanges(20_000L, segs)
        assertEquals(
            listOf(0L to 2_000L, 4_000L to 10_000L, 13_000L to 16_000L, 18_000L to 20_000L),
            kept
        )
    }

    @Test
    fun previewSkipJumpsOverOmittedSections() {
        val segs = TimelineSegmentHelper.addOmitRange(
            TimelineSegmentHelper.fullRange(10_000L),
            cutStartMs = 3_000L,
            cutEndMs = 6_000L,
            totalDurationMs = 10_000L
        )
        assertNull(TimelineSegmentHelper.nextKeptPositionIfOmitted(1_500L, 10_000L, segs))
        assertEquals(6_000L, TimelineSegmentHelper.nextKeptPositionIfOmitted(4_200L, 10_000L, segs))
        assertNull(TimelineSegmentHelper.nextKeptPositionIfOmitted(7_500L, 10_000L, segs))
    }

    @Test
    fun nudgeClampsSafely() {
        val segs = listOf(TimelineSegment("a", 1_000L, 2_000L, true))
        val nudged = TimelineSegmentHelper.nudgeStart(segs, 0, -5_000L, 10_000L)
        assertEquals(0L, nudged.first().startMs)
        val nudgedEnd = TimelineSegmentHelper.nudgeEnd(nudged, 0, 1_500L, 10_000L)
        assertEquals(3_500L, nudgedEnd.first().endMs)
    }

    @Test
    fun splitAndToggleMultipleOmitSegmentsWorks() {
        var segs = TimelineSegmentHelper.fullRange(20_000L)
        segs = TimelineSegmentHelper.splitAt(segs, 5_000L)
        segs = TimelineSegmentHelper.splitAt(segs, 10_000L)
        segs = TimelineSegmentHelper.splitAt(segs, 15_000L)
        assertEquals(4, segs.size)

        segs = TimelineSegmentHelper.toggleKeep(segs, 1)
        segs = TimelineSegmentHelper.toggleKeep(segs, 3)

        val kept = TimelineSegmentHelper.resolveKeptRanges(20_000L, segs)
        assertEquals(listOf(0L to 5_000L, 10_000L to 15_000L), kept)
    }

    @Test
    fun overlappingOmitAlwaysWins() {
        val segs = listOf(
            TimelineSegment("a", 0L, 10_000L, keep = true),
            TimelineSegment("b", 2_000L, 4_000L, keep = false),
            TimelineSegment("c", 3_500L, 7_000L, keep = false)
        )
        val kept = TimelineSegmentHelper.resolveKeptRanges(10_000L, segs)
        assertEquals(listOf(0L to 2_000L, 7_000L to 10_000L), kept)
    }
}
