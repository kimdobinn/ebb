package dev.ebb.calendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** The dates Glance's own Swift code works out, so both apps always show the same days. */
@RunWith(AndroidJUnit4::class)
class GlanceVectorsTest {
    private val vectors = InstrumentationRegistry.getInstrumentation().context.assets
        .open("glance-vectors.json").use { CalendarJson.decode(it.readBytes().decodeToString())!! }

    @Suppress("UNCHECKED_CAST")
    private fun list(key: String) = vectors[key] as List<Fields>

    @Test
    fun repeatingTasks_fallOnTheSameDays() = list("tasks").forEach { case ->
        val document = case.map("task")!!
        val task = Record.from(SyncCollection.Repeating, "", document) as RepeatingTask
        val from = LocalDate.parse(case.string("from"))
        val dates = (0L..case.int("days")!!).map(from::plusDays).filter(task::occurs)
        assertEquals(document.toString(), case["dates"], dates.map { it.toString() })
        assertEquals(case["summary"], task.rule.summary)
        // Written back exactly as it was read.
        assertEquals(CalendarJson.encode(document), CalendarJson.encode(task.fields()))
    }

    @Test
    fun grids_showTheSameWeeks() = list("grids").forEach { case ->
        val look = CalendarLook(
            displayMode = DisplayMode.entries.first { it.stored == case["mode"] },
            rows = case.int("rows")!!,
            columns = ColumnMode.entries.first { it.stored == case["columns"] },
            firstWeekday = case.int("firstWeekday")!!,
            weekNumbers = WeekNumberMode.entries.first { it.stored == case["weekNumberMode"] },
            academicStart = LocalDate.of(2026, 9, 1),
            pastWeeks = case.int("pastWeeks")!!
        )
        val anchor = LocalDate.parse(case.string("anchor"))
        val first = CalendarGrid.firstWeek(anchor, look)
        val weeks = List(CalendarGrid.rowCount(anchor, look)) {
            val week = CalendarGrid.week(first.plusWeeks(it.toLong()), look)
            mapOf("days" to week.days.map { day -> day.toString() }, "number" to week.number)
        }
        assertEquals(case.toString(), case["weeks"], weeks)
        assertEquals(case["next"], CalendarGrid.shifted(anchor, 1, look).toString())
    }
}
