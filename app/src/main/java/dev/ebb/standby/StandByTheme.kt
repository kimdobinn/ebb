package dev.ebb.standby

import androidx.compose.ui.graphics.Color
import com.minimo.launcher.ui.theme.ThemeMode
import dev.ebb.ui.Backdrop

enum class ThemeGroup(val label: String) {
    Black("On Black"), Quiet("Paper & Ink"), Scene("Scenes")
}

/**
 * StandBy's ready-made looks: colours, a font, a clock and sometimes a picture. Choosing one sets
 * all of them ([StandBySettings.with]); each can then be changed on its own. The names of the
 * entries and fonts are saved, so never rename one.
 */
enum class StandByTheme(
    val label: String,
    val group: ThemeGroup,
    val background: Color,
    val text: Color,
    val accent: Color,
    /** One of ebb's fonts, or the phone's own. */
    val font: String = "",
    val clock: ClockStyle = ClockStyle.DIGITAL,
    /** The clock in the accent colour and the date in the text's, instead of the other way round. */
    val colorClock: Boolean = true,
    val backdrop: Backdrop? = null
) {
    CLASSIC("Classic", Color.White, 0xFFFF9F0A),
    MONO("Mono", Color.White, 0xFFFFFFFF, "Inter"),
    DOTS("Dots", Color(0xFFF2F2F2), 0xFFFF4B3E, "Doto", colorClock = false),
    FLIP_BOARD("Flip Board", Color(0xFFF5F1E6), 0xFFFFC53D, "Bebas Neue", ClockStyle.FLIP, false),
    EMBER("Ember", Color(0xFFFFE3D3), 0xFFFF6B35, "Big Shoulders Display"),
    PHOSPHOR("Phosphor", Color(0xFFB8FFC9), 0xFF35F06B, "JetBrains Mono"),
    AMBER_TUBE("Amber Tube", Color(0xFFFFD9A0), 0xFFFFA41F, "DM Mono"),
    ARCADE("Arcade", Color(0xFFFFF3B0), 0xFFFFD60A, "Pixelify Sans"),
    NEON("Neon", Color(0xFF8CF3FF), 0xFFFF5AC8, "Righteous"),
    ICE("Ice", Color(0xFFE9F7FF), 0xFF9FDDFF, "Outfit"),
    MINT("Mint", Color(0xFFE2FFF3), 0xFF6FE8BE, "Quicksand"),
    GOLD("Gold", Color(0xFFF7EBCB), 0xFFE3BE68, "Playfair Display", ClockStyle.ANALOG),
    NIGHT_PRESS("Night Press", Color(0xFFF4EEE2), 0xFFF4EEE2, "Instrument Serif"),
    BUBBLEGUM("Bubblegum", Color(0xFFFFE4F1), 0xFFFF8CC6, "DynaPuff"),
    WIDE("Wide", Color(0xFFEDEBFF), 0xFFB7A6FF, "Unbounded"),

    PAPER(ThemeMode.Paper, ThemeGroup.Quiet, "Newsreader"),
    LINEN(ThemeMode.Linen, ThemeGroup.Quiet, "Fraunces"),
    PORCELAIN(ThemeMode.Porcelain, ThemeGroup.Quiet, "Manrope", ClockStyle.ANALOG),
    BUTTER(ThemeMode.Butter, ThemeGroup.Quiet, "Bricolage Grotesque"),
    PEACH(ThemeMode.Peach, ThemeGroup.Quiet, "Gloock", colorClock = true),
    BLUSH(ThemeMode.Blush, ThemeGroup.Quiet, "Playfair Display", colorClock = true),
    LILAC(ThemeMode.Lilac, ThemeGroup.Quiet, "Syne", colorClock = true),
    PISTACHIO(ThemeMode.Pistachio, ThemeGroup.Quiet, "Do Hyeon"),
    TERRACOTTA(ThemeMode.Terracotta, ThemeGroup.Quiet, "Barlow Condensed", ClockStyle.FLIP),
    ESPRESSO(ThemeMode.Espresso, ThemeGroup.Quiet, "Cormorant Garamond", colorClock = true),
    PINE(ThemeMode.Pine, ThemeGroup.Quiet, "Space Grotesk", colorClock = true),
    HARBOR(ThemeMode.Harbor, ThemeGroup.Quiet, "Lexend", ClockStyle.FLIP),
    PLUM(ThemeMode.Plum, ThemeGroup.Quiet, "Fraunces", ClockStyle.ANALOG),

    AURORA(ThemeMode.Aurora, ThemeGroup.Scene, "Outfit"),
    GOLDEN_HOUR(ThemeMode.GoldenHour, ThemeGroup.Scene, "Instrument Serif", colorClock = true),
    SYNTHWAVE(ThemeMode.Synthwave, ThemeGroup.Scene, "Righteous", colorClock = true),
    STARGAZER(ThemeMode.Stargazer, ThemeGroup.Scene, "Quicksand", colorClock = true),
    ECLIPSE(ThemeMode.Eclipse, ThemeGroup.Scene, "Bebas Neue", colorClock = true),
    DEEP_SEA(ThemeMode.DeepSea, ThemeGroup.Scene, "Nunito"),
    NIGHT_RAIN(ThemeMode.NightRain, ThemeGroup.Scene, "Manrope"),
    BLUEPRINT(ThemeMode.Blueprint, ThemeGroup.Scene, "JetBrains Mono"),
    HANJI(ThemeMode.Hanji, ThemeGroup.Scene, "Song Myung"),
    BLOSSOM(ThemeMode.Blossom, ThemeGroup.Scene, "Gowun Batang"),
    MISTY_PEAKS(ThemeMode.MistyPeaks, ThemeGroup.Scene, "Newsreader", colorClock = true),
    DUNES(ThemeMode.Dunes, ThemeGroup.Scene, "Poppins", colorClock = true);

    /** On pure black, which leaves an OLED screen's pixels off. */
    constructor(
        label: String, text: Color, accent: Long, font: String = "",
        clock: ClockStyle = ClockStyle.DIGITAL, colorClock: Boolean = true
    ) : this(label, ThemeGroup.Black, Color.Black, text, Color(accent), font, clock, colorClock)

    /** In the colours of one of Home's themes. */
    constructor(
        home: ThemeMode, group: ThemeGroup, font: String,
        clock: ClockStyle = ClockStyle.DIGITAL, colorClock: Boolean = false
    ) : this(
        home.preset!!.name, group, home.preset.background, home.preset.foreground,
        home.preset.accent, font, clock, colorClock, home.backdrop
    )
}
