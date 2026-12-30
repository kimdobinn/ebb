package dev.ebb.calendar

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** How the calendar is laid out. On its side the phone shows [Month] or, for the rest, [Grid]. */
enum class CalendarView(val label: String) {
    /** A whole month like Samsung's calendar, with a box for each line of a day. */
    Month("Month"),

    /** A week as two columns of large days, with the to-do list last. */
    Planner("Planner"),

    /** A week with a row for each day. */
    Days("Day list"),

    /** Glance's weeks, a column for each weekday. */
    Grid("Grid")
}

/**
 * The calendar's look on this phone. It follows the look Glance keeps in the account until one of
 * those settings is changed here; nothing here is ever sent back, so the Mac keeps its own.
 */
class CalendarSettings(private val preferences: SharedPreferences) {
    private var accountLook by mutableStateOf(preferences.getString(KEY_ACCOUNT_LOOK, null)?.let(CalendarLook::from))
    private var ownLook by mutableStateOf(preferences.getString(KEY_OWN_LOOK, null)?.let(CalendarLook::from))

    val look: CalendarLook get() = ownLook ?: accountLook ?: CalendarLook()
    val followsGlance: Boolean get() = ownLook == null

    // A phone's day is a sixth of the Mac's, so sizes and the font are only ever set here.
    var textSize by mutableStateOf(preferences.getInt(KEY_TEXT_SIZE, DEFAULT_TEXT_SIZE))
        private set

    var view by mutableStateOf(
        preferences.getString(KEY_VIEW, null).let { saved ->
            CalendarView.entries.firstOrNull { it.name == saved } ?: CalendarView.Month
        }
    )
        private set

    /** Null uses ebb's font. */
    var font by mutableStateOf(preferences.getString(KEY_FONT, null))
        private set
    var showWallpaper by mutableStateOf(preferences.getBoolean(KEY_WALLPAPER, true))
        private set

    /** Percent of black over the wallpaper. */
    var dim by mutableStateOf(preferences.getInt(KEY_DIM, DEFAULT_DIM))
        private set

    fun setAccountLook(json: String) {
        val look = CalendarLook.from(json)
        if (look == accountLook) return
        accountLook = look
        preferences.edit { putString(KEY_ACCOUNT_LOOK, json) }
    }

    fun change(edit: (CalendarLook) -> CalendarLook) {
        val changed = edit(look)
        ownLook = changed
        preferences.edit { putString(KEY_OWN_LOOK, CalendarJson.encode(changed.fields())) }
    }

    fun followGlance() {
        ownLook = null
        preferences.edit { remove(KEY_OWN_LOOK) }
    }

    fun changeTextSize(value: Int) {
        textSize = value
        preferences.edit { putInt(KEY_TEXT_SIZE, value) }
    }

    fun changeView(value: CalendarView) {
        view = value
        preferences.edit { putString(KEY_VIEW, value.name) }
    }

    fun changeFont(value: String?) {
        font = value
        preferences.edit { putString(KEY_FONT, value) }
    }

    fun toggleWallpaper() {
        showWallpaper = !showWallpaper
        preferences.edit { putBoolean(KEY_WALLPAPER, showWallpaper) }
    }

    fun changeDim(value: Int) {
        dim = value
        preferences.edit { putInt(KEY_DIM, value) }
    }

    companion object {
        const val DEFAULT_TEXT_SIZE = 10
        val TEXT_SIZES = 8..16
        private const val DEFAULT_DIM = 25
        private const val KEY_ACCOUNT_LOOK = "account_look"
        private const val KEY_OWN_LOOK = "own_look"
        private const val KEY_TEXT_SIZE = "text_size"
        // Not "view": everyone starts on Month, which came later than the others.
        private const val KEY_VIEW = "view_2"
        private const val KEY_FONT = "font"
        private const val KEY_WALLPAPER = "wallpaper"
        private const val KEY_DIM = "dim"
    }
}
