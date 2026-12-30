package com.lumina.media.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    fun bytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1_000_000_000_000L -> String.format(Locale.US, "%.2f TB", safe / 1_000_000_000_000.0)
            safe >= 1_000_000_000L -> String.format(Locale.US, "%.1f GB", safe / 1_000_000_000.0)
            safe >= 1_000_000L -> String.format(Locale.US, "%.1f MB", safe / 1_000_000.0)
            safe >= 1_000L -> String.format(Locale.US, "%.0f KB", safe / 1_000.0)
            else -> "$safe B"
        }
    }

    fun duration(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun durationPrecise(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val mins = safe / 60_000L
        val secs = (safe % 60_000L) / 1000L
        val tenths = (safe % 1000L) / 100L
        return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
    }

    fun dateHeader(epochSeconds: Long): String {
        val ms = epochSeconds * 1000L
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = ms }
        val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
        val dayDiff = now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> "Today"
            sameYear && dayDiff == 1 -> "Yesterday"
            sameYear && abs(dayDiff) < 7 && dayDiff > 0 ->
                SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(ms))
            sameYear -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(ms))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))
        }
    }

    fun fullDate(epochMs: Long): String {
        return SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(epochMs))
    }

    fun fileStamp(): String {
        return SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    }
}
