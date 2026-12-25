package dev.ebb.calendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimo.launcher.R
import com.minimo.launcher.ui.home.rememberDrawerImeInsets
import dev.ebb.calendar.CalendarStore
import dev.ebb.calendar.TodoItem
import dev.ebb.calendar.TodoSticky
import dev.ebb.calendar.parseHex

/** Glance's to-do list: a tile for each sticky, with its items. */
@Composable
fun TodoPanel(store: CalendarStore, style: CalendarStyle, modifier: Modifier = Modifier) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var naming by remember { mutableStateOf<TodoSticky?>(null) }
    var adding by remember { mutableStateOf(false) }

    fun edit(id: String?) {
        val previous = editingId
        if (previous == id) return
        editingId = id
        store.editingTodoId = id
        // An item left empty was never written.
        if (previous != null && store.data.todos[previous]?.text?.isBlank() == true) {
            store.deleteTodo(previous)
        }
    }

    // A field also loses focus because the next one took over.
    fun endEdit(id: String) {
        if (editingId == id) edit(null)
    }
    DisposableEffect(store) { onDispose { edit(null) } }
    BackHandler(enabled = editingId != null) { edit(null) }

    val text = style.body.copy(fontSize = 15.sp, lineHeight = 21.sp, color = style.text)
    val stickies = store.stickies
    Column(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(rememberDrawerImeInsets())
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(style.gap)
    ) {
        stickies.forEach { sticky ->
            key(sticky.id) {
                StickyTile(
                    sticky = sticky,
                    items = store.todos(sticky.id),
                    others = stickies.filter { it.id != sticky.id },
                    store = store,
                    style = style,
                    text = text,
                    editingId = editingId,
                    onEdit = ::edit,
                    onEndEdit = ::endEdit,
                    onRename = { naming = sticky },
                    onAddSticky = { adding = true }
                )
            }
        }
    }

    naming?.let { sticky ->
        NameDialog("Rename Sticky", sticky.name, onDismiss = { naming = null }) {
            store.editSticky(sticky.copy(name = it))
        }
    }
    if (adding) NameDialog("New Sticky", "", onDismiss = { adding = false }, store::addSticky)
}

