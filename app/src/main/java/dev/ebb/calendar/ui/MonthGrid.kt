package dev.ebb.calendar.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimo.launcher.R
import dev.ebb.calendar.CalendarGrid
import dev.ebb.calendar.CalendarStore
import dev.ebb.calendar.CalendarView
import dev.ebb.calendar.DayNote
import dev.ebb.calendar.RepeatingTask
import dev.ebb.calendar.occurs
import dev.ebb.calendar.parseHex
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as NameStyle
import java.util.Locale

// Weeks as Samsung's calendar shows it: dark tiles on black, and in each day a small box for
// every line of its note.

private val Saturday = Color(0xFF3E7FDB)
private val Sunday = Color(0xFFF2685C)
private val PlainChip = Color(0xFF3B3C40)
private val RepeatingBar = Color(0xFF2B8CC9)

private val ChipShape = RoundedCornerShape(3.dp)
private val CHIP_GAP = 2.dp
private val CHIP_SIDE = 2.dp
private val CHIP_TOP = 1.dp
private val BAR_WIDTH = 2.5.dp

private fun LocalDate.numberColor(): Color = dayOfWeek.color()

private fun DayOfWeek.color(): Color = when (this) {
    DayOfWeek.SATURDAY -> Saturday
    DayOfWeek.SUNDAY -> Sunday
    else -> Color.White
}

/** One box of a day. */
internal data class Chip(val text: String, val repeating: Boolean = false)

/** Repeating tasks first, then a box for each line that says something. */
internal fun chipsOf(note: DayNote?, tasks: List<RepeatingTask>): List<Chip> =
    tasks.map { Chip(it.text.trim(), repeating = true) } +
            note?.text.orEmpty().split(Regex("\\R")).map { it.trim() }
                .filter { it.isNotEmpty() }.map { Chip(it) }

/** How many of a day's boxes are drawn, and the most lines one may take. */
internal data class ChipFit(val shown: Int, val maxLines: Int)

/**
 * Fits boxes that would like [wanted] lines each into [room]. Long ones are cut to fewer lines, down
 * to one, before any box is left out; then "+N" takes a [line] at the end, unless it is shown
 * [elsewhere]. A box is [around] taller than its text and [gap] from the next.
 */
internal fun fitChips(
    wanted: List<Int>, room: Float, line: Float, around: Float, gap: Float, elsewhere: Boolean = false
): ChipFit {
    fun height(maxLines: Int) =
        wanted.sumOf { (minOf(it, maxLines) * line + around + gap).toDouble() } - gap
    for (maxLines in (wanted.maxOrNull() ?: 1) downTo 1) {
        if (height(maxLines) <= room) return ChipFit(wanted.size, maxLines)
    }
    val left = if (elsewhere) room + gap else room - line
    return ChipFit((left / (line + around + gap)).toInt().coerceIn(0, wanted.size), 1)
}

/** A day's colour as the fill of a box: strong, and dark enough for white text on it. */
internal fun chipColor(color: Color): Color {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) }
    // Glance's lighter colours are pastels, which would only turn grey. Greys stay grey.
    if (hsv[1] > 0.1f) hsv[1] = hsv[1].coerceAtLeast(0.6f)
    fun fill() = Color(android.graphics.Color.HSVToColor(hsv))
    while (1.05f / (fill().luminance() + 0.05f) < 5.5f) hsv[2] -= 0.02f
    return fill()
}

private val TitleFormat = DateTimeFormatter.ofPattern("MMMM yyyy")

/** The menu, the month (touch it to jump to another), the to-do list, and today. */
@Composable
internal fun MonthBar(
    style: CalendarStyle,
    anchor: LocalDate,
    today: LocalDate,
    height: Dp,
    todoOpen: Boolean,
    onViewChange: (CalendarView) -> Unit,
    onJumpClick: () -> Unit,
    onTodoClick: () -> Unit,
    onTodayClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(height).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        var menu by remember { mutableStateOf(false) }
        Box {
            CalendarIcon(R.drawable.ic_menu, "Menu", style, size = 40.dp, iconSize = 24.dp, highlighted = true) {
                menu = true
            }
            DropdownMenu(menu, { menu = false }) {
                CalendarView.entries.forEach { view ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                view.label,
                                fontWeight = if (view == CalendarView.Month) FontWeight.Bold else null
                            )
                        },
                        onClick = { menu = false; onViewChange(view) }
                    )
                }
                HorizontalDivider()
                DropdownMenuItem({ Text("Settings") }, { menu = false; onSettingsClick() })
            }
        }
        Text(
            anchor.format(TitleFormat),
            Modifier
                .weight(1f)
                .clickable(onClickLabel = "Jump to a date", onClick = onJumpClick)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            style = style.header.copy(
                fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold
            ),
            color = style.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        CalendarIcon(
            R.drawable.ic_checklist, "To-do list", style, size = 40.dp, iconSize = 22.dp,
            highlighted = true, selected = todoOpen, onClick = onTodoClick
        )
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClickLabel = "Go to today", onClick = onTodayClick)
                .semantics { contentDescription = "Today" },
            Alignment.Center
        ) {
            Text(
                today.dayOfMonth.toString(),
                Modifier
                    .border(1.5.dp, style.text, RoundedCornerShape(5.dp))
                    .widthIn(min = 22.dp)
                    .padding(horizontal = 2.dp, vertical = 1.dp),
                style = style.header.copy(
                    fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold
                ),
                color = style.text, textAlign = TextAlign.Center, maxLines = 1, softWrap = false
            )
        }
    }
}

