package dev.ebb.standby

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.compositeOver
import dev.ebb.ui.Backdrop

/** StandBy's colours: the theme's, and all red on black at night. */
data class Palette(
    val background: Color,
    val primary: Color,
    val secondary: Color,
    val faint: Color,
    val accent: Color,
    val card: Color,
    val clock: Color,
    val date: Color,
    /** Over a photo, whatever the theme. */
    val onPhoto: Color,
    val backdrop: Backdrop?,
    val night: Boolean,
) {
    /** For photos and other full-colour content: nothing by day, red monochrome at night. */
    val imageFilter: ColorFilter? get() = if (night) RedMonochrome else null

    /** A colour that isn't ours (a calendar's), kept by day and made red at night. */
    fun tint(color: Color): Color = if (night) accent else color

    companion object {
        fun day(settings: StandBySettings): Palette {
            val theme = settings.theme
            val accent = settings.accent?.let(::Color) ?: theme.accent
            // Opaque: the halves of a flip card lie over each other.
            fun shade(part: Float) = theme.text.copy(alpha = part).compositeOver(theme.background)
            return Palette(
                background = theme.background,
                primary = theme.text,
                secondary = shade(0.66f),
                faint = shade(0.24f),
                accent = accent,
                card = shade(0.11f),
                clock = if (settings.colorClock) accent else theme.text,
                date = if (settings.colorClock) theme.text else accent,
                onPhoto = Color.White,
                backdrop = theme.backdrop,
                night = false,
            )
        }

        private val Red = Color(0xFFE5200F)

        val Night = Palette(
            background = Color.Black,
            primary = Red,
            secondary = Color(0xFF8C1409),
            faint = Color(0xFF3D0803),
            accent = Red,
            card = Color(0xFF160201),
            clock = Red,
            date = Red,
            onPhoto = Red,
            backdrop = null,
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

val LocalPalette = staticCompositionLocalOf { Palette.day(StandBySettings()) }
