package dev.ebb.calendar

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.ebb.calendar.ui.Chip
import dev.ebb.calendar.ui.ChipFit
import dev.ebb.calendar.ui.chipColor
import dev.ebb.calendar.ui.chipsOf
import dev.ebb.calendar.ui.fitChips
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthTest {
    private val day = LocalDate.of(2027, 1, 5)

    @Test
    fun everyLineIsABox() {
        val note = DayNote(day, "과외 7시\n\n  대현 김포  \r\nDentist\n \n")
        val task = RepeatingTask(text = "Gym", rule = RepeatRule.Weekdays, startDate = day)
        assertEquals(
            listOf(Chip("Gym", repeating = true), Chip("과외 7시"), Chip("대현 김포"), Chip("Dentist")),
            chipsOf(note, listOf(task))
        )
        assertEquals(emptyList<Chip>(), chipsOf(null, emptyList()))
    }

    @Test
    fun todayIsAlwaysInTheSecondOfFiveWeeks() {
        val look = CalendarLook(rows = 3, pastWeeks = 0, displayMode = DisplayMode.FullMonth).month()
        // A month of six weeks, one of four, and the last day of a year.
        for (today in listOf(LocalDate.of(2027, 5, 31), LocalDate.of(2027, 2, 1), LocalDate.of(2026, 12, 31))) {
            assertEquals(5, CalendarGrid.rowCount(today, look))
            val second = CalendarGrid.week(CalendarGrid.firstWeek(today, look).plusWeeks(1), look)
            assertTrue("$today", today in second.days)
        }
    }

    @Test
    fun longBoxesAreCutBeforeAnyIsLeftOut() {
        fun fit(room: Float, vararg wanted: Int) = fitChips(wanted.toList(), room, 10f, 2f, 2f)
        assertEquals(ChipFit(2, 3), fit(100f, 3, 1))
        // 3 + 1 lines take 46, 2 + 1 take 36, 1 + 1 take 26.
        assertEquals(ChipFit(2, 2), fit(45f, 3, 1))
        assertEquals(ChipFit(2, 1), fit(26f, 3, 1))
        // Not even one line each: some are shown and the rest counted.
        assertEquals(ChipFit(2, 1), fit(40f, 1, 1, 1, 1))
        // With the count beside them there is room for one more.
        assertEquals(ChipFit(3, 1), fitChips(listOf(1, 1, 1, 1), 40f, 10f, 2f, 2f, elsewhere = true))
        assertEquals(ChipFit(0, 1), fit(5f, 1))
        assertEquals(0, fit(50f).shown)
    }

    @Test
    fun whiteTextReadsOnEveryColour() {
        val colors = listOf(
            "#F12424", "#FF9500", "#FFCC00", "#34C759", "#20B2AA", "#007AFF", "#5856D6", "#AF52DE",
            "#FF2D55", "#A2845E", "#8E8E93", "#FFB3B3", "#FFD3A8", "#FFF1A8", "#CBFB91", "#B4EBD9",
            "#B5CEF6", "#D4CDF0", "#DDA0DD", "#FFB8C9", "#E6D5B8", "#D1D1D6", "#FFFFFF", "#000000"
        )
        val hard = colors.filter { 1.05f / (chipColor(parseHex(it)!!).luminance() + 0.05f) < 4.4f }
        assertTrue("Hard to read: $hard", hard.isEmpty())
        assertEquals(Color(0xFF000000), chipColor(Color.Black))
    }
}
