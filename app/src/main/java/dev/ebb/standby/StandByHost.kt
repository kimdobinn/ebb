package dev.ebb.standby

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ebb.calendar.CalendarStore
import javax.inject.Inject

/** What the screen asks of whatever is showing it (the launcher, the activity or the screen saver). */
fun interface StandByHost {
    /** Stop showing StandBy. */
    fun close()
}

@HiltViewModel
class StandByViewModel @Inject constructor(
    val store: StandByStore,
    val calendar: CalendarStore
) : ViewModel()
