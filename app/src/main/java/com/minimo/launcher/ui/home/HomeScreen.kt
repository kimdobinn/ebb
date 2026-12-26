package com.minimo.launcher.ui.home

import android.app.Activity
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.minimo.launcher.R
import com.minimo.launcher.ui.components.RenameDialog
import com.minimo.launcher.ui.components.rememberCurrentDateTime
import com.minimo.launcher.ui.entities.AppInfo
import com.minimo.launcher.ui.home.components.FolderDialogs
import com.minimo.launcher.ui.home.components.HomeBody
import com.minimo.launcher.ui.theme.LocalScreenMargin
import com.minimo.launcher.utils.canUninstallApp
import com.minimo.launcher.utils.launchAppInfo
import com.minimo.launcher.utils.showNotificationDrawer
import com.minimo.launcher.utils.uninstallApp
import dev.ebb.home.HomeEditAction
import dev.ebb.home.HomeEditBar
import dev.ebb.ui.onDoubleTapAnywhere

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    drawerState: LauncherDrawerState,
    calendarState: LauncherDrawerState,
    standbyState: LauncherDrawerState,
    // False while the App Drawer, calendar or StandBy is in front; shared dialogs and system bar colours then belong to it.
    active: Boolean,
    enableWallpaper: Boolean,
    statusBarVisible: Boolean,
    navigationBarVisible: Boolean,
    onSettingsClick: () -> Unit,
    onScreenTimeDetailsClick: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val homeLazyListState = rememberLazyListState()
    var shortcutToDelete by remember { mutableStateOf<AppInfo?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current

    // Screen time is counted each time Home is resumed, and again when the day changes while it
    // stays shown, so it starts from 0 at midnight.
    val today = rememberCurrentDateTime(
        enabled = state.showScreenTimeWidget,
        updateEveryMinute = false
    )
    LaunchedEffect(state.showScreenTimeWidget, lifecycleOwner, today) {
        if (state.showScreenTimeWidget) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.refreshScreenTime()
            }
        }
    }

    val nestedScrollConnection = rememberHomeSwipeConnection(
        drawerState = drawerState,
        listState = homeLazyListState,
        // Home's folders are closed by the time the drawer is left again.
        onDrawerOpen = viewModel::collapseAllFolders,
        onShadeSwipe = context::showNotificationDrawer
    )

    val edit = viewModel.homeEdit
    var editBarHeight by remember { mutableStateOf(0.dp) }

    // Home always starts from the first app.
    LaunchedEffect(viewModel, homeLazyListState) {
        viewModel.homePresses.collect { fromAnotherApp ->
            if (fromAnotherApp) homeLazyListState.scrollToItem(0)
            else homeLazyListState.animateScrollToItem(0)
        }
    }

    // The stopwatch's buttons may be tapped twice in a row without meaning a search.
    val stopwatchBounds = remember { mutableStateOf(Rect.Zero) }

    val systemNavigationHeight =
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeDrawingTop =
        WindowInsets.statusBars.union(WindowInsets.displayCutout)
    val surfaceColor = MaterialTheme.colorScheme.surface

    val useDarkIconsOnSurface = useDarkIconsOnColor(surfaceColor)
    val useDarkNavigationIcons = shouldUseDarkNavigationIcons(
        enableWallpaper = enableWallpaper,
        lightTextOnWallpaper = state.lightTextOnWallpaper,
        useDarkIconsOnSurface = useDarkIconsOnSurface
    )

    if (active) {
        ApplyNavigationBarIconColor(useDarkNavigationIcons)
    }

    val useDarkBottomSheetStatusBarIcons =
        shouldUseDarkStatusBarIcons(
            enableWallpaper = enableWallpaper,
            lightTextOnWallpaper = state.lightTextOnWallpaper,
            useDarkIconsOnSurface = useDarkIconsOnSurface
        )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onDoubleTapAnywhere(
                ignore = { edit.isActive || stopwatchBounds.value.contains(it) },
                onDoubleTap = viewModel.spotlight::open
            )
            .pointerInput(onSettingsClick) {
                detectTapGestures(
                    onLongPress = {
                        if (!edit.isActive) {
                            viewModel.collapseAllFolders()
                            onSettingsClick()
                        }
                    },
                    onTap = { edit.finish() }
                )
            }
            .homeSideSwipes(
                calendarState,
                standbyState,
                enabled = { !edit.isActive }
            )
            .windowInsetsPadding(safeDrawingTop)
            // The list and clock bring the margin at the sides, so a row can slide through it.
            .padding(vertical = LocalScreenMargin.current)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            // Ripples take the content colour, which would stay black over a transparent container.
            contentColor = when {
                !state.enableWallpaper -> MaterialTheme.colorScheme.onSurface
                state.lightTextOnWallpaper -> Color.White
                else -> Color.Black
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { paddingValues ->
            if (state.initialLoaded) {
                HomeBody(
                    paddingValues = paddingValues,
                    state = state,
                    viewModel = viewModel,
                    homeLazyListState = homeLazyListState,
                    nestedScrollConnection = nestedScrollConnection,
                    systemNavigationHeight = systemNavigationHeight,
                    statusBarVisible = statusBarVisible,
                    navigationBarVisible = navigationBarVisible,
                    useDarkBottomSheetStatusBarIcons = useDarkBottomSheetStatusBarIcons,
                    useDarkBottomSheetNavigationBarIcons = useDarkIconsOnSurface,
                    onDeleteShortcutClick = { shortcutToDelete = it },
                    editBarHeight = editBarHeight,
                    onStopwatchPlaced = { stopwatchBounds.value = it },
                    onScreenTimeDetailsClick = onScreenTimeDetailsClick
                )
            }
        }
    }

    if (!active) return

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            nestedScrollConnection.waitsForSecond && !edit.isActive, enter = fadeIn(), exit = fadeOut()
        ) {
            Text(
                "Swipe up again for all apps",
                color = (if (!state.enableWallpaper) MaterialTheme.colorScheme.onSurface
                else if (state.lightTextOnWallpaper) Color.White else Color.Black).copy(alpha = 0.75f),
                fontSize = 13.sp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp)
            )
        }
        AnimatedVisibility(
            edit.isActive,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            val density = LocalDensity.current
            HomeEditBar(
                edit,
                actions = homeEditActions(viewModel, context, onDeleteShortcut = { shortcutToDelete = it }),
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .onSizeChanged { editBarHeight = with(density) { it.height.toDp() } }
            )
        }
    }

    FolderDialogs(
        state, viewModel, statusBarVisible, navigationBarVisible,
        useDarkBottomSheetStatusBarIcons, useDarkIconsOnSurface
    )

    if (state.renameAppDialog != null) {
        val app = state.renameAppDialog!!
        RenameDialog(
            title = stringResource(
                if (app.isShortcut) R.string.rename_shortcut else R.string.rename_app
            ),
            label = stringResource(
                if (app.isShortcut) R.string.shortcut_name else R.string.app_name_label
            ),
            originalName = app.appName,
            currentName = app.name,
            onRenameClick = viewModel::onRenameApp,
            onCancelClick = viewModel::onDismissRenameAppDialog
        )
    }

    shortcutToDelete?.let { shortcut ->
        DeleteShortcutConfirmationDialog(
            onConfirm = {
                shortcutToDelete = null
                viewModel.onConfirmDeleteShortcut(shortcut)
            },
            onDismiss = { shortcutToDelete = null }
        )
    }
}

