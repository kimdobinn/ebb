package dev.ebb.standby

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

data class Battery(val percent: Int, val charging: Boolean, val full: Boolean) {
    companion object {
        fun from(intent: Intent?): Battery {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            val plugged = (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
            return Battery(
                percent = if (level < 0) 100 else level * 100 / scale,
                charging = plugged,
                full = status == BatteryManager.BATTERY_STATUS_FULL,
            )
        }

        fun now(context: Context): Battery = from(context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
    }
}

@Composable
fun rememberBattery(): State<Battery> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(Battery.now(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) { state.value = Battery.from(intent) }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return state
}

/** The time, ticking on the second (or, to let the phone rest, on the minute). */
@Composable
fun rememberNow(everySecond: Boolean): State<LocalDateTime> = produceState(LocalDateTime.now(), everySecond) {
    val unit = if (everySecond) ChronoUnit.SECONDS else ChronoUnit.MINUTES
    while (true) {
        val now = LocalDateTime.now()
        value = now
        val next = now.truncatedTo(unit).plus(1, unit)
        delay(ChronoUnit.MILLIS.between(now, next).coerceAtLeast(1) + 5)
    }
}

/**
 * Whether to show the red night theme. On auto it follows the light sensor: its first reading
 * counts at once, and after that dark or clearly lit has to last a few seconds, so a passing
 * shadow or the screen's own glow doesn't flicker it. Without a sensor it goes by the clock.
 */
@Composable
fun rememberNight(mode: NightMode, active: Boolean): Boolean {
    if (mode != NightMode.AUTO) return mode == NightMode.ALWAYS
    val context = LocalContext.current
    var night by remember { mutableStateOf(isNightByClock()) }
    var wanted by remember { mutableStateOf<Boolean?>(null) }
    DisposableEffect(context, active) {
        if (!active) return@DisposableEffect onDispose { }
        val sensors = context.getSystemService(SensorManager::class.java)
        val light = sensors?.getDefaultSensor(Sensor.TYPE_LIGHT)
        val listener = object : SensorEventListener {
            var first = true
            override fun onSensorChanged(event: SensorEvent) {
                val lux = event.values[0]
                wanted = when {
                    lux <= NIGHT_BELOW_LUX -> true
                    lux >= DAY_ABOVE_LUX -> false
                    else -> night
                }
                if (first) night = wanted ?: night
                first = false
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (light != null) sensors.registerListener(listener, light, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { sensors?.unregisterListener(listener) }
    }
    // A steady light sends no more readings, so the wait is timed here.
    LaunchedEffect(wanted) {
        val settled = wanted ?: return@LaunchedEffect
        delay(SETTLE_MS)
        night = settled
    }
    return night
}

private fun isNightByClock(time: LocalTime = LocalTime.now()) = time.hour >= 22 || time.hour < 7

private const val NIGHT_BELOW_LUX = 4f
private const val DAY_ABOVE_LUX = 15f
private const val SETTLE_MS = 3_000L
