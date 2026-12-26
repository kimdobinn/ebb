package com.minimo.launcher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.LazyListState
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Velocity
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Swipes on Home and the App Drawer. The screens only attach these: the connections to their
// lists, the modifiers to their roots.

// How long after the last finger lifts the drawer still counts as touched (see isTouching).
private const val TOUCH_GRACE_MILLIS = 150L

// A downward swipe past the top of the Home list opens the notification shade once it is dragged
// this fraction of the screen height, or flung faster than this.
private const val SHADE_DRAG_FRACTION = 0.8f
private const val SHADE_FLING_VELOCITY = 1000f

/** How long a second swipe up opens the app list after the end of Home's list was reached. */
const val SECOND_SWIPE_MILLIS = 2_000L

/**
 * Sees every touch on the launcher first, without consuming it: starts each one afresh for
 * [LauncherDrawerState.onNewGesture] and keeps [LauncherDrawerState.isTouching] up to date.
 */
fun Modifier.observeLauncherTouches(drawerState: LauncherDrawerState): Modifier =
    pointerInput(drawerState) {
        coroutineScope {
            // The grace timer outlives each touch, so it runs in this scope, not the gesture's.
            val timerScope = this
            var releaseJob: Job? = null
            try {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    drawerState.onNewGesture()
                    // A touch that lands within the grace period of the last one still counts, or
                    // a quick second swipe down would only scroll the drawer list.
                    releaseJob?.cancel()
                    drawerState.isTouching = true
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                    releaseJob = timerScope.launch {
                        delay(TOUCH_GRACE_MILLIS.milliseconds)
                        drawerState.isTouching = false
                    }
                }
            } finally {
                // The launcher left the screen mid-touch (e.g. a long press opened Settings).
                drawerState.isTouching = false
            }
        }
    }

/**
 * Home's list: swiping up past its end pulls the drawer open with the finger; swiping down past
 * its top opens the notification shade. Where the list scrolls, the swipe that reaches its end
 * stops there, and only another soon after ([HomeSwipeConnection.waitsForSecond]) opens the
 * drawer, so scrolling to the last app does not open it by accident. [onDrawerOpen] runs when such a swipe lets go open; one
 * that falls back closed changes nothing on Home.
 */
@Composable
fun rememberHomeSwipeConnection(
    drawerState: LauncherDrawerState,
    listState: LazyListState,
    onDrawerOpen: () -> Unit,
    onShadeSwipe: () -> Unit
): HomeSwipeConnection {
    val shadeDragPx = LocalWindowInfo.current.containerSize.height * SHADE_DRAG_FRACTION
    val drawerOpen = rememberUpdatedState(onDrawerOpen)
    val shadeSwipe = rememberUpdatedState(onShadeSwipe)
    return remember(drawerState, listState, shadeDragPx) {
        HomeSwipeConnection(drawerState, listState, shadeDragPx, drawerOpen, shadeSwipe)
    }.also { connection ->
        LaunchedEffect(connection.reachedEndAt) {
            if (connection.reachedEndAt == 0L) return@LaunchedEffect
            delay(SECOND_SWIPE_MILLIS.milliseconds)
            connection.reachedEndAt = 0L
        }
    }
}

/** The drawer's list: pulling down past its top with a finger pulls the drawer closed. */
@Composable
fun rememberDrawerSwipeConnection(
    drawerState: LauncherDrawerState,
    listState: LazyListState,
    onCloseDragStart: () -> Unit
): NestedScrollConnection {
    val dragStart = rememberUpdatedState(onCloseDragStart)
    return remember(drawerState, listState) {
        DrawerSwipeConnection(drawerState, listState, dragStart)
    }
}

/**
 * Home's sideways swipes: to the right pulls the calendar in with the finger, to the left StandBy.
 * A page's state counts opening as a negative distance, so the calendar's is turned around.
 */
fun Modifier.homeSideSwipes(
    calendarState: LauncherDrawerState,
    standbyState: LauncherDrawerState,
    // Asked on every move. Taking the modifier away instead would cut off the touch under it.
    enabled: () -> Boolean
): Modifier =
    pointerInput(calendarState, standbyState) {
        // Home moves with the finger, so the speed is measured from the distances, not from
        // positions on Home.
        val tracker = VelocityTracker()
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = {
                dragged = 0f
                tracker.resetTracking()
            },
            onDragEnd = {
                val velocity = tracker.calculateVelocity().x
                if (calendarState.isDragging) calendarState.release(-velocity)
                if (standbyState.isDragging) standbyState.release(velocity)
            },
            onDragCancel = {
                calendarState.release(0f)
                standbyState.release(0f)
            },
            onHorizontalDrag = drag@{ change, amount ->
                if (!enabled()) return@drag
                dragged += amount
                tracker.addPosition(change.uptimeMillis, Offset(dragged, 0f))
                if (calendarState.isDragging || (amount > 0f && !standbyState.isDragging)) {
                    calendarState.dragBy(-amount)
                } else {
                    standbyState.dragBy(amount)
                }
            }
        )
    }

