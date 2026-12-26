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
import dev.ebb.home.BoxRows
import dev.ebb.home.HomeBox
import dev.ebb.home.drawHomeBox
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
    private fun typical(theme: ThemeMode, text: Color, over: DrawScope.() -> Unit = {}): Float {
        val image = ImageBitmap(width, height)
        CanvasDrawScope().draw(
            Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat())
        ) {
            drawRect(theme.preset!!.background)
            theme.backdrop!!.paint(this)
            over()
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

    /** The names are large text (3:1), whatever box is drawn under them. */
    @Test
    fun namesReadInEveryBox() {
        val rows = BoxRows(-20f, height + 20f, emptyList())
        val problems = pictures.flatMap { theme ->
            val text = theme.preset!!.foreground
            val ground = theme.preset!!.background
            HomeBox.entries.mapNotNull { box ->
                val typical = typical(theme, box.textColor(text, ground)) {
                    drawHomeBox(box, rows, 44f, width * 0.75f, text, ground)
                }
                "${theme.name}/${box.name} %.1f".format(typical).takeIf { typical < 3f }
            }
        }
        assertTrue("Hard to read: $problems", problems.isEmpty())
    }

    @Test
    fun everyFontLoads() {
        assertTrue(EbbFonts.map { it.name }.toSet().size == EbbFonts.size)
        EbbFonts.forEach { it.family }
    }
}
