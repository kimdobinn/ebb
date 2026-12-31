package dev.ebb.calendar.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.ebb.calendar.CalendarGrid
import dev.ebb.calendar.CalendarLook
import dev.ebb.calendar.CalendarStore
import dev.ebb.calendar.CalendarView
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.Density
import dev.ebb.calendar.DayNote
import dev.ebb.calendar.DisplayMode
import dev.ebb.calendar.RepeatingTask
import dev.ebb.calendar.WeekNumberMode
import dev.ebb.calendar.isWeekend
import dev.ebb.calendar.occurs
import dev.ebb.calendar.parseHex
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.roundToInt

val WEEK_NUMBER_WIDTH = 16.dp
private val NUMBER_SPACING = 2.dp

/** What can be done with a day. Holding it offers them all but [Tap], as a right-click does in Glance. */
enum class DayAction(val label: String) {
    /** One tap shows the day larger, a second edits it. */
    Tap("Show"), Edit("Edit"), Color("Color…"), Repeating("Repeating Tasks…"), ColorDays("Color Days…"),
    History("History…")
}

/** Where the calendar is scrolled to. Rolling weeks follow the finger, a week at a time. */
@Stable
class WeekScroll(start: LocalDate) {
    var anchor by mutableStateOf(start)
        private set

    /** How far the rows are from their place; positive shows earlier weeks. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** In the views with large days: which of the week's rows is at the top. */
    var row by mutableIntStateOf(0)
        private set

    fun show(date: LocalDate) {
        anchor = date
        row = 0
        offset = 0f
    }

    /** Moves with the finger, a row at a time; a week has [weekRows] of them. */
    internal fun dragBy(delta: Float, pitch: Float, look: CalendarLook, weekRows: Int = 1) {
        offset += delta
        if (look.displayMode != DisplayMode.CrossMonth || pitch <= 0f) return
        while (offset >= pitch) {
            step(-1, weekRows)
            offset -= pitch
        }
        while (offset <= -pitch) {
            step(1, weekRows)
            offset += pitch
        }
    }

    private fun step(rows: Int, weekRows: Int) {
        val next = row + rows
        anchor = anchor.plusWeeks(next.floorDiv(weekRows).toLong())
        row = next.mod(weekRows)
    }

