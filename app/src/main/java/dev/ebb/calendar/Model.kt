package dev.ebb.calendar

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

// Glance's documents (kimdobinn/glance, CalendarCore/Models.swift and docs/FIREBASE.md). Field
// names, types and defaults are the contract every Glance client shares, so keep them exactly.

typealias Fields = Map<String, Any?>

enum class SyncCollection(val path: String) {
    Days("days"), Repeating("repeating"), History("history"), Todos("todos"), Stickies("stickies")
}

data class RecordKey(val collection: SyncCollection, val id: String)

/** One synced document. */
sealed interface Record {
    val id: String
    val updatedAt: Long
    val deviceId: String
    val collection: SyncCollection
    val key: RecordKey get() = RecordKey(collection, id)

    /** The document's fields as Firestore and data.json hold them; absent optionals are left out. */
    fun fields(): Map<String, Any>

    companion object {
        /** Null for a document that cannot be read, which is then left alone. */
        fun from(collection: SyncCollection, documentId: String, fields: Fields): Record? = try {
            when (collection) {
                SyncCollection.Days -> DayNote.from(documentId, fields)
                SyncCollection.Repeating -> RepeatingTask.from(documentId, fields)
                SyncCollection.History -> HistoryEntry.from(documentId, fields)
                SyncCollection.Todos -> TodoItem.from(documentId, fields)
                SyncCollection.Stickies -> TodoSticky.from(documentId, fields)
            }
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: DateTimeParseException) {
            null
        }
    }
}

data class DayNote(
    val date: LocalDate,
    /** Lines separated by \n; each line is a task. */
    val text: String = "",
    /** #RRGGBB, or null. */
    val color: String? = null,
    override val updatedAt: Long = 0,
    val deleted: Boolean = false,
    override val deviceId: String = ""
) : Record {
    override val id: String get() = date.toString()
    override val collection get() = SyncCollection.Days
    val isEmpty: Boolean get() = text.isEmpty() && color == null

    /** The lines as typed: blank lines in between are kept (as ""), those at the end dropped. */
    val displayLines: List<String>
        get() = text.split("\n").map { if (it.isBlank()) "" else it }.dropLastWhile { it.isEmpty() }

    fun hasSameContent(other: DayNote) =
        text == other.text && color == other.color && deleted == other.deleted

    override fun fields() = buildMap<String, Any> {
        put("id", id)
        put("date", id)
        put("text", text)
        color?.let { put("color", it) }
        putSync(updatedAt, deleted, deviceId)
    }

    companion object {
        fun from(id: String, f: Fields) = DayNote(
            date = LocalDate.parse(f.string("date") ?: id),
            text = f.string("text").orEmpty(),
            color = f.string("color"),
            updatedAt = f.long("updatedAt") ?: 0,
            deleted = f.bool("deleted"),
            deviceId = f.string("deviceId").orEmpty()
        )
    }
}

/** How a repeating task recurs. Weekdays are 1 = Sunday to 7 = Saturday. */
sealed interface RepeatRule {
    data class Daily(val interval: Int) : RepeatRule
    data object Weekdays : RepeatRule

    /** [weekStart] is the day a week begins on when counting "every N weeks" (iCalendar's WKST). */
    data class Weekly(val interval: Int, val weekdays: Set<Int>, val weekStart: Int = 1) : RepeatRule
    data class Monthly(val interval: Int, val dayOfMonth: Int) : RepeatRule
    data class Yearly(val month: Int, val day: Int) : RepeatRule

    fun fields(): Map<String, Any> = when (this) {
        is Daily -> mapOf("kind" to "daily", "interval" to interval.toLong())
        Weekdays -> mapOf("kind" to "weekdays")
        is Weekly -> mapOf(
            "kind" to "weekly",
            "interval" to interval.toLong(),
            "weekdays" to weekdays.sorted().map { it.toLong() },
            "weekStart" to weekStart.toLong()
        )

        is Monthly -> mapOf(
            "kind" to "monthly", "interval" to interval.toLong(), "dayOfMonth" to dayOfMonth.toLong()
        )

        is Yearly -> mapOf("kind" to "yearly", "month" to month.toLong(), "day" to day.toLong())
    }

