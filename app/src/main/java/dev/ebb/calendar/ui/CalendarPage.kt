package dev.ebb.calendar.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.minimo.launcher.R
import com.minimo.launcher.ui.components.rememberCurrentDateTime
import com.minimo.launcher.ui.theme.LocalScreenMargin
import dev.ebb.calendar.CalendarGrid
import dev.ebb.calendar.CalendarSettings
import dev.ebb.calendar.CalendarStore
import dev.ebb.calendar.CalendarSync
import dev.ebb.calendar.CalendarView
import dev.ebb.calendar.CalendarViewModel
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import dev.ebb.calendar.DisplayMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A sheet open over the calendar. */
private sealed interface CalendarSheet {
    val date: LocalDate

    data class DayColor(override val date: LocalDate) : CalendarSheet
    data class ColorDays(override val date: LocalDate) : CalendarSheet
    data class Repeating(override val date: LocalDate) : CalendarSheet
    data class History(override val date: LocalDate) : CalendarSheet
}

/** Glance's calendar, full screen: the page to the right of Home. */
@Composable
fun CalendarPage(
    viewModel: CalendarViewModel,
    // Whether the page is the one in front; it is built before that, so a swipe can show it.
    active: Boolean,
    onClose: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val store = viewModel.store
    val settings = viewModel.settings
    val onItsSide = LocalWindowInfo.current.containerSize.run { width > height }
    val month = settings.view == CalendarView.Month
    val view = if (onItsSide && !month) CalendarView.Grid else settings.view
    val look = remember(settings.look, onItsSide, view) {
        if (month) settings.look.month()
        else if (onItsSide) settings.look.onItsSide()
        else if (view == CalendarView.Grid) settings.look
        else settings.look.oneWeek()
    }
    val style = rememberCalendarStyle(settings, look, LocalTextStyle.current.fontFamily)
    val today = rememberCurrentDateTime(enabled = true, updateEveryMinute = false).toLocalDate()
    val scroll = remember { WeekScroll(today) }
    // The day shown larger at the bottom, and whether it is being edited there.
    var open by remember { mutableStateOf<LocalDate?>(null) }
    var editing by remember { mutableStateOf<LocalDate?>(null) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    var sheet by remember { mutableStateOf<CalendarSheet?>(null) }
    var picking by remember { mutableStateOf(false) }
    var todoOpen by remember { mutableStateOf(false) }

    fun edit(date: LocalDate?) {
        open = date
        val previous = editing
        if (previous == date) return
        editing = date
        store.editingDate = date
        previous?.let(store::commitEdits)
    }

    // Shown on the first tap, without waiting for a second. That may land on the day's own box, where
    // it has come up over the day.
    fun tap(date: LocalDate) {
        val now = SystemClock.uptimeMillis()
        if (date == open && now - lastTap < doubleTap) edit(date) else open = date
        lastTap = now
    }

    BackHandler(enabled = active) { if (todoOpen) todoOpen = false else onClose() }
    LaunchedEffect(active) {
        // The next swipe finds the calendar on today again, with nothing left open.
        if (!active) {
            edit(null)
            sheet = null
            picking = false
            todoOpen = false
            scroll.show(today)
        }
    }
    LaunchedEffect(today) { scroll.show(today) }

    fun onAction(date: LocalDate, action: DayAction) {
        when (action) {
            DayAction.Tap -> tap(date)
            DayAction.Edit -> edit(date)
            DayAction.Color -> sheet = CalendarSheet.DayColor(date)
            DayAction.ColorDays -> sheet = CalendarSheet.ColorDays(date)
            DayAction.Repeating -> sheet = CalendarSheet.Repeating(date)
            DayAction.History -> {
                store.commitEdits(date)
                sheet = CalendarSheet.History(date)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                // The days need the width more than a margin.
                .padding(minOf(LocalScreenMargin.current, 8.dp)),
            verticalArrangement = Arrangement.spacedBy(style.gap)
        ) {
            fun changeView(view: CalendarView) {
                todoOpen = false
                edit(null)
                // From the top of the same week.
                scroll.show(scroll.anchor)
                settings.changeView(view)
            }
            if (month) MonthBar(
                style = style,
                anchor = scroll.anchor,
                today = today,
                height = if (onItsSide) 40.dp else 52.dp,
                todoOpen = todoOpen,
                onViewChange = ::changeView,
                onJumpClick = { picking = true },
                onTodoClick = { edit(null); todoOpen = !todoOpen },
                onTodayClick = { todoOpen = false; scroll.show(today) },
                onSettingsClick = onSettingsClick
            ) else TopBar(
                style = style,
                title = title(scroll, today, style, view),
                // On its side there is only the grid.
                view = view.takeIf { !onItsSide },
                onViewChange = ::changeView,
                todoOpen = todoOpen,
                onTitleClick = { todoOpen = false; scroll.show(today) },
                onJumpClick = { picking = true },
                onTodoClick = { edit(null); todoOpen = !todoOpen },
                onSettingsClick = onSettingsClick,
                onStep = {
                    todoOpen = false
                    scroll.show(CalendarGrid.shifted(scroll.anchor, it, style.look))
                }
            )
            if (viewModel.sync.status == CalendarSync.Status.SignedOut) {
                SyncButton(viewModel.sync, style)
            }
            if (todoOpen) {
                TodoPanel(store, style, Modifier.weight(1f))
            } else {
                val place = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                if (month) {
                    MonthHeader(style, today)
                    MonthGrid(scroll, store, style, today, open, ::onAction, place)
                } else if (view == CalendarView.Grid) {
                    WeekdayHeader(style, today)
                    WeekGrid(scroll, store, style, today, open, ::onAction, place)
                } else {
                    LargeDays(
                        view, scroll, store, style, today, open, ::onAction,
                        onTodoClick = { edit(null); todoOpen = true }, place
                    )
                }
            }
        }

        open?.let { date ->
            DayPanel(
                date = date,
                editing = date == editing,
                store = store,
                style = style,
                onAction = { action ->
                    // A second tap that hits a button here was meant for the day.
                    val second = editing == null && SystemClock.uptimeMillis() - lastTap < doubleTap
                    onAction(date, if (second) DayAction.Tap else action)
                },
                onClose = { edit(null) }
            )
        }
    }

    if (active) AccountQuestion(viewModel.sync)
    if (picking) {
        DatePick(scroll.anchor, onPick = { todoOpen = false; scroll.show(it) }) { picking = false }
    }
    CalendarSheets(sheet, store, firstWeekday = style.look.firstWeekday) { sheet = null }
}

@Composable
private fun CalendarSheets(
    sheet: CalendarSheet?,
    store: CalendarStore,
    firstWeekday: Int,
    onDismiss: () -> Unit
) {
    when (sheet) {
        null -> Unit
        is CalendarSheet.DayColor -> DayColorSheet(sheet.date, store, onDismiss)
        is CalendarSheet.ColorDays -> ColorDaysSheet(sheet.date, store, onDismiss)
        is CalendarSheet.Repeating -> RepeatingSheet(sheet.date, store, firstWeekday, onDismiss)
        is CalendarSheet.History -> HistorySheet(sheet.date, store, onDismiss)
    }
}

/** Only until signed in; from then on it syncs by itself. */
@Composable
private fun SyncButton(sync: CalendarSync, style: CalendarStyle) {
    val context = LocalContext.current
    Text(
        sync.signInError ?: if (sync.isSigningIn) "Signing in…" else "Sync with Glance",
        modifier = Modifier
            .fillMaxWidth()
            .calendarTile(style, editing = true)
            .clip(style.shape)
            .clickable(enabled = !sync.isSigningIn) { sync.signIn(context) }
            .padding(vertical = 10.dp, horizontal = 8.dp),
        style = style.header,
        color = style.text,
        textAlign = TextAlign.Center
    )
}

private val TodayFormat = DateTimeFormatter.ofPattern("EEE, MMM d")
private val DayFormat = DateTimeFormatter.ofPattern("MMM d")
private val LastDayFormat = DateTimeFormatter.ofPattern("d")
private val MonthFormat = DateTimeFormatter.ofPattern("MMMM yyyy")

private fun title(
    scroll: WeekScroll, today: LocalDate, style: CalendarStyle, view: CalendarView
): String =
    if (view != CalendarView.Grid) {
        val (first, last) = view.daysShown(scroll, style.look)
        first.format(DayFormat) + " – " +
                last.format(if (last.month == first.month) LastDayFormat else DayFormat)
    } else if (style.look.displayMode == DisplayMode.FullMonth) scroll.anchor.format(MonthFormat)
    else "Today is ${today.format(TodayFormat)}"

@Composable
private fun TopBar(
    style: CalendarStyle,
    title: String,
    view: CalendarView?,
    onViewChange: (CalendarView) -> Unit,
    todoOpen: Boolean,
    onTitleClick: () -> Unit,
    onJumpClick: () -> Unit,
    onTodoClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onStep: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .calendarTile(style)
            .padding(start = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier
                .weight(1f)
                .clickable(onClickLabel = "Go to today", onClick = onTitleClick)
                .padding(vertical = 8.dp),
            style = style.header,
            color = style.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (view != null) {
            var choosing by remember { mutableStateOf(false) }
            Box {
                CalendarIcon(R.drawable.ic_view, "View", style) { choosing = true }
                DropdownMenu(choosing, { choosing = false }) {
                    CalendarView.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    option.label,
                                    fontWeight = if (option == view) FontWeight.Bold else null
                                )
                            },
                            onClick = { choosing = false; onViewChange(option) }
                        )
                    }
                }
            }
        }
        CalendarIcon(R.drawable.ic_calendar, "Jump to a date", style, onClick = onJumpClick)
        CalendarIcon(
            R.drawable.ic_checklist, "To-do list", style, highlighted = todoOpen,
            onClick = onTodoClick
        )
        CalendarIcon(R.drawable.ic_settings, "Calendar settings", style, onClick = onSettingsClick)
        CalendarIcon(R.drawable.ic_chevron_left, "Previous", style) { onStep(-1) }
        CalendarIcon(R.drawable.ic_chevron_right, "Next", style) { onStep(1) }
    }
}

@Composable
internal fun CalendarIcon(
    @DrawableRes icon: Int,
    description: String,
    style: CalendarStyle,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    iconSize: Dp = 18.dp,
    highlighted: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (selected) style.text.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(icon),
            contentDescription = description,
            modifier = Modifier.size(iconSize),
            tint = if (highlighted) style.text else style.text.copy(alpha = 0.72f)
        )
    }
}

/** What is behind the calendar: the dimmed wallpaper, or one dark colour; black for the month. */
fun calendarBackground(settings: CalendarSettings): Color = when {
    settings.view == CalendarView.Month -> Color.Black
    settings.showWallpaper -> Color.Black.copy(alpha = settings.dim / 100f)
    else -> Color(0xFF101114)
}
