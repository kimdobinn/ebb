package com.minimo.launcher.ui.home.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimo.launcher.ui.components.TimeAndDateView
import com.minimo.launcher.ui.entities.AppInfo
import com.minimo.launcher.ui.home.HomeScreenState
import com.minimo.launcher.ui.home.HomeViewModel
import com.minimo.launcher.ui.home.LauncherRow
import com.minimo.launcher.ui.home.launcherRows
import com.minimo.launcher.ui.theme.Dimens
import com.minimo.launcher.ui.theme.LocalScreenMargin
import com.minimo.launcher.utils.Constants
import com.minimo.launcher.utils.openDefaultCalendarApp
import com.minimo.launcher.utils.openDefaultClockApp
import com.minimo.launcher.utils.openDigitalWellbeing
import com.minimo.launcher.utils.openPowerUsageSummary
import androidx.compose.ui.draw.drawBehind
import dev.ebb.home.BOX_PADDING
import dev.ebb.home.HomeBox
import dev.ebb.home.boxRows
import dev.ebb.home.drawHomeBox
import dev.ebb.home.HomeEditRow
import dev.ebb.home.HomeEditScrolling
import dev.ebb.home.homeEditGestures
import dev.ebb.stopwatch.StopwatchView
import dev.ebb.ui.fadingEdges

// The empty space above and below the clock, as a part of the screen's height.
private const val HEADER_ROOM = 0.045f

