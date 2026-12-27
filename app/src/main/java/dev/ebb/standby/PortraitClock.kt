package dev.ebb.standby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.ebb.calendar.CalendarStore
import java.time.LocalDateTime

private const val TODAY_LINES = 5

/** Upright: the hour over the minutes, or the dial, with the date and today in Glance under it. */
@Composable
fun PortraitClock(settings: StandBySettings, now: LocalDateTime, battery: Battery, calendar: CalendarStore) {
    val palette = LocalPalette.current
    val digits = rememberDigits()
    val today = now.toLocalDate()
    val lines = if (!settings.showToday) emptyList()
    else remember(calendar.data, today) { calendar.linesOn(today) }
    val under = underClock(settings, now, battery)
    val scale = settings.clockSize / 100f
    // The digits start at the edge, like the text under them; cards and a dial stand in the middle.
    val fromEdge = settings.clockStyle == ClockStyle.DIGITAL
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        if (fromEdge) Alignment.CenterStart else Alignment.Center
    ) {
        val height = min(maxWidth / digits.widthOf("00"), maxHeight * 0.26f) * scale
        val gap = 12.dp
        val card = min((maxHeight * 0.62f - gap) / 2, maxWidth * 0.86f / CARD_ASPECT) * scale
        val dial = min(maxWidth * 0.94f, maxHeight * 0.55f) * scale
        Column(horizontalAlignment = if (fromEdge) Alignment.Start else Alignment.CenterHorizontally) {
            val spoken = Modifier.clearAndSetSemantics {
                contentDescription = Format.spoken(now, settings.use24Hour)
            }
            when (settings.clockStyle) {
                ClockStyle.DIGITAL -> Column(spoken, Arrangement.spacedBy(height * 0.2f)) {
                    DigitRow(Format.hours(now, settings.use24Hour), height, palette.clock, digits)
                    DigitRow(Format.minutes(now), height, palette.clock, digits)
                }

                ClockStyle.FLIP -> Column(spoken, Arrangement.spacedBy(gap)) {
                    FlipCards(now, settings.use24Hour, card)
                }

                ClockStyle.ANALOG -> AnalogDial(now, sweepSeconds = battery.charging, spoken.size(dial))
            }
            if (under == null && lines.isEmpty()) return@Column
            Spacer(Modifier.height(30.dp))
            Column(
                Modifier.padding(start = if (fromEdge) height * digits.bearing else 0.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = if (fromEdge) Alignment.Start else Alignment.CenterHorizontally
            ) {
                if (under != null) {
                    UnderLine(under, 22.dp)
                    Spacer(Modifier.height(2.dp))
                }
                lines.take(TODAY_LINES).forEach { TodayLine(it) }
                if (lines.size > TODAY_LINES) TodayLine("+${lines.size - TODAY_LINES}")
            }
        }
    }
}

@Composable
private fun TodayLine(text: String) = BasicText(
    text,
    style = clockText(17.dp, LocalPalette.current.secondary, FontWeight.Medium).let {
        // Room for Korean and for letters that hang below the line.
        it.copy(lineHeight = it.fontSize * 1.25f)
    },
    maxLines = 1,
    overflow = TextOverflow.Ellipsis
)
