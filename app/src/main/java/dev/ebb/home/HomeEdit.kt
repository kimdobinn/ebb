package dev.ebb.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.minimo.launcher.R
import com.minimo.launcher.ui.entities.AppInfo
import com.minimo.launcher.ui.theme.Dimens
import dev.ebb.ui.Pill
import dev.ebb.ui.settingsTextSize
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val ROW_KEY = "app:"
private val HANDLE_WIDTH = 72.dp
private val EDGE = 56.dp
private val EDGE_SPEED = 9.dp

/**
 * Home while its apps are being edited: which are chosen, their order, and the one being dragged.
 * Only apps outside folders take part; folders keep their own menu and place.
 */
@Stable
class HomeEdit {
    var isActive by mutableStateOf(false)
        private set
    var selected by mutableStateOf<Set<String>>(emptySet())
        private set

    /** The apps in the order shown while editing. */
    var order by mutableStateOf<List<AppInfo>>(emptyList())
        private set
    val chosen: List<AppInfo> get() = order.filter { it.id in selected }

    var draggedId by mutableStateOf<String?>(null)
        private set
    private var finger by mutableFloatStateOf(0f)
    private var grabbed = 0f
    private var moved = false
    private var orderAtGrab: List<String> = emptyList()

    // A row let go glides into its place.
    private var landingId by mutableStateOf<String?>(null)
    private val landing = Animatable(0f)
    private var landingJob: Job? = null

    /** Whether the row is out of the list's hands: moved by the finger, or landing. */
    fun isLoose(id: String) = id == draggedId || id == landingId

    fun start(apps: List<AppInfo>, id: String) {
        order = apps
        selected = setOf(id)
        isActive = true
    }

    fun finish() {
        if (!isActive) return
        isActive = false
        selected = emptySet()
        draggedId = null
        landingJob?.cancel()
        landingId = null
    }

    fun toggle(id: String) {
        selected = if (id in selected) selected - id else selected + id
    }

    /** Apps changed underneath, such as one uninstalled: keeps the order shown for the rest. */
    fun sync(apps: List<AppInfo>) {
        if (!isActive) return
        val byId = apps.associateBy { it.id }
        val kept = order.mapNotNull { byId[it.id] }
        val keptIds = kept.mapTo(HashSet()) { it.id }
        order = kept + apps.filter { it.id !in keptIds }
        selected = selected intersect byId.keys
        if (order.isEmpty()) finish()
    }

    /** Moves an app by [steps] places, for TalkBack. */
    fun move(id: String, steps: Int): Boolean {
        val from = order.indexOfFirst { it.id == id }
        val to = from + steps
        if (from < 0 || to !in order.indices) return false
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }

    internal fun grab(id: String, row: LazyListItemInfo, list: LazyListState, y: Float) {
        landingJob?.cancel()
        landingId = null
        draggedId = id
        orderAtGrab = order.map { it.id }
        finger = y
        grabbed = y - list.top(row)
        moved = false
    }

    internal fun dragTo(y: Float, list: LazyListState): Boolean {
        finger = y
        moved = true
        return reorder(list)
    }

    /** Takes the place the dragged row is over; true if it moved. */
    private fun reorder(list: LazyListState): Boolean {
        val id = draggedId ?: return false
        val rows = list.layoutInfo.visibleItemsInfo
        val dragged = rows.firstOrNull { it.key == ROW_KEY + id } ?: return false
        val middle = finger - grabbed + dragged.size / 2f
        val target = rows.firstOrNull { row ->
            row !== dragged && row.appId != null && middle >= list.top(row) && middle < list.top(row) + row.size
        } ?: return false
        val from = order.indexOfFirst { it.id == id }
        val to = order.indexOfFirst { it.id == target.appId }
        if (from < 0 || to < 0) return false
        // The list keeps its first visible row in place, which must not be the one that moves.
        val first = list.firstVisibleItemIndex
        if (dragged.index == first || target.index == first) {
            list.requestScrollToItem(first, list.firstVisibleItemScrollOffset)
        }
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }

    /** Lets the row go; true if the order changed. */
    internal fun drop(list: LazyListState, scope: CoroutineScope): Boolean {
        val id = draggedId ?: return false
        val from = shift(id, list)
        draggedId = null
        landingId = id
        landingJob = scope.launch {
            landing.snapTo(from)
            landing.animateTo(0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium))
            landingId = null
        }
        return order.map { it.id } != orderAtGrab
    }

    /** How far the row is drawn from its place in the list. */
    fun shift(id: String, list: LazyListState): Float = when (id) {
        draggedId -> list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == ROW_KEY + id }
            ?.let { finger - grabbed - list.top(it) } ?: 0f

        landingId -> landing.value
        else -> 0f
    }

    /** Scrolls while the dragged row is held at the top or bottom. */
    internal fun scrollAtEdge(list: LazyListState, edge: Float, speed: Float): Boolean {
        if (!moved) return false
        // The end padding is where the bar covers the list.
        val height = list.layoutInfo.run { viewportSize.height - afterContentPadding }
        val over = when {
            finger < edge -> (finger - edge) / edge
            finger > height - edge -> (finger - (height - edge)) / edge
            else -> return false
        }
        list.dispatchRawDelta(over.coerceIn(-1f, 1f) * speed)
        return reorder(list)
    }
}

private val LazyListItemInfo.appId: String?
    get() = (key as? String)?.takeIf { it.startsWith(ROW_KEY) }?.removePrefix(ROW_KEY)

/** Where the row is, from the top of the list as laid out. */
private fun LazyListState.top(row: LazyListItemInfo): Float =
    (row.offset - layoutInfo.viewportStartOffset).toFloat()

