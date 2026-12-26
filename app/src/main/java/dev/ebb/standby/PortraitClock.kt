package dev.ebb.standby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.ebb.calendar.CalendarStore
import java.time.LocalDateTime

private const val TODAY_LINES = 5

/** Upright: the hour over the minutes, as large as fits, with the date and today in Glance. */
@Composable
fun PortraitClock(now: LocalDateTime, use24Hour: Boolean, calendar: CalendarStore) {
    val palette = LocalPalette.current
    val today = now.toLocalDate()
    val lines = remember(calendar.data, today) { calendar.linesOn(today) }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp), Alignment.CenterStart) {
        // Two bold digits are about 1.2 times as wide as their size.
        val size = min(maxWidth / 1.2f, maxHeight * 0.36f)
        val style = clockText(size, palette.accent)
        Column {
            listOf(Format.hours(now, use24Hour), Format.minutes(now)).forEach { part ->
                Row(Modifier.height(size * 0.86f), verticalAlignment = Alignment.CenterVertically) {
                    part.forEachIndexed { i, char ->
                        key(part.length - i) {
                            SlidingDigit(char, style, Modifier.wrapContentHeight(unbounded = true))
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Column(
                Modifier.padding(start = size * 0.05f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicText(
                    Format.date(now),
                    style = clockText(22.dp, palette.primary, FontWeight.SemiBold)
                )
                Spacer(Modifier.height(2.dp))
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
