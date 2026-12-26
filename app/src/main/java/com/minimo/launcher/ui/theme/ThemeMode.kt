package com.minimo.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import dev.ebb.ui.Backdrop

// Entry names are persisted preference IDs. Preset names are intentionally not localized.
// Presets with a darkPreset follow the system dark mode.
enum class ThemeMode(
    internal val preset: ThemePreset? = null,
    internal val darkPreset: ThemePreset? = null
) {
    System, Dark, Light,

    /** The colours chosen in Customization; see [CustomColors]. */
    Custom,
    // With a picture behind them.
    Aurora(
        ThemePreset(
            name = "Aurora",
            background = Color(0xFF07111F),
            foreground = Color(0xFFE8F7F3),
            accent = Color(0xFF7CF5C4),
            dark = true,
            backdrop = Backdrop.Aurora
        )
    ),
    GoldenHour(
        ThemePreset(
            name = "Golden Hour",
            background = Color(0xFF3A2340),
            foreground = Color(0xFFFFF1DE),
            accent = Color(0xFFFFC46B),
            dark = true,
            backdrop = Backdrop.GoldenHour
        )
    ),
    Synthwave(
        ThemePreset(
            name = "Synthwave",
            background = Color(0xFF220C3A),
            foreground = Color(0xFFFFEAFB),
            accent = Color(0xFFFF7AD9),
            dark = true,
            backdrop = Backdrop.Synthwave
        )
    ),
    Stargazer(
        ThemePreset(
            name = "Stargazer",
            background = Color(0xFF090B1C),
            foreground = Color(0xFFECEFFF),
            accent = Color(0xFFF6D365),
            dark = true,
            backdrop = Backdrop.Stargazer
        )
    ),
    Eclipse(
        ThemePreset(
            name = "Eclipse",
            background = Color(0xFF0D0A09),
            foreground = Color(0xFFF6EFE6),
            accent = Color(0xFFFFB36B),
            dark = true,
            backdrop = Backdrop.Eclipse
        )
    ),
    DeepSea(
        ThemePreset(
            name = "Deep Sea",
            background = Color(0xFF073248),
            foreground = Color(0xFFE1F7FF),
            accent = Color(0xFF66E0D0),
            dark = true,
            backdrop = Backdrop.DeepSea
        )
    ),
    NightRain(
        ThemePreset(
            name = "Night Rain",
            background = Color(0xFF121B26),
            foreground = Color(0xFFDFE8F0),
            accent = Color(0xFF8CC7FF),
            dark = true,
            backdrop = Backdrop.NightRain
        )
    ),
    Terminal(
        ThemePreset(
            name = "Terminal",
            background = Color(0xFF040A06),
            foreground = Color(0xFF7CFF9B),
            accent = Color(0xFFD2FFDC),
            dark = true,
            backdrop = Backdrop.Terminal
        )
    ),
    Blueprint(
        ThemePreset(
            name = "Blueprint",
            background = Color(0xFF11407A),
            foreground = Color(0xFFEDF4FF),
            accent = Color(0xFFFFD166),
            dark = true,
            backdrop = Backdrop.Blueprint
        )
    ),
    Contours(
        ThemePreset(
            name = "Contour Map",
            background = Color(0xFF1F2B25),
            foreground = Color(0xFFEBF1E6),
            accent = Color(0xFFE9B872),
            dark = true,
            backdrop = Backdrop.Contours
        )
    ),
    Hanji(
        ThemePreset(
            name = "Hanji",
            background = Color(0xFFF2EADB),
            foreground = Color(0xFF2B2622),
            accent = Color(0xFFA93226),
            dark = false,
            backdrop = Backdrop.Hanji
        )
    ),
    Notebook(
        ThemePreset(
            name = "Notebook",
            background = Color(0xFFFBF8EF),
            foreground = Color(0xFF27304D),
            accent = Color(0xFFC2334C),
            dark = false,
            backdrop = Backdrop.Notebook
        )
    ),
    Blossom(
        ThemePreset(
            name = "Cherry Blossom",
            background = Color(0xFFFDEBF0),
            foreground = Color(0xFF561F33),
            accent = Color(0xFFB02E5B),
            dark = false,
            backdrop = Backdrop.Blossom
        )
    ),
    ZenGarden(
        ThemePreset(
            name = "Zen Garden",
            background = Color(0xFFE9E5D8),
            foreground = Color(0xFF333B35),
            accent = Color(0xFF4F6F36),
            dark = false,
            backdrop = Backdrop.ZenGarden
        )
    ),
    MistyPeaks(
        ThemePreset(
            name = "Misty Peaks",
            background = Color(0xFFE2EAEE),
            foreground = Color(0xFF1B2933),
            accent = Color(0xFF1F5F85),
            dark = false,
            backdrop = Backdrop.MistyPeaks
        )
    ),
    Dunes(
        ThemePreset(
            name = "Desert Dunes",
            background = Color(0xFFFBEBD0),
            foreground = Color(0xFF42260F),
            accent = Color(0xFF9A3F1D),
            dark = false,
            backdrop = Backdrop.Dunes
        )
    ),
    Riso(
        ThemePreset(
            name = "Risograph",
            background = Color(0xFFF7F2E8),
            foreground = Color(0xFF23214A),
            accent = Color(0xFFC4244F),
            dark = false,
            backdrop = Backdrop.Riso
        )
    ),
    Bauhaus(
        ThemePreset(
            name = "Bauhaus",
            background = Color(0xFFF4EEE1),
            foreground = Color(0xFF1D1D1B),
            accent = Color(0xFFB92C20),
            dark = false,
            backdrop = Backdrop.Bauhaus
        )
    ),
    Pocket(
        ThemePreset(
            name = "Pocket 1989",
            background = Color(0xFFC5D08B),
            foreground = Color(0xFF23300F),
            accent = Color(0xFF3F5A14),
            dark = false,
            backdrop = Backdrop.Pocket
        )
    ),

    // Quiet pairs of a paper and an ink: ebb's own.
    Paper(
        ThemePreset(
            name = "Paper",
            background = Color(0xFFF6F3EE),
            foreground = Color(0xFF1D1B19),
            accent = Color(0xFF9A4524),
            dark = false,
            quiet = true
        )
    ),
    Linen(
        ThemePreset(
            name = "Linen",
            background = Color(0xFFEAE2D3),
            foreground = Color(0xFF2E2620),
            accent = Color(0xFF8C4A2F),
            dark = false,
            quiet = true
        )
    ),
    Porcelain(
        ThemePreset(
            name = "Porcelain",
            background = Color(0xFFEEF1F3),
            foreground = Color(0xFF1B2126),
            accent = Color(0xFF2F5D7C),
            dark = false,
            quiet = true
        )
    ),
    Butter(
        ThemePreset(
            name = "Butter",
            background = Color(0xFFF6E9B8),
            foreground = Color(0xFF2D2710),
            accent = Color(0xFF7F5200),
            dark = false,
            quiet = true
        )
    ),
    Peach(
        ThemePreset(
            name = "Peach",
            background = Color(0xFFF8D9C4),
            foreground = Color(0xFF3B1E14),
            accent = Color(0xFFA13D1B),
            dark = false,
            quiet = true
        )
    ),
    Blush(
        ThemePreset(
            name = "Blush",
            background = Color(0xFFF3DEDF),
            foreground = Color(0xFF3A1A22),
            accent = Color(0xFF9C2F4F),
            dark = false,
            quiet = true
        )
    ),
    Lilac(
        ThemePreset(
            name = "Lilac",
            background = Color(0xFFE3DDF0),
            foreground = Color(0xFF251C3A),
            accent = Color(0xFF5B3FA0),
            dark = false,
            quiet = true
        )
    ),
    PowderBlue(
        ThemePreset(
            name = "Powder Blue",
            background = Color(0xFFD3E1EC),
            foreground = Color(0xFF14263A),
            accent = Color(0xFF1F5A96),
            dark = false,
            quiet = true
        )
    ),
    Pistachio(
        ThemePreset(
            name = "Pistachio",
            background = Color(0xFFDFE6D2),
            foreground = Color(0xFF232B1C),
            accent = Color(0xFF4B6B2F),
            dark = false,
            quiet = true
        )
    ),
    Terracotta(
        ThemePreset(
            name = "Terracotta",
            background = Color(0xFF963F24),
            foreground = Color(0xFFFFF0E4),
            accent = Color(0xFFFFD9A8),
            dark = true,
            quiet = true
        )
    ),
    Ink(
        ThemePreset(
            name = "Ink",
            background = Color(0xFF121315),
            foreground = Color(0xFFECEAE6),
            accent = Color(0xFFE0A57E),
            dark = true,
            quiet = true
        )
    ),
    Espresso(
        ThemePreset(
            name = "Espresso",
            background = Color(0xFF211915),
            foreground = Color(0xFFEBDCCB),
            accent = Color(0xFFD9A066),
            dark = true,
            quiet = true
        )
    ),
    Pine(
        ThemePreset(
            name = "Pine",
            background = Color(0xFF14231D),
            foreground = Color(0xFFDDE7DA),
            accent = Color(0xFFA9C77F),
            dark = true,
            quiet = true
        )
    ),
    Harbor(
        ThemePreset(
            name = "Harbor",
            background = Color(0xFF131E2E),
            foreground = Color(0xFFDCE6F0),
            accent = Color(0xFF8DB8E0),
            dark = true,
            quiet = true
        )
    ),
    Plum(
        ThemePreset(
            name = "Plum",
            background = Color(0xFF251626),
            foreground = Color(0xFFEFDDE8),
            accent = Color(0xFFE39AC0),
            dark = true,
            quiet = true
        )
    ),

    // Plain colours.
    ClassicPaper(
        ThemePreset(
            name = "Classic Paper",
            background = Color(0xFFFFFFFF),
            foreground = Color(0xFF111827),
            accent = Color(0xFF2563EB),
            dark = false
        )
    ),
    Midnight(
        ThemePreset(
            name = "Midnight",
            background = Color(0xFF0F172A),
            foreground = Color(0xFFF8FAFC),
            accent = Color(0xFF38BDF8),
            dark = true
        )
    ),
    SlateNight(
        ThemePreset(
            name = "Slate Night",
            background = Color(0xFF1E293B),
            foreground = Color(0xFFE2E8F0),
            accent = Color(0xFFFBBF24),
            dark = true
        )
    ),
    Dracula(
        ThemePreset(
            name = "Dracula",
            background = Color(0xFF282A36),
            foreground = Color(0xFFF8F8F2),
            accent = Color(0xFFBD93F9),
            dark = true
        )
    ),
    SolarizedDark(
        ThemePreset(
            name = "Solarized Dark",
            background = Color(0xFF002B36),
            foreground = Color(0xFFEEE8D5),
            accent = Color(0xFF2AA198),
            dark = true
        )
    ),
    Gruvbox(
        preset = ThemePreset(
            name = "Gruvbox",
            background = Color(0xFFFBF1C7),
            foreground = Color(0xFF3C3836),
            accent = Color(0xFFAF3A03),
            dark = false
        ),
        darkPreset = ThemePreset(
            name = "Gruvbox",
            background = Color(0xFF282828),
            foreground = Color(0xFFEBDBB2),
            accent = Color(0xFFFE8019),
            dark = true
        )
    ),
    CharcoalGold(
        ThemePreset(
            name = "Charcoal Gold",
            background = Color(0xFF1C1C1E),
            foreground = Color(0xFFF5F5F0),
            accent = Color(0xFFF5C542),
            dark = true
        )
    ),
    NavyAmber(
        ThemePreset(
            name = "Navy Amber",
            background = Color(0xFF14213D),
            foreground = Color(0xFFF5F7FA),
            accent = Color(0xFFFCA311),
            dark = true
        )
    ),
    IndigoDusk(
        ThemePreset(
            name = "Indigo Dusk",
            background = Color(0xFF312E81),
            foreground = Color(0xFFE0E7FF),
            accent = Color(0xFFFCD34D),
            dark = true
        )
    ),
    OceanDeep(
        ThemePreset(
            name = "Ocean Deep",
            background = Color(0xFF0B3C5D),
            foreground = Color(0xFFF1F5F9),
            accent = Color(0xFFFFC857),
            dark = true
        )
    ),
    DeepTeal(
        ThemePreset(
            name = "Deep Teal",
            background = Color(0xFF0F766E),
            foreground = Color(0xFFF0FDFA),
            accent = Color(0xFFFDE68A),
            dark = true
        )
    ),
    Forest(
        ThemePreset(
            name = "Forest",
            background = Color(0xFF14532D),
            foreground = Color(0xFFECFDF5),
            accent = Color(0xFFBEF264),
            dark = true
        )
    ),
    Crimson(
        ThemePreset(
            name = "Crimson",
            background = Color(0xFF7F1D1D),
            foreground = Color(0xFFFEE2E2),
            accent = Color(0xFFFCD34D),
            dark = true
        )
    ),
    CreamEspresso(
        ThemePreset(
            name = "Cream Espresso",
            background = Color(0xFFFAF3E7),
            foreground = Color(0xFF3E2723),
            accent = Color(0xFFB45309),
            dark = false
        )
    ),
    Sunrise(
        ThemePreset(
            name = "Sunrise",
            background = Color(0xFFFFF4E0),
            foreground = Color(0xFF5A2D0C),
            accent = Color(0xFFC2410C),
            dark = false
        )
    ),
    SageMist(
        ThemePreset(
            name = "Sage Mist",
            background = Color(0xFFE8F0E4),
            foreground = Color(0xFF1F3A2B),
            accent = Color(0xFF6D28D9),
            dark = false
        )
    ),
    MintFresh(
        ThemePreset(
            name = "Mint Fresh",
            background = Color(0xFFD1FAE5),
            foreground = Color(0xFF064E3B),
            accent = Color(0xFF0E7490),
            dark = false
        )
    ),
    SkyBlue(
        ThemePreset(
            name = "Sky Blue",
            background = Color(0xFFE0F2FE),
            foreground = Color(0xFF0C4A6E),
            accent = Color(0xFFBE185D),
            dark = false
        )
    ),
    Lavender(
        ThemePreset(
            name = "Lavender",
            background = Color(0xFFEDE9FE),
            foreground = Color(0xFF3B1D8A),
            accent = Color(0xFF0F766E),
            dark = false
        )
    ),
    RosePetal(
        ThemePreset(
            name = "Rose Petal",
            background = Color(0xFFFFE4E6),
            foreground = Color(0xFF881337),
            accent = Color(0xFF0369A1),
            dark = false
        )
    );

    val isCustom: Boolean
        get() = preset != null || this == Custom

    val backdrop: Backdrop?
        get() = preset?.backdrop
}
