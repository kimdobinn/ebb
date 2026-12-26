package dev.ebb.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.foundation.Canvas as DrawArea
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale
import kotlin.math.ceil

// Between the two digits, as a part of their size.
private const val LETTER_SPACING = -0.045f

// Between the hour and the minutes, as a part of the digits' height.
private const val GAP = 0.13f

/** The hour and the minutes, each in two digits. */
fun stackedTime(time: LocalTime, is24Hour: Boolean, locale: Locale): Pair<String, String> {
    fun format(pattern: String) =
        time.format(DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)))
    return format(if (is24Hour) "HH" else "hh") to format("mm")
}

/**
 * [top] over [bottom]. Drawn from the digits themselves rather than laid out as lines of text:
 * fonts leave very different room above and below their digits, and here they nearly touch.
 */
@Composable
fun StackedClock(
    top: String,
    bottom: String,
    size: TextUnit,
    maxHeight: Dp,
    fontFamily: FontFamily?,
    color: Color,
    shadow: Shadow?,
    description: String,
    modifier: Modifier = Modifier
) {
    val typeface by LocalFontFamilyResolver.current.resolve(fontFamily, FontWeight.Bold)
    val density = LocalDensity.current
    BoxWithConstraints {
        val fitted = remember(typeface, size, maxHeight, density, constraints.maxWidth, top.first()) {
            with(density) {
                Digits(typeface as? Typeface, size.toPx(), top.first())
                    .fit(constraints.maxWidth.toFloat(), maxHeight.toPx())
            }
        }
        val (width, height) = with(density) { ceil(fitted.width).toDp() to ceil(fitted.height).toDp() }
        DrawArea(modifier.size(width, height).semantics { contentDescription = description }) {
            fitted.paint.color = color.toArgb()
            if (shadow != null) {
                fitted.paint.setShadowLayer(
                    shadow.blurRadius, shadow.offset.x, shadow.offset.y, shadow.color.toArgb()
                )
            } else {
                fitted.paint.clearShadowLayer()
            }
            val canvas = drawContext.canvas.nativeCanvas
            fitted.draw(canvas, top, fitted.ascent)
            fitted.draw(canvas, bottom, fitted.ascent + fitted.line)
        }
    }
}

/** A font's digits at [size]: the room any of them takes, so nothing moves as the time does. */
private class Digits(private val typeface: Typeface?, private val size: Float, private val sample: Char) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.typeface = this@Digits.typeface
        textSize = size
    }
    private val digits: List<String> = run {
        val zero = sample - Character.digit(sample, 10).coerceAtLeast(0)
        List(10) { (zero + it).toString() }
    }
    private val bounds = digits.map { digit -> Rect().also { paint.getTextBounds(digit, 0, 1, it) } }

    /** How far a zero starts into its room, taken off so the clock lines up with what is below. */
    private val left = bounds[0].left.toFloat()
    val ascent = -bounds.minOf { it.top }.toFloat()
    private val digitHeight = ascent + bounds.maxOf { it.bottom }
    val line = digitHeight * (1 + GAP)
    val height = line + digitHeight
    val width = digits.maxOf { paint.measureText(it) } * 2 + size * LETTER_SPACING - left

    /** One digit at a time: Android versions differ in where the space between letters goes. */
    fun draw(canvas: Canvas, text: String, baseline: Float) {
        var x = -left
        text.forEach {
            val digit = it.toString()
            canvas.drawText(digit, x, baseline, paint)
            x += paint.measureText(digit) + size * LETTER_SPACING
        }
    }

    fun fit(maxWidth: Float, maxHeight: Float): Digits {
        val scale = minOf(1f, maxWidth / width, maxHeight / height)
        return if (scale < 1f) Digits(typeface, size * scale, sample) else this
    }
}
