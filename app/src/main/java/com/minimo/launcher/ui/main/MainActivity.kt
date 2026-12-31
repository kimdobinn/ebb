package com.minimo.launcher.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.minimo.launcher.ui.home.HomeViewModel
import com.minimo.launcher.ui.home.LauncherDrawerState
import com.minimo.launcher.ui.home.rememberSidePageState
import com.minimo.launcher.ui.home.rememberLauncherDrawerState
import com.minimo.launcher.ui.navigation.AppNavGraph
import com.minimo.launcher.ui.navigation.Routes
import com.minimo.launcher.ui.theme.AppTheme
import com.minimo.launcher.ui.theme.LocalAppTextSize
import com.minimo.launcher.ui.theme.LocalScreenMargin
import com.minimo.launcher.utils.AppsManager
import com.minimo.launcher.utils.HomePressedNotifier
import dagger.hilt.android.AndroidEntryPoint
import dev.ebb.calendar.CalendarViewModel
import dev.ebb.calendar.parseHex
import dev.ebb.standby.StandByStore
import dev.ebb.standby.StandByViewModel
import android.content.pm.ActivityInfo
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import javax.inject.Inject
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var appsManager: AppsManager

    private val viewModel: MainViewModel by viewModels()
    private val homeViewModel: HomeViewModel by viewModels()
    private val calendarViewModel: CalendarViewModel by viewModels()
    private val standbyViewModel: StandByViewModel by viewModels()

    // True while the launcher is off screen, e.g. behind an app launched from it.
    private var isStopped = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        appsManager.registerCallback()

        setContent {
            val state by viewModel.state.collectAsState()
            // Keep the transparent window background until the saved appearance is available.
            if (!state.initialLoaded) return@setContent

            val navController = rememberNavController()

            // Closing resets the search first, so the rebuilt drawer never starts from old results.
            val drawerState = rememberLauncherDrawerState(
                onClosed = homeViewModel::onAppDrawerClosed
            )
            val calendarState = rememberSidePageState()
            val standbyState = rememberSidePageState()

            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val visibleEntries by navController.visibleEntries.collectAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            val isLauncherRoute = currentRoute == Routes.HOME
            // Flips once, halfway through the Home to drawer swipe.
            val drawerInFront = isLauncherRoute && drawerState.showsDrawer
            val calendarInFront = isLauncherRoute && calendarState.showsDrawer
            val standbyInFront = isLauncherRoute && standbyState.showsDrawer
            val isHomeScreen =
                isLauncherRoute && !drawerInFront && !calendarInFront && !standbyInFront
            TurnWithPhone(
                usual = state.screenOrientation.orientation,
                calendarState = calendarState,
                standbyState = standbyState,
                standby = standbyViewModel.store
            )
            // StandBy takes the whole screen. The bars are back before Home comes into view.
            val fullScreen by remember {
                derivedStateOf { standbyState.isOpen && standbyState.progress > 0.99f }
            }
            val barsVisible = !(isLauncherRoute && fullScreen)
            // The calendar syncs only while something of it, or its settings, can be seen.
            val calendarShown = calendarInFront || standbyInFront || currentRoute == Routes.SETTINGS_CALENDAR
            LifecycleResumeEffect(calendarShown) {
                calendarViewModel.sync.setShown(calendarShown)
                onPauseOrDispose { calendarViewModel.sync.setShown(false) }
            }
            val enableWallpaperOnCurrentScreen = when (currentRoute) {
                null, Routes.LAUNCH -> state.enableWallpaper
                Routes.HOME -> if (drawerInFront) {
                    state.enableWallpaperOnDrawer
                } else {
                    state.enableWallpaper
                }

                else -> false
            }

            ObserveNavigationEvents(
                navController = navController,
                drawerState = drawerState,
                pages = listOf(calendarState, standbyState),
                homePressedNotifier = viewModel.getHomePressedNotifier(),
                onHomePressed = homeViewModel::onHomePressed
            )

            AppTheme(
                themeMode = state.themeMode,
                statusBarVisible = state.statusBarVisible && barsVisible,
                navigationBarVisible = state.navigationBarVisible && barsVisible,
                useDynamicTheme = state.useDynamicTheme,
                blackTheme = state.blackTheme,
                setWallpaperToThemeColor = state.setWallpaperToThemeColor,
                enableWallpaper = enableWallpaperOnCurrentScreen || calendarInFront,
                isHomeScreen = isHomeScreen,
                lightTextOnWallpaper = state.lightTextOnWallpaper,
                customColors = state.customColors,
                darkSystemBarIcons = if (standbyInFront) {
                    false
                } else if (calendarInFront) {
                    parseHex(calendarViewModel.settings.look.textColor).let {
                        // Glance's own gray text is for a dark background; only near-black is not.
                        it != null && it.luminance() < 0.2f
                    }
                } else {
                    null
                },
                fontPreference = state.fontPreference
            ) {
                val surfaceColor = MaterialTheme.colorScheme.surface
                fun screenBackground(wallpaper: Boolean) = when {
                    !wallpaper -> surfaceColor
                    state.dimWallpaper -> Color.Black.copy(
                        alpha = state.dimWallpaperPercentage / 100f
                    )

                    else -> Color.Transparent
                }
                // The launcher screen cross-fades between the Home and drawer backgrounds itself.
                // Follow what is on screen rather than the back stack: navigate() moves the
                // current route a few frames before the NavHost swaps content, which would
                // otherwise show Home over the next screen's background.
                val launcherOnScreen = visibleEntries.any { it.destination.route == Routes.HOME }
                val backgroundColor = if (launcherOnScreen) {
                    Color.Transparent
                } else {
                    screenBackground(enableWallpaperOnCurrentScreen)
                }

                CompositionLocalProvider(
                    LocalScreenMargin provides state.screenMargin.dp,
                    LocalAppTextSize provides state.textSize
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(backgroundColor)
                            .drawBehind {
                                if (!launcherOnScreen && !enableWallpaperOnCurrentScreen) {
                                    state.themeMode.backdrop?.paint?.invoke(this)
                                }
                            }
                    ) {
                        AppNavGraph(
                            navController = navController,
                            homeViewModel = homeViewModel,
                            drawerState = drawerState,
                            calendarState = calendarState,
                            standbyState = standbyState,
                            standbyViewModel = standbyViewModel,
                            calendarViewModel = calendarViewModel,
                            enableWallpaper = state.enableWallpaper,
                            homeBackground = screenBackground(state.enableWallpaper),
                            drawerBackground = screenBackground(state.enableWallpaperOnDrawer),
                            statusBarVisible = state.statusBarVisible,
                            navigationBarVisible = state.navigationBarVisible,
                            onBackPressed = {
                                onBackPressedDispatcher.onBackPressed()
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        isStopped = true
    }

    override fun onResume() {
        super.onResume()
        isStopped = false
        // Private space access depends on Minimo being the default launcher, which can change
        // while it is in the background.
        appsManager.refreshPrivateSpace()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            // Called before onResume, so isStopped still tells where Home was pressed from.
            viewModel.onHomeButtonPressed(fromAnotherApp = isStopped)
        }
    }

    override fun onDestroy() {
        appsManager.unregisterCallback()
        super.onDestroy()
    }
}

private enum class Page { Home, Calendar, StandBy }

/**
 * The calendar and StandBy also have a layout for the phone on its side; the rest keep [usual].
 * StandBy opens upright and is turned only by its double tap, never by how the phone is held.
 */
@Composable
private fun ComponentActivity.TurnWithPhone(
    usual: Int,
    calendarState: LauncherDrawerState,
    standbyState: LauncherDrawerState,
    standby: StandByStore
) {
    val standbyWay by remember(standby) {
        combine(standby.landscape, standby.settings) { landscape, settings ->
            when {
                !landscape -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                settings.flipped -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                else -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        }
    }.collectAsState(initial = null)
    var turning by rememberSaveable { mutableStateOf<Int?>(null) }
    // After StandBy on its side the calendar is upright until Home was next shown: a phone that
    // lies flat or still stands on its side would otherwise keep it on its side.
    var stayUpright by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(calendarState, standbyState) {
        snapshotFlow {
            // Changes only once a page has come to rest: turning under the finger would end the swipe.
            val page = when {
                standbyState.progress >= 1f && standbyState.isOpen -> Page.StandBy
                standbyState.progress > 0f -> null
                calendarState.progress >= 1f && calendarState.isOpen -> Page.Calendar
                calendarState.progress <= 0f -> Page.Home
                else -> null
            }
            page to standbyWay
        }.collect { (page, way) ->
            if (page == null) return@collect
            if (page == Page.StandBy) {
                if (way == null) return@collect
                turning = way
                stayUpright = way != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                return@collect
            }
            standby.landscape.value = false
            if (page == Page.Calendar) {
                // Follows the phone's own auto-rotate switch.
                turning = if (stayUpright) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                else ActivityInfo.SCREEN_ORIENTATION_USER
            } else {
                turning = null
                stayUpright = false
            }
        }
    }
    LaunchedEffect(usual, turning) { requestedOrientation = turning ?: usual }
}

@Composable
private fun ObserveNavigationEvents(
    navController: NavHostController,
    drawerState: LauncherDrawerState,
    pages: List<LauncherDrawerState>,
    homePressedNotifier: HomePressedNotifier,
    onHomePressed: (fromAnotherApp: Boolean) -> Unit
) {
    LaunchedEffect(navController, drawerState, pages, homePressedNotifier) {
        homePressedNotifier.homePressedEvent.collect { fromAnotherApp ->
            onHomePressed(fromAnotherApp)
            // Also stops a swipe still in progress: mid-drag the drawer is not open yet, and the
            // touch that Home cancels would otherwise be released past its threshold and open it.
            val drawerShown = drawerState.isOpen || drawerState.isDragging
            val onHome = navController.currentDestination?.route == Routes.HOME
            if (!onHome) navController.popBackStack(Routes.HOME, inclusive = false)
            pages.filter { it.isOpen || it.isDragging }.forEach {
                if (onHome && !fromAnotherApp) it.close() else it.snapClosed()
            }
            if (drawerShown) {
                // Animate only a close the user is watching. From another screen or app, land on
                // Home directly, with the drawer already reset for its next open.
                if (onHome && !fromAnotherApp) drawerState.close() else drawerState.snapClosed()
            }
        }
    }
}