/** The weekdays' first letters. */
@Composable
internal fun MonthHeader(style: CalendarStyle, today: LocalDate) {
    Row(Modifier.padding(bottom = 5.dp), Arrangement.spacedBy(style.gap)) {
        CalendarGrid.week(CalendarGrid.weekStart(today, style.look), style.look).days.forEach { day ->
            Text(
                day.dayOfWeek.getDisplayName(NameStyle.NARROW, Locale.getDefault()),
                Modifier.weight(1f)
                    .semantics { contentDescription = day.dayOfWeek.getDisplayName(NameStyle.FULL, Locale.getDefault()) },
                style = style.header.copy(fontWeight = FontWeight.Bold),
                color = day.numberColor(), textAlign = TextAlign.Center, maxLines = 1
            )
        }
    }
}

/** Weeks that run on from one month to the next: they follow the finger and stop at whole weeks. */
@Composable
internal fun MonthGrid(
    scroll: WeekScroll,
    store: CalendarStore,
    style: CalendarStyle,
    today: LocalDate,
    editing: LocalDate?,
    onAction: (LocalDate, DayAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val look = style.look
    val measurer = rememberTextMeasurer(cacheSize = 256)
    val small = remember(style) { style.small() }
    BoxWithConstraints(modifier.clipToBounds()) {
        val rows = CalendarGrid.rowCount(scroll.anchor, look)
        val pitch = (maxHeight + style.gap) / rows
        val pitchPx = with(LocalDensity.current) { pitch.toPx() }
        Box(
            Modifier
                .fillMaxSize()
                .draggable(
                    state = rememberDraggableState { scroll.dragBy(it, pitchPx, look) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> scroll.settle(velocity, pitchPx, look) }
                )
        ) {
            val first = CalendarGrid.firstWeek(scroll.anchor, look)
            // One row above and one below, for while the finger is between two weeks.
            for (index in -1..rows) {
                val start = first.plusWeeks(index.toLong())
                key(start) {
                    MonthWeek(
                        start, store, small, measurer, today, editing,
                        width = this@BoxWithConstraints.maxWidth, height = pitch - style.gap, onAction,
                        Modifier.graphicsLayer { translationY = index * pitchPx + scroll.offset }
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthWeek(
    start: LocalDate,
    store: CalendarStore,
    style: CalendarStyle,
    measurer: TextMeasurer,
    today: LocalDate,
    editing: LocalDate?,
    width: Dp,
    height: Dp,
    onAction: (LocalDate, DayAction) -> Unit,
    modifier: Modifier
) {
    val days = remember(start, style.look) { CalendarGrid.week(start, style.look).days }
    val data = store.data
    val chips = remember(data.days, data.tasks, days) {
        val active = store.activeTasks
        days.map { day -> chipsOf(store.note(day), active.filter { it.occurs(day) }) }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(style.gap)) {
        days.forEachIndexed { index, day ->
            MonthDay(
                date = day,
                color = parseHex(store.note(day)?.color),
                chips = chips[index],
                today = today,
                isEditing = day == editing,
                style = style,
                measurer = measurer,
                width = (width - style.gap * (days.size - 1)) / days.size,
                height = height,
                onAction = onAction
            )
        }
    }
}

private val DayDescription = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
private val ShortMonth = DateTimeFormatter.ofPattern("MMM")
private val NUMBER_TOP = 4.dp
private val TODAY_BORDER = 2.dp

/** Days gone by are faint, so the first bright one is today. */
private const val PAST_ALPHA = 0.55f

/** Where a day is lower than this, on a phone on its side, its number is beside the boxes. */
private val LOW_DAY = 72.dp
private val NUMBER_WIDTH = 22.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthDay(
    date: LocalDate,
    color: Color?,
    chips: List<Chip>,
    today: LocalDate,
    isEditing: Boolean,
    style: CalendarStyle,
    measurer: TextMeasurer,
    width: Dp,
    height: Dp,
    onAction: (LocalDate, DayAction) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val isToday = date == today
    // Today's boxes stay clear of its outline.
    val side = if (isToday) TODAY_BORDER + 1.dp else style.padding
    val number = style.header.copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    val density = LocalDensity.current
    val beside = height < LOW_DAY && width > height
    val fit = remember(chips, style, side, width, height, density) {
        with(density) {
            val line = style.body.lineHeight.toPx()
            val text = (width - side * 2 - CHIP_SIDE * 2 - if (beside) NUMBER_WIDTH else 0.dp).roundToPx().coerceAtLeast(1)
            val wanted = chips.map {
                measurer.measure(it.text, style.body, constraints = Constraints(maxWidth = text)).lineCount
            }
            val room = height - NUMBER_TOP - side -
                    if (beside) 0.dp else number.lineHeight.toDp() + CHIP_GAP
            fitChips(wanted, room.toPx(), line, (CHIP_TOP * 2).toPx(), CHIP_GAP.toPx(), elsewhere = beside)
        }
    }
    Box(
        Modifier
            .size(width, height)
            .alpha(if (date < today) PAST_ALPHA else 1f)
            // Every other month is a shade lighter, to tell where one ends.
            .calendarTile(style, color, editing = isEditing || color == null && (isToday || date.monthValue % 2 == 1))
            .then(
                if (isToday) Modifier.border(TODAY_BORDER, style.text, style.shape)
                else if (isEditing) Modifier.border(1.5.dp, style.text.copy(alpha = 0.6f), style.shape)
                else Modifier
            )
            .clip(style.shape)
            .combinedClickable(
                onLongClick = { menu = true },
                onClickLabel = DayAction.Tap.label,
                onClick = { onAction(date, DayAction.Tap) }
            )
            .semantics { contentDescription = date.format(DayDescription) }
            .padding(start = side, end = side, top = NUMBER_TOP)
    ) {
        val day = @Composable {
            // The 1st names its month.
            val name = if (date.dayOfMonth == 1) date.format(ShortMonth) + (if (beside) "\n" else " ") else ""
            Text(
                name + date.dayOfMonth,
                if (isToday) Modifier.background(style.text, RoundedCornerShape(5.dp)).padding(horizontal = 4.dp)
                else Modifier,
                style = number, color = if (isToday) Color.Black else date.numberColor(),
                softWrap = false
            )
        }
        val fill = remember(color) { color?.let(::chipColor) ?: PlainChip }
        val boxes = @Composable {
            chips.take(fit.shown).forEach { ChipBox(it, fill, style.body, fit.maxLines) }
        }
        val more = @Composable {
            if (fit.shown < chips.size) {
                Text("+${chips.size - fit.shown}", style = style.body, color = style.muted, maxLines = 1)
            }
        }
        if (beside) Row {
            Column(Modifier.width(NUMBER_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
                day()
                more()
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(CHIP_GAP)) { boxes() }
        } else Column(
            Modifier.fillMaxWidth(), Arrangement.spacedBy(CHIP_GAP), Alignment.CenterHorizontally
        ) {
            day()
            boxes()
            more()
        }
        DayMenu(menu, { menu = false }) { onAction(date, it) }
    }
}

/** A line of the note in its own box; a repeating task has a bar beside it instead. */
@Composable
private fun ChipBox(chip: Chip, fill: Color, style: TextStyle, maxLines: Int) {
    Box(
        Modifier
            .fillMaxWidth()
            .then(if (chip.repeating) Modifier else Modifier.background(fill, ChipShape))
    ) {
        if (chip.repeating) {
            // As tall as the text beside it.
            Box(Modifier.matchParentSize()) {
                Box(Modifier.width(BAR_WIDTH).fillMaxHeight().background(RepeatingBar, RoundedCornerShape(1.dp)))
            }
        }
        Text(
            chip.text,
            Modifier.padding(
                start = if (chip.repeating) BAR_WIDTH + 1.5.dp else CHIP_SIDE,
                // On one line the end is simply cut off: an ellipsis would take a letter's room.
                end = if (maxLines == 1 || chip.repeating) 1.dp else CHIP_SIDE,
                top = CHIP_TOP, bottom = CHIP_TOP
            ),
            style = style, color = Color.White, maxLines = maxLines, softWrap = maxLines > 1,
            overflow = if (maxLines > 1) TextOverflow.Ellipsis else TextOverflow.Clip
        )
    }
}
