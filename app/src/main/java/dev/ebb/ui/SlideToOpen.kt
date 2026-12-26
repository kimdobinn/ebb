package dev.ebb.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val OPEN_DISTANCE = 72.dp
private val FLING_DISTANCE = 24.dp
private val FLING_SPEED = 500.dp
private val NUDGE = 12.dp
private const val FOLLOW = 0.65f

/**
 * Opens by sliding to the left: it follows the finger, ticks once it is far enough, and opens when
 * let go. Sliding back first cancels. A tap only nudges it, to show which way it goes; for TalkBack
 * a double tap opens it as usual.
 */
@Composable
fun Modifier.slideToOpen(onLongPress: (() -> Unit)? = null, onOpen: () -> Unit): Modifier {
    val open by rememberUpdatedState(onOpen)
    val longPress by rememberUpdatedState(onLongPress)
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    fun settle(velocity: Float = 0f) = scope.launch {
        offset.animateTo(
            0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium), velocity
        )
    }
    return graphicsLayer { translationX = offset.value }
        .semantics {
            onClick { open(); true }
            if (longPress != null) onLongClick { longPress?.invoke(); true }
        }
        .pointerInput(Unit) {
            detectTapGestures(
                onLongPress = longPress?.let { action ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        action()
                    }
                },
                onTap = {
                    scope.launch {
                        offset.animateTo(-NUDGE.toPx(), spring(stiffness = Spring.StiffnessMedium))
                        settle()
                    }
                }
            )
        }
        .pointerInput(Unit) {
            val openPx = OPEN_DISTANCE.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // To the right belongs to the page behind, which brings in the calendar.
                val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                    if (over < 0f) change.consume()
                } ?: return@awaitEachGesture
                // It moves with the finger, so the speed is measured from the distances, not from
                // positions on it.
                val tracker = VelocityTracker()
                var travelled = 0f
                var dragged = 0f
                var armed = false
                tracker.addPosition(start.uptimeMillis, Offset.Zero)
                val finished = horizontalDrag(start.id) { change ->
                    val moved = change.positionChange().x
                    travelled += moved
                    dragged = (dragged - moved).coerceAtLeast(0f)
                    tracker.addPosition(change.uptimeMillis, Offset(travelled, 0f))
                    change.consume()
                    if (dragged >= openPx != armed) {
                        armed = !armed
                        if (armed) {
                            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        }
                    }
                    // It follows at a distance, more so past the point where it opens, so a name at
                    // the left edge stays readable.
                    val shown = FOLLOW * if (dragged <= openPx) dragged else openPx + (dragged - openPx) * 0.4f
                    scope.launch { offset.snapTo(-shown) }
                }
                val velocity = -tracker.calculateVelocity().x
                val flung = velocity > FLING_SPEED.toPx() && dragged > FLING_DISTANCE.toPx()
                if (finished && (flung || dragged >= openPx && velocity > -FLING_SPEED.toPx())) {
                    open()
                }
                settle()
            }
        }
}

/**
 * Opens when held, for what is on Home but not an app: a swipe there turns the page. For TalkBack a
 * double tap opens it as usual.
 */
@Composable
fun Modifier.holdToOpen(onOpen: () -> Unit): Modifier {
    val open by rememberUpdatedState(onOpen)
    val haptics = LocalHapticFeedback.current
    return semantics { onClick { open(); true } }
        .pointerInput(Unit) {
            detectTapGestures(
                onLongPress = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    open()
                }
            )
        }
}

/**
 * Two quick taps anywhere, whatever is under them. Only watches, so everything under the finger
 * still works. [ignore] leaves out places whose own taps come this fast, such as buttons.
 */
fun Modifier.onDoubleTapAnywhere(ignore: (Offset) -> Boolean, onDoubleTap: () -> Unit): Modifier =
    pointerInput(onDoubleTap) {
        var lastTap = 0L
        var lastPosition = Offset.Zero
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var isTap = !ignore(down.position)
            var upTime = down.uptimeMillis
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size > 1 || event.changes.any {
                        (it.position - down.position).getDistance() > viewConfiguration.touchSlop
                    }
                ) isTap = false
                upTime = event.changes.first().uptimeMillis
            } while (event.changes.any { it.pressed })
            if (upTime - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) isTap = false
            val isSecond = isTap &&
                    down.uptimeMillis - lastTap <= viewConfiguration.doubleTapTimeoutMillis &&
                    (down.position - lastPosition).getDistance() < 100.dp.toPx()
            lastTap = if (isTap && !isSecond) upTime else 0L
            lastPosition = down.position
            if (isSecond) onDoubleTap()
        }
    }
