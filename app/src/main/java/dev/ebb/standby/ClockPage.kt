package dev.ebb.standby

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlinx.coroutines.flow.drop
import java.time.LocalDateTime

/** The full-screen clock; swipe up or down for the next style. */
@Composable
fun ClockPage(settings: StandBySettings, onUpdate: ((StandBySettings) -> StandBySettings) -> Unit, now: LocalDateTime, sweepSeconds: Boolean) {
    val styles = ClockStyle.entries
    val pager = rememberPagerState(initialPage = settings.clockStyle.ordinal) { styles.size }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { index -> onUpdate { it.copy(clockStyle = styles[index]) } }
    }
    VerticalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
        when (styles[index]) {
            ClockStyle.DIGITAL -> DigitalClock(now, settings.use24Hour, Modifier.fillMaxSize())
            ClockStyle.FLIP -> FlipClock(now, settings.use24Hour, Modifier.fillMaxSize())
            ClockStyle.ANALOG -> AnalogClock(now, sweepSeconds, Modifier.fillMaxSize())
        }
    }
}

/** Text sized in dp of height: the line is exactly as tall as the font size, whatever the font's own spacing. */
@Composable
internal fun clockText(size: Dp, color: Color, weight: FontWeight = FontWeight.Bold): TextStyle {
    val sp = with(LocalDensity.current) { size.toSp() }
    return TextStyle(
        color = color,
        fontSize = sp,
        lineHeight = sp,
        fontWeight = weight,
        fontFamily = FontFamily.SansSerif,
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

@Composable
internal fun DateLine(now: LocalDateTime, size: Dp, modifier: Modifier = Modifier) {
    BasicText(Format.date(now), modifier, style = clockText(size, LocalPalette.current.accent, FontWeight.SemiBold))
}

// Bold digital

/** The time as large as the space allows, each digit sliding to the next, with the date under it. */
@Composable
fun DigitalClock(now: LocalDateTime, use24Hour: Boolean, modifier: Modifier = Modifier, showDate: Boolean = true) {
    val palette = LocalPalette.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val time = Format.time(now, use24Hour)
        val dateSize = (maxHeight * 0.085f).coerceIn(14.dp, 30.dp)
        val dateBlock = if (showDate) dateSize * 2.2f else 0.dp
        // A bold digit is about 0.6 of its size wide; AM/PM takes about one more.
        val columns = time.length * 0.6f + if (use24Hour) 0f else 0.9f
        val size = min((maxHeight - dateBlock) * 0.92f / DIGIT_BOX, maxWidth / columns)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // The row is as tall as the digits themselves; the font's own taller line is let
            // overflow it evenly, so the date sits right under the numbers.
            Row(Modifier.height(size * DIGIT_BOX), verticalAlignment = Alignment.CenterVertically) {
                val style = clockText(size, palette.primary)
                // Keyed from the right, so 9:59 → 10:00 keeps the minutes in place.
                time.forEachIndexed { i, char ->
                    key(time.length - i) { SlidingDigit(char, style, Modifier.wrapContentHeight(unbounded = true)) }
                }
                if (!use24Hour) {
                    BasicText(
                        Format.amPm(now),
                        Modifier.align(Alignment.Bottom).padding(start = size * 0.06f, bottom = size * 0.04f),
                        style = clockText(size * 0.2f, palette.secondary),
                    )
                }
            }
            if (showDate) {
                Spacer(Modifier.height(dateSize * 0.7f))
                DateLine(now, dateSize)
            }
        }
    }
}

@Composable
internal fun SlidingDigit(char: Char, style: TextStyle, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = char,
        modifier = modifier,
        transitionSpec = {
            (slideInVertically(tween(500)) { it / 2 } + fadeIn(tween(500)))
                .togetherWith(slideOutVertically(tween(500)) { -it / 2 } + fadeOut(tween(300)))
                .using(SizeTransform(clip = false))
        },
        label = "digit",
    ) { BasicText(it.toString(), style = style) }
}

/** How much of the font size a row of digits really takes (they have no descenders). */
private const val DIGIT_BOX = 0.8f

// Flip

/** Two split-flap cards, hours and minutes, whose top half falls to show the next number. */
@Composable
fun FlipClock(now: LocalDateTime, use24Hour: Boolean, modifier: Modifier = Modifier, showDate: Boolean = true) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val dateSize = (maxHeight * 0.075f).coerceIn(14.dp, 28.dp)
        val dateBlock = if (showDate) dateSize * 2.2f else 0.dp
        val gap = maxWidth * 0.03f
        val cardHeight = min((maxHeight - dateBlock) * 0.92f, (maxWidth - gap) / 2 / CARD_ASPECT)
        val cardModifier = Modifier.height(cardHeight).aspectRatio(CARD_ASPECT)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                FlipCard(Format.hours(now, use24Hour), cardHeight, cardModifier, corner = if (use24Hour) null else Format.amPm(now))
                FlipCard(Format.minutes(now), cardHeight, cardModifier)
            }
            if (showDate) {
                Spacer(Modifier.height(dateSize * 0.7f))
                DateLine(now, dateSize)
            }
        }
    }
}

