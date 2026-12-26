package com.minimo.launcher.ui.settings.customisation

import com.minimo.launcher.data.CustomFont
import com.minimo.launcher.ui.theme.CustomColors
import com.minimo.launcher.ui.theme.ThemeMode
import com.minimo.launcher.utils.Constants
import com.minimo.launcher.utils.FastScrollerAlignment
import com.minimo.launcher.utils.HomeTimeFormat
import com.minimo.launcher.utils.IconPackOption
import dev.ebb.home.HomeLayout

data class CustomisationState(
    val initialLoaded: Boolean = false,
    val themeMode: ThemeMode? = null,
    val blackTheme: Boolean = false,
    val fontPreference: String = "",
    val customFonts: List<CustomFont> = emptyList(),
    val importingFont: Boolean = false,
    val fontError: Int? = null,
    // One value for Home and the drawer, as are the wallpaper and the icons.
    val textSize: Float = Constants.DEFAULT_HOME_TEXT_SIZE.toFloat(),
    val clockSize: Int = Constants.DEFAULT_HOME_TIME_TEXT_SIZE,
    /** Null until the custom theme is first chosen. */
    val customColors: CustomColors? = null,
    val screenMargin: Int = Constants.DEFAULT_SCREEN_MARGIN,
    val showWallpaper: Boolean = false,
    val showAppIcons: Boolean = false,
    val iconPack: String = "",
    val iconPacks: List<IconPackOption> = emptyList(),
    val loadingIconPacks: Boolean = true,
    val homeLayout: HomeLayout = HomeLayout.Classic,
    val showHomeClock: Boolean = false,
    val timeFormat: HomeTimeFormat = HomeTimeFormat.TwelveHour,
    val showBatteryLevel: Boolean = false,
    val showScreenTimeWidget: Boolean = false,
    val showStopwatch: Boolean = false,
    val screenTimeAppName: String = "",
    // Tapping the screen time on Home opens ebb's own screen time details.
    val screenTimeOpensDetails: Boolean = false,
    val notificationDot: Boolean = false,
    val enableFastScroller: Boolean = false,
    val fastScrollerAlignment: FastScrollerAlignment = FastScrollerAlignment.Right,
    val autoOpenKeyboardAllApps: Boolean = false,
    val autoOpenApp: Boolean = false,
    val showHiddenAppsInSearch: Boolean = true
)
