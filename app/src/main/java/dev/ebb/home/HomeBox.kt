package dev.ebb.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The box around Home's apps. In it a slide to the left opens an app; beside it the same slide
 * turns to StandBy. All of them take the same place, so only the look changes.
 */
enum class HomeBox(val label: String) {
    Soft("Soft"), Outline("Outline"), Glass("Glass"), EdgeTab("Edge Tab"), Line("Line"),
    Corners("Corners"), Label("Label"), Notebook("Notebook"), Pills("Pills");

    /** The names' colour, where [text] is the usual one and [ground] what is behind the box. */
    fun textColor(text: Color, ground: Color): Color = if (this == Label) ground else text

    companion object {
        /** From the screen's margin to the box, and from the box to the names. */
        val INSET = 12.dp

        // Free of apps at the right, where the thumb turns the page.
        private const val FREE_WIDTH = 0.25f

        fun freeWidth(screenWidth: Dp, margin: Dp): Dp = maxOf(screenWidth * FREE_WIDTH, margin)
    }
}

/** Where the rows are, for drawing around them: from the first to the last, or past the edges. */
class BoxRows(val top: Float, val bottom: Float, val ends: List<Float>)

fun LazyListState.boxRows(beyond: Float): BoxRows? {
    val info = layoutInfo
    val rows = info.visibleItemsInfo
    if (rows.isEmpty()) return null
    val ends = rows.map { (it.offset + it.size - info.viewportStartOffset).toFloat() }
    return BoxRows(
        top = if (rows.first().index == 0) (rows.first().offset - info.viewportStartOffset).toFloat() else -beyond,
        bottom = if (rows.last().index == info.totalItemsCount - 1) ends.last()
        else info.viewportSize.height + beyond,
        ends = ends
    )
}

/** Room above the first and below the last row. */
val BOX_PADDING = 8.dp

/** Draws [box] around [rows], from [left] to [right]. [Pills] are drawn by the rows themselves. */
fun DrawScope.drawHomeBox(
    box: HomeBox, rows: BoxRows, left: Float, right: Float, text: Color, ground: Color,
    // Smaller for a preview.
    scale: Float = 1f
) {
    val u = 1.dp.toPx() * scale
    val hair = 1.dp.toPx()
    val pad = BOX_PADDING.toPx() * scale
    val place = Rect(left, rows.top - pad, right, rows.bottom + pad)
    val round = CornerRadius(20 * u)
    fun fill(color: Color, corner: CornerRadius = round) =
        drawRoundRect(color, topLeft = place.topLeft, size = place.size, cornerRadius = corner)

    fun line(from: Offset, to: Offset, alpha: Float) = drawLine(
        text.copy(alpha = alpha), from, to, hair
    )
    when (box) {
        HomeBox.Soft -> fill(text.copy(alpha = 0.09f))
        HomeBox.Outline -> drawRoundRect(
            text.copy(alpha = 0.45f), topLeft = place.topLeft, size = place.size, cornerRadius = round,
            style = Stroke(hair)
        )

        HomeBox.Glass -> {
            // Tinted towards the background, so the names stay as readable as without it.
            drawRoundRect(
                Brush.linearGradient(
                    listOf(ground.copy(alpha = 0.42f), ground.copy(alpha = 0.2f)),
                    place.topLeft, place.bottomRight
                ), topLeft = place.topLeft, size = place.size, cornerRadius = round
            )
            drawRoundRect(
                Brush.linearGradient(
                    listOf(text.copy(alpha = 0.55f), text.copy(alpha = 0.08f), text.copy(alpha = 0.3f)),
                    place.topLeft, place.bottomRight
                ), topLeft = place.topLeft, size = place.size, cornerRadius = round, style = Stroke(hair)
            )
        }

        HomeBox.EdgeTab -> {
            val corner = CornerRadius(28 * u)
            val path = Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(0f, place.top, place.right, place.bottom),
                        topRight = corner, bottomRight = corner
                    )
                )
            }
            drawPath(path, text.copy(alpha = 0.11f))
        }

        HomeBox.Line -> line(place.topRight, place.bottomRight, 0.6f)
        HomeBox.Corners -> {
            val arm = 18 * u
            for ((corner, dx, dy) in listOf(
                Triple(place.topLeft, 1, 1), Triple(place.topRight, -1, 1),
                Triple(place.bottomLeft, 1, -1), Triple(place.bottomRight, -1, -1)
            )) {
                line(corner, corner + Offset(dx * arm, 0f), 0.9f)
                line(corner, corner + Offset(0f, dy * arm), 0.9f)
            }
        }

        HomeBox.Label -> fill(text, CornerRadius(8 * u))
        // Under the names rather than the box, which it does not draw.
        HomeBox.Notebook -> rows.ends.forEach { y ->
            line(Offset(place.left + 20 * u, y), Offset(place.right, y), 0.3f)
        }

        HomeBox.Pills -> Unit
    }
}
