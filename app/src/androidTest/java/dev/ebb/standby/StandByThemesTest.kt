package dev.ebb.standby

import android.content.pm.ActivityInfo
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.ebb.ui.EbbFonts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StandByThemesTest {
    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** The one in a hundred hardest contrast with each of [colors] in the middle of the screen. */
    private fun typical(theme: StandByTheme, width: Int, height: Int, colors: List<Color>): List<Float> {
        val image = ImageBitmap(width, height)
        CanvasDrawScope().draw(
            Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat())
        ) {
            drawRect(theme.background)
            theme.backdrop?.paint?.invoke(this)
        }
        val pixels = image.toPixelMap()
        return colors.map { color ->
            val all = buildList {
                for (y in height / 6 until height * 5 / 6 step 4) for (x in width / 8 until width * 7 / 8 step 4) {
                    add(contrast(color, lerp(theme.background, pixels[x, y], PICTURE_ALPHA)))
                }
            }.sorted()
            all[all.size / 100]
        }
    }

    /** The clock is large, so 3 is enough for it; the date is small. */
    @Test
    fun everyThemeReadsBothWays() {
        val problems = StandByTheme.entries.flatMap { theme ->
            val palette = Palette.day(StandBySettings().with(theme))
            listOf(380 to 780, 780 to 380).mapNotNull { (width, height) ->
                val (clock, date) = typical(theme, width, height, listOf(palette.clock, palette.date))
                "${theme.name} ${width}x$height clock %.1f date %.1f".format(clock, date)
                    .takeIf { clock < 3f || date < 4.5f }
            }
        }
        assertTrue("Hard to read: $problems", problems.isEmpty())
    }

    @Test
    fun themesUseFontsThatExist() {
        val fonts = EbbFonts.map { it.name } + ""
        assertEquals(emptyList<StandByTheme>(), StandByTheme.entries.filter { it.font !in fonts })
    }

    @Test
    fun choosingAThemeDropsChangesToTheLastButKeepsTheRest() {
        val before = StandBySettings(accent = 1, font = "Doto", clockSize = 70, showBattery = true, landscape = true)
        val after = before.with(StandByTheme.GOLD)
        assertNull(after.accent)
        assertEquals("Playfair Display", after.font)
        assertEquals(ClockStyle.ANALOG, after.clockStyle)
        assertEquals(listOf(70, true, true), listOf(after.clockSize, after.showBattery, after.landscape))
    }

    @Test
    fun restingOnEitherSideOpensThatWayUp() {
        fun way(x: Float) = Posture.landscape(List(20) { floatArrayOf(x, 0f, 1f) })
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, way(9.6f))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE, way(-9.6f))
    }
}
