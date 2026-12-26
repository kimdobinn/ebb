package dev.ebb.standby

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostureTest {
    private fun still(x: Float, y: Float, z: Float) = List(20) { floatArrayOf(x, y, z) }

    @Test
    fun restingOnEitherLongEdgeIsLandscape() {
        assertTrue(Posture.restsInLandscape(still(9.6f, 0.3f, 0.8f)))
        assertTrue(Posture.restsInLandscape(still(-9.2f, 1.0f, 3.0f)))
    }

    @Test
    fun uprightFlatOrMovingIsNot() {
        assertFalse(Posture.restsInLandscape(still(0.2f, 9.8f, 0.3f)))
        assertFalse(Posture.restsInLandscape(still(0.1f, 0.2f, 9.8f)))
        val shaky = List(20) { i -> floatArrayOf(9f + if (i % 2 == 0) 2.5f else -2.5f, 0f, 1f) }
        assertFalse(Posture.restsInLandscape(shaky))
        assertFalse(Posture.restsInLandscape(still(9.8f, 0f, 0f).take(3)))
    }
}
