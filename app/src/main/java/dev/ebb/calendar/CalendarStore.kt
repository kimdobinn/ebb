package dev.ebb.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds

/** Told of every change made on this phone, to send it to the account. */
interface UploadSink {
    fun upsert(record: Record)
    fun deleteHistory(id: String)
}

/**
 * All calendar data, with Glance's rules for changing it (CalendarCore/CalendarStore.swift): the
 * phone's copy is the source of truth, every committed change keeps the version before it, and
 * other devices' changes merge by [resolve]. Use it on the main thread only.
 */
class CalendarStore(
    private val file: CalendarFile,
    val deviceId: String,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis
) {
    var data by mutableStateOf(CalendarData())
        private set

    /** Completes once the file is read. Nothing may change the data before that. */
    val loaded = CompletableDeferred<Unit>()
    var isLoaded by mutableStateOf(false)
        private set

    var sink: UploadSink? = null

    private var lastTimestamp = 0L

    // Each day being typed in, with the note as it was before.
    private val editSessions = mutableMapOf<String, DayNote?>()
    private val idleCommits = mutableMapOf<String, Job>()

    // Other devices' versions of what is being edited here, waiting for the edit to end.
    private val heldDays = mutableMapOf<String, DayNote>()
    private val heldTodos = mutableMapOf<String, TodoItem>()

    init {
        scope.launch {
            val saved = file.load()
            data = saved
            lastTimestamp = saved.records.maxOfOrNull { it.updatedAt } ?: 0
            isLoaded = true
            loaded.complete(Unit)
        }
    }

    /** The day open in the editor; its text never changes under the cursor. */
    var editingDate: LocalDate? = null
        set(value) {
            val previous = field
            field = value
            if (previous != null && previous != value) releaseHeld(previous.toString())
        }

    var editingTodoId: String? = null
        set(value) {
            val previous = field
            field = value
            if (previous != null && previous != value) {
                heldTodos.remove(previous)?.let { mergeRemote(listOf(it)) }
            }
        }

    // Reading

    fun note(date: LocalDate): DayNote? = data.days[date.toString()]?.takeIf { !it.deleted }

    val activeTasks: List<RepeatingTask>
        get() = data.tasks.values.filter { !it.deleted }
            .sortedWith(compareBy({ it.startDate }, { it.text }, { it.id }))

    /** Newest first. */
    fun history(kind: HistoryKind, id: String): List<HistoryEntry> =
        data.history.filter { it.kind == kind && it.targetId == id && !it.deleted }.asReversed()

    val stickies: List<TodoSticky>
        get() = data.stickies.values.filter { !it.deleted }
            .sortedWith(compareBy({ it.order }, { it.createdAt }, { it.id }))
            .ifEmpty { TodoSticky.DEFAULTS }

    /** Open items by order, then done ones. Items of a removed sticky show on the first. */
    fun todos(stickyId: String): List<TodoItem> {
        val shown = stickies.map { it.id }
        return data.todos.values.filter { item ->
            !item.deleted && stickyId ==
                    if (item.stickyId in shown) item.stickyId else shown.first()
        }.sortedWith(compareBy({ it.done }, { it.order }, { it.createdAt }, { it.id }))
    }

    // Days

    /** Call on every keystroke. The version before is kept once the edit is committed. */
    fun setText(date: LocalDate, text: String) {
        val id = date.toString()
        val current = data.days[id]
        if (id !in editSessions) editSessions[id] = current
        idleCommits.remove(id)?.cancel()
        idleCommits[id] = scope.launch {
            delay(IDLE_COMMIT)
            commitEdits(date)
        }
        if (current != null && !current.deleted && current.text == text) return
        if (current?.deleted != false && text.isEmpty()) return
        val color = current?.takeIf { !it.deleted }?.color
        saveDay(DayNote(date, text, color))
    }

    fun commitEdits(date: LocalDate) {
        val id = date.toString()
        idleCommits.remove(id)?.cancel()
        if (id in editSessions) {
            val original = editSessions.remove(id)
            val before = original?.takeIf { !it.deleted }?.text.orEmpty()
            if (before != note(date)?.text.orEmpty()) keepVersion(original ?: missing(date))
        }
        releaseHeld(id)
    }

    fun commitAllEdits() = editSessions.keys.toList().forEach { commitEdits(LocalDate.parse(it)) }

    fun setColor(date: LocalDate, color: String?) {
        commitEdits(date)
        val current = data.days[date.toString()]
        val live = current?.takeIf { !it.deleted }
        if (live?.color == color) return
        keepVersion(current ?: missing(date))
        saveDay(DayNote(date, live?.text.orEmpty(), color))
    }

    fun setColor(from: LocalDate, through: LocalDate, color: String?) {
        var date = minOf(from, through)
        while (date <= maxOf(from, through)) {
            setColor(date, color)
            date = date.plusDays(1)
        }
    }

    // Repeating tasks

    fun saveTask(task: RepeatingTask) {
        val previous = data.tasks[task.id]
        if (previous != null) {
            if (previous.hasSameContent(task)) return
            keepVersion(previous)
        }
        save(task)
    }

    fun deleteTask(task: RepeatingTask) = saveTask(task.copy(deleted = true))

    fun setSkipped(task: RepeatingTask, date: LocalDate, skipped: Boolean) = saveTask(
        task.copy(
            exceptions = if (skipped) (task.exceptions + date).distinct().sorted()
            else task.exceptions - date
        )
    )

    /** Brings back an earlier version. The current one is kept first, so this can be undone. */
    fun restore(entry: HistoryEntry) {
        entry.dayNote?.let { old ->
            commitEdits(old.date)
            val current = data.days[old.id] ?: missing(old.date)
            val restored = DayNote(old.date, old.text, old.color)
                .let { it.copy(deleted = old.deleted || it.isEmpty) }
            if (current.hasSameContent(restored)) return
            keepVersion(current)
            save(restored)
        }
        entry.repeatingTask?.let(::saveTask)
    }

    fun matchesCurrent(entry: HistoryEntry): Boolean {
        entry.dayNote?.let { old ->
            val current = note(old.date)
            val live = old.takeIf { !it.deleted }
            return current?.text.orEmpty() == live?.text.orEmpty() && current?.color == live?.color
        }
        val task = entry.repeatingTask ?: return false
        return data.tasks[task.id]?.hasSameContent(task) == true
    }

    // To-do list

    fun addTodo(stickyId: String, text: String = "", afterId: String? = null): TodoItem {
        val item = TodoItem(
            text = text,
            stickyId = stickyId,
            order = insertionOrder(stickyId, afterId, excluding = null),
            createdAt = timestamp()
        )
        save(item)
        return item
    }

    fun setTodoText(id: String, text: String) = editTodo(id) { it.copy(text = text) }
    fun setTodoDone(id: String, done: Boolean) = editTodo(id) { it.copy(done = done) }
    fun deleteTodo(id: String) = editTodo(id) { it.copy(deleted = true) }
    fun moveTodo(id: String, stickyId: String) = editTodo(id) {
        it.copy(stickyId = stickyId, order = insertionOrder(stickyId, null, excluding = id))
    }

    fun clearDoneTodos() =
        data.todos.values.filter { it.done && !it.deleted }.forEach { deleteTodo(it.id) }

    private fun editTodo(id: String, change: (TodoItem) -> TodoItem) {
        val item = data.todos[id]?.takeIf { !it.deleted } ?: return
        val changed = change(item)
        if (changed != item) save(changed)
    }

    /** Right after [afterId], or below the last open item and above the done ones. */
    private fun insertionOrder(stickyId: String, afterId: String?, excluding: String?): Double {
        val siblings = todos(stickyId).filter { it.id != excluding }
        val open = siblings.filter { !it.done }
        val index = open.indexOfFirst { it.id == afterId }
        if (index >= 0) {
            val next = open.getOrNull(index + 1) ?: return open[index].order + 1
            return (open[index].order + next.order) / 2
        }
        return (open.maxOfOrNull { it.order } ?: siblings.minOfOrNull { it.order }?.minus(1)
        ?: 0.0) + 1
    }

    fun addSticky(name: String) {
        writeDefaultStickies()
        val shown = stickies
        val used = shown.map { it.color.uppercase() }
        save(
            TodoSticky(
                name = name,
                color = TodoSticky.PALETTE.firstOrNull { it !in used } ?: TodoSticky.PALETTE[0],
                order = shown.maxOf { it.order } + 1,
                createdAt = timestamp()
            )
        )
    }

    fun editSticky(sticky: TodoSticky) {
        writeDefaultStickies()
        val current = data.stickies[sticky.id] ?: return
        save(current.copy(name = sticky.name, color = sticky.color))
    }

    /** Its items move to the first sticky left. The last one stays. */
    fun removeSticky(id: String) {
        val destination = stickies.firstOrNull { it.id != id } ?: return
        writeDefaultStickies()
        todos(id).forEach { moveTodo(it.id, destination.id) }
        data.stickies[id]?.let { save(it.copy(deleted = true)) }
    }

    /** The default stickies are only implied until one changes; then the others must exist too. */
    private fun writeDefaultStickies() {
        if (data.stickies.values.any { !it.deleted }) return
        TodoSticky.DEFAULTS.forEach { save(it.copy(createdAt = timestamp())) }
    }

    // Saving

    private fun missing(date: LocalDate) = DayNote(date, deleted = true, deviceId = deviceId)

    private fun saveDay(note: DayNote) = save(note.copy(deleted = note.isEmpty))

    /** Always later than anything seen, here or from another device. */
    private fun timestamp(): Long {
        lastTimestamp = maxOf(now(), lastTimestamp + 1)
        return lastTimestamp
    }

    private fun save(record: Record) {
        val time = timestamp()
        val stamped = when (record) {
            is DayNote -> record.copy(updatedAt = time, deviceId = deviceId)
            is RepeatingTask -> record.copy(updatedAt = time, deviceId = deviceId)
            is TodoItem -> record.copy(updatedAt = time, deviceId = deviceId)
            is TodoSticky -> record.copy(updatedAt = time, deviceId = deviceId)
            is HistoryEntry -> record
        }
        put(listOf(stamped))
        sink?.upsert(stamped)
    }

    private fun put(records: List<Record>) {
        if (records.isEmpty()) return
        val days = data.days.toMutableMap()
        val tasks = data.tasks.toMutableMap()
        val todos = data.todos.toMutableMap()
        val stickies = data.stickies.toMutableMap()
        val history = records.filterIsInstance<HistoryEntry>().associateBy { it.id }
        records.forEach {
            when (it) {
                is DayNote -> days[it.id] = it
                is RepeatingTask -> tasks[it.id] = it
                is TodoItem -> todos[it.id] = it
                is TodoSticky -> stickies[it.id] = it
                is HistoryEntry -> Unit
            }
        }
        data = CalendarData(
            days = days,
            tasks = tasks,
            history = if (history.isEmpty()) data.history
            else (data.history.filter { it.id !in history } + history.values).sortedBy { it.createdAt },
            todos = todos,
            stickies = stickies
        )
        file.save(data)
    }

    private fun keepVersion(previous: Record) {
        save(HistoryEntry.of(previous, timestamp(), deviceId))
        limitHistory(setOf(previous.id))
    }

    private fun limitHistory(targets: Set<String>) {
        val excess = data.history.filter { it.targetId in targets }
            .groupBy { it.kind to it.targetId }.values
            .flatMap { it.dropLast(HISTORY_LIMIT) }.mapTo(HashSet()) { it.id }
        if (excess.isEmpty()) return
        removeHistory(excess)
        excess.forEach { sink?.deleteHistory(it) }
    }

    private fun removeHistory(ids: Set<String>) {
        if (data.history.none { it.id in ids }) return
        data = data.copy(history = data.history.filter { it.id !in ids })
        file.save(data)
    }

    fun flush() = file.flush()

    // Other devices' changes

    /**
     * Merges documents from the account. A version older than the one here is out of date there, so
     * the one here is sent again. [keepReplaced], for the first comparison after a while away,
     * also keeps this phone's replaced text in the day's history in case it never got through.
     */
    fun mergeRemote(
        remote: List<Record>,
        removedHistory: Set<String> = emptySet(),
        keepReplaced: Boolean = false
    ) {
        val local = data.records.associateBy { it.key }
        val accepted = mutableListOf<Record>()
        val replaced = mutableListOf<DayNote>()
        for (record in remote) {
            if (record is DayNote && isHeld(record.id)) {
                // What is typed from now on must count as later than this version.
                lastTimestamp = maxOf(lastTimestamp, record.updatedAt)
                if (resolve(heldDays[record.id], record) == Resolution.TakeRemote) {
                    heldDays[record.id] = record
                }
                continue
            }
            if (record is TodoItem && record.id == editingTodoId) {
                if (resolve(heldTodos[record.id], record) == Resolution.TakeRemote) {
                    heldTodos[record.id] = record
                }
                continue
            }
            val mine = local[record.key]
            when (resolve(mine, record)) {
                Resolution.TakeRemote -> {
                    accepted += record
                    if (keepReplaced && mine is DayNote && record is DayNote && !mine.deleted &&
                        mine.deviceId == deviceId && !mine.hasSameContent(record)
                    ) {
                        replaced += mine
                    }
                }

                Resolution.KeepLocal -> mine?.let { sink?.upsert(it) }
                Resolution.Same -> Unit
            }
        }
        put(accepted)
        removeHistory(removedHistory)
        lastTimestamp = maxOf(lastTimestamp, accepted.maxOfOrNull { it.updatedAt } ?: 0)
        limitHistory(accepted.filterIsInstance<HistoryEntry>().mapTo(HashSet()) { it.targetId })
        replaced.filter { note ->
            history(HistoryKind.Day, note.id).none { it.dayNote?.hasSameContent(note) == true }
        }.forEach(::keepVersion)
    }

    /** Uses the account's calendar instead of the one here. */
    fun replaceAll(records: List<Record>) {
        idleCommits.values.forEach { it.cancel() }
        idleCommits.clear()
        editSessions.clear()
        heldDays.clear()
        heldTodos.clear()
        data = CalendarData.of(records)
        lastTimestamp = maxOf(lastTimestamp, records.maxOfOrNull { it.updatedAt } ?: 0)
        file.save(data)
        file.flush()
    }

    private fun isHeld(day: String) = day in editSessions || editingDate?.toString() == day

    private fun releaseHeld(day: String) {
        if (isHeld(day)) return
        val remote = heldDays.remove(day) ?: return
        val local = data.days[day]
        when (resolve(local, remote)) {
            Resolution.Same -> Unit
            Resolution.TakeRemote -> {
                if (local != null && local.deviceId == deviceId && !local.hasSameContent(remote)) {
                    keepVersion(local)
                }
                lastTimestamp = maxOf(lastTimestamp, remote.updatedAt)
                put(listOf(remote))
            }

            Resolution.KeepLocal -> {
                if (!remote.deleted && local?.hasSameContent(remote) == false) keepVersion(remote)
                local?.let { sink?.upsert(it) }
            }
        }
    }

    companion object {
        const val HISTORY_LIMIT = 50
        private val IDLE_COMMIT = 5.seconds
    }
}
