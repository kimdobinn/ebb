package dev.ebb.calendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.ebb.calendar.ui.WeekScroll
import dev.ebb.calendar.ui.daysShown
import dev.ebb.standby.linesOn
import dev.ebb.standby.upcoming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class CalendarStoreTest {
    private val day = LocalDate.of(2026, 12, 25)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val path = File(
        InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "store-test.json"
    ).also { it.delete() }
    private var clock = 1000L
    private val sent = mutableListOf<Record>()

    @After
    fun tearDown() {
        scope.cancel()
        path.delete()
    }

    private fun test(block: suspend (CalendarStore) -> Unit) = runBlocking(Dispatchers.Main) {
        val store = open()
        store.sink = object : UploadSink {
            override fun upsert(record: Record) {
                sent += record
            }

            override fun deleteHistory(id: String) = Unit
        }
        block(store)
    }

    private suspend fun open() =
        CalendarStore(CalendarFile(path, scope), "android-a", scope) { clock }
            .also { it.loaded.await() }

    @Test
    fun typing_keepsOneVersionPerEdit() = test { store ->
        store.setText(day, "a")
        store.setText(day, "ab")
        store.commitEdits(day)
        store.setText(day, "abc")
        store.commitEdits(day)
        val versions = store.history(HistoryKind.Day, day.toString())
        assertEquals(listOf("ab", ""), versions.map { it.dayNote!!.text })
        store.restore(versions.first())
        assertEquals("ab", store.note(day)?.text)
        assertEquals("abc", store.history(HistoryKind.Day, day.toString()).first().dayNote!!.text)
    }

    @Test
    fun emptyDay_isDeletedUnlessColored() = test { store ->
        store.setText(day, "a")
        store.setText(day, "")
        assertNull(store.note(day))
        assertTrue(store.data.days.getValue(day.toString()).deleted)
        store.setColor(day, "#FFB3B3")
        store.setText(day, "b")
        store.setText(day, "")
        assertEquals("#FFB3B3", store.note(day)?.color)
    }

    @Test
    fun newerVersionWins_andAnOlderOneIsSentAgain() = test { store ->
        store.setText(day, "mine")
        store.commitEdits(day)
        sent.clear()
        store.mergeRemote(listOf(DayNote(day, "older", updatedAt = 5, deviceId = "mac-b")))
        assertEquals("mine", store.note(day)?.text)
        assertEquals(listOf("mine"), sent.map { (it as DayNote).text })
        store.mergeRemote(listOf(DayNote(day, "newer", updatedAt = 9_000, deviceId = "mac-b")))
        assertEquals("newer", store.note(day)?.text)
        // Anything written here next must count as later, though this clock is behind.
        store.setText(day, "after")
        assertTrue(store.data.days.getValue(day.toString()).updatedAt > 9_000)
    }

    @Test
    fun remoteChange_waitsWhileTheDayIsEdited_andNothingIsLost() = test { store ->
        store.editingDate = day
        store.setText(day, "typing")
        store.mergeRemote(listOf(DayNote(day, "from the Mac", updatedAt = 9_000, deviceId = "mac-b")))
        assertEquals("typing", store.note(day)?.text)
        store.setText(day, "typing more")
        store.editingDate = null
        store.commitEdits(day)
        assertEquals("typing more", store.note(day)?.text)
        assertTrue(store.history(HistoryKind.Day, day.toString())
            .any { it.dayNote?.text == "from the Mac" })
    }

    @Test
    fun replacedText_isKeptOnTheFirstComparison() = test { store ->
        store.setText(day, "never sent")
        store.commitEdits(day)
        store.mergeRemote(
            listOf(DayNote(day, "newer", updatedAt = 9_000, deviceId = "mac-b")), keepReplaced = true
        )
        assertEquals("newer", store.note(day)?.text)
        assertEquals("never sent", store.history(HistoryKind.Day, day.toString()).first().dayNote?.text)
    }

    @Test
    fun history_keepsFiftyVersions() = test { store ->
        repeat(60) {
            store.setText(day, "v$it")
            store.commitEdits(day)
        }
        assertEquals(50, store.history(HistoryKind.Day, day.toString()).size)
        assertEquals("v58", store.history(HistoryKind.Day, day.toString()).first().dayNote?.text)
    }

    @Test
    fun todos_insertMoveAndSink() = test { store ->
        val first = store.addTodo("p0", "one")
        store.addTodo("p0", "three")
        store.addTodo("p0", "two", afterId = first.id)
        assertEquals(listOf("one", "two", "three"), store.todos("p0").map { it.text })
        store.setTodoDone(first.id, true)
        assertEquals(listOf("two", "three", "one"), store.todos("p0").map { it.text })
        store.removeSticky("p0")
        assertEquals(listOf("two", "three", "one"), store.todos("p1").map { it.text })
        assertEquals(listOf("p1", "p2"), store.stickies.map { it.id })
    }

    @Test
    fun everything_survivesARestart() = test { store ->
        store.setText(day, "한글 ✓ \"quotes\"\n\nthird / line")
        store.setColor(day, "#CBFB91")
        store.saveTask(RepeatingTask(text = "gym", rule = RepeatRule.Weekly(2, setOf(2, 4), 2), startDate = day))
        store.addTodo("p1", "later")
        store.addSticky("New")
        val before = store.data
        store.flush()
        withContext(Dispatchers.IO) { delay(700) }
        val after = open().data
        assertEquals(before.records.associateBy { it.key }, after.records.associateBy { it.key })
    }

    @Test
    fun standbyShowsTheComingDays() = test { store ->
        store.loaded.await()
        store.setText(day, "Christmas\n\nCall home")
        store.setText(day.plusDays(2), "Laundry")
        store.setText(day.plusDays(7), "Too far")
        assertEquals(listOf("Christmas", "Call home"), store.linesOn(day))
        assertEquals(
            listOf(day to "Christmas", day to "Call home", day.plusDays(2) to "Laundry"),
            store.upcoming(day, limit = 9).map { it.date to it.text }
        )
        assertEquals(1, store.upcoming(day, limit = 1).size)
    }

    @Test
    fun aLargeWeekIsOneScreen() {
        val look = CalendarLook(displayMode = DisplayMode.FullMonth, rows = 6, pastWeeks = 3).oneWeek()
        assertEquals(1, CalendarGrid.rowCount(day, look))
        assertEquals(LocalDate.of(2026, 12, 21), CalendarGrid.firstWeek(day, look))
        assertEquals(day.plusWeeks(1), CalendarGrid.shifted(day, 1, look))
    }

    @Test
    fun largeViewsMoveARowAtATime() {
        val look = CalendarLook().oneWeek()
        val scroll = WeekScroll(day)
        fun move(view: CalendarView, rows: Int, weekRows: Int): Pair<LocalDate, LocalDate> {
            scroll.dragBy(-100f * rows, 100f, look, weekRows)
            return view.daysShown(scroll, look)
        }
        val monday = LocalDate.of(2026, 12, 21)
        assertEquals(monday to monday.plusDays(6), CalendarView.Planner.daysShown(scroll, look))
        assertEquals(monday.plusDays(2) to monday.plusDays(8), move(CalendarView.Planner, 1, 4))
        // The row with the to-do list has one day, so the next week starts at the left again.
        assertEquals(monday.plusDays(6) to monday.plusDays(12), move(CalendarView.Planner, 2, 4))
        assertEquals(monday.plusDays(7) to monday.plusDays(13), move(CalendarView.Planner, 1, 4))
        assertEquals(monday to monday.plusDays(6), move(CalendarView.Planner, -4, 4))
        assertEquals(monday.plusDays(1) to monday.plusDays(7), move(CalendarView.Days, 1, 7))
        assertEquals(monday.plusDays(-2) to monday.plusDays(4), move(CalendarView.Days, -3, 7))
    }
}
