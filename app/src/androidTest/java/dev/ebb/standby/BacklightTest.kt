package dev.ebb.standby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BacklightTest {
    /** Or the screen would jump as a drag starts. */
    @Test
    fun theLevelReadFromThePhoneGivesTheSameBrightness() {
        for (setting in 2..255) {
            val power = (setting - 1) / 254f
            assertEquals(power, Backlight.of(Backlight.level(power)), 0.002f)
        }
    }

    @Test
    fun itRisesAllTheWayAndIsNeverOff() {
        val steps = (0..100).map { Backlight.of(it / 100f) }
        assertTrue(steps.first() > 0f)
        assertEquals(1f, steps.last(), 0.001f)
        assertEquals(steps.sorted(), steps)
        assertTrue("Half way is dim", steps[50] < 0.1f)
    }
}
