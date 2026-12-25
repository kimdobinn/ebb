package com.minimo.launcher.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

object Dimens {
    val APP_HORIZONTAL_SPACING = 32.dp
    val APP_ICON_LABEL_SPACING = 16.dp
    val APP_ICON_SHADOW_ELEVATION = 1.dp
}

/** The empty space the user keeps around every screen, on top of each screen's own spacing. */
val LocalScreenMargin = staticCompositionLocalOf { 0.dp }
