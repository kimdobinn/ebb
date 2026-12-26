package dev.ebb.standby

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import android.os.BatteryManager
import android.os.Build
import androidx.compose.runtime.remember
import dev.ebb.calendar.CalendarStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle as DayStyle
import java.util.Locale

/**
 * The split page: the clock on the left and a widget on the right. Swipe the widget up or down
 * for the next one. New kinds of widget (now playing, weather, hosted app widgets) are one more
 * [WidgetKind] and one more branch in the pager.
 */
@Composable
fun WidgetsPage(settings: StandBySettings, onUpdate: ((StandBySettings) -> StandBySettings) -> Unit, now: LocalDateTime, battery: Battery, calendar: CalendarStore) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            when (settings.clockStyle) {
                ClockStyle.ANALOG -> AnalogDial(now, sweepSeconds = battery.charging, Modifier.fillMaxHeight(0.92f).aspectRatio(1f))
                ClockStyle.FLIP -> FlipClock(now, settings.use24Hour, Modifier.fillMaxSize())
                ClockStyle.DIGITAL -> DigitalClock(now, settings.use24Hour, Modifier.fillMaxSize())
            }
        }
        val kinds = WidgetKind.entries
        val pager = rememberPagerState(initialPage = settings.widgetKind.ordinal) { kinds.size }
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.drop(1).collect { index -> onUpdate { it.copy(widgetKind = kinds[index]) } }
        }
        VerticalPager(state = pager, modifier = Modifier.weight(1f).fillMaxHeight(), pageSpacing = 16.dp) { index ->
            WidgetCard {
                when (kinds[index]) {
                    WidgetKind.CALENDAR -> CalendarWidget(now, calendar)
                    WidgetKind.BATTERY -> BatteryWidget(battery)
                }
            }
        }
    }
}

@Composable
private fun WidgetCard(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp)
            .background(LocalPalette.current.card, RoundedCornerShape(32.dp))
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) { content() }
}

// Glance

@Composable
private fun CalendarWidget(now: LocalDateTime, calendar: CalendarStore) {
    val palette = LocalPalette.current
    val today = now.toLocalDate()
    val lines = remember(calendar.data, today) { calendar.upcoming(today, limit = 4) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val unit = (maxHeight / 11).coerceIn(14.dp, 30.dp)
        Column(Modifier.fillMaxSize()) {
            BasicText("UP NEXT", style = clockText(unit * 0.62f, palette.accent, FontWeight.Bold))
            Spacer(Modifier.height(unit * 0.6f))
            if (lines.isEmpty()) {
                BasicText(
                    "Nothing in Glance for the next seven days.",
                    style = clockText(unit * 0.8f, palette.secondary, FontWeight.Medium)
                        .let { it.copy(lineHeight = it.fontSize * 1.35f) }
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(unit * 0.5f)) {
                    lines.forEach { AgendaRow(it, today, unit) }
                }
            }
        }
    }
}

@Composable
private fun AgendaRow(line: AgendaLine, today: LocalDate, unit: Dp) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().height(unit * 2f), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.width(unit * 0.2f).fillMaxHeight()
                .background(line.color?.let(palette::tint) ?: palette.faint, RoundedCornerShape(50))
        )
        Spacer(Modifier.width(unit * 0.5f))
        Column {
            BasicText(
                line.text,
                style = clockText(unit * 0.9f, palette.primary, FontWeight.SemiBold)
                    .let { it.copy(lineHeight = it.fontSize * 1.25f) },
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            BasicText(
                when (line.date) {
                    today -> "Today"
                    today.plusDays(1) -> "Tomorrow"
                    else -> line.date.dayOfWeek.getDisplayName(DayStyle.FULL, Locale.getDefault())
                },
                style = clockText(unit * 0.68f, palette.secondary, FontWeight.Medium), maxLines = 1
            )
        }
    }
}

// Battery

@Composable
private fun BatteryWidget(battery: Battery) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val minutesToFull by produceState<Long?>(null, battery) {
        value = if (battery.charging && !battery.full) {
            context.getSystemService(BatteryManager::class.java)?.takeIf { Build.VERSION.SDK_INT >= 28 }?.computeChargeTimeRemaining()?.takeIf { it > 0 }?.let { it / 60_000 }
        } else {
            null
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val height = maxHeight
        val ring = height * 0.74f
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(ring).aspectRatio(1f), contentAlignment = Alignment.Center) {
                val low = !battery.charging && battery.percent <= 20
                val color = if (low) palette.tint(Color(0xFFFF453A)) else palette.accent
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = size.minDimension * 0.085f
                    val inset = Offset(stroke / 2, stroke / 2)
                    val arc = Size(size.width - stroke, size.height - stroke)
                    drawArc(palette.faint, -90f, 360f, false, inset, arc, style = Stroke(stroke))
                    drawArc(color, -90f, 360f * battery.percent / 100f, false, inset, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                BasicText("${battery.percent}%", style = clockText(ring * 0.27f, palette.primary))
            }
            Spacer(Modifier.height(height * 0.05f))
            val status = when {
                battery.full -> "Fully charged"
                battery.charging -> minutesToFull?.let { "Charging · ${duration(it)} until full" } ?: "Charging"
                else -> "On battery"
            }
            BasicText(status, style = clockText((height * 0.075f).coerceIn(13.dp, 24.dp), palette.secondary, FontWeight.Medium))
        }
    }
}

private fun duration(minutes: Long): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0L -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}
