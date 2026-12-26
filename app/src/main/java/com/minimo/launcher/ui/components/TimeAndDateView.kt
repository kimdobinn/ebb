package com.minimo.launcher.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.minimo.launcher.ui.theme.rememberFontFamily
import com.minimo.launcher.utils.Constants
import com.minimo.launcher.utils.HomeClockMode
import com.minimo.launcher.utils.HomeDateFormat
import com.minimo.launcher.utils.HomeTimeFormat
import com.minimo.launcher.utils.defaultHomeDateTextSize
import dev.ebb.home.HomeLayout
import dev.ebb.home.StackedClock
import dev.ebb.home.stackedTime
import dev.ebb.ui.holdToOpen
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// The most of the screen the stacked clock takes, so some apps always fit below it.
private const val STACKED_HEIGHT = 0.36f

@Composable
fun TimeAndDateView(
    layout: HomeLayout,
    horizontalAlignment: Alignment.Horizontal,
    showHomeClock: Boolean,
    clockMode: HomeClockMode,
    timeFormat: HomeTimeFormat,
    showBatteryLevel: Boolean,
    timeTextSize: Int?,
    dateTextSize: Int?,
    timeFont: String?,
    dateFormat: HomeDateFormat,
    textColor: Color,
    textShadow: Shadow?,
    onClockClick: () -> Unit,
    onDateClick: () -> Unit,
    onBatteryClick: () -> Unit
) {
    val showTime = showHomeClock && clockMode != HomeClockMode.DateOnly
    val showDate = showHomeClock && clockMode != HomeClockMode.TimeOnly
    val currentDateTime = rememberCurrentDateTime(
        enabled = showHomeClock,
        updateEveryMinute = showTime
    )
    val locale = LocalConfiguration.current.locales[0]
    val timeText = if (showTime) {
        val formatter = remember(timeFormat, locale) { timeFormat.createFormatter(locale) }
        remember(currentDateTime, formatter) { currentDateTime.format(formatter) }
    } else {
        ""
    }
    val dateText = if (showDate) {
        val formatter = remember(dateFormat, locale) { dateFormat.createFormatter(locale) }
        val date = currentDateTime.toLocalDate()
        remember(date, formatter) { date.format(formatter) }
    } else {
        ""
    }
    val timeSize = timeTextSize ?: Constants.DEFAULT_HOME_TIME_TEXT_SIZE
    // The date grows with the clock.
    val dateFontSize = (dateTextSize ?: if (showTime) {
        maxOf(Constants.DEFAULT_HOME_DATE_TEXT_SIZE, timeSize / 4)
    } else {
        defaultHomeDateTextSize(showHomeClock, clockMode)
    }).sp
    val dateColor = textColor.copy(alpha = textColor.alpha * layout.dateAlpha)
    val dateFontWeight =
        if (showDate && clockMode == HomeClockMode.DateOnly) FontWeight.Bold else null
    val timeFontFamily = timeFont?.let { rememberFontFamily(it) ?: FontFamily.Default }
        ?: LocalTextStyle.current.fontFamily

    Column(
        horizontalAlignment = horizontalAlignment,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (showTime) {
            if (layout == HomeLayout.Stacked) {
                val (hour, minute) = remember(currentDateTime, timeFormat, locale) {
                    stackedTime(currentDateTime.toLocalTime(), timeFormat.is24Hour, locale)
                }
                val screenHeight = with(LocalDensity.current) {
                    LocalWindowInfo.current.containerSize.height.toDp()
                }
                StackedClock(
                    hour, minute,
                    size = (timeSize * layout.clockScale).sp,
                    maxHeight = screenHeight * STACKED_HEIGHT,
                    fontFamily = timeFontFamily,
                    color = textColor,
                    shadow = textShadow,
                    description = timeText,
                    modifier = Modifier.holdToOpen(onOpen = onClockClick)
                )
                // The digits fill their place; lines of text bring some room of their own.
                Spacer(Modifier.height(12.dp))
            } else {
                Text(
                    modifier = Modifier.holdToOpen(onOpen = onClockClick),
                    text = remember(timeText, locale) { withSmallAmPm(timeText, currentDateTime, locale) },
                    // Shrinks where the chosen size would not fit in one line.
                    autoSize = TextAutoSize.StepBased(minOf(24, timeSize).sp, (timeSize * layout.clockScale).sp, 2.sp),
                    maxLines = 1,
                    softWrap = false,
                    lineHeight = 1.1.em,
                    letterSpacing = (-0.02).em,
                    fontWeight = FontWeight.Bold,
                    fontFamily = timeFontFamily,
                    color = textColor,
                    style = LocalTextStyle.current.copy(shadow = textShadow)
                )
            }
        }
        if (showDate || showBatteryLevel) {
            // Preserve the existing date spacing; a battery on its own needs no top gap.
            if (showDate || showTime) Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showDate) {
                    Text(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .holdToOpen(onOpen = onDateClick),
                        text = dateText,
                        fontSize = dateFontSize,
                        lineHeight = 1.25.em,
                        fontWeight = dateFontWeight,
                        color = dateColor,
                        style = LocalTextStyle.current.copy(shadow = textShadow)
                    )
                }

                if (showDate && showBatteryLevel) {
                    Text(
                        "  |  ",
                        fontSize = dateFontSize,
                        fontWeight = dateFontWeight,
                        color = dateColor,
                        style = LocalTextStyle.current.copy(shadow = textShadow)
                    )
                }

                if (showBatteryLevel) {
                    BatteryPercentView(
                        fontSize = dateFontSize,
                        fontWeight = dateFontWeight,
                        textColor = dateColor,
                        textShadow = textShadow,
                        onClick = onBatteryClick
                    )
                }
            }
        }
    }
}

/** "2:30 PM" with a small PM, wherever the language puts it. */
private fun withSmallAmPm(text: String, time: LocalDateTime, locale: Locale): AnnotatedString {
    val marker = DateTimeFormatter.ofPattern("a", locale).format(time)
    val start = text.indexOf(marker)
    if (start < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(fontSize = 0.32.em, letterSpacing = 0.em), start, start + marker.length)
    }
}