/** A page's own swipe, which pushes it back to its side of Home. */
fun Modifier.pageSideSwipes(state: LauncherDrawerState, onLeft: Boolean): Modifier =
    pointerInput(state, onLeft) {
        // Measured as on Home: the page moves with the finger too.
        val tracker = VelocityTracker()
        val sign = if (onLeft) -1f else 1f
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = {
                dragged = 0f
                tracker.resetTracking()
            },
            onDragEnd = { state.release(sign * tracker.calculateVelocity().x) },
            onDragCancel = { state.release(0f) },
            onHorizontalDrag = { change, amount ->
                dragged += amount
                tracker.addPosition(change.uptimeMillis, Offset(dragged, 0f))
                state.dragBy(sign * amount)
            }
        )
    }

/** StandBy on its side has pages of its own; swiping back past the first returns to Home. */
class StandByExitConnection(private val state: LauncherDrawerState) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput && state.isDragging) drag(available) else Offset.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput && available.x > 0f) drag(available) else Offset.Zero

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!state.isDragging) return Velocity.Zero
        state.release(available.x)
        return available
    }

    private fun drag(available: Offset): Offset {
        state.dragBy(available.x)
        return Offset(available.x, 0f)
    }
}

/** Lets a list's finger scrolls move the drawer: [drag] starts that, the rest follows the finger. */
abstract class DrawerDragConnection(
    protected val drawerState: LauncherDrawerState
) : NestedScrollConnection {
    /** Whether the drawer springs away from this list's screen; a drag then catches it. */
    protected abstract val settlingAway: Boolean

    // Once the drawer follows the finger, reversing moves it back before the list scrolls. While
    // it springs towards the other screen, a new drag catches it and follows the finger again, as
    // on the lockscreen, instead of scrolling a screen (or opening the shade) on its way out.
    // Only a finger catches it: a mouse wheel sends no fling to release the drag.
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput &&
            (drawerState.isDragging || (settlingAway && drawerState.isTouching))
        ) {
            drag(available)
        } else {
            Offset.Zero
        }

    /** Ends a drawer drag with the fling's velocity; false if the drawer was not dragged. */
    protected fun release(available: Velocity): Boolean {
        if (!drawerState.isDragging) return false
        drawerState.release(available.y)
        return true
    }

    protected fun drag(available: Offset): Offset {
        drawerState.dragBy(available.y)
        return Offset(0f, available.y)
    }
}

class HomeSwipeConnection(
    drawerState: LauncherDrawerState,
    private val listState: LazyListState,
    private val shadeDragPx: Float,
    private val onDrawerOpen: State<() -> Unit>,
    private val onShadeSwipe: State<() -> Unit>
) : DrawerDragConnection(drawerState) {
    // How far this swipe went down past the top of the list, towards the shade.
    private var shadeDrag = 0f

    internal var reachedEndAt by mutableLongStateOf(0L)

    /** The end was just reached: the next swipe up opens the drawer. */
    val waitsForSecond: Boolean get() = reachedEndAt != 0L

    // Decided once for each touch, as it starts to scroll.
    private var gesture = -1
    private var mayOpen = false
    private var goingUp = false

    override val settlingAway get() = drawerState.isSettlingOpen

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && gesture != drawerState.gesture) {
            gesture = drawerState.gesture
            goingUp = false
            // A list that fits on the screen has nothing to scroll by accident.
            mayOpen = !listState.canScrollForward && (waitsForSecond || !listState.canScrollBackward)
        }
        return super.onPreScroll(available, source)
    }

    private fun waitForSecond() {
        if (goingUp && !mayOpen && !listState.canScrollForward) {
            reachedEndAt = SystemClock.uptimeMillis()
        }
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset {
        if (source != NestedScrollSource.UserInput) {
            shadeDrag = 0f
            return Offset.Zero
        }
        if (consumed.y + available.y != 0f) goingUp = consumed.y + available.y < 0
        // Only with a finger on the screen: a mouse wheel sends no fling to release the drag.
        if (available.y < 0 &&
            mayOpen &&
            drawerState.isTouching &&
            !listState.canScrollForward &&
            !drawerState.isOpen
        ) {
            shadeDrag = 0f
            return drag(available)
        }
        shadeDrag =
            if (available.y > 0 && !listState.canScrollBackward) shadeDrag + available.y else 0f
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val swipedDown = shadeDrag
        shadeDrag = 0f
        if (release(available)) {
            if (drawerState.isOpen) onDrawerOpen.value()
            return available
        }
        if (swipedDown > shadeDragPx ||
            (available.y > SHADE_FLING_VELOCITY && !listState.canScrollBackward)
        ) {
            onShadeSwipe.value()
        }
        waitForSecond()
        return Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        shadeDrag = 0f
        // The fling may have been what reached the end.
        waitForSecond()
        return Velocity.Zero
    }
}

private class DrawerSwipeConnection(
    drawerState: LauncherDrawerState,
    private val listState: LazyListState,
    private val onCloseDragStart: State<() -> Unit>
) : DrawerDragConnection(drawerState) {
    override val settlingAway get() = drawerState.isSettlingClosed

    // Only with a finger on the screen: not a mouse wheel, nor a fling's overscroll.
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset =
        if (source == NestedScrollSource.UserInput &&
            drawerState.isTouching &&
            available.y > 0 &&
            !listState.canScrollBackward &&
            drawerState.isOpen
        ) {
            if (!drawerState.isDragging) onCloseDragStart.value()
            drag(available)
        } else {
            Offset.Zero
        }

    override suspend fun onPreFling(available: Velocity): Velocity =
        if (release(available)) available else Velocity.Zero
}
