package dev.ebb.standby

import android.text.format.DateFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object Format {
    /** 09:41 on a 24-hour clock, 9:41 on a 12-hour one. */
    fun time(now: LocalDateTime, use24Hour: Boolean): String =
        if (use24Hour) "%02d:%02d".format(now.hour, now.minute) else "%d:%02d".format(hour12(now.hour), now.minute)

    fun hours(now: LocalDateTime, use24Hour: Boolean): String =
        if (use24Hour) "%02d".format(now.hour) else hour12(now.hour).toString()

    fun minutes(now: LocalDateTime): String = "%02d".format(now.minute)

    /** The time as read out. */
    fun spoken(now: LocalDateTime, use24Hour: Boolean): String =
        if (use24Hour) time(now, true) else "${time(now, false)} ${amPm(now)}"

    fun amPm(now: LocalDateTime): String = if (now.hour < 12) "AM" else "PM"

    /** Thursday, December 17 in the phone's language and order. */
    fun date(now: LocalDateTime, skeleton: String = "EEEEMMMMd"): String {
        val locale = Locale.getDefault()
        return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(now)
    }

    private fun hour12(hour: Int) = (hour % 12).let { if (it == 0) 12 else it }
}
