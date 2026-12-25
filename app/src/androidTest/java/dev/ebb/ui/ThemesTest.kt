package dev.ebb.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.minimo.launcher.ui.theme.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemesTest {
    private val width = 400
    private val height = 868

    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** Text goes nearly everywhere, so it has to read on nearly all of the picture. */
    @Test
    fun textReadsOnEveryPicture() {
        val problems = ThemeMode.entries.filter { it.backdrop != null }.mapNotNull { theme ->
            val preset = theme.preset!!
            val image = ImageBitmap(width, height)
            CanvasDrawScope().draw(
                Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat())
            ) {
                drawRect(preset.background)
                theme.backdrop!!.paint(this)
            }
            val pixels = image.toPixelMap()
            // Where the names of apps are: the left two thirds, below the status bar.
            val contrasts = buildList {
                for (y in 40 until height step 3) for (x in 48 until width * 2 / 3 step 3) {
                    add(contrast(preset.foreground, pixels[x, y]))
                }
            }.sorted()
            val typical = contrasts[contrasts.size / 100]
            "${theme.name} %.1f".format(typical).takeIf { typical < 4.5f }
        }
        assertTrue("Hard to read: $problems", problems.isEmpty())
    }

    @Test
    fun everyFontLoads() {
        assertTrue(EbbFonts.map { it.name }.toSet().size == EbbFonts.size)
        EbbFonts.forEach { it.family }
    }
}