@Composable
private fun StickyTile(
    sticky: TodoSticky,
    items: List<TodoItem>,
    others: List<TodoSticky>,
    store: CalendarStore,
    style: CalendarStyle,
    text: TextStyle,
    editingId: String?,
    onEdit: (String?) -> Unit,
    onEndEdit: (String) -> Unit,
    onRename: () -> Unit,
    onAddSticky: () -> Unit
) {
    var folded by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var coloring by remember { mutableStateOf(false) }
    val addItem = { onEdit(store.addTodo(sticky.id).id) }
    Column(
        Modifier
            .fillMaxWidth()
            .calendarTile(style)
            .padding(start = 12.dp, end = 4.dp, bottom = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .clickable { folded = !folded }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .size(9.dp)
                        .background(parseHex(sticky.color) ?: Color.Gray, CircleShape)
                )
                Text(
                    sticky.name.ifEmpty { "Untitled" } +
                            if (folded) " · ${items.count { !it.done }}" else "",
                    style = text,
                    color = style.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CalendarIcon(R.drawable.ic_add, "Add to ${sticky.name}", style, size = 40.dp) {
                folded = false
                addItem()
            }
            Box {
                CalendarIcon(R.drawable.ic_more_vert, "Options for ${sticky.name}", style, size = 40.dp) {
                    menu = true
                }
                DropdownMenu(menu, { menu = false }) {
                    @Composable
                    fun item(label: String, action: () -> Unit) =
                        DropdownMenuItem({ Text(label) }, { menu = false; action() })
                    item("Rename…", onRename)
                    item("Color…") { coloring = true }
                    item("New Sticky…", onAddSticky)
                    if (items.any { it.done }) item("Clear Done") {
                        items.filter { it.done }.forEach { store.deleteTodo(it.id) }
                    }
                    if (others.isNotEmpty()) item("Remove Sticky") { store.removeSticky(sticky.id) }
                }
                DropdownMenu(coloring, { coloring = false }) {
                    TodoSticky.PALETTE.chunked(3).forEach { row ->
                        Row {
                            row.forEach { hex ->
                                Box(
                                    Modifier
                                        .padding(8.dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(parseHex(hex)!!)
                                        .clickable {
                                            coloring = false
                                            store.editSticky(sticky.copy(color = hex))
                                        }
                                        .semantics { contentDescription = hex }
                                )
                            }
                        }
                    }
                }
            }
        }
        if (folded) return@Column
        if (items.isEmpty()) {
            Text(
                "Tap to add",
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = addItem)
                    .padding(vertical = 6.dp),
                style = text,
                color = style.text.copy(alpha = 0.3f)
            )
        }
        items.forEach { item ->
            key(item.id) {
                TodoRow(item, others, item.id == editingId, store, style, text, onEdit, onEndEdit)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TodoRow(
    item: TodoItem,
    otherStickies: List<TodoSticky>,
    editing: Boolean,
    store: CalendarStore,
    style: CalendarStyle,
    text: TextStyle,
    onEdit: (String?) -> Unit,
    onEndEdit: (String) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .clickable(role = Role.Checkbox) { store.setTodoDone(item.id, !item.done) }
                .semantics { contentDescription = if (item.done) "Done" else "Not done" }
                .padding(top = 9.dp, bottom = 9.dp, end = 10.dp)
                .size(16.dp)
                .border(1.5.dp, style.muted, CircleShape)
                .padding(4.dp)
                .background(if (item.done) style.muted else Color.Transparent, CircleShape)
        )
        Box(
            Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            if (editing) {
                TodoField(item, store, style, text, onEdit, onEndEdit)
            } else {
                Text(
                    item.text,
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onLongClick = { menu = true }, onClick = { onEdit(item.id) }
                        )
                        .padding(vertical = 6.dp),
                    style = text.copy(
                        textDecoration = if (item.done) TextDecoration.LineThrough else null
                    ),
                    color = if (item.done) style.text.copy(alpha = 0.4f) else style.text
                )
            }
            DropdownMenu(menu, { menu = false }) {
                otherStickies.forEach { sticky ->
                    DropdownMenuItem(
                        { Text("Move to ${sticky.name.ifEmpty { "Untitled" }}") },
                        { menu = false; store.moveTodo(item.id, sticky.id) }
                    )
                }
                DropdownMenuItem({ Text("Delete") }, { menu = false; store.deleteTodo(item.id) })
            }
        }
    }
}

@Composable
private fun TodoField(
    item: TodoItem,
    store: CalendarStore,
    style: CalendarStyle,
    text: TextStyle,
    onEdit: (String?) -> Unit,
    onEndEdit: (String) -> Unit
) {
    val focus = remember { FocusRequester() }
    var hadFocus by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(item.text, TextRange(item.text.length))) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = field,
        onValueChange = { typed ->
            val cursor = typed.selection.start
            val isReturn = typed.text.length == field.text.length + 1 && cursor > 0 &&
                    typed.text[cursor - 1] == '\n'
            if (isReturn) {
                // Return goes on to a new item, with whatever was after the cursor.
                store.setTodoText(item.id, typed.text.take(cursor - 1))
                onEdit(store.addTodo(item.stickyId, typed.text.drop(cursor), afterId = item.id).id)
            } else {
                field = typed
                store.setTodoText(item.id, typed.text)
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged {
                if (it.isFocused) hadFocus = true else if (hadFocus) onEndEdit(item.id)
            }
            .padding(vertical = 6.dp),
        textStyle = text,
        cursorBrush = SolidColor(style.text),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    )
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onDone: (String) -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true) },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onDone(name.trim()); onDismiss() }) {
                Text("Done")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
