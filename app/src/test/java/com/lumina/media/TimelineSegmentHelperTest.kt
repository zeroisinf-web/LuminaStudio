package com.lumina.media

import com.lumina.media.data.model.TimelineSegment
import com.lumina.media.engine.video.TimelineSegmentHelper
import org.junit.Assert.assertEquals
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
    fun splitAndToggleMultipleOmitSegmentsWorks() {
        var segs = TimelineSegmentHelper.fullRange(20_000L)
        segs = TimelineSegmentHelper.splitAt(segs, 5_000L)
        segs = TimelineSegmentHelper.splitAt(segs, 10_000L)
        segs = TimelineSegmentHelper.splitAt(segs, 15_000L)
        assertEquals(4, segs.size)

        // Omit segments 1 (5s..10s) and 3 (15s..20s)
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
