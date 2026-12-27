package dev.ebb.standby

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp

/** The font of everything StandBy writes. */
val LocalStandByFont = staticCompositionLocalOf<FontFamily> { FontFamily.SansSerif }

/**
 * A font's digits, measured from their shapes. Fonts leave very different room around their
 * digits and draw them in very different widths, so sizes here are the height of the digits
 * themselves, and widths are given as a part of it.
 */
class Digits(typeface: Typeface?) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.typeface = typeface
        textSize = REFERENCE
    }
    private val bounds = ('0'..'9').map { digit ->
        Rect().also { paint.getTextBounds(digit.toString(), 0, 1, it) }
    }
    private val top = -bounds.minOf { it.top }.toFloat()
    private val height = top + bounds.maxOf { it.bottom }
    private val advance = ('0'..'9').maxOf { paint.measureText(it.toString()) }

    /** Every digit gets the same room, so nothing moves as the time does. */
    fun widthOf(char: Char): Float =
        (if (char in '0'..'9') advance else paint.measureText(char.toString())) / height

    fun widthOf(text: String): Float = text.sumOf { widthOf(it).toDouble() }.toFloat()

    /** How far a zero starts into its room. */
    val bearing: Float =
        ((advance - paint.measureText("0")) / 2 + bounds[0].left).coerceAtLeast(0f) / height

    fun draw(canvas: android.graphics.Canvas, char: Char, width: Float, digitHeight: Float, color: Int) {
        val scale = digitHeight / height
        paint.color = color
        paint.textSize = REFERENCE * scale
        canvas.drawText(char.toString(), (width - paint.measureText(char.toString())) / 2, top * scale, paint)
        paint.textSize = REFERENCE
    }

    private companion object {
        const val REFERENCE = 200f
    }
}

@Composable
fun rememberDigits(): Digits {
    val typeface by LocalFontFamilyResolver.current.resolve(LocalStandByFont.current, FontWeight.Bold)
    return remember(typeface) { Digits(typeface as? Typeface) }
}

/** [text] exactly [height] tall, each digit sliding to the next when it changes. */
@Composable
fun DigitRow(text: String, height: Dp, color: Color, digits: Digits, modifier: Modifier = Modifier) {
    Row(modifier) {
        // Keyed from the right, so 9:59 → 10:00 keeps the minutes in place.
        text.forEachIndexed { i, char ->
            key(text.length - i) {
                AnimatedContent(
                    targetState = char,
                    transitionSpec = {
                        (slideInVertically(tween(500)) { it / 2 } + fadeIn(tween(500)))
                            .togetherWith(slideOutVertically(tween(500)) { -it / 2 } + fadeOut(tween(300)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "digit"
                ) { Digit(it, height, color, digits) }
            }
        }
    }
}

/** [text] exactly [height] tall, changing at once. */
@Composable
fun StillDigits(text: String, height: Dp, color: Color, digits: Digits) =
    Row { text.forEach { Digit(it, height, color, digits) } }

@Composable
private fun Digit(char: Char, height: Dp, color: Color, digits: Digits) =
    Canvas(Modifier.size(height * digits.widthOf(char), height)) {
        digits.draw(drawContext.canvas.nativeCanvas, char, size.width, size.height, color.toArgb())
    }
