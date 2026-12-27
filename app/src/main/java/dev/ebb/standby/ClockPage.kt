package dev.ebb.standby

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import dev.ebb.calendar.CalendarStore
import kotlinx.coroutines.flow.drop
import java.time.LocalDateTime

/** The full-screen clock; swipe up or down for the next style. */
@Composable
fun ClockPage(
    settings: StandBySettings,
    onUpdate: ((StandBySettings) -> StandBySettings) -> Unit,
    now: LocalDateTime,
    battery: Battery,
    calendar: CalendarStore,
    portrait: Boolean
) {
    val styles = ClockStyle.entries
    val pager = rememberPagerState(initialPage = settings.clockStyle.ordinal) { styles.size }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { index -> onUpdate { it.copy(clockStyle = styles[index]) } }
    }
    // Changed in settings, over the page the pager remembers.
    LaunchedEffect(pager, settings.clockStyle) {
        val page = settings.clockStyle.ordinal
        if (!pager.isScrollInProgress && pager.currentPage != page) pager.scrollToPage(page)
    }
    VerticalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
        ClockFace(settings.copy(clockStyle = styles[index]), now, battery, calendar, portrait)
    }
}

/** The clock as set, filling its space. */
@Composable
fun ClockFace(
    settings: StandBySettings,
    now: LocalDateTime,
    battery: Battery,
    calendar: CalendarStore,
    portrait: Boolean
) {
    if (portrait) {
        PortraitClock(settings, now, battery, calendar)
    } else {
        LandscapeClock(settings, now, battery, Modifier.fillMaxSize())
    }
}

/** The clock on one line, with the date under it. */
@Composable
fun LandscapeClock(settings: StandBySettings, now: LocalDateTime, battery: Battery, modifier: Modifier = Modifier) {
    val under = underClock(settings, now, battery)
    val scale = settings.clockSize / 100f
    val spoken = modifier.clearAndSetSemantics {
        contentDescription = listOfNotNull(Format.spoken(now, settings.use24Hour), under).joinToString()
    }
    when (settings.clockStyle) {
        ClockStyle.DIGITAL -> DigitalClock(now, settings.use24Hour, under, scale, spoken)
        ClockStyle.FLIP -> FlipClock(now, settings.use24Hour, under, scale, spoken)
        ClockStyle.ANALOG -> AnalogClock(now, sweepSeconds = battery.charging, under, scale, spoken)
    }
}

/** The line under the clock: the date and the battery, whichever are on. */
internal fun underClock(settings: StandBySettings, now: LocalDateTime, battery: Battery): String? =
    listOfNotNull(
        Format.date(now).takeIf { settings.showDate },
        "${battery.percent}%".takeIf { settings.showBattery }
    ).joinToString("  ·  ").ifEmpty { null }

/** Text sized in dp of height: the line is exactly as tall as the font size, whatever the font's own spacing. */
@Composable
internal fun clockText(size: Dp, color: Color, weight: FontWeight = FontWeight.Bold): TextStyle {
    val sp = with(LocalDensity.current) { size.toSp() }
    return TextStyle(
        color = color,
        fontSize = sp,
        lineHeight = sp,
        fontWeight = weight,
        fontFamily = LocalStandByFont.current,
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

/** What [underClock] says, on one line: smaller where a wide font wouldn't fit. */
@Composable
internal fun UnderLine(text: String, size: Dp) {
    val style = clockText(size, LocalPalette.current.date, FontWeight.SemiBold)
    BasicText(
        text, style = style.copy(lineHeight = TextUnit.Unspecified), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.4f, maxFontSize = style.fontSize, stepSize = 0.5.sp)
    )
}

// Digits

/** The time as large as the space allows, each digit sliding to the next. */
@Composable
private fun DigitalClock(now: LocalDateTime, use24Hour: Boolean, under: String?, scale: Float, modifier: Modifier) {
    val palette = LocalPalette.current
    val digits = rememberDigits()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val time = Format.time(now, use24Hour)
        val underSize = (maxHeight * 0.085f).coerceIn(14.dp, 30.dp)
        val underBlock = if (under != null) underSize * 2.4f else 0.dp
        // AM/PM is a quarter as tall as the digits and about twice as wide as it is tall.
        val columns = digits.widthOf(time) + if (use24Hour) 0f else 0.62f
        val height = min((maxHeight - underBlock) * 0.8f, maxWidth * 0.97f / columns) * scale
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                DigitRow(time, height, palette.clock, digits)
                if (!use24Hour) {
                    BasicText(
                        Format.amPm(now), Modifier.padding(start = height * 0.08f),
                        style = clockText(height * 0.25f, palette.secondary)
                    )
                }
            }
            if (under != null) {
                Spacer(Modifier.height(underSize * 1.2f))
                UnderLine(under, underSize)
            }
        }
    }
}

// Flip

/** Two split-flap cards, hours and minutes, whose top half falls to show the next number. */
@Composable
private fun FlipClock(now: LocalDateTime, use24Hour: Boolean, under: String?, scale: Float, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val underSize = (maxHeight * 0.075f).coerceIn(14.dp, 28.dp)
        val underBlock = if (under != null) underSize * 2.2f else 0.dp
        val gap = maxWidth * 0.03f
        val cardHeight = min((maxHeight - underBlock) * 0.92f, (maxWidth - gap) / 2 / CARD_ASPECT) * scale
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) { FlipCards(now, use24Hour, cardHeight) }
            if (under != null) {
                Spacer(Modifier.height(underSize * 0.9f))
                UnderLine(under, underSize)
            }
        }
    }
}

/** The hours' card and the minutes', for a row or a column. */
@Composable
internal fun FlipCards(now: LocalDateTime, use24Hour: Boolean, height: Dp) {
    val modifier = Modifier.height(height).aspectRatio(CARD_ASPECT)
    FlipCard(Format.hours(now, use24Hour), height, modifier, corner = if (use24Hour) null else Format.amPm(now))
    FlipCard(Format.minutes(now), height, modifier)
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
        val digits = rememberDigits()
        // Always the room of two digits, so that both cards match.
        val size = min(height * 0.54f, height * CARD_ASPECT * 0.82f / digits.widthOf("00"))
        StillDigits(text, size, palette.clock, digits)
        if (corner != null) {
            BasicText(
                corner,
                Modifier.align(Alignment.TopStart).padding(height * 0.07f),
                style = clockText(height * 0.085f, palette.secondary),
            )
        }
    }
}

/** One half of a card, leaving a thin seam along the middle. */
private class HalfShape(private val top: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val seam = size.height * 0.004f
        val middle = size.height / 2
        return Outline.Rectangle(if (top) Rect(0f, 0f, size.width, middle - seam) else Rect(0f, middle + seam, size.width, size.height))
    }
}

private val TopHalf = HalfShape(top = true)
private val BottomHalf = HalfShape(top = false)
internal const val CARD_ASPECT = 0.92f

// Analog

/** A dial with hour and minute hands, and on power a second hand that ticks with a little bounce. */
@Composable
private fun AnalogClock(now: LocalDateTime, sweepSeconds: Boolean, under: String?, scale: Float, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val underSize = (maxHeight * 0.075f).coerceIn(14.dp, 28.dp)
        val underBlock = if (under != null) underSize * 1.9f else 0.dp
        val dial = min(maxHeight - underBlock, maxWidth) * scale
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnalogDial(now, sweepSeconds, Modifier.size(dial))
            if (under != null) {
                Spacer(Modifier.height(underSize * 0.6f))
                UnderLine(under, underSize)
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
        drawCircle(palette.background, radius * 0.014f)
    }
}
