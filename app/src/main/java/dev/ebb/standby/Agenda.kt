package dev.ebb.standby

import androidx.compose.ui.graphics.Color
import dev.ebb.calendar.CalendarStore
import dev.ebb.calendar.occurs
import dev.ebb.calendar.parseHex
import java.time.LocalDate

/** What Glance has on a day: its repeating tasks, then its note. */
fun CalendarStore.linesOn(date: LocalDate): List<String> =
    activeTasks.filter { it.occurs(date) }.map { it.text } +
            note(date)?.displayLines.orEmpty().filter { it.isNotEmpty() }

data class AgendaLine(val date: LocalDate, val text: String, val color: Color?)

/** The next [limit] lines in Glance, from [today] through the coming week. */
fun CalendarStore.upcoming(today: LocalDate, limit: Int): List<AgendaLine> =
    (0L..6L).asSequence().map(today::plusDays).flatMap { date ->
        val color = parseHex(note(date)?.color)
        linesOn(date).map { AgendaLine(date, it, color) }
    }.take(limit).toList()