    companion object {
        fun from(f: Fields): RepeatRule {
            val interval = (f.int("interval") ?: 1).coerceAtLeast(1)
            return when (f.string("kind")) {
                "daily" -> Daily(interval)
                "weekdays" -> Weekdays
                "weekly" -> Weekly(
                    interval,
                    (f["weekdays"] as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toInt() }.toSet(),
                    f.int("weekStart")?.takeIf { it in 1..7 } ?: 1
                )

                "monthly" -> Monthly(interval, requireNotNull(f.int("dayOfMonth")))
                "yearly" -> Yearly(requireNotNull(f.int("month")), requireNotNull(f.int("day")))
                else -> throw IllegalArgumentException("Unknown repeat rule")
            }
        }
    }
}

sealed interface RepeatEnd {
    data object Never : RepeatEnd
    data class OnDate(val date: LocalDate) : RepeatEnd

    /** Counts every occurrence the rule makes, skipped ones included. */
    data class AfterCount(val count: Int) : RepeatEnd

    fun fields(): Map<String, Any> = when (this) {
        Never -> mapOf("kind" to "never")
        is OnDate -> mapOf("kind" to "onDate", "date" to date.toString())
        is AfterCount -> mapOf("kind" to "afterCount", "count" to count.toLong())
    }

    companion object {
        fun from(f: Fields?): RepeatEnd = when (f?.string("kind")) {
            null, "never" -> Never
            "onDate" -> OnDate(LocalDate.parse(requireNotNull(f.string("date"))))
            "afterCount" -> AfterCount(requireNotNull(f.int("count")))
            else -> throw IllegalArgumentException("Unknown repeat end")
        }
    }
}

data class RepeatingTask(
    override val id: String = newId(),
    val text: String,
    val rule: RepeatRule,
    val startDate: LocalDate,
    val end: RepeatEnd = RepeatEnd.Never,
    /** Days skipped with "Skip this day". */
    val exceptions: List<LocalDate> = emptyList(),
    override val updatedAt: Long = 0,
    val deleted: Boolean = false,
    override val deviceId: String = ""
) : Record {
    override val collection get() = SyncCollection.Repeating

    fun hasSameContent(other: RepeatingTask) =
        text == other.text && rule == other.rule && startDate == other.startDate &&
                end == other.end && exceptions.toSet() == other.exceptions.toSet() &&
                deleted == other.deleted

    override fun fields() = buildMap<String, Any> {
        put("id", id)
        put("text", text)
        put("rule", rule.fields())
        put("startDate", startDate.toString())
        put("end", end.fields())
        put("exceptions", exceptions.map { it.toString() })
        putSync(updatedAt, deleted, deviceId)
    }

    companion object {
        fun from(id: String, f: Fields) = RepeatingTask(
            id = f.string("id") ?: id,
            text = f.string("text").orEmpty(),
            rule = RepeatRule.from(requireNotNull(f.map("rule"))),
            startDate = LocalDate.parse(requireNotNull(f.string("startDate"))),
            end = RepeatEnd.from(f.map("end")),
            exceptions = (f["exceptions"] as? List<*>).orEmpty()
                .filterIsInstance<String>().map(LocalDate::parse),
            updatedAt = f.long("updatedAt") ?: 0,
            deleted = f.bool("deleted"),
            deviceId = f.string("deviceId").orEmpty()
        )
    }
}

enum class HistoryKind(val stored: String) { Day("day"), Repeating("repeating") }

