package dev.ebb.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minimo.launcher.R
import dev.ebb.calendar.CalendarStore
import dev.ebb.calendar.HistoryEntry
import dev.ebb.calendar.HistoryKind
import dev.ebb.calendar.RepeatEnd
import dev.ebb.calendar.RepeatRule
import dev.ebb.calendar.RepeatingTask
import dev.ebb.calendar.isSkipped
import dev.ebb.calendar.occurs
import dev.ebb.calendar.parseHex
import dev.ebb.calendar.summary
import dev.ebb.calendar.toHex
import dev.ebb.calendar.weekday
import dev.ebb.calendar.wouldOccur
import dev.ebb.ui.ColorPickerDialog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val MediumDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
private val DateAndTime =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePick(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // The picker works in UTC.
    val state = rememberDatePickerState(
        initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
                onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DatePicker(state)
    }
}

@Composable
private fun DateField(label: String, date: LocalDate, onPick: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { picking = true }
            .padding(vertical = 10.dp)
    ) {
        Text(label, Modifier.weight(1f))
        Text(date.format(MediumDate), color = MaterialTheme.colorScheme.primary)
    }
    if (picking) DatePick(date, onPick) { picking = false }
}

// Colours

// Glance's table: a column for each hue, from pale to dark, so a day looks the same on both.
private val DayColors: List<List<String>> = run {
    val vivid = listOf(
        "#F12424", "#FF9500", "#FFCC00", "#34C759", "#20B2AA", "#007AFF", "#5856D6", "#AF52DE",
        "#FF2D55", "#A2845E", "#8E8E93"
    )
    val pastel = listOf(
        "#FFB3B3", "#FFD3A8", "#FFF1A8", "#CBFB91", "#B4EBD9", "#B5CEF6", "#D4CDF0", "#DDA0DD",
        "#FFB8C9", "#E6D5B8", "#D1D1D6"
    )
    fun mix(hex: String, target: Float, amount: Float): String {
        val color = parseHex(hex)!!
        fun channel(value: Float) = value + (target - value) * amount
        return Color(channel(color.red), channel(color.green), channel(color.blue)).toHex()
    }
    vivid.mapIndexed { index, hex ->
        listOf(mix(hex, 1f, 0.82f), pastel[index], hex, mix(hex, 0f, 0.3f), mix(hex, 0f, 0.55f))
    }
}

@Composable
private fun ColorTable(selected: String?, onPick: (String) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (shade in 0 until 5) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayColors.forEach { column ->
                    val hex = column[shade]
                    val isSelected = hex.equals(selected, ignoreCase = true)
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(parseHex(hex)!!)
                            .then(
                                if (isSelected) Modifier.border(
                                    3.dp, MaterialTheme.colorScheme.onSurface, CircleShape
                                ) else Modifier
                            )
                            .clickable { onPick(hex) }
                            .semantics {
                                contentDescription = hex
                                this.selected = isSelected
                            }
                    )
                }
            }
        }
        TextButton(onClick = { custom = true }) { Text("Custom Color…") }
    }
    if (custom) {
        ColorPickerDialog(
            title = "Custom Color",
            initial = parseHex(selected) ?: Color(0xFF007AFF),
            onPick = { onPick(it.toHex()) },
            onDismiss = { custom = false }
        )
    }
}

@Composable
fun DayColorSheet(date: LocalDate, store: CalendarStore, onDismiss: () -> Unit) {
    Sheet(date.format(MediumDate), onDismiss) {
        val color = store.note(date)?.color
        ColorTable(color) { store.setColor(date, it); onDismiss() }
        TextButton(enabled = color != null, onClick = { store.setColor(date, null); onDismiss() }) {
            Text("Clear Color")
        }
    }
}

@Composable
fun ColorDaysSheet(date: LocalDate, store: CalendarStore, onDismiss: () -> Unit) {
    var from by remember { mutableStateOf(date) }
    var to by remember { mutableStateOf(date) }
    var color by remember { mutableStateOf<String?>("#FFB3B3") }
    Sheet("Color Days", onDismiss) {
        DateField("From", from) { from = it; if (to < it) to = it }
        DateField("To", to) { to = it; if (from > it) from = it }
        ColorTable(color) { color = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { store.setColor(from, to, color); onDismiss() }) { Text("Apply") }
            TextButton(onClick = { store.setColor(from, to, null); onDismiss() }) {
                Text("Clear Colors")
            }
        }
    }
}

// History

