package com.minimo.launcher.ui.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import com.minimo.launcher.ui.theme.Dimens
import dev.ebb.home.HomeBox
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimo.launcher.ui.home.HomeScreenState
import com.minimo.launcher.utils.AppIconAlignment

/**
 * What a Home or App Drawer row needs from the screen state, worked out once per screen.
 *
 * Rows take this rather than the whole [HomeScreenState], which is a new instance on every
 * update (a search keystroke, a notification dot), so rows whose own data did not change skip.
 */
data class LauncherItemStyle(
    val textSize: TextUnit,
    val verticalPadding: Dp,
    val showIcon: Boolean,
    val iconAlignment: AppIconAlignment,
    val arrangement: Arrangement.Horizontal,
    val iconScale: Float,
    val iconSizePx: Int,
    val iconPack: String,
    val compactTouchArea: Boolean,
    /** Each row in a pill of its own of this colour, as wide as its name. */
    val pillColor: Color? = null,
    val textColor: Color,
    val textShadow: Shadow?,
    val statusBarVisible: Boolean,
    val navigationBarVisible: Boolean,
    val useDarkStatusBarIcons: Boolean,
    val useDarkNavigationBarIcons: Boolean
)

/** Between two pills, on each side. */
private val PILL_GAP = 4.dp

/** The space around a row's content, less where a pill has part of it outside. */
internal fun rowSpacing(pillColor: Color?): Dp =
    Dimens.APP_HORIZONTAL_SPACING - if (pillColor == null) 0.dp else HomeBox.INSET

internal fun rowVerticalPadding(padding: Dp, pillColor: Color?): Dp =
    if (pillColor == null) padding else (padding - PILL_GAP).coerceAtLeast(0.dp)

/** Around the row's touches. */
internal fun Modifier.outsidePill(pillColor: Color?): Modifier = if (pillColor == null) this
else padding(start = HomeBox.INSET, top = PILL_GAP, bottom = PILL_GAP)

internal fun Modifier.pill(pillColor: Color?): Modifier =
    if (pillColor == null) this else background(pillColor, CircleShape)

@Composable
fun rememberLauncherItemStyle(
    state: HomeScreenState,
    home: Boolean,
    pillColor: Color? = null,
    textColor: Color,
    textShadow: Shadow?,
    statusBarVisible: Boolean,
    navigationBarVisible: Boolean,
    useDarkStatusBarIcons: Boolean,
    useDarkNavigationBarIcons: Boolean
): LauncherItemStyle {
    val textSize = (if (home) state.homeTextSize else state.drawerTextSize).sp
    val verticalPadding =
        (if (home) state.homeAppVerticalPadding else state.drawerAppVerticalPadding).dp
    val showIcon = if (home) state.showAppIconInHome else state.showAppIconInDrawer
    val iconAlignment = if (home) state.homeAppIconAlignment else state.drawerAppIconAlignment
    val arrangement =
        if (home) state.appsArrangementHorizontal else state.drawerAppsArrangementHorizontal
    val iconScale =
        (if (home) state.homeAppIconSizePercent else state.drawerAppIconSizePercent) / 100f
    val density = LocalDensity.current
    val iconSizePx = remember(density, textSize, iconScale) {
        with(density) { (textSize * iconScale).toDp().roundToPx() }
    }
    return remember(
        textSize, verticalPadding, showIcon, iconAlignment, arrangement, iconScale, iconSizePx,
        state.iconPack, state.compactAppTouchArea, pillColor, textColor, textShadow, statusBarVisible,
        navigationBarVisible, useDarkStatusBarIcons, useDarkNavigationBarIcons
    ) {
        LauncherItemStyle(
            textSize = textSize,
            verticalPadding = verticalPadding,
            showIcon = showIcon,
            iconAlignment = iconAlignment,
            arrangement = arrangement,
            iconScale = iconScale,
            iconSizePx = iconSizePx,
            iconPack = state.iconPack,
            compactTouchArea = state.compactAppTouchArea || pillColor != null,
            pillColor = pillColor,
            textColor = textColor,
            textShadow = textShadow,
            statusBarVisible = statusBarVisible,
            navigationBarVisible = navigationBarVisible,
            useDarkStatusBarIcons = useDarkStatusBarIcons,
            useDarkNavigationBarIcons = useDarkNavigationBarIcons
        )
    }
}
