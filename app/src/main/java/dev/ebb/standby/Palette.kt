package dev.ebb.standby

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

/** StandBy's colours: always on pure black, and all red at night. */
data class Palette(
    val primary: Color,
    val secondary: Color,
    val faint: Color,
    val accent: Color,
    val card: Color,
    val night: Boolean,
) {
    /** For photos and other full-colour content: nothing by day, red monochrome at night. */
    val imageFilter: ColorFilter? get() = if (night) RedMonochrome else null

    /** A colour that isn't ours (a calendar's), kept by day and made red at night. */
    fun tint(color: Color): Color = if (night) accent else color

    companion object {
        fun day(accent: Color) = Palette(
            primary = Color.White,
            secondary = Color(0xFF9A9AA0),
            faint = Color(0xFF3A3A3C),
            accent = accent,
            card = Color(0xFF1C1C1E),
            night = false,
        )

        val Night = Palette(
            primary = Color(0xFFE5200F),
            secondary = Color(0xFF8C1409),
            faint = Color(0xFF3D0803),
            accent = Color(0xFFE5200F),
            card = Color(0xFF160201),
            night = true,
        )

        private val RedMonochrome = ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.27f, 0.53f, 0.10f, 0f, 0f,
                    0f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }
}

val LocalPalette = staticCompositionLocalOf { Palette.day(Color(0xFFFF9F0A)) }