@Composable
private fun FlipCard(text: String, height: Dp, modifier: Modifier = Modifier, corner: String? = null) {
    var shown by remember { mutableStateOf(text) }
    var previous by remember { mutableStateOf(text) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(text) {
        if (text != shown) {
            previous = shown
            shown = text
            progress.snapTo(0f)
            progress.animateTo(1f, tween(700, easing = LinearEasing))
        }
    }
    val flip = progress.value
    Box(modifier) {
        // Behind: the new number's top and the old number's bottom. In front: the flap, first the
        // old top falling to the middle, then the new bottom falling from it.
        CardHalf(shown, height, top = true, corner = corner)
        CardHalf(previous, height, top = false)
        if (flip < 0.5f) {
            CardHalf(previous, height, top = true, rotation = -180f * flip, corner = corner)
        } else if (flip < 1f) {
            CardHalf(shown, height, top = false, rotation = 180f * (1f - flip))
        } else {
            CardHalf(shown, height, top = false)
        }
    }
}

@Composable
private fun CardHalf(text: String, height: Dp, top: Boolean, rotation: Float = 0f, corner: String? = null) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationX = rotation
                cameraDistance = 14f * density
                shape = if (top) TopHalf else BottomHalf
                clip = true
            }
            .background(palette.card, RoundedCornerShape(percent = 9)),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = clockText(height * 0.74f, palette.primary))
        if (corner != null) {
            BasicText(
                corner,
                Modifier.align(Alignment.TopStart).padding(height * 0.07f),
                style = clockText(height * 0.085f, palette.secondary),
            )
        }
    }
}

/** One half of a card, leaving a thin black seam along the middle. */
private class HalfShape(private val top: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val seam = size.height * 0.004f
        val middle = size.height / 2
        return Outline.Rectangle(if (top) Rect(0f, 0f, size.width, middle - seam) else Rect(0f, middle + seam, size.width, size.height))
    }
}

private val TopHalf = HalfShape(top = true)
private val BottomHalf = HalfShape(top = false)
private const val CARD_ASPECT = 0.92f

// Analog

/** A dial with hour and minute hands, and on power a second hand that ticks with a little bounce. */
@Composable
fun AnalogClock(now: LocalDateTime, sweepSeconds: Boolean, modifier: Modifier = Modifier, showDate: Boolean = true) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val dateSize = (maxHeight * 0.075f).coerceIn(14.dp, 28.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxHeight()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                AnalogDial(now, sweepSeconds, Modifier.fillMaxHeight().aspectRatio(1f))
            }
            if (showDate) {
                Spacer(Modifier.height(dateSize * 0.6f))
                DateLine(now, dateSize)
                Spacer(Modifier.height(dateSize * 0.3f))
            }
        }
    }
}

@Composable
fun AnalogDial(now: LocalDateTime, sweepSeconds: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val secondOfDay = now.toLocalTime().toSecondOfDay()
    val secondAngle = remember { Animatable(secondOfDay % 60 * 6f) }
    LaunchedEffect(secondOfDay) {
        val target = secondOfDay % 60 * 6f
        // Past the top the hand keeps going round rather than swinging back.
        if (target < secondAngle.value) secondAngle.snapTo(secondAngle.value - 360f)
        secondAngle.animateTo(target, spring(dampingRatio = 0.45f, stiffness = 500f))
    }
    Canvas(modifier) {
        val radius = size.minDimension / 2
        for (i in 0 until 60) {
            val hour = i % 5 == 0
            rotate(i * 6f) {
                drawLine(
                    color = if (hour) palette.primary else palette.faint,
                    start = Offset(center.x, center.y - radius * 0.985f),
                    end = Offset(center.x, center.y - radius * (if (hour) 0.88f else 0.94f)),
                    strokeWidth = radius * (if (hour) 0.022f else 0.01f),
                    cap = StrokeCap.Round,
                )
            }
        }
        fun hand(angle: Float, length: Float, width: Float, color: Color, tail: Float = 0f) = rotate(angle) {
            drawLine(color, Offset(center.x, center.y + radius * tail), Offset(center.x, center.y - radius * length), radius * width, StrokeCap.Round)
        }
        hand(secondOfDay / 3600f % 12f * 30f, 0.5f, 0.055f, palette.primary)
        hand(secondOfDay / 60f % 60f * 6f, 0.8f, 0.038f, palette.primary)
        if (sweepSeconds) hand(secondAngle.value, 0.86f, 0.012f, palette.accent, tail = 0.14f)
        drawCircle(palette.accent, radius * 0.035f)
        drawCircle(Color.Black, radius * 0.014f)
    }
}
