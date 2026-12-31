package dev.ebb.calendar

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * How the calendar looks and is laid out. The names and defaults are Glance's shared settings
 * (CalendarCore/AppSettings.swift), which the account holds as a JSON string.
 */
data class CalendarLook(
    val tileColor: String = "#656565",
    val tileOpacity: Float = 0.28f,
    val tileGap: Float = 2f,
    val tileCornerRadius: Float = 0f,
    val cellPadding: Float = 5f,
    val borderWidth: Float = 0f,
    val borderColor: String = "#FFFFFF",
    val borderOpacity: Float = 0.3f,
    val todayBorderWidth: Float = 2f,
    val textColor: String = "#B6B7B8",
    val weekendColor: String? = null,
    val todayColor: String = "#FFFDFA",
    val displayMode: DisplayMode = DisplayMode.CrossMonth,
    /** 0 is automatic. */
    val rows: Int = 0,
    val columns: ColumnMode = ColumnMode.SevenDays,
    /** 1 = Sunday, 2 = Monday. */
    val firstWeekday: Int = 2,
    val weekNumbers: WeekNumberMode = WeekNumberMode.Iso,
    val academicStart: LocalDate = LocalDate.of(LocalDate.now().year, 9, 1),
    val pastWeeks: Int = 0
) {
    /**
     * For the month view, which has colours of its own: tiles nearly black, white text. Five
     * weeks, with today's always the second. Only the days it shows are chosen.
     */
    fun month() = CalendarLook(
        tileColor = "#484848", tileOpacity = 0.28f, tileGap = 5f, tileCornerRadius = 7f, cellPadding = 2f,
        textColor = "#FFFFFF", displayMode = DisplayMode.CrossMonth, rows = 5, pastWeeks = 1, columns = columns,
        firstWeekday = firstWeekday, weekNumbers = WeekNumberMode.Off
    )

    /** One week at a time, for the views made of large days. */
    fun oneWeek() = copy(displayMode = DisplayMode.CrossMonth, rows = 1, pastWeeks = 0)

    /** For a phone on its side, which has the width but not the height. */
    fun onItsSide() = if (displayMode == DisplayMode.FullMonth) this
    else copy(rows = 3, pastWeeks = pastWeeks.coerceAtMost(1))

    fun fields(): Map<String, Any?> = mapOf(
        "tileColor" to tileColor,
        "tileOpacity" to tileOpacity.toDouble(),
        "tileGap" to tileGap.toDouble(),
        "tileCornerRadius" to tileCornerRadius.toDouble(),
        "cellPadding" to cellPadding.toDouble(),
        "cellBorderWidth" to borderWidth.toDouble(),
        "cellBorderColor" to borderColor,
        "cellBorderOpacity" to borderOpacity.toDouble(),
        "todayBorderWidth" to todayBorderWidth.toDouble(),
        "textColor" to textColor,
        "weekendDayNumberColor" to weekendColor,
        "todayHighlightColor" to todayColor,
        "displayMode" to displayMode.stored,
        "rows" to rows,
        "columns" to columns.stored,
        "firstWeekday" to firstWeekday,
        "weekNumberMode" to weekNumbers.stored,
        "academicYearStart" to academicStart.toString(),
        "pastWeeksShown" to pastWeeks
    )

    companion object {
        /** Reads Glance's settings JSON; anything missing or invalid keeps its default. */
        fun from(json: String): CalendarLook {
            val f = CalendarJson.decode(json) ?: return CalendarLook()
            val d = CalendarLook()
            fun float(key: String, default: Float, range: ClosedFloatingPointRange<Float>) =
                ((f[key] as? Number)?.toFloat() ?: default).coerceIn(range)

            fun color(key: String, default: String) =
                f.string(key)?.takeIf { parseHex(it) != null } ?: default
            return CalendarLook(
                tileColor = color("tileColor", d.tileColor),
                tileOpacity = float("tileOpacity", d.tileOpacity, 0f..1f),
                tileGap = float("tileGap", d.tileGap, 0f..12f),
                tileCornerRadius = float("tileCornerRadius", d.tileCornerRadius, 0f..12f),
                cellPadding = float("cellPadding", d.cellPadding, 0f..16f),
                borderWidth = float("cellBorderWidth", d.borderWidth, 0f..4f),
                borderColor = color("cellBorderColor", d.borderColor),
                borderOpacity = float("cellBorderOpacity", d.borderOpacity, 0f..1f),
                todayBorderWidth = float("todayBorderWidth", d.todayBorderWidth, 0f..6f),
                textColor = color("textColor", d.textColor),
                weekendColor = f.string("weekendDayNumberColor")?.takeIf { parseHex(it) != null },
                todayColor = color("todayHighlightColor", d.todayColor),
                displayMode = DisplayMode.entries.firstOrNull { it.stored == f["displayMode"] }
                    ?: d.displayMode,
                rows = (f.int("rows") ?: 0).let { if (it <= 0) 0 else it.coerceIn(4, 8) },
                columns = ColumnMode.entries.firstOrNull { it.stored == f["columns"] } ?: d.columns,
                firstWeekday = f.int("firstWeekday")?.takeIf { it in 1..2 } ?: d.firstWeekday,
                weekNumbers = WeekNumberMode.entries.firstOrNull { it.stored == f["weekNumberMode"] }
                    ?: d.weekNumbers,
                academicStart = try {
                    f.string("academicYearStart")?.let(LocalDate::parse) ?: d.academicStart
                } catch (_: DateTimeParseException) {
                    d.academicStart
                },
                pastWeeks = (f.int("pastWeeksShown") ?: 0).coerceIn(0, 4)
            )
        }
    }
}

/** "#RRGGBB" as a colour, or null. */
fun parseHex(hex: String?): Color? {
    val digits = hex?.removePrefix("#")?.takeIf { it.length == 6 } ?: return null
    return digits.toLongOrNull(16)?.let { Color(0xFF000000 or it) }
}

fun Color.toHex(): String = "#%02X%02X%02X".format(
    (red * 255 + 0.5f).toInt(), (green * 255 + 0.5f).toInt(), (blue * 255 + 0.5f).toInt()
)