/** The chosen apps' actions: all of a single app's, or what makes sense for several at once. */
@Composable
private fun homeEditActions(
    viewModel: HomeViewModel,
    context: Context,
    onDeleteShortcut: (AppInfo) -> Unit
): List<HomeEditAction> {
    val edit = viewModel.homeEdit
    val apps = edit.chosen
    val app = apps.singleOrNull()
    val rename = stringResource(R.string.rename)
    val info = stringResource(R.string.app_info)
    val uninstall = stringResource(R.string.uninstall)
    val deleteShortcut = stringResource(R.string.delete_shortcut)
    fun action(label: String, run: () -> Unit) = HomeEditAction(label) {
        edit.finish()
        run()
    }
    return remember(apps) {
        buildList {
            if (apps.isEmpty()) return@buildList
            add(action("Remove from Home") { viewModel.removeFromHome(apps) })
            add(action("Folder") { viewModel.showFolderPicker(apps, fromHome = true) })
            add(action("Hide") { viewModel.hideApps(apps) })
            if (app == null) return@buildList
            add(action(rename) { viewModel.onRenameAppClick(app) })
            if (app.isShortcut) {
                add(action(deleteShortcut) { onDeleteShortcut(app) })
            } else {
                add(action(info) { context.launchAppInfo(app) })
                if (context.canUninstallApp(app)) {
                    add(action(uninstall) { context.uninstallApp(app) })
                }
            }
        }
    }
}

@Composable
fun DeleteShortcutConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.delete_shortcut_confirmation)) },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun ApplyNavigationBarIconColor(useDarkNavigationIcons: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, useDarkNavigationIcons) {
        if (!view.isInEditMode) {
            val window = (view.context as Activity).window
            // In Android's API, "light navigation bars" means dark nav icons.
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars =
                useDarkNavigationIcons
        }
        onDispose { }
    }
}

private fun shouldUseDarkNavigationIcons(
    enableWallpaper: Boolean,
    lightTextOnWallpaper: Boolean,
    useDarkIconsOnSurface: Boolean
): Boolean {
    return if (enableWallpaper) !lightTextOnWallpaper else useDarkIconsOnSurface
}

private fun shouldUseDarkStatusBarIcons(
    enableWallpaper: Boolean,
    lightTextOnWallpaper: Boolean,
    useDarkIconsOnSurface: Boolean
): Boolean {
    return if (enableWallpaper) !lightTextOnWallpaper else useDarkIconsOnSurface
}

private fun useDarkIconsOnColor(color: Color): Boolean = color.luminance() > 0.5f
