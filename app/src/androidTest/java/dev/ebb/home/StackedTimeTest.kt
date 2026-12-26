package dev.ebb.home

import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class StackedTimeTest {
    @Test
    fun hoursAndMinutesHaveTwoDigits() {
        assertEquals("09" to "05", stackedTime(LocalTime.of(9, 5), false, Locale.US))
        assertEquals("09" to "05", stackedTime(LocalTime.of(21, 5), false, Locale.US))
        assertEquals("21" to "05", stackedTime(LocalTime.of(21, 5), true, Locale.KOREA))
        assertEquals("12" to "00", stackedTime(LocalTime.MIDNIGHT, false, Locale.US))
        assertEquals("00" to "00", stackedTime(LocalTime.MIDNIGHT, true, Locale.US))
    }
}
