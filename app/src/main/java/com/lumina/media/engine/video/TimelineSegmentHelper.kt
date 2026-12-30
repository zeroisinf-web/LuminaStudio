package com.lumina.media.engine.video

import com.lumina.media.data.model.TimelineSegment
import java.util.UUID

/**
 * Pure algorithmic helper for multi-segment Trim / Cut / Omit / Split timelines.
 * Supports removing ANY number of middle segments and keeping ANY number of highlight segments.
 */
object TimelineSegmentHelper {

    /**
     * Given a list of user-defined [TimelineSegment]s (some kept, some omitted),
     * returns the canonical, non-overlapping, time-ordered list of KEPT intervals.
     */
    fun resolveKeptRanges(
        totalDurationMs: Long,
        segments: List<TimelineSegment>,
        minSegmentMs: Long = 100L
    ): List<Pair<Long, Long>> {
        if (totalDurationMs <= 0L) return emptyList()
        if (segments.isEmpty()) return listOf(0L to totalDurationMs)

        val kept = segments
            .filter { it.keep }
            .map { it.startMs.coerceIn(0L, totalDurationMs) to it.endMs.coerceIn(0L, totalDurationMs) }
            .filter { it.second - it.first >= minSegmentMs }
            .sortedBy { it.first }

        if (kept.isEmpty()) return emptyList()

        // Subtract omitted segments explicitly so overlapping omit ranges always win
        val omitted = mergeRanges(
            segments
                .filter { !it.keep }
                .map { it.startMs.coerceIn(0L, totalDurationMs) to it.endMs.coerceIn(0L, totalDurationMs) }
                .filter { it.second > it.first }
        )

        var current = mergeRanges(kept)
        for ((cutStart, cutEnd) in omitted) {
            val next = mutableListOf<Pair<Long, Long>>()
            for ((ks, ke) in current) {
                when {
                    cutEnd <= ks || cutStart >= ke -> next.add(ks to ke)
                    else -> {
                        if (cutStart - ks >= minSegmentMs) next.add(ks to cutStart)
                        if (ke - cutEnd >= minSegmentMs) next.add(cutEnd to ke)
                    }
                }
            }
            current = next
        }
        return current
    }

    /** Merge adjacent or overlapping [start, end] ranges. */
    fun mergeRanges(ranges: List<Pair<Long, Long>>): List<Pair<Long, Long>> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.first }
        val result = mutableListOf(sorted.first())
        for (i in 1 until sorted.size) {
            val (s, e) = sorted[i]
            val last = result.last()
            if (s <= last.second + 10L) {
                result[result.lastIndex] = last.first to maxOf(last.second, e)
            } else {
                result.add(s to e)
            }
        }
        return result
    }

    /** Split the segment containing [splitMs] into two contiguous segments. */
    fun splitAt(
        segments: List<TimelineSegment>,
        splitMs: Long,
        minSegmentMs: Long = 200L
    ): List<TimelineSegment> {
        val out = mutableListOf<TimelineSegment>()
        for (seg in segments) {
            if (splitMs > seg.startMs + minSegmentMs && splitMs < seg.endMs - minSegmentMs) {
                out.add(seg.copy(id = UUID.randomUUID().toString(), endMs = splitMs))
                out.add(seg.copy(id = UUID.randomUUID().toString(), startMs = splitMs))
            } else {
                out.add(seg)
            }
        }
        return out
    }

    /** Toggle keep/omit on the segment at index [index]. */
    fun toggleKeep(segments: List<TimelineSegment>, index: Int): List<TimelineSegment> {
        return segments.mapIndexed { i, seg ->
            if (i == index) seg.copy(keep = !seg.keep) else seg
        }
    }

    /** Build an initial single-segment timeline covering the full media duration. */
    fun fullRange(totalDurationMs: Long): List<TimelineSegment> {
        return listOf(
            TimelineSegment(
                id = UUID.randomUUID().toString(),
                startMs = 0L,
                endMs = totalDurationMs.coerceAtLeast(1L),
                keep = true
            )
        )
    }

    /** Quick Omit preset: splits into 3 parts [0..cutStart] keep, [cutStart..cutEnd] omit, [cutEnd..end] keep. */
    fun createOmitTimeline(
        totalDurationMs: Long,
        cutStartMs: Long,
        cutEndMs: Long
    ): List<TimelineSegment> {
        val safeStart = cutStartMs.coerceIn(0L, totalDurationMs)
        val safeEnd = cutEndMs.coerceIn(safeStart, totalDurationMs)
        return buildList {
            if (safeStart > 100L) add(TimelineSegment(UUID.randomUUID().toString(), 0L, safeStart, keep = true))
            if (safeEnd > safeStart + 100L) add(TimelineSegment(UUID.randomUUID().toString(), safeStart, safeEnd, keep = false))
            if (totalDurationMs - safeEnd > 100L) add(TimelineSegment(UUID.randomUUID().toString(), safeEnd, totalDurationMs, keep = true))
        }
    }

    fun totalKeptDurationMs(totalDurationMs: Long, segments: List<TimelineSegment>): Long {
        return resolveKeptRanges(totalDurationMs, segments).sumOf { it.second - it.first }
    }
}
