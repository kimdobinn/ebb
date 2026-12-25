package dev.ebb.calendar

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// Glance's recurrence rules (CalendarCore/Recurrence.swift), so a task falls on the same days here.

/** 1 = Sunday to 7 = Saturday. */
val LocalDate.weekday: Int get() = dayOfWeek.value % 7 + 1
val LocalDate.isWeekend: Boolean get() = dayOfWeek.value >= 6
private fun LocalDate.daysTo(other: LocalDate) = ChronoUnit.DAYS.between(this, other).toInt()

/**
 * The zero-based place of [date] among the dates the rule makes from [start], or null when it makes
 * none on that date. End conditions and skipped days are not looked at.
 */
fun RepeatRule.occurrenceIndex(date: LocalDate, start: LocalDate): Int? {
    if (date < start) return null
    return when (this) {
        is RepeatRule.Daily -> {
            val every = interval.coerceAtLeast(1)
            val days = start.daysTo(date)
            if (days % every == 0) days / every else null
        }

        RepeatRule.Weekdays -> if (date.isWeekend) null else countWeekdays(start, date)

        is RepeatRule.Weekly -> weeklyIndex(this, date, start)

        is RepeatRule.Monthly -> {
            val every = interval.coerceAtLeast(1)
            val months = (date.year * 12 + date.monthValue) - (start.year * 12 + start.monthValue)
            val target = dayOfMonth.coerceIn(1, date.lengthOfMonth())
            if (months % every != 0 || date.dayOfMonth != target) return null
            val firstTarget = dayOfMonth.coerceIn(1, start.lengthOfMonth())
            months / every - if (firstTarget >= start.dayOfMonth) 0 else 1
        }

        is RepeatRule.Yearly -> {
            if (month !in 1..12 || date.monthValue != month) return null
            if (date.dayOfMonth != day.coerceIn(1, date.lengthOfMonth())) return null
            val firstYear = YearMonth.of(start.year, month)
            val firstDate = firstYear.atDay(day.coerceIn(1, firstYear.lengthOfMonth()))
            date.year - start.year - if (firstDate >= start) 0 else 1
        }
    }
}

private fun weeklyIndex(rule: RepeatRule.Weekly, date: LocalDate, start: LocalDate): Int? {
    val every = rule.interval.coerceAtLeast(1)
    val days = rule.weekdays.filter { it in 1..7 }
    if (date.weekday !in days) return null
    // Each weekday's place in a week that begins on weekStart, 0 being its first day.
    val weekStart = rule.weekStart.takeIf { it in 1..7 } ?: 1
    fun place(weekday: Int) = (weekday - weekStart + 7) % 7
    val places = days.map(::place)
    val startPlace = place(start.weekday)
    val datePlace = place(date.weekday)
    val week = start.minusDays(startPlace.toLong()).daysTo(date.minusDays(datePlace.toLong())) / 7
    if (week % every != 0) return null
    if (week == 0) return places.count { it in startPlace until datePlace }
    return places.count { it >= startPlace } + (week / every - 1) * days.size +
            places.count { it < datePlace }
}

/** Monday to Friday days from [from] up to, not including, [to]. */
private fun countWeekdays(from: LocalDate, to: LocalDate): Int {
    val total = from.daysTo(to)
    val weeks = total / 7
    return weeks * 5 + (weeks * 7 until total).count { !from.plusDays(it.toLong()).isWeekend }
}

/** Whether the task falls on [date] if that day was not skipped. */
fun RepeatingTask.wouldOccur(date: LocalDate): Boolean {
    if (deleted) return false
    val index = rule.occurrenceIndex(date, startDate) ?: return false
    return when (end) {
        RepeatEnd.Never -> true
        is RepeatEnd.OnDate -> date <= end.date
        is RepeatEnd.AfterCount -> index < end.count
    }
}

fun RepeatingTask.occurs(date: LocalDate) = date !in exceptions && wouldOccur(date)
fun RepeatingTask.isSkipped(date: LocalDate) = date in exceptions && wouldOccur(date)

private val WEEKDAY_NAMES = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val MONTH_NAMES = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

/** For example "Every 2 weeks on Mon, Wed". */
val RepeatRule.summary: String
    get() = when (this) {
        is RepeatRule.Daily -> if (interval <= 1) "Every day" else "Every $interval days"
        RepeatRule.Weekdays -> "Every weekday (Mon–Fri)"
        is RepeatRule.Weekly -> {
            val base = if (interval <= 1) "Every week" else "Every $interval weeks"
            val days = weekdays.filter { it in 1..7 }.sortedBy { (it - weekStart + 7) % 7 }
                .joinToString { WEEKDAY_NAMES[it - 1] }
            if (days.isEmpty()) base else "$base on $days"
        }

        is RepeatRule.Monthly ->
            (if (interval <= 1) "Every month" else "Every $interval months") + " on day $dayOfMonth"

        is RepeatRule.Yearly -> "Every year on ${MONTH_NAMES.getOrElse(month - 1) { "?" }} $day"
    }

val RepeatEnd.summary: String
    get() = when (this) {
        RepeatEnd.Never -> "never ends"
        is RepeatEnd.OnDate -> "until $date"
        is RepeatEnd.AfterCount -> if (count == 1) "once" else "$count times"
    }
