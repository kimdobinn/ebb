package com.minimo.launcher.utils

import android.content.pm.ActivityInfo

object Constants {
    const val DEFAULT_SCREEN_MARGIN = 32
    val SCREEN_MARGIN_RANGE = 0..96
    const val INTRO_MINIMUM_FAVOURITE_COUNT = 1

    const val DEFAULT_HOME_TIME_TEXT_SIZE = 88
    val CLOCK_SIZE_RANGE = 40..160
    const val DEFAULT_HOME_DATE_TEXT_SIZE = 18
    const val DEFAULT_HOME_DATE_ONLY_TEXT_SIZE = 26

    const val DEFAULT_HOME_TEXT_SIZE = 20
    val HOME_TEXT_SIZE_RANGE = 16..50

    const val DEFAULT_APP_ICON_SIZE_PERCENT = 160

    const val DEFAULT_HOME_VERTICAL_PADDING = 16

    const val DEFAULT_DIM_WALLPAPER_PERCENTAGE = 20

    const val DEFAULT_SEARCH_BAR_BORDER_PERCENT = 7

    // A dummy package used to show "Minimo Settings" in the app drawer when "Hide App Drawer Search" toggle is on.
    const val MINIMO_SETTINGS_PACKAGE = "APP::com.minimo.launcher.settings"

    // The screen time app setting's value for Minimo's own screen time details, kept apart from
    // app targets: no app is resolved or cleared for it.
    const val SCREEN_TIME_DETAILS_TARGET = "minimo:screen_time"
}

enum class HomeAppsAlignmentHorizontal {
    Start, Center, End
}

enum class AppIconAlignment {
    Left, Right
}

enum class FastScrollerAlignment {
    Left, Right
}

enum class HomeAppsAlignmentVertical {
    Top, Center, Bottom
}

enum class HomeClockAlignment {
    Start, Center, End
}

enum class HomeClockMode {
    Full, TimeOnly, DateOnly
}

enum class SearchMode {
    Contains, StartsWith
}

enum class MinimoSettingsPosition {
    Auto, Top, Bottom, Hidden
}

enum class ScreenOrientation(val label: String, val orientation: Int) {
    Portrait("Portrait", ActivityInfo.SCREEN_ORIENTATION_PORTRAIT),
    Landscape("Landscape", ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE),
    Auto("Auto", ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
}