/** The version of a day or repeating task from before a change. */
data class HistoryEntry(
    override val id: String = newId(),
    val kind: HistoryKind,
    /** The date for a day, the task's id otherwise. */
    val targetId: String,
    /** The previous document as a JSON string. */
    val snapshot: String,
    val createdAt: Long,
    override val updatedAt: Long = createdAt,
    val deleted: Boolean = false,
    override val deviceId: String = ""
) : Record {
    override val collection get() = SyncCollection.History

    val dayNote: DayNote?
        get() = if (kind == HistoryKind.Day) decode() as? DayNote else null
    val repeatingTask: RepeatingTask?
        get() = if (kind == HistoryKind.Repeating) decode() as? RepeatingTask else null

    private fun decode(): Record? = CalendarJson.decode(snapshot)?.let {
        Record.from(
            if (kind == HistoryKind.Day) SyncCollection.Days else SyncCollection.Repeating, targetId, it
        )
    }

    /** What the version says, for a list of versions. */
    val fullText: String
        get() {
            val day = dayNote
            val task = repeatingTask
            val text = day?.text ?: task?.let { "${it.text}\n${it.rule.summary}" } ?: ""
            return when {
                text.isNotBlank() -> text
                day?.deleted ?: task?.deleted ?: false -> "(deleted)"
                else -> "(empty)"
            }
        }

    override fun fields() = buildMap<String, Any> {
        put("id", id)
        put("targetKind", kind.stored)
        put("targetId", targetId)
        put("snapshot", snapshot)
        put("createdAt", createdAt)
        putSync(updatedAt, deleted, deviceId)
    }

    companion object {
        fun of(previous: Record, createdAt: Long, deviceId: String) = HistoryEntry(
            kind = if (previous is DayNote) HistoryKind.Day else HistoryKind.Repeating,
            targetId = previous.id,
            snapshot = CalendarJson.encode(previous.fields()),
            createdAt = createdAt,
            deviceId = deviceId
        )

        fun from(id: String, f: Fields): HistoryEntry {
            val createdAt = requireNotNull(f.long("createdAt"))
            return HistoryEntry(
                id = f.string("id") ?: id,
                kind = HistoryKind.entries.firstOrNull { it.stored == f.string("targetKind") }
                    ?: throw IllegalArgumentException("Unknown history kind"),
                targetId = requireNotNull(f.string("targetId")),
                snapshot = requireNotNull(f.string("snapshot")),
                createdAt = createdAt,
                updatedAt = f.long("updatedAt") ?: createdAt,
                deleted = f.bool("deleted"),
                deviceId = f.string("deviceId").orEmpty()
            )
        }
    }
}

/** One named section of the to-do list. */
data class TodoSticky(
    override val id: String = newId(),
    val name: String,
    val color: String,
    val order: Double = 0.0,
    val createdAt: Long = 0,
    override val updatedAt: Long = 0,
    val deleted: Boolean = false,
    override val deviceId: String = ""
) : Record {
    override val collection get() = SyncCollection.Stickies

    override fun fields() = buildMap<String, Any> {
        put("id", id)
        put("name", name)
        put("color", color)
        put("order", order.asNumber())
        put("createdAt", createdAt)
        putSync(updatedAt, deleted, deviceId)
    }

    companion object {
        /** Shown while no sticky exists, and written on the first change to any of them. */
        val DEFAULTS = listOf(
            TodoSticky("p0", "Urgent", "#FF5F57", 0.0),
            TodoSticky("p1", "Soon", "#FFCC00", 1.0),
            TodoSticky("p2", "No rush", "#8E8E93", 2.0)
        )
        val PALETTE = listOf(
            "#FF5F57", "#FFCC00", "#8E8E93", "#34C759", "#0A84FF", "#BF5AF2", "#FF9F0A", "#64D2FF",
            "#FF375F"
        )

        fun from(id: String, f: Fields): TodoSticky {
            val updatedAt = f.long("updatedAt") ?: 0
            return TodoSticky(
                id = id,
                name = f.string("name").orEmpty(),
                color = f.string("color") ?: PALETTE[2],
                order = f.double("order"),
                createdAt = f.long("createdAt") ?: updatedAt,
                updatedAt = updatedAt,
                deleted = f.bool("deleted"),
                deviceId = f.string("deviceId").orEmpty()
            )
        }
    }
}