@Composable
fun HomeBody(
    paddingValues: PaddingValues,
    state: HomeScreenState,
    viewModel: HomeViewModel,
    homeLazyListState: LazyListState,
    nestedScrollConnection: NestedScrollConnection,
    systemNavigationHeight: Dp,
    statusBarVisible: Boolean,
    navigationBarVisible: Boolean,
    useDarkBottomSheetStatusBarIcons: Boolean,
    useDarkBottomSheetNavigationBarIcons: Boolean,
    onDeleteShortcutClick: (AppInfo) -> Unit,
    /** Room for the bar over the list while editing. */
    editBarHeight: Dp,
    /** Where the stopwatch is on the screen. */
    onStopwatchPlaced: (Rect) -> Unit,
    onScreenTimeDetailsClick: () -> Unit
) {
    val context = LocalContext.current
    val iconCacheRevision by viewModel.iconCacheRevision.collectAsStateWithLifecycle()

    fun launchPreferredApp(preference: String, fallback: () -> Unit) {
        if (!viewModel.onPreferenceAppLaunchRequest(preference)) {
            fallback()
        }
    }

    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    val textColor =
        remember(state.enableWallpaper, state.lightTextOnWallpaper, onSurfaceColor) {
            if (state.enableWallpaper) {
                if (state.lightTextOnWallpaper) Color.White else Color.Black
            } else {
                onSurfaceColor
            }
        }

    // What is behind the names, as far as is known.
    val groundColor = when {
        !state.enableWallpaper -> MaterialTheme.colorScheme.surface
        state.lightTextOnWallpaper -> Color.Black
        else -> Color.White
    }
    val box = state.homeBox
    val appColor = box.textColor(textColor, groundColor)

    val textShadow = remember(state.enableWallpaper, state.lightTextOnWallpaper) {
        if (state.enableWallpaper && state.lightTextOnWallpaper) {
            Shadow(
                color = Color.Black.copy(alpha = 0.5f),
                offset = Offset(2f, 2f),
                blurRadius = 4f
            )
        } else {
            null
        }
    }

    val itemStyle = rememberLauncherItemStyle(
        state = state,
        home = true,
        pillColor = if (box == HomeBox.Pills && !viewModel.homeEdit.isActive) {
            textColor.copy(alpha = 0.11f)
        } else {
            null
        },
        textColor = appColor,
        textShadow = textShadow.takeIf { appColor == textColor },
        statusBarVisible = statusBarVisible,
        navigationBarVisible = navigationBarVisible,
        useDarkStatusBarIcons = useDarkBottomSheetStatusBarIcons,
        useDarkNavigationBarIcons = useDarkBottomSheetNavigationBarIcons
    )

    val lazyColumnPadding = remember(systemNavigationHeight, paddingValues) {
        PaddingValues(
            bottom = max(systemNavigationHeight, paddingValues.calculateBottomPadding()) + 16.dp
        )
    }

    val margin = LocalScreenMargin.current
    val edit = viewModel.homeEdit
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.favouriteApps) {
        edit.sync(state.favouriteApps.filter { it.folderId == null })
    }
    HomeEditScrolling(edit, homeLazyListState)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(paddingValues)
    ) {
        val screenTimeMinutes = state.screenTimeMinutes.takeIf { state.showScreenTimeWidget }
        if (state.showHomeClock || state.showBatteryLevel || state.showScreenTimeWidget ||
            state.showStopwatch
        ) {
            val roomAbove = with(LocalDensity.current) {
                (LocalWindowInfo.current.containerSize.height * HEADER_ROOM).toDp()
            }
            Column(
                modifier = Modifier.padding(
                    start = Dimens.APP_HORIZONTAL_SPACING + margin,
                    end = Dimens.APP_HORIZONTAL_SPACING + margin,
                    top = roomAbove,
                    bottom = roomAbove
                )
            ) {
                if (state.showHomeClock || state.showBatteryLevel) {
                    TimeAndDateView(
                        horizontalAlignment = state.homeClockAlignment,
                        showHomeClock = state.showHomeClock,
                        clockMode = state.homeClockMode,
                        timeTextSize = state.homeTimeTextSize,
                        dateTextSize = state.homeDateTextSize,
                        timeFont = state.homeTimeFont,
                        dateFormat = state.homeDateFormat,
                        timeFormat = state.timeFormat,
                        showBatteryLevel = state.showBatteryLevel,
                        textColor = textColor,
                        textShadow = textShadow,
                        onClockClick = {
                            launchPreferredApp(state.clockAppPreference) {
                                context.openDefaultClockApp()
                            }
                        },
                        onDateClick = {
                            launchPreferredApp(state.calendarAppPreference) {
                                context.openDefaultCalendarApp()
                            }
                        },
                        onBatteryClick = {
                            launchPreferredApp(state.batteryAppPreference) {
                                context.openPowerUsageSummary()
                            }
                        }
                    )
                }

                if (screenTimeMinutes != null) {
                    if (state.showHomeClock || state.showBatteryLevel) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    HomeInfoLine(
                        horizontalAlignment = state.homeClockAlignment,
                        screenTimeMinutes = screenTimeMinutes,
                        onScreenTimeClick = {
                            if (state.screenTimeAppPreference ==
                                Constants.SCREEN_TIME_DETAILS_TARGET
                            ) {
                                onScreenTimeDetailsClick()
                            } else {
                                // Without the chosen app or a Digital Wellbeing, Minimo's own.
                                launchPreferredApp(state.screenTimeAppPreference) {
                                    if (!context.openDigitalWellbeing()) onScreenTimeDetailsClick()
                                }
                            }
                        },
                        textColor = textColor,
                        textShadow = textShadow
                    )
                }

                if (state.showStopwatch) {
                    StopwatchView(
                        horizontalAlignment = state.homeClockAlignment,
                        textColor = textColor,
                        textShadow = textShadow,
                        modifier = Modifier.onGloballyPositioned { onStopwatchPlaced(it.boundsInRoot()) }
                    )
                }
            }
        }

        val savedRows = remember(state.folders, state.favouriteApps) { state.homeRows }
        val homeRows = if (edit.isActive) {
            val order = edit.order
            remember(state.folders, order) {
                launcherRows(state.folders.filter { it.folder.isFavourite }, order)
            }
        } else {
            savedRows
        }
        // While editing, the rows need the whole width for their handles.
        val freeWidth = if (edit.isActive) margin else HomeBox.freeWidth(
            with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }, margin
        )
        val listPadding = PaddingValues(
            start = margin,
            end = freeWidth,
            top = BOX_PADDING + 2.dp,
            // The last apps scroll clear of the bar.
            bottom = lazyColumnPadding.calculateBottomPadding().let {
                if (edit.isActive) max(it, editBarHeight + 20.dp - margin) else it
            }
        )
        LazyColumn(
            state = homeLazyListState,
            modifier = Modifier
                .fillMaxSize()
                .homeEditGestures(
                    edit, homeLazyListState, haptics, scope, margin,
                    onStart = viewModel::startHomeEdit,
                    onReordered = viewModel::saveHomeOrder
                )
                .fadingEdges(
                    { homeLazyListState.canScrollBackward },
                    { homeLazyListState.canScrollForward }
                )
                .drawBehind {
                    homeLazyListState.boxRows(beyond = 60.dp.toPx())?.let {
                        drawHomeBox(
                            // The marks beside the names are inside it too.
                            box, it, left = (if (edit.isActive) margin else margin + HomeBox.INSET).toPx(),
                            right = size.width - freeWidth.toPx(), textColor, groundColor
                        )
                    }
                }
                // While editing, a swipe only scrolls.
                .then(if (edit.isActive) Modifier else Modifier.nestedScroll(nestedScrollConnection)),
            contentPadding = listPadding,
            verticalArrangement = state.appsArrangementVertical
        ) {
            items(
                items = homeRows,
                key = { it.key },
                contentType = { it.contentType }
            ) { row ->
                val editing = edit.isActive
                val editable = editing && row is LauncherRow.App && row.parentFolderId == null
                val item: @Composable (Modifier) -> Unit = { modifier ->
                    LauncherListItem(
                        modifier = modifier,
                        row = row,
                        style = itemStyle,
                        viewModel = viewModel,
                        context = context,
                        home = true,
                        iconCacheRevision = iconCacheRevision,
                        onHoldApp = viewModel::startHomeEdit,
                        inert = editing,
                        onDeleteShortcut = onDeleteShortcutClick
                    )
                }
                if (editable) {
                    val app = (row as LauncherRow.App).app
                    val loose = edit.isLoose(app.id)
                    HomeEditRow(
                        app, edit, homeLazyListState,
                        modifier = if (loose) Modifier.zIndex(1f) else Modifier.animateItem(),
                        textColor = appColor,
                        mark = if (state.enableWallpaper || appColor != textColor) appColor else MaterialTheme.colorScheme.primary,
                        onReordered = viewModel::saveHomeOrder
                    ) { item(Modifier) }
                } else {
                    item(Modifier.animateItem().alpha(if (editing) 0.4f else 1f))
                }
            }
        }
    }
}
