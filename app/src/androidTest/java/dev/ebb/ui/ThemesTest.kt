package dev.ebb.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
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

    /** The one in a hundred hardest contrast where the names of apps are. */
    private fun typical(theme: ThemeMode, text: Color): Float {
        val image = ImageBitmap(width, height)
        CanvasDrawScope().draw(
            Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat())
        ) {
            drawRect(theme.preset!!.background)
            theme.backdrop!!.paint(this)
        }
        val pixels = image.toPixelMap()
        // The left two thirds, below the status bar.
        val contrasts = buildList {
            for (y in 40 until height step 3) for (x in 48 until width * 2 / 3 step 3) {
                add(contrast(text, pixels[x, y]))
            }
        }.sorted()
        return contrasts[contrasts.size / 100]
    }

    private val pictures = ThemeMode.entries.filter { it.backdrop != null }

    /** Text goes nearly everywhere, so it has to read on nearly all of the picture. */
    @Test
    fun textReadsOnEveryPicture() {
        val problems = pictures.mapNotNull { theme ->
            val typical = typical(theme, theme.preset!!.foreground)
            "${theme.name} %.1f".format(typical).takeIf { typical < 4.5f }
        }
        assertTrue("Hard to read: $problems", problems.isEmpty())
    }

    @Test
    fun quietPairsRead() {
        val quiet = ThemeMode.entries.mapNotNull { it.preset }.filter { it.quiet }
        assertTrue(quiet.size == 15)
        val problems = quiet.filter {
            contrast(it.foreground, it.background) < 5.5f || contrast(it.accent, it.background) < 4.5f
        }
        assertTrue("Hard to read: ${problems.map { it.name }}", problems.isEmpty())
    }

    @Test
    fun everyFontLoads() {
        assertTrue(EbbFonts.map { it.name }.toSet().size == EbbFonts.size)
        EbbFonts.forEach { it.family }
    }
}
