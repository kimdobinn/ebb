package dev.ebb.calendar

import android.util.AtomicFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

/** Everything the calendar holds, deleted documents included (their tombstones sync). */
data class CalendarData(
    val days: Map<String, DayNote> = emptyMap(),
    val tasks: Map<String, RepeatingTask> = emptyMap(),
    /** Oldest first. */
    val history: List<HistoryEntry> = emptyList(),
    val todos: Map<String, TodoItem> = emptyMap(),
    val stickies: Map<String, TodoSticky> = emptyMap()
) {
    val records: List<Record>
        get() = days.values + tasks.values + history + todos.values + stickies.values

    val isEmpty: Boolean
        get() = days.isEmpty() && tasks.isEmpty() && history.isEmpty() && todos.isEmpty() &&
                stickies.isEmpty()

    fun of(collection: SyncCollection): Collection<Record> = when (collection) {
        SyncCollection.Days -> days.values
        SyncCollection.Repeating -> tasks.values
        SyncCollection.History -> history
        SyncCollection.Todos -> todos.values
        SyncCollection.Stickies -> stickies.values
    }

    companion object {
        fun of(records: List<Record>) = CalendarData(
            days = records.filterIsInstance<DayNote>().associateBy { it.id },
            tasks = records.filterIsInstance<RepeatingTask>().associateBy { it.id },
            history = records.filterIsInstance<HistoryEntry>().sortedBy { it.createdAt },
            todos = records.filterIsInstance<TodoItem>().associateBy { it.id },
            stickies = records.filterIsInstance<TodoSticky>().associateBy { it.id }
        )
    }
}

/** The calendar on this phone, as one JSON file in the shape of Glance's data.json. */
class CalendarFile(private val file: File, private val scope: CoroutineScope) {
    private val atomicFile = AtomicFile(file)
    private val writeLock = Mutex()
    private var pending: CalendarData? = null
    private var saveJob: Job? = null

    suspend fun load(): CalendarData = withContext(Dispatchers.IO) {
        // AtomicFile restores its backup after an interrupted write.
        val json = try {
            atomicFile.readFully().decodeToString()
        } catch (_: IOException) {
            return@withContext CalendarData()
        }
        val fields = CalendarJson.decode(json)
        if (fields == null) {
            // Never write over data that could not be read.
            Timber.e("Unreadable calendar file moved aside")
            file.renameTo(File(file.path + ".unreadable-" + System.currentTimeMillis()))
            return@withContext CalendarData()
        }
        CalendarData.of(SyncCollection.entries.flatMap { collection ->
            (fields[collection.path] as? List<*>).orEmpty().mapNotNull {
                @Suppress("UNCHECKED_CAST")
                val document = it as? Fields ?: return@mapNotNull null
                Record.from(collection, document.string("id").orEmpty(), document)
            }
        })
    }

    /** Saves soon, so typing does not write the file on every key. */
    fun save(data: CalendarData) {
        pending = data
        if (saveJob?.isActive == true) return
        saveJob = scope.launch {
            delay(SAVE_DELAY)
            write()
        }
    }

    /** Saves what is waiting now. */
    fun flush() {
        if (pending == null) return
        saveJob?.cancel()
        saveJob = scope.launch { write() }
    }

    private suspend fun write() {
        val data = pending ?: return
        pending = null
        withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
            writeLock.withLock {
                val json = CalendarJson.encode(
                    mapOf("schemaVersion" to 1) + SyncCollection.entries.associate { collection ->
                        collection.path to data.of(collection).map { it.fields() }
                    }
                )
                try {
                    val stream = atomicFile.startWrite()
                    try {
                        stream.write(json.encodeToByteArray())
                        atomicFile.finishWrite(stream)
                    } catch (error: IOException) {
                        atomicFile.failWrite(stream)
                        throw error
                    }
                } catch (error: IOException) {
                    Timber.e(error, "Calendar not saved")
                }
            }
        }
        // Changed again while writing.
        if (pending != null) write()
    }

    private companion object {
        val SAVE_DELAY = 400.milliseconds
    }
}
