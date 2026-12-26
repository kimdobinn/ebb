package dev.ebb.calendar

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields

enum class DisplayMode(val stored: String, val label: String) {
    /** Rolling weeks that flow across months, starting at the current one. */
    CrossMonth("crossMonth", "Rolling weeks"),
    FullMonth("fullMonth", "Full month")
}

enum class ColumnMode(val stored: String, val label: String) {
    SevenDays("sevenDays", "7 days"), SixDays("sixDays", "Mon–Sat"), FiveDays("fiveDays", "Mon–Fri");

    fun shows(date: LocalDate) = when (this) {
        SevenDays -> true
        SixDays -> date.weekday != 1
        FiveDays -> !date.isWeekend
    }
}

enum class WeekNumberMode(val stored: String, val label: String) {
    Off("off", "Off"), Iso("iso", "ISO"), Academic("academic", "Academic")
}

data class GridWeek(
    /** First day of the full week, even when its column is hidden. */
    val start: LocalDate,
    val days: List<LocalDate>,
    val number: Int?
)

/** Which weeks the calendar shows (Glance's CalendarCore/CalendarGrid.swift). */
object CalendarGrid {
    private const val AUTO_ROWS = 5

    fun weekStart(date: LocalDate, look: CalendarLook): LocalDate =
        date.minusDays(((date.weekday - look.firstWeekday + 7) % 7).toLong())

    /** The first row for [anchor]. */
    fun firstWeek(anchor: LocalDate, look: CalendarLook): LocalDate = when (look.displayMode) {
        DisplayMode.CrossMonth -> weekStart(anchor, look).minusWeeks(look.pastWeeks.toLong())
        DisplayMode.FullMonth -> {
            val first = anchor.withDayOfMonth(1)
            // Skip a week whose only days in this month are in hidden columns.
            generateSequence(weekStart(first, look)) { it.plusWeeks(1) }.first { start ->
                (0L..6L).any { i ->
                    start.plusDays(i).let { it >= first && look.columns.shows(it) }
                }
            }
        }
    }

    fun rowCount(anchor: LocalDate, look: CalendarLook): Int {
        if (look.rows > 0) return look.rows.coerceIn(1, 8)
        if (look.displayMode == DisplayMode.CrossMonth) return AUTO_ROWS
        val first = firstWeek(anchor, look)
        val last = anchor.withDayOfMonth(anchor.lengthOfMonth())
        return generateSequence(first) { it.plusWeeks(1) }.takeWhile { it <= last }
            .count { start ->
                (0L..6L).any { i ->
                    start.plusDays(i)
                        .let { it.month == anchor.month && look.columns.shows(it) }
                }
            }.coerceAtLeast(AUTO_ROWS)
    }

    fun week(start: LocalDate, look: CalendarLook) = GridWeek(
        start = start,
        days = (0L..6L).map(start::plusDays).filter(look.columns::shows),
        number = weekNumber(start, look)
    )

    private fun weekNumber(start: LocalDate, look: CalendarLook): Int? = when (look.weekNumbers) {
        WeekNumberMode.Off -> null
        // The Monday, so a row that starts on Sunday is numbered by the rest of its days.
        WeekNumberMode.Iso -> (if (look.firstWeekday == 2) start else start.plusDays(1))
            .get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)

        WeekNumberMode.Academic -> {
            val days = ChronoUnit.DAYS.between(weekStart(look.academicStart, look), start)
            if (days < 0) null else (days / 7 + 1).toInt()
        }
    }

    /** The anchor after pressing next ([steps] 1) or previous (-1): a screen of weeks, or a month. */
    fun shifted(anchor: LocalDate, steps: Int, look: CalendarLook): LocalDate =
        when (look.displayMode) {
            DisplayMode.CrossMonth -> anchor.plusWeeks(steps.toLong() * rowCount(anchor, look))
            DisplayMode.FullMonth -> anchor.withDayOfMonth(1).plusMonths(steps.toLong())
        }
}
