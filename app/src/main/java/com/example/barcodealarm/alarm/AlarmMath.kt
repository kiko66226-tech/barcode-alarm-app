package com.example.barcodealarm.alarm

import java.util.Calendar
import java.util.Locale

/**
 * Pure Kotlin helper functions for alarm time math and barcode verification.
 * Keeping these free of Android Context makes them easy to read and unit test.
 */
object AlarmMath {

    /**
     * Computes the next epoch timestamp (in milliseconds) when [hour]:[minute] occurs.
     * If that time has already passed today (or equals the current minute), schedules for tomorrow.
     */
    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        require(hour in 0..23) { "hour must be in 0..23, got $hour" }
        require(minute in 0..59) { "minute must be in 0..59, got $minute" }

        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (target.timeInMillis <= nowMillis) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }

        return target.timeInMillis
    }

    /**
     * Checks whether a scanned barcode exactly matches the saved wake-up key.
     */
    fun isExactBarcodeMatch(savedBarcode: String?, scannedBarcode: String?): Boolean {
        val expected = savedBarcode?.trim().orEmpty()
        val actual = scannedBarcode?.trim().orEmpty()
        return expected.isNotEmpty() && expected == actual
    }

    /**
     * Formats a 24-hour time pair as a friendly 12-hour clock string (e.g., "07:05 AM").
     */
    fun formatTime12Hour(hour: Int, minute: Int): String {
        val period = if (hour < 12) "AM" else "PM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.US, "%d:%02d %s", displayHour, minute, period)
    }

    /**
     * Formats a countdown from [nowMillis] to [triggerAtMillis], e.g. "7h 24m".
     */
    fun formatCountdown(triggerAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffMillis = triggerAtMillis - nowMillis
        if (diffMillis <= 0L) return "Ringing soon"

        val totalMinutes = ((diffMillis + 59_999L) / 60_000L) // round up to nearest minute
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L

        return when {
            hours > 0 && minutes > 0 -> "In ${hours}h ${minutes}m"
            hours > 0 -> "In ${hours}h"
            else -> "In ${minutes}m"
        }
    }
}