    internal suspend fun settle(velocity: Float, pitch: Float, look: CalendarLook, weekRows: Int = 1) {
        if (pitch <= 0f) return
        val projected = offset + velocity * FLING_SECONDS
        if (look.displayMode == DisplayMode.FullMonth && abs(projected) > pitch * 0.6f) {
            show(CalendarGrid.shifted(anchor, if (projected > 0) -1 else 1, look))
            return
        }
        val target = if (look.displayMode == DisplayMode.FullMonth) 0f
        else (projected / pitch).roundToInt() * pitch
        var last = offset
        animate(
            initialValue = offset,
            targetValue = target,
            initialVelocity = velocity,
            animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, 0.5f)
        ) { value, _ ->
            dragBy(value - last, pitch, look, weekRows)
            last = value
        }
        offset = 0f
    }

    private companion object {
        const val FLING_SECONDS = 0.18f
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeekGrid(
    scroll: WeekScroll,
    store: CalendarStore,
    style: CalendarStyle,
    today: LocalDate,
    editing: LocalDate?,
    onAction: (LocalDate, DayAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val look = style.look
    val measurer = rememberTextMeasurer(cacheSize = 128)
    BoxWithConstraints(modifier.clipToBounds()) {
        val anchor = scroll.anchor
        val rows = CalendarGrid.rowCount(anchor, look)
        val rowPitch = (maxHeight + style.gap) / rows
        val rowHeight = rowPitch - style.gap
        val density = LocalDensity.current
        val pitchPx = with(density) { rowPitch.toPx() }
        val columns = remember(look) { CalendarGrid.week(CalendarGrid.weekStart(today, look), look).days.size }
        val numbers = look.weekNumbers != WeekNumberMode.Off
        val dayArea = maxWidth - if (numbers) WEEK_NUMBER_WIDTH + style.gap else 0.dp
        val dayWidth = (dayArea - style.gap * (columns - 1)) / columns
        // The same for every day, so measured once.
        val fit = remember(style, rowHeight, dayWidth, density) {
            lineFit(density, style, dayWidth, rowHeight)
        }

        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .draggable(
                    state = rememberDraggableState { scroll.dragBy(it, pitchPx, look) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> scroll.settle(velocity, pitchPx, look) }
                )
        ) {
            val first = CalendarGrid.firstWeek(anchor, look)
            // One row above and one below, for while the finger is between two weeks.
            for (index in -1..rows) {
                val start = first.plusWeeks(index.toLong())
                key(start) {
                    val place = Modifier
                        .height(rowHeight)
                        .graphicsLayer { translationY = index * pitchPx + scroll.offset }
                    WeekRow(
                        start = start,
                        store = store,
                        style = style,
                        fit = fit,
                        measurer = measurer,
                        today = today,
                        editing = editing,
                        month = anchor.takeIf { look.displayMode == DisplayMode.FullMonth },
                        dayWidth = dayWidth,
                        onAction = onAction,
                        modifier = place
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekRow(
    start: LocalDate,
    store: CalendarStore,
    style: CalendarStyle,
    fit: LineFit,
    measurer: TextMeasurer,
    today: LocalDate,
    editing: LocalDate?,
    // Full month only: days outside it are dimmed.
    month: LocalDate?,
    dayWidth: Dp,
    onAction: (LocalDate, DayAction) -> Unit,
    modifier: Modifier
) {
    val week = remember(start, style.look) { CalendarGrid.week(start, style.look) }
    val data = store.data
    val tasks = remember(data.tasks, week) {
        val active = store.activeTasks
        week.days.map { day -> active.filter { it.occurs(day) } }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(style.gap)) {
        if (style.look.weekNumbers != WeekNumberMode.Off) {
            Box(
                Modifier
                    .width(WEEK_NUMBER_WIDTH)
                    .fillMaxHeight()
                    .calendarTile(style),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    week.number?.toString().orEmpty(),
                    style = style.body,
                    color = style.muted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        week.days.forEachIndexed { index, day ->
            DayCell(
                date = day,
                note = data.days[day.toString()]?.takeIf { !it.deleted },
                tasks = tasks[index],
                isToday = day == today,
                isEditing = day == editing,
                dimmed = month != null && (day.year != month.year || day.month != month.month),
                style = style,
                fit = fit,
                measurer = measurer,
                onAction = onAction,
                modifier = Modifier.width(dayWidth)
            )
        }
    }
}

private val DayDescription = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
private val MonthName = DateTimeFormatter.ofPattern("MMM")
private val MonthDay = DateTimeFormatter.ofPattern("MMM d")

/** The days in a row of a large view: two in the planner, one in the list. */
private fun CalendarView.rowDays() = if (this == CalendarView.Planner) 2 else 1

/** The planner's last row has the to-do list after the days. */
private fun CalendarView.weekRows(days: Int) =
    if (this == CalendarView.Planner) days / 2 + 1 else days

/** The first and last day on the screen in a large view. */
fun CalendarView.daysShown(scroll: WeekScroll, look: CalendarLook): Pair<LocalDate, LocalDate> {
    val start = CalendarGrid.weekStart(scroll.anchor, look)
    val week = CalendarGrid.week(start, look).days
    val days = week + week.map { it.plusWeeks(1) }
    // As many rows as a week has are shown, so it is always a week's days.
    val first = minOf(scroll.row * rowDays(), week.size)
    return days[first] to days[first + week.size - 1]
}

/** Large days, a week's worth at once: the planner in twos with the to-do list, or a row a day. */
@Composable
fun LargeDays(
    view: CalendarView,
    scroll: WeekScroll,
    store: CalendarStore,
    style: CalendarStyle,
    today: LocalDate,
    editing: LocalDate?,
    onAction: (LocalDate, DayAction) -> Unit,
    onTodoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val large = remember(style) { style.large() }
    val look = style.look
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val planner = view == CalendarView.Planner
    val rowDays = view.rowDays()
    BoxWithConstraints(modifier.clipToBounds()) {
        val first = CalendarGrid.weekStart(scroll.anchor, look)
        val rows = view.weekRows(CalendarGrid.week(first, look).days.size)
        val pitch = (maxHeight + large.gap) / rows
        val height = pitch - large.gap
        val width = (maxWidth - large.gap * (rowDays - 1)) / rowDays
        val density = LocalDensity.current
        val pitchPx = with(density) { pitch.toPx() }
        val fit = remember(large, height, width, density) {
            lineFit(density, large, width, height, beside = !planner)
        }
        val active = store.activeTasks
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .draggable(
                    state = rememberDraggableState { scroll.dragBy(it, pitchPx, look, rows) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> scroll.settle(velocity, pitchPx, look, rows) }
                )
        ) {
            for (index in -1..rows) {
                val place = scroll.row + index
                val start = first.plusWeeks(place.floorDiv(rows).toLong())
                val row = place.mod(rows)
                key(start, row) {
                    val days = remember(start, row, look, rowDays) {
                        CalendarGrid.week(start, look).days.drop(row * rowDays).take(rowDays)
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(height)
                            .graphicsLayer { translationY = index * pitchPx + scroll.offset },
                        horizontalArrangement = Arrangement.spacedBy(large.gap)
                    ) {
                        days.forEach { date ->
                            DayCell(
                                date = date,
                                note = store.note(date),
                                tasks = active.filter { it.occurs(date) },
                                isToday = date == today,
                                isEditing = date == editing,
                                dimmed = false,
                                named = true,
                                beside = !planner,
                                style = large,
                                fit = fit,
                                measurer = measurer,
                                onAction = onAction,
                                modifier = Modifier.width(width)
                            )
                        }
                        if (planner && row == rows - 1) {
                            TodoCell(store, large, onTodoClick, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }
    }
}

/** What is still open, from every sticky. */
@Composable
private fun TodoCell(
    store: CalendarStore, style: CalendarStyle, onClick: () -> Unit, modifier: Modifier
) {
    val data = store.data
    val open = remember(data.todos, data.stickies) {
        store.stickies.flatMap { store.todos(it.id) }.filter { !it.done && it.text.isNotBlank() }
    }
    Column(
        modifier
            .calendarTile(style)
            .clip(style.shape)
            .clickable(onClickLabel = "To-do list", onClick = onClick)
            .padding(style.padding)
            .clipToBounds(),
        verticalArrangement = Arrangement.spacedBy(NUMBER_SPACING)
    ) {
        Text("To-do", style = style.header, color = style.muted, maxLines = 1)
        if (open.isNotEmpty()) Text(
            open.joinToString("\n") { "□ ${it.text}" },
            style = style.body,
            color = style.text,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val BESIDE_WIDTH = 46.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayCell(
    date: LocalDate,
    note: DayNote?,
    tasks: List<RepeatingTask>,
    isToday: Boolean,
    isEditing: Boolean,
    dimmed: Boolean,
    style: CalendarStyle,
    fit: LineFit,
    measurer: TextMeasurer,
    onAction: (LocalDate, DayAction) -> Unit,
    modifier: Modifier,
    /** With the weekday, where no header names it. */
    named: Boolean = false,
    /** The date to the left of the lines rather than above them. */
    beside: Boolean = false
) {
    var menu by remember { mutableStateOf(false) }
    val lines = remember(note, tasks, style, fit) { fit.lines(note, tasks, style, measurer) }
    Box(
        modifier
            .fillMaxHeight()
            .calendarTile(style, parseHex(note?.color), isEditing)
            .then(
                when {
                    isEditing -> Modifier.border(2.dp, style.text, style.shape)
                    isToday && style.todayBorder > 0.dp ->
                        Modifier.border(style.todayBorder, style.today, style.shape)

                    else -> Modifier
                }
            )
            .clip(style.shape)
            .combinedClickable(
                onLongClick = { menu = true },
                onClickLabel = DayAction.Tap.label,
                onClick = { onAction(date, DayAction.Tap) }
            )
            .semantics { contentDescription = date.format(DayDescription) }
            .padding(style.padding)
            .alpha(if (dimmed) 0.4f else 1f)
    ) {
        val number = @Composable {
            // The 1st shows its month, so the weeks can run on without a title.
            val day = if (date.dayOfMonth != 1) date.dayOfMonth.toString()
            else date.format(if (named) MonthDay else MonthName)
            Text(
                if (!named) day else date.format(WeekdayName) + (if (beside) "\n" else " ") + day,
                style = style.header,
                color = style.weekend?.takeIf { date.isWeekend } ?: style.muted,
                softWrap = false
            )
        }
        val text = @Composable {
            if (lines.maxLines > 0 && lines.text.isNotEmpty()) {
                Column {
                    Text(
                        lines.text,
                        style = style.body,
                        color = style.text,
                        maxLines = lines.maxLines,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (lines.hidden > 0) {
                        Text(
                            "+${lines.hidden}",
                            style = style.body,
                            color = style.muted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        if (beside) Row {
            Box(Modifier.width(BESIDE_WIDTH)) { number() }
            text()
        } else Column(verticalArrangement = Arrangement.spacedBy(NUMBER_SPACING)) {
            number()
            text()
        }
        DayMenu(menu, { menu = false }) { onAction(date, it) }
    }
}

/** What holding a day offers. */
@Composable
internal fun DayMenu(open: Boolean, onDismiss: () -> Unit, onAction: (DayAction) -> Unit) {
    DropdownMenu(open, onDismiss) {
        (DayAction.entries - DayAction.Tap).forEach { action ->
            DropdownMenuItem(
                text = { Text(action.label) },
                onClick = { onDismiss(); onAction(action) }
            )
        }
    }
}

private class FittedLines(val text: AnnotatedString, val maxLines: Int, val hidden: Int)

/** How wide a line is in a day of this size, and how many fit. */
private fun lineFit(
    density: Density, style: CalendarStyle, width: Dp, height: Dp, beside: Boolean = false
): LineFit = with(density) {
    val lines = height - style.padding * 2 -
            if (beside) 0.dp else NUMBER_SPACING + style.header.lineHeight.toDp()
    val line = width - style.padding * 2 - if (beside) BESIDE_WIDTH else 0.dp
    LineFit(
        widthPx = line.roundToPx().coerceAtLeast(1),
        capacity = (lines.toPx() / style.body.lineHeight.toPx()).toInt().coerceAtLeast(0)
    )
}

private data class LineFit(val widthPx: Int, val capacity: Int) {
    /**
     * Repeating tasks first, then the note as typed, each wrapped as far as it needs. What does not
     * fit is counted in "+N", which takes the last line.
     */
    fun lines(
        note: DayNote?,
        tasks: List<RepeatingTask>,
        style: CalendarStyle,
        measurer: TextMeasurer
    ): FittedLines {
        val lines = tasks.map { it.text } + note?.displayLines.orEmpty()
        val text = buildAnnotatedString {
            lines.forEachIndexed { index, line ->
                if (index > 0) append('\n')
                if (index < tasks.size) withStyle(SpanStyle(style.repeating)) { append(line) }
                else append(line)
            }
        }
        if (text.isEmpty() || capacity == 0) return FittedLines(text, capacity, 0)
        val layout = measurer.measure(text, style.body, constraints = Constraints(maxWidth = widthPx))
        if (layout.lineCount <= capacity) return FittedLines(text, capacity, 0)
        if (capacity == 1) return FittedLines(text, 1, 0)
        val end = layout.getLineEnd(capacity - 2)
        val lastShown = text.text.take(end).count { it == '\n' }
            .let { if (text.text.getOrNull(end - 1) == '\n') it - 1 else it }
        val hidden = lines.drop(lastShown + 1).count { it.isNotEmpty() }
        // Only the last line is cut short: it can have the room "+N" would take.
        return FittedLines(text, if (hidden > 0) capacity - 1 else capacity, hidden)
    }
}

private val WeekdayName = DateTimeFormatter.ofPattern("EEE")

@Composable
fun WeekdayHeader(style: CalendarStyle, today: LocalDate) {
    val days = remember(style.look, today) {
        CalendarGrid.week(CalendarGrid.weekStart(today, style.look), style.look).days
    }
    Row(horizontalArrangement = Arrangement.spacedBy(style.gap)) {
        if (style.look.weekNumbers != WeekNumberMode.Off) Box(Modifier.width(WEEK_NUMBER_WIDTH))
        days.forEach { day ->
            Text(
                day.format(WeekdayName),
                modifier = Modifier
                    .weight(1f)
                    .calendarTile(style)
                    .padding(vertical = 4.dp),
                style = style.header,
                color = style.weekend?.takeIf { day.isWeekend } ?: style.muted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
