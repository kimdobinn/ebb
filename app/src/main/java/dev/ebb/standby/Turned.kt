package dev.ebb.standby

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/**
 * Lays its content out in [landscape] or upright whichever way the window is, by turning it a
 * quarter. The screen saver needs this: Android gives it no say over the screen's orientation.
 */
@Composable
fun Turned(
    landscape: Boolean,
    flipped: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) = Box(
    modifier.layout { measurable, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if ((width >= height) == landscape) {
            val placeable = measurable.measure(constraints)
            layout(width, height) { placeable.place(0, 0) }
        } else {
            val placeable = measurable.measure(Constraints.fixed(height, width))
            layout(width, height) {
                placeable.placeWithLayer(
                    (width - placeable.width) / 2, (height - placeable.height) / 2
                ) { rotationZ = if (flipped) -90f else 90f }
            }
        }
    }
) { content() }
