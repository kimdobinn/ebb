package dev.ebb.stopwatch

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/**
 * The stopwatch on Home. Only the moment it was started is kept, so it goes on counting with the
 * launcher closed or the phone restarted, and nothing runs in the background for it.
 */
class Stopwatch private constructor(private val preferences: SharedPreferences) {
    /** Counted before the last pause. */
    private var counted by mutableStateOf(preferences.getLong(KEY_COUNTED, 0))

    /** When it was last started, or null while it stands still. */
    private var startedAt by mutableStateOf(preferences.getLong(KEY_STARTED_AT, 0).takeIf { it > 0 })

    val isRunning: Boolean get() = startedAt != null
    val isReset: Boolean get() = !isRunning && counted == 0L

    fun elapsed(now: Long = System.currentTimeMillis()): Long =
        counted + (startedAt?.let { (now - it).coerceAtLeast(0) } ?: 0)

    fun start() {
        if (!isRunning) change(counted, System.currentTimeMillis())
    }

    fun pause() = change(elapsed(), null)

    fun reset() = change(0, null)

    private fun change(counted: Long, startedAt: Long?) {
        this.counted = counted
        this.startedAt = startedAt
        preferences.edit {
            putLong(KEY_COUNTED, counted)
            putLong(KEY_STARTED_AT, startedAt ?: 0)
        }
    }

    companion object {
        private const val KEY_COUNTED = "counted"
        private const val KEY_STARTED_AT = "started_at"

        private var instance: Stopwatch? = null

        fun get(context: Context): Stopwatch = instance ?: Stopwatch(
            context.applicationContext.getSharedPreferences("stopwatch", Context.MODE_PRIVATE)
        ).also { instance = it }
    }
}

/** "4:59", or "1:04:59" from an hour. */
fun stopwatchText(millis: Long): String {
    val seconds = millis / 1000
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds % 60)
    else "%d:%02d".format(minutes, seconds % 60)
}
