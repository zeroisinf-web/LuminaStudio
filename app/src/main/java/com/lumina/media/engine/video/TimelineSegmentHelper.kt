package com.lumina.media.engine.video

import com.lumina.media.data.model.TimelineSegment
import java.util.UUID

/**
 * Pure algorithmic helper for multi-segment Trim / Cut / Omit / Split timelines.
 * Supports:
 *  - Unlimited stacked Keep trim ranges (highlight reel mode)
 *  - Unlimited stacked Omit cut-outs (remove pauses, coughs, bloopers)
 *  - Split at playhead, Delete segment, Nudge start/end by ±100ms/±500ms
 *  - Real-time skip-cuts lookup for Preview Output Only playback
 */
object TimelineSegmentHelper {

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

    fun toggleKeep(segments: List<TimelineSegment>, index: Int): List<TimelineSegment> {
        return segments.mapIndexed { i, seg ->
            if (i == index) seg.copy(keep = !seg.keep) else seg
        }
    }

    /**
     * Add an independent Keep trim range [startMs..endMs].
     * Automatically replaces the untouched full-duration default segment so the user
     * can cleanly stack multiple highlight trims (`#1`, `#2`, `#3`…).
     */
    fun addKeepRange(
        segments: List<TimelineSegment>,
        startMs: Long,
        endMs: Long,
        totalDurationMs: Long,
        minSegmentMs: Long = 200L
    ): List<TimelineSegment> {
        val s = startMs.coerceIn(0L, totalDurationMs)
        val e = endMs.coerceIn(s, totalDurationMs)
        if (e - s < minSegmentMs) return segments

        val isUntouchedFull = segments.size == 1 &&
            segments.first().keep &&
            segments.first().startMs <= 50L &&
            segments.first().endMs >= totalDurationMs - 50L

        val base = if (isUntouchedFull) emptyList() else segments
        return (base + TimelineSegment(UUID.randomUUID().toString(), s, e, keep = true))
            .sortedWith(compareBy<TimelineSegment> { it.startMs }.thenBy { it.endMs })
    }

    /**
     * Stack an Omit (cut-out) range [cutStartMs..cutEndMs] on top of ANY existing timeline.
     * Splits overlapping segments cleanly so you can remove 2, 5, or 20 middle sections.
     */
    fun addOmitRange(
        segments: List<TimelineSegment>,
        cutStartMs: Long,
        cutEndMs: Long,
        totalDurationMs: Long,
        minSegmentMs: Long = 150L
    ): List<TimelineSegment> {
        val cs = cutStartMs.coerceIn(0L, totalDurationMs)
        val ce = cutEndMs.coerceIn(cs, totalDurationMs)
        if (ce - cs < minSegmentMs) return segments

        val base = if (segments.isEmpty()) fullRange(totalDurationMs) else segments
        val out = mutableListOf<TimelineSegment>()
        for (seg in base) {
            when {
                ce <= seg.startMs || cs >= seg.endMs -> out.add(seg)
                else -> {
                    if (cs - seg.startMs >= minSegmentMs) {
                        out.add(seg.copy(id = UUID.randomUUID().toString(), endMs = cs))
                    }
                    if (seg.endMs - ce >= minSegmentMs) {
                        out.add(seg.copy(id = UUID.randomUUID().toString(), startMs = ce))
                    }
                }
            }
        }
        out.add(TimelineSegment(UUID.randomUUID().toString(), cs, ce, keep = false))
        return out.sortedBy { it.startMs }
    }

    fun removeSegment(
        segments: List<TimelineSegment>,
        index: Int,
        totalDurationMs: Long
    ): List<TimelineSegment> {
        val remaining = segments.filterIndexed { i, _ -> i != index }
        return if (remaining.isEmpty()) fullRange(totalDurationMs) else remaining
    }

    fun nudgeStart(
        segments: List<TimelineSegment>,
        index: Int,
        deltaMs: Long,
        totalDurationMs: Long,
        minSegmentMs: Long = 200L
    ): List<TimelineSegment> {
        return segments.mapIndexed { i, seg ->
            if (i == index) {
                val maxStart = (seg.endMs - minSegmentMs).coerceAtLeast(0L)
                seg.copy(startMs = (seg.startMs + deltaMs).coerceIn(0L, maxStart))
            } else seg
        }
    }

    fun nudgeEnd(
        segments: List<TimelineSegment>,
        index: Int,
        deltaMs: Long,
        totalDurationMs: Long,
        minSegmentMs: Long = 200L
    ): List<TimelineSegment> {
        return segments.mapIndexed { i, seg ->
            if (i == index) {
                val minEnd = (seg.startMs + minSegmentMs).coerceAtMost(totalDurationMs)
                seg.copy(endMs = (seg.endMs + deltaMs).coerceIn(minEnd, totalDurationMs))
            } else seg
        }
    }

    /**
     * Used during live "Preview Cuts" playback: if [currentMs] falls inside an omitted region,
     * returns the start of the next kept region (or null if inside a kept region / at end).
     */
    fun nextKeptPositionIfOmitted(
        currentMs: Long,
        totalDurationMs: Long,
        segments: List<TimelineSegment>
    ): Long? {
        val kept = resolveKeptRanges(totalDurationMs, segments)
        if (kept.isEmpty()) return null
        if (kept.any { (s, e) -> currentMs in s..e }) return null
        return kept.firstOrNull { (s, _) -> s > currentMs }?.first ?: kept.last().second
    }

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

    fun createOmitTimeline(
        totalDurationMs: Long,
        cutStartMs: Long,
        cutEndMs: Long
    ): List<TimelineSegment> {
        return addOmitRange(fullRange(totalDurationMs), cutStartMs, cutEndMs, totalDurationMs)
    }

    fun totalKeptDurationMs(totalDurationMs: Long, segments: List<TimelineSegment>): Long {
        return resolveKeptRanges(totalDurationMs, segments).sumOf { it.second - it.first }
    }
}
