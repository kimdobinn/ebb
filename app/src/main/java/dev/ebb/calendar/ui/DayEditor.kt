package dev.ebb.calendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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

private val DateFormat = DateTimeFormatter.ofPattern("EEEE, MMMM d")

/**
 * A day being edited. Glance edits inside the tile; a tile here is a finger wide, so the same tile
 * opens larger above the keyboard. Every keystroke is saved, and shows in the calendar behind it.
 */
@Composable
fun DayEditor(
    date: LocalDate,
    store: CalendarStore,
    style: CalendarStyle,
    onAction: (DayAction) -> Unit,
    onDone: () -> Unit
) {
    BackHandler(onBack = onDone)
    val note = store.note(date)
    val dark = Color(0xFF16171A)
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxSize()
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDone)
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
                // Taps on the tile itself do not close it.
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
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
                    R.drawable.ic_check, "Done", style, size = 40.dp, highlighted = true,
                    onClick = onDone
                )
            }
            val textStyle = style.body.copy(fontSize = 17.sp, lineHeight = 24.sp, color = style.text)
            store.activeTasks.filter { it.occurs(date) }.forEach {
                Text(it.text, style = textStyle, color = style.muted)
            }
            key(date) {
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