data class TodoItem(
    override val id: String = newId(),
    val text: String = "",
    val stickyId: String,
    val done: Boolean = false,
    /** Ascending within a sticky; fractions go between two items. Done items show last. */
    val order: Double = 0.0,
    val createdAt: Long = 0,
    override val updatedAt: Long = 0,
    val deleted: Boolean = false,
    override val deviceId: String = ""
) : Record {
    override val collection get() = SyncCollection.Todos

    override fun fields() = buildMap<String, Any> {
        put("id", id)
        put("text", text)
        put("stickyId", stickyId)
        put("done", done)
        put("order", order.asNumber())
        put("createdAt", createdAt)
        putSync(updatedAt, deleted, deviceId)
    }

    companion object {
        fun from(id: String, f: Fields): TodoItem {
            val updatedAt = f.long("updatedAt") ?: 0
            return TodoItem(
                id = id,
                text = f.string("text").orEmpty(),
                // Items from before stickies existed only have a priority.
                stickyId = f.string("stickyId")?.takeIf { it.isNotEmpty() }
                    ?: "p${(f.int("priority") ?: 0).coerceIn(0, 2)}",
                done = f.bool("done"),
                order = f.double("order"),
                createdAt = f.long("createdAt") ?: updatedAt,
                updatedAt = updatedAt,
                deleted = f.bool("deleted"),
                deviceId = f.string("deviceId").orEmpty()
            )
        }
    }
}

/** The larger [Record.updatedAt] wins; equal times go to the larger device id. */
enum class Resolution { Same, TakeRemote, KeepLocal }

fun resolve(local: Record?, remote: Record): Resolution = when {
    local == null || remote.updatedAt > local.updatedAt -> Resolution.TakeRemote
    remote.updatedAt < local.updatedAt -> Resolution.KeepLocal
    remote.deviceId == local.deviceId -> Resolution.Same
    remote.deviceId > local.deviceId -> Resolution.TakeRemote
    else -> Resolution.KeepLocal
}

object CalendarJson {
    fun encode(fields: Map<String, Any?>): String = (wrap(fields) as JSONObject).toString()

    fun decode(json: String): Map<String, Any?>? = try {
        toMap(JSONObject(json))
    } catch (_: org.json.JSONException) {
        null
    }

    // Keys sorted, as Glance writes them.
    private fun wrap(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is Map<*, *> -> JSONObject().apply {
            value.entries.sortedBy { it.key as String }.forEach { put(it.key as String, wrap(it.value)) }
        }

        is List<*> -> JSONArray().apply { value.forEach { put(wrap(it)) } }
        else -> value
    }

    private fun toMap(json: JSONObject): Map<String, Any?> =
        json.keys().asSequence().associateWith { unwrap(json.get(it)) }

    private fun unwrap(value: Any): Any? = when (value) {
        JSONObject.NULL -> null
        is JSONObject -> toMap(value)
        is JSONArray -> List(value.length()) { unwrap(value.get(it)) }
        else -> value
    }
}

fun newId(): String = UUID.randomUUID().toString().uppercase()

private fun MutableMap<String, Any>.putSync(updatedAt: Long, deleted: Boolean, deviceId: String) {
    put("updatedAt", updatedAt)
    put("deleted", deleted)
    put("deviceId", deviceId)
}

// Whole numbers are stored as integers, as Glance does.
private fun Double.asNumber(): Number =
    if (this % 1.0 == 0.0 && kotlin.math.abs(this) < 9e15) toLong() else this

internal fun Fields.string(key: String) = this[key] as? String
internal fun Fields.long(key: String) = (this[key] as? Number)?.toLong()
internal fun Fields.int(key: String) = (this[key] as? Number)?.toInt()
internal fun Fields.bool(key: String) = this[key] as? Boolean ?: false
internal fun Fields.double(key: String) =
    (this[key] as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: 0.0

@Suppress("UNCHECKED_CAST")
internal fun Fields.map(key: String) = this[key] as? Fields
