package com.example.barcodealarm.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AlarmMathTest {

    private fun epochFor(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `next trigger stays today when target time is in the future`() {
        val now = epochFor(2026, Calendar.MAY, 10, 6, 30)
        val trigger = AlarmMath.computeNextTriggerMillis(hour = 7, minute = 15, nowMillis = now)
        val expected = epochFor(2026, Calendar.MAY, 10, 7, 15)
        assertEquals(expected, trigger)
    }

    @Test
    fun `next trigger rolls to tomorrow when target time already passed`() {
        val now = epochFor(2026, Calendar.MAY, 10, 8, 0)
        val trigger = AlarmMath.computeNextTriggerMillis(hour = 7, minute = 15, nowMillis = now)
        val expected = epochFor(2026, Calendar.MAY, 11, 7, 15)
        assertEquals(expected, trigger)
    }

    @Test
    fun `next trigger rolls to tomorrow when target time equals current time`() {
        val now = epochFor(2026, Calendar.MAY, 10, 7, 15)
        val trigger = AlarmMath.computeNextTriggerMillis(hour = 7, minute = 15, nowMillis = now)
        val expected = epochFor(2026, Calendar.MAY, 11, 7, 15)
        assertEquals(expected, trigger)
    }

    @Test
    fun `exact barcode match succeeds only for identical non-blank strings`() {
        assertTrue(AlarmMath.isExactBarcodeMatch("012345678905", "012345678905"))
        assertTrue(AlarmMath.isExactBarcodeMatch("  QR-KEY-99 ", "QR-KEY-99"))
        assertFalse(AlarmMath.isExactBarcodeMatch("012345678905", "012345678906"))
        assertFalse(AlarmMath.isExactBarcodeMatch("012345678905", "0123456789"))
        assertFalse(AlarmMath.isExactBarcodeMatch("abc", "ABC"))
        assertFalse(AlarmMath.isExactBarcodeMatch("", ""))
        assertFalse(AlarmMath.isExactBarcodeMatch(null, "123"))
    }

    @Test
    fun `formatTime12Hour handles midnight, morning, noon, and evening`() {
        assertEquals("12:00 AM", AlarmMath.formatTime12Hour(0, 0))
        assertEquals("7:05 AM", AlarmMath.formatTime12Hour(7, 5))
        assertEquals("12:30 PM", AlarmMath.formatTime12Hour(12, 30))
        assertEquals("9:45 PM", AlarmMath.formatTime12Hour(21, 45))
    }

    @Test
    fun `formatCountdown formats hours and minutes cleanly`() {
        val now = 1_000_000L
        assertEquals("In 2h 15m", AlarmMath.formatCountdown(now + (135 * 60_000L), now))
        assertEquals("In 3h", AlarmMath.formatCountdown(now + (180 * 60_000L), now))
        assertEquals("In 12m", AlarmMath.formatCountdown(now + (12 * 60_000L), now))
        assertEquals("Ringing soon", AlarmMath.formatCountdown(now, now))
    }
}