@Composable
fun HistorySheet(date: LocalDate, store: CalendarStore, onDismiss: () -> Unit) {
    // The day itself, or a repeating task that falls on it.
    var task by remember { mutableStateOf<RepeatingTask?>(null) }
    val tasks = store.data.tasks.values.filter { it.copy(deleted = false).wouldOccur(date) }
    Sheet("History", onDismiss) {
        if (tasks.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(task == null, { task = null }, { Text(date.format(MediumDate)) })
                tasks.forEach {
                    FilterChip(task?.id == it.id, { task = it }, { Text(it.text, maxLines = 1) })
                }
            }
        } else {
            Text(date.format(MediumDate), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val target = task
        Versions(
            entries = if (target == null) store.history(HistoryKind.Day, date.toString())
            else store.history(HistoryKind.Repeating, target.id),
            store = store,
            onRestore = { store.restore(it); onDismiss() }
        )
    }
}

@Composable
private fun Versions(
    entries: List<HistoryEntry>,
    store: CalendarStore,
    onRestore: (HistoryEntry) -> Unit
) {
    if (entries.isEmpty()) {
        Text("No earlier versions yet. They appear here after a change.")
        return
    }
    var openId by remember { mutableStateOf<String?>(null) }
    entries.forEach { entry ->
        val open = entry.id == openId
        Column(
            Modifier
                .fillMaxWidth()
                .clickable { openId = if (open) null else entry.id }
                .padding(vertical = 8.dp)
        ) {
            val color = parseHex(entry.dayNote?.color)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    Instant.ofEpochMilli(entry.createdAt).atZone(ZoneId.systemDefault())
                        .format(DateAndTime),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (color != null) Box(
                    Modifier
                        .size(10.dp)
                        .background(color, CircleShape)
                )
            }
            Text(
                entry.fullText,
                maxLines = if (open) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
            if (open) {
                if (store.matchesCurrent(entry)) Text(
                    "This is what it says now.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ) else Button(onClick = { onRestore(entry) }) { Text("Restore") }
            }
        }
        HorizontalDivider()
    }
}

// Repeating tasks

@Composable
fun RepeatingSheet(
    date: LocalDate,
    store: CalendarStore,
    firstWeekday: Int,
    onDismiss: () -> Unit
) {
    var editing by remember { mutableStateOf<RepeatingTask?>(null) }
    var adding by remember { mutableStateOf(false) }
    val tasks = store.activeTasks
    val here = tasks.filter { it.occurs(date) }
    val skipped = tasks.filter { it.isSkipped(date) }
    val task = editing
    if (task != null || adding) {
        Sheet(if (task == null) "New Repeating Task" else "Repeating Task", onDismiss) {
            RepeatEditor(date, task, firstWeekday, onSave = { store.saveTask(it); onDismiss() })
        }
        return
    }
    Sheet("Repeating Tasks", onDismiss) {
        Text(date.format(MediumDate), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (here.isEmpty() && skipped.isEmpty()) Text("Nothing repeats on this day.")
        here.forEach { item ->
            TaskRow(item, "Skip", onEdit = { editing = item }, onDelete = { store.deleteTask(item) }) {
                store.setSkipped(item, date, true)
            }
        }
        skipped.forEach { item ->
            TaskRow(
                item, "Undo Skip", dimmed = true, onEdit = { editing = item },
                onDelete = { store.deleteTask(item) }
            ) { store.setSkipped(item, date, false) }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { adding = true }) { Text("Add") }
    }
}

@Composable
private fun TaskRow(
    task: RepeatingTask,
    skipLabel: String,
    dimmed: Boolean = false,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSkip: () -> Unit
) {
    // Deleting takes two taps; the history can bring a series back.
    var armed by remember(task.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(
            task.text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (dimmed) colors.onSurfaceVariant else colors.onSurface
        )
        Text(
            task.rule.summary + ", " + task.end.summary,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
        Row {
            TextButton(onClick = onEdit) { Text("Edit") }
            TextButton(onClick = onSkip) { Text(skipLabel) }
            TextButton(onClick = { if (armed) onDelete() else armed = true }) {
                Text("Delete Series", color = if (armed) colors.error else colors.primary)
            }
        }
    }
}

private enum class RepeatKind(val label: String) {
    Daily("Daily"), Weekdays("Weekdays"), Weekly("Weekly"), Monthly("Monthly"), Yearly("Yearly")
}

private enum class EndKind(val label: String) { Never("Never"), OnDate("On date"), After("After") }

@Composable
private fun RepeatEditor(
    date: LocalDate,
    task: RepeatingTask?,
    firstWeekday: Int,
    onSave: (RepeatingTask) -> Unit
) {
    val rule = task?.rule
    var text by remember { mutableStateOf(task?.text.orEmpty()) }
    var kind by remember {
        mutableStateOf(
            when (rule) {
                is RepeatRule.Daily -> RepeatKind.Daily
                RepeatRule.Weekdays -> RepeatKind.Weekdays
                is RepeatRule.Weekly, null -> RepeatKind.Weekly
                is RepeatRule.Monthly -> RepeatKind.Monthly
                is RepeatRule.Yearly -> RepeatKind.Yearly
            }
        )
    }
    var interval by remember {
        mutableIntStateOf(
            when (rule) {
                is RepeatRule.Daily -> rule.interval
                is RepeatRule.Weekly -> rule.interval
                is RepeatRule.Monthly -> rule.interval
                else -> 1
            }
        )
    }
    var start by remember { mutableStateOf(task?.startDate ?: date) }
    var weekdays by remember {
        mutableStateOf((rule as? RepeatRule.Weekly)?.weekdays ?: setOf(start.weekday))
    }
    var monthDay by remember {
        mutableIntStateOf((rule as? RepeatRule.Monthly)?.dayOfMonth ?: start.dayOfMonth)
    }
    var yearly by remember {
        mutableStateOf((rule as? RepeatRule.Yearly) ?: RepeatRule.Yearly(start.monthValue, start.dayOfMonth))
    }
    var endKind by remember {
        mutableStateOf(
            when (task?.end) {
                is RepeatEnd.OnDate -> EndKind.OnDate
                is RepeatEnd.AfterCount -> EndKind.After
                else -> EndKind.Never
            }
        )
    }
    var endDate by remember {
        mutableStateOf((task?.end as? RepeatEnd.OnDate)?.date ?: start.plusMonths(1))
    }
    var count by remember { mutableIntStateOf((task?.end as? RepeatEnd.AfterCount)?.count ?: 10) }

    val newRule = when (kind) {
        RepeatKind.Daily -> RepeatRule.Daily(interval)
        RepeatKind.Weekdays -> RepeatRule.Weekdays
        // Counting weeks from another day would move an unchanged rule's occurrences.
        RepeatKind.Weekly -> if (rule is RepeatRule.Weekly && rule.interval == interval &&
            rule.weekdays == weekdays
        ) rule else RepeatRule.Weekly(interval, weekdays, firstWeekday)

        RepeatKind.Monthly -> RepeatRule.Monthly(interval, monthDay)
        RepeatKind.Yearly -> yearly
    }
    val end = when (endKind) {
        EndKind.Never -> RepeatEnd.Never
        EndKind.OnDate -> RepeatEnd.OnDate(maxOf(endDate, start))
        EndKind.After -> RepeatEnd.AfterCount(count)
    }

    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("What repeats?") },
        singleLine = true
    )
    Chips(RepeatKind.entries, kind, { it.label }) { kind = it }
    when (kind) {
        RepeatKind.Daily -> Stepper("Every", interval, 1..99, if (interval == 1) "day" else "days") {
            interval = it
        }

        RepeatKind.Weekdays -> Text("Monday to Friday")
        RepeatKind.Weekly -> {
            Stepper("Every", interval, 1..99, if (interval == 1) "week" else "weeks") { interval = it }
            val order = (0..6).map { (firstWeekday - 1 + it) % 7 + 1 }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                order.forEach { day ->
                    FilterChip(
                        selected = day in weekdays,
                        onClick = {
                            weekdays = if (day in weekdays) weekdays - day else weekdays + day
                        },
                        label = { Text(listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")[day - 1]) }
                    )
                }
            }
        }

        RepeatKind.Monthly -> {
            Stepper("Every", interval, 1..99, if (interval == 1) "month" else "months") {
                interval = it
            }
            Stepper("On day", monthDay, 1..31) { monthDay = it }
            if (monthDay > 28) Text("In shorter months it falls on the last day.")
        }

        // Only the month and day count; 2024 is a leap year, so February 29 can be chosen.
        RepeatKind.Yearly -> DateField(
            "On", LocalDate.of(2024, yearly.month, 1).let {
                it.withDayOfMonth(yearly.day.coerceIn(1, it.lengthOfMonth()))
            }
        ) { yearly = RepeatRule.Yearly(it.monthValue, it.dayOfMonth) }
    }
    HorizontalDivider()
    DateField("Starts", start) { start = it }
    Text("Ends")
    Chips(EndKind.entries, endKind, { it.label }) { endKind = it }
    when (endKind) {
        EndKind.Never -> Unit
        EndKind.OnDate -> DateField("Last day", endDate) { endDate = it }
        EndKind.After -> Stepper("Times", count, 1..999) { count = it }
    }

    val draft = (task ?: RepeatingTask(text = "", rule = newRule, startDate = start))
        .copy(text = text.trim(), rule = newRule, startDate = start, end = end)
    val valid = draft.text.isNotEmpty() && !(kind == RepeatKind.Weekly && weekdays.isEmpty())
    Text(newRule.summary + ", " + end.summary, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (valid && !draft.wouldOccur(date)) Text(
        "It won't appear on ${date.format(MediumDate)}.",
        color = MaterialTheme.colorScheme.error
    )
    Button(enabled = valid, onClick = { onSave(draft) }) { Text(if (task == null) "Add" else "Save") }
}

@Composable
private fun <T> Chips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(option == selected, { onSelect(option) }, { Text(label(option)) })
        }
    }
}

@Composable
private fun Stepper(
    label: String,
    value: Int,
    range: IntRange,
    unit: String = "",
    onChange: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        IconButton(enabled = value > range.first, onClick = { onChange(value - 1) }) {
            Icon(painterResource(R.drawable.ic_remove), "Less")
        }
        Text("$value $unit".trim())
        IconButton(enabled = value < range.last, onClick = { onChange(value + 1) }) {
            Icon(painterResource(R.drawable.ic_add), "More")
        }
    }
}
