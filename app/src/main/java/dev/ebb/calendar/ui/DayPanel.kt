package dev.ebb.calendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimo.launcher.R
import com.minimo.launcher.ui.home.rememberDrawerImeInsets
import com.minimo.launcher.ui.theme.LocalScreenMargin
import dev.ebb.calendar.CalendarStore
import dev.ebb.calendar.occurs
import dev.ebb.calendar.parseHex
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DateFormat = DateTimeFormatter.ofPattern("EEE, MMM d")

/**
 * A day larger, at the bottom: a tile in the calendar is a finger wide. While it is only shown the
 * calendar behind it can still be used. When [editing] it is above the keyboard, and every keystroke
 * is saved and shows in the calendar.
 */
@Composable
fun DayPanel(
    date: LocalDate,
    editing: Boolean,
    store: CalendarStore,
    style: CalendarStyle,
    onAction: (DayAction) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val note = store.note(date)
    val dark = Color(0xFF16171A)
    val shape = RoundedCornerShape(16.dp)
    // Pulled down, it closes.
    var pulled by remember { mutableFloatStateOf(0f) }
    val closeAt = with(LocalDensity.current) { 48.dp.toPx() }
    Box(
        Modifier
            .fillMaxSize()
            .then(
                if (editing) Modifier.clickable(
                    remember { MutableInteractionSource() }, indication = null, onClick = onClose
                ) else Modifier
            )
            .windowInsetsPadding(rememberDrawerImeInsets().union(WindowInsets.navigationBars)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .padding(LocalScreenMargin.current)
                .fillMaxWidth()
                .background(
                    style.fill(parseHex(note?.color), editing = true).compositeOver(dark), shape
                )
                .border(2.dp, style.text, shape)
                .draggable(
                    rememberDraggableState { pulled += it }, Orientation.Vertical, enabled = !editing,
                    onDragStarted = { pulled = 0f },
                    onDragStopped = { velocity -> if (pulled + velocity * 0.1f > closeAt) onClose() }
                )
                // While editing, taps on the tile itself do nothing, not even close it.
                .clickable(
                    remember { MutableInteractionSource() }, indication = null,
                    onClickLabel = DayAction.Edit.label
                ) { if (!editing) onAction(DayAction.Tap) }
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    date.format(DateFormat),
                    modifier = Modifier.weight(1f),
                    style = style.header.copy(fontSize = 14.sp, lineHeight = 18.sp),
                    color = style.muted,
                    maxLines = 1
                )
                CalendarIcon(R.drawable.ic_palette, "Day color", style) { onAction(DayAction.Color) }
                CalendarIcon(R.drawable.ic_repeat, "Repeating tasks", style) {
                    onAction(DayAction.Repeating)
                }
                CalendarIcon(R.drawable.ic_date_range, "Color days", style) {
                    onAction(DayAction.ColorDays)
                }
                CalendarIcon(R.drawable.ic_history, "History", style) { onAction(DayAction.History) }
                CalendarIcon(
                    if (editing) R.drawable.ic_check else R.drawable.ic_close,
                    if (editing) "Done" else "Close", style, size = 40.dp, highlighted = true,
                    onClick = onClose
                )
            }
            val textStyle = style.body.copy(fontSize = 17.sp, lineHeight = 24.sp, color = style.text)
            val tasks = store.activeTasks.filter { it.occurs(date) }
            tasks.forEach { Text(it.text, style = textStyle, color = style.muted) }
            if (!editing) key(date) {
                val scroll = rememberScrollState()
                val text = note?.text.orEmpty().trimEnd()
                if (text.isNotEmpty() || tasks.isEmpty()) Text(
                    text.ifEmpty { "Double tap to write" },
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        // Only a long day scrolls; elsewhere a pull down closes the box.
                        .verticalScroll(scroll, enabled = scroll.maxValue > 0)
                        .padding(end = 8.dp),
                    style = textStyle, color = if (text.isEmpty()) style.muted else style.text
                )
            } else key(date) {
                val focus = remember { FocusRequester() }
                val saved = note?.text.orEmpty()
                var field by remember {
                    mutableStateOf(TextFieldValue(saved, TextRange(saved.length)))
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
                // An earlier version was restored while the day is open.
                LaunchedEffect(saved) {
                    if (saved != field.text) field = TextFieldValue(saved, TextRange(saved.length))
                }
                BasicTextField(
                    value = field,
                    onValueChange = {
                        field = it
                        store.setText(date, it.text)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 240.dp)
                        .verticalScroll(rememberScrollState())
                        .focusRequester(focus)
                        .padding(end = 8.dp),
                    textStyle = textStyle,
                    cursorBrush = SolidColor(style.text),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
            }
        }
    }
}