/**
 * Holding an app starts editing with it chosen, and moving on without letting go drags it. Later,
 * its handle drags at once. On the list's own place, so it goes on while the rows change under it.
 */
fun Modifier.homeEditGestures(
    edit: HomeEdit,
    list: LazyListState,
    haptics: HapticFeedback,
    scope: CoroutineScope,
    /** The empty space at the end of the rows. */
    margin: Dp,
    onStart: (id: String) -> Unit,
    onReordered: () -> Unit
): Modifier = pointerInput(edit, list, margin) {
    fun rowAt(y: Float) = list.layoutInfo.visibleItemsInfo.firstOrNull {
        it.appId != null && y >= list.top(it) && y < list.top(it) + it.size
    }
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val touched = rowAt(down.position.y) ?: return@awaitEachGesture
        if (edit.isActive && down.position.x > size.width - (margin + HANDLE_WIDTH).toPx()) {
            down.consume()
        } else {
            // The same touch again, once the rows have seen it.
            val seen = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
            // Beside the box there is no app to hold, only a row's height.
            if (!edit.isActive && seen?.isConsumed != true) return@awaitEachGesture
            awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
        }
        val row = rowAt(down.position.y) ?: return@awaitEachGesture
        val id = row.appId?.takeIf { it == touched.appId } ?: return@awaitEachGesture
        if (!edit.isActive) onStart(id)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        edit.grab(id, row, list, down.position.y)
        var moving = false
        try {
            while (true) {
                // Before the list sees it, which would scroll.
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                event.changes.forEach { it.consume() }
                if (!change.pressed) break
                if (abs(change.position.y - down.position.y) > viewConfiguration.touchSlop) {
                    moving = true
                }
                if (moving && edit.dragTo(change.position.y, list)) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                }
            }
        } finally {
            if (edit.drop(list, scope)) onReordered()
        }
    }
}

/** Keeps the list moving while a row is held at its edge. */
@Composable
fun HomeEditScrolling(edit: HomeEdit, list: LazyListState) {
    val density = LocalDensity.current
    LaunchedEffect(edit.draggedId) {
        if (edit.draggedId == null) return@LaunchedEffect
        val edge = with(density) { EDGE.toPx() }
        val speed = with(density) { EDGE_SPEED.toPx() }
        while (true) {
            withFrameNanos { }
            edit.scrollAtEdge(list, edge, speed)
        }
    }
}

/** Around an app's row while editing: a mark when chosen, a handle, and its place under the finger. */
@Composable
fun HomeEditRow(
    app: AppInfo,
    edit: HomeEdit,
    list: LazyListState,
    modifier: Modifier,
    textColor: Color,
    /** The chosen mark's colour. */
    mark: Color,
    onReordered: () -> Unit,
    content: @Composable () -> Unit
) {
    val selected = app.id in edit.selected
    val dragged = edit.draggedId == app.id
    val colors = MaterialTheme.colorScheme
    // Over a wallpaper the names are not in the theme's colour, so its surface may not suit them.
    val lifted = if (textColor == colors.onSurface) colors.surfaceContainerHighest
    else if (textColor.luminance() > 0.5f) Color(0xFF2A2A2E) else Color(0xFFF1F1F4)
    Row(
        modifier
            .graphicsLayer {
                translationY = edit.shift(app.id, list)
                alpha = if (dragged) 0.92f else 1f
                scaleX = if (dragged) 1.03f else 1f
                scaleY = scaleX
            }
            .fillMaxWidth()
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Move up") { edit.move(app.id, -1).also { if (it) onReordered() } },
                    CustomAccessibilityAction("Move down") { edit.move(app.id, 1).also { if (it) onReordered() } }
                )
            }
            .toggleable(
                selected, interactionSource = null, indication = null, role = Role.Checkbox
            ) { edit.toggle(app.id) }
            .then(
                if (dragged) Modifier.background(lifted, RoundedCornerShape(16.dp))
                else Modifier
            )
            .drawBehind {
                val center = Offset(Dimens.APP_HORIZONTAL_SPACING.toPx() / 2, size.height / 2)
                if (selected) drawCircle(mark, 5.dp.toPx(), center)
                else drawCircle(
                    textColor.copy(alpha = 0.45f), 4.5.dp.toPx(), center,
                    style = Stroke(1.dp.toPx())
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) { content() }
        Icon(
            painterResource(R.drawable.ic_drag_handle),
            contentDescription = null,
            tint = textColor.copy(alpha = 0.6f),
            modifier = Modifier
                .padding(end = 16.dp)
                .size(24.dp)
        )
    }
}

class HomeEditAction(val label: String, val onClick: () -> Unit)

/** What can be done with the chosen apps. */
@Composable
fun HomeEditBar(
    edit: HomeEdit,
    actions: List<HomeEditAction>,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val chosen = edit.chosen
    Column(
        modifier
            .navigationBarsPadding()
            .fillMaxWidth()
            .shadow(12.dp, shape)
            .background(colors.surfaceContainerHighest, shape)
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (chosen.size) {
                    0 -> "Choose apps"
                    1 -> chosen[0].name
                    else -> "${chosen.size} apps"
                },
                fontSize = settingsTextSize(),
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = edit::finish) { Text("Done", fontSize = settingsTextSize() * 0.85f) }
        }
        if (actions.isEmpty()) {
            Text(
                "Tap apps to choose them. Drag to change the order.",
                color = colors.onSurfaceVariant,
                fontSize = settingsTextSize() * 0.75f
            )
        }
        FlowRow(
            Modifier.padding(top = if (actions.isEmpty()) 0.dp else 4.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            actions.forEach { Pill(it.label, onClick = it.onClick) }
        }
    }
}
