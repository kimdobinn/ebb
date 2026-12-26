package dev.ebb.standby

import android.app.Activity
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ebb.calendar.CalendarStore
import javax.inject.Inject

/** What the screen asks of whatever is showing it (the launcher, the activity or the screen saver). */
interface StandByHost {
    /** The window's brightness, 0..1, or null to leave it to the system. */
    fun setBrightness(level: Float?)

    /** Stop showing StandBy. */
    fun close()
}

internal fun Window.setBrightness(level: Float?) {
    attributes = attributes.apply {
        screenBrightness = level ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
}

/** StandBy as the page beside Home. */
class StandByPageHost(private val view: View, private val onClose: () -> Unit) : StandByHost {
    override fun setBrightness(level: Float?) {
        (view.context as? Activity)?.window?.setBrightness(level)
    }

    override fun close() = onClose()
}

@HiltViewModel
class StandByViewModel @Inject constructor(
    val store: StandByStore,
    val calendar: CalendarStore
) : ViewModel()
