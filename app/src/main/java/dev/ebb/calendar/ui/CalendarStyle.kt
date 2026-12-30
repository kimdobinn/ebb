package dev.ebb.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimo.launcher.ui.theme.rememberFontFamily
import dev.ebb.calendar.CalendarLook
import dev.ebb.calendar.CalendarSettings
import dev.ebb.calendar.parseHex

/** The look as Compose draws it. Glance's distances are for a Mac window, so they shrink here. */
@Immutable
data class CalendarStyle(
    val look: CalendarLook,
    val text: Color,
    val weekend: Color?,
    val today: Color,
    val tile: Color,
    val gap: Dp,
    val shape: Shape,
    val padding: Dp,
    val todayBorder: Dp,
    val border: Dp,
    val borderColor: Color,
    /** A day's lines. */
    val body: TextStyle,
    /** Day numbers, weekday names and the top bar. */
    val header: TextStyle
) {
    val muted: Color = text.copy(alpha = 0.62f)
    val repeating: Color = text.copy(alpha = 0.86f)

    /** For days with room: larger text, and more space in and between them. */
    fun large(): CalendarStyle {
        fun TextStyle.larger() =
            copy(fontSize = (fontSize.value + 4).sp, lineHeight = ((fontSize.value + 4) * 1.35f).sp)
        return copy(gap = gap * 2, padding = padding * 2.4f, body = body.larger(), header = header.larger())
    }

    /** For the boxes in a month's days: about five Korean letters to a line at the usual size. */
    fun small(): CalendarStyle {
        val size = body.fontSize.value - 1.5f
        return copy(body = body.copy(fontSize = size.sp, lineHeight = (size * 1.35f).sp))
    }

    /** A tile's fill: [color] or the usual one, stronger while it is edited. */
    fun fill(color: Color? = null, editing: Boolean = false): Color = (color ?: tile)
        .copy(alpha = (look.tileOpacity + if (editing) 0.2f else 0f).coerceAtMost(1f))
}

private const val PHONE_SCALE = 0.6f

@Composable
fun rememberCalendarStyle(
    settings: CalendarSettings,
    look: CalendarLook,
    appFont: FontFamily?
): CalendarStyle {
    val font = settings.font?.let { rememberFontFamily(it) ?: FontFamily.Default } ?: appFont
    val size = settings.textSize
    return remember(look, font, size) {
        val body = TextStyle(
            fontFamily = font,
            fontSize = size.sp,
            lineHeight = (size * 1.3f).sp,
            // Every line exactly as tall as the next, so the number that fit can be counted.
            lineHeightStyle = LineHeightStyle(
                LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None
            )
        )
        CalendarStyle(
            look = look,
            text = parseHex(look.textColor) ?: Color.White,
            weekend = parseHex(look.weekendColor),
            today = parseHex(look.todayColor) ?: Color.White,
            tile = parseHex(look.tileColor) ?: Color.Gray,
            gap = (look.tileGap * PHONE_SCALE).dp,
            shape = RoundedCornerShape((look.tileCornerRadius * PHONE_SCALE).dp),
            padding = (look.cellPadding * PHONE_SCALE).dp,
            todayBorder = (look.todayBorderWidth * 0.75f).dp,
            border = (look.borderWidth * PHONE_SCALE).dp,
            borderColor = (parseHex(look.borderColor) ?: Color.White)
                .copy(alpha = look.borderOpacity),
            body = body,
            header = body.copy(fontSize = (size + 1).sp, lineHeight = (size * 1.3f + 1.3f).sp)
        )
    }
}

fun Modifier.calendarTile(
    style: CalendarStyle,
    color: Color? = null,
    editing: Boolean = false
): Modifier = background(style.fill(color, editing), style.shape).then(
    if (style.border > 0.dp && style.borderColor.alpha > 0f) {
        Modifier.border(style.border, style.borderColor, style.shape)
    } else {
        Modifier
    }
)
