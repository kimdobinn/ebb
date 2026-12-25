package com.minimo.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.ebb.calendar.parseHex
import dev.ebb.calendar.toHex

/** The user's own theme. Everything else is worked out from these three, as for a preset. */
data class CustomColors(val background: Color, val text: Color, val accent: Color) {
    internal val preset = ThemePreset(
        name = "Custom",
        background = background,
        foreground = text,
        accent = accent,
        dark = background.luminance() < 0.5f
    )

    fun stored(): String = listOf(background, text, accent).joinToString(",") { it.toHex() }

    companion object {
        val Default = CustomColors(Color(0xFF101114), Color(0xFFEFF0FC), Color(0xFFD5DCFF))

        fun from(stored: String): CustomColors? {
            val colors = stored.split(",").mapNotNull(::parseHex)
            return if (colors.size == 3) CustomColors(colors[0], colors[1], colors[2]) else null
        }
    }
}
