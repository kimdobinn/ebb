package dev.ebb.standby

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints

/**
 * Lays its content out in landscape even when the window is portrait, by turning it a quarter
 * towards whichever long edge is up. The screen saver needs this: Android gives it no say over
 * the screen's orientation, so with auto-rotate off it would otherwise stand on its side.
 */
@Composable
fun ForceLandscape(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var quarter by remember { mutableFloatStateOf(90f) }
    DisposableEffect(context) {
        val sensors = context.getSystemService(SensorManager::class.java)
        val accelerometer = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // x points out of the phone's right edge: positive when that edge is up.
                val x = event.values[0]
                if (x > 5f) quarter = 90f else if (x < -5f) quarter = -90f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (accelerometer != null) sensors.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensors?.unregisterListener(listener) }
    }
    Box(
        modifier.layout { measurable, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            if (width >= height) {
                val placeable = measurable.measure(constraints)
                layout(width, height) { placeable.place(0, 0) }
            } else {
                val placeable = measurable.measure(Constraints.fixed(height, width))
                layout(width, height) {
                    placeable.placeWithLayer((width - placeable.width) / 2, (height - placeable.height) / 2) { rotationZ = quarter }
                }
            }
        },
    ) { content() }
}
