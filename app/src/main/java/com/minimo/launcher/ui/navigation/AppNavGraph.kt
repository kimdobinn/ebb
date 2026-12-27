package com.minimo.launcher.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.minimo.launcher.ui.favourite_apps.FavouriteAppsScreen
import com.minimo.launcher.ui.hidden_apps.HiddenAppsScreen
import com.minimo.launcher.ui.home.HomeViewModel
import com.minimo.launcher.ui.home.LauncherDrawerState
import com.minimo.launcher.ui.home.LauncherScreen
import com.minimo.launcher.ui.intro.IntroScreen
import com.minimo.launcher.ui.launch.LaunchScreen
import com.minimo.launcher.ui.screen_time.ScreenTimeScreen
import com.minimo.launcher.ui.settings.about.AboutAppScreen
import com.minimo.launcher.ui.theme.LocalScreenMargin
import dev.ebb.calendar.CalendarViewModel
import dev.ebb.calendar.ui.CalendarSettingsScreen
import dev.ebb.settings.AppListSettings
import dev.ebb.settings.AppearanceScreen
import dev.ebb.standby.StandBySettingsScreen
import dev.ebb.standby.StandByViewModel
import dev.ebb.settings.FontScreen
import dev.ebb.settings.LayoutScreen
import dev.ebb.settings.HomeScreenSettings
import dev.ebb.settings.SettingsScreen
import dev.ebb.settings.ThemeScreen

object Routes {
    const val LAUNCH = "LAUNCH"
    const val INTRO = "INTRO"
    const val HOME = "HOME"
    const val SETTINGS = "SETTINGS"
    const val SETTINGS_APPEARANCE = "SETTINGS_APPEARANCE"
    const val SETTINGS_THEME = "SETTINGS_THEME"
    const val SETTINGS_FONT = "SETTINGS_FONT"
    const val SETTINGS_HOME_LAYOUT = "SETTINGS_HOME_LAYOUT"
    const val SETTINGS_HOME_SCREEN = "SETTINGS_HOME_SCREEN"
    const val SETTINGS_APP_LIST = "SETTINGS_APP_LIST"
    const val SETTINGS_CALENDAR = "SETTINGS_CALENDAR"
    const val SETTINGS_STANDBY = "SETTINGS_STANDBY"
    const val HIDDEN_APPS = "HIDDEN_APPS"
    const val FAVOURITE_APPS = "FAVOURITE_APPS"
    const val ABOUT_APP = "ABOUT_APP"
    const val SCREEN_TIME = "SCREEN_TIME"
}

@Composable
fun AppNavGraph(
    navController: NavHostController,
    homeViewModel: HomeViewModel,
    drawerState: LauncherDrawerState,
    calendarState: LauncherDrawerState,
    standbyState: LauncherDrawerState,
    standbyViewModel: StandByViewModel,
    calendarViewModel: CalendarViewModel,
    enableWallpaper: Boolean,
    homeBackground: Color,
    drawerBackground: Color,
    statusBarVisible: Boolean,
    navigationBarVisible: Boolean,
    onBackPressed: () -> Unit
) {
    val openCalendarSettings = {
        navController.navigate(Routes.SETTINGS_CALENDAR) { launchSingleTop = true }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.LAUNCH,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        // Pop transitions default to the ones above, but Navigation 2.10 defaults predictive
        // Back to scaleOut; match toolbar Back instead.
        predictivePopEnterTransition = { EnterTransition.None },
        predictivePopExitTransition = { ExitTransition.None }
    ) {
        screen(route = Routes.LAUNCH) {
            LaunchScreen(
                viewModel = hiltViewModel(it),
                onNavigateToRoute = { route ->
                    navController.navigate(route) {
                        popUpTo(0) {
                            inclusive = true
                        }
                    }
                },
            )
        }
        screen(route = Routes.INTRO) {
            IntroScreen(
                viewModel = hiltViewModel(it),
                onIntroCompleted = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(0) {
                            inclusive = true
                        }
                    }
                }
            )
        }
        composable(route = Routes.HOME) {
            LauncherScreen(
                drawerState = drawerState,
                calendarState = calendarState,
                standbyState = standbyState,
                standbyViewModel = standbyViewModel,
                calendarViewModel = calendarViewModel,
                viewModel = homeViewModel,
                enableWallpaper = enableWallpaper,
                statusBarVisible = statusBarVisible,
                navigationBarVisible = navigationBarVisible,
                homeBackground = homeBackground,
                drawerBackground = drawerBackground,
                onSettingsClick = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
                onCalendarSettingsClick = openCalendarSettings,
                onStandBySettingsClick = {
                    navController.navigate(Routes.SETTINGS_STANDBY) { launchSingleTop = true }
                },
                onScreenTimeDetailsClick = {
                    navController.navigate(Routes.SCREEN_TIME) {
                        launchSingleTop = true
                    }
                }
            )
        }
        screen(route = Routes.SCREEN_TIME) {
            ScreenTimeScreen(
                viewModel = hiltViewModel(it),
                onBackClick = onBackPressed
            )
        }
        screen(route = Routes.SETTINGS) {
            val homeState by homeViewModel.state.collectAsStateWithLifecycle()
            SettingsScreen(
                onBackClick = onBackPressed,
                onHiddenAppsClick = {
                    navController.navigate(Routes.HIDDEN_APPS)
                },
                // Only needed while "Hide private space when locked" keeps the drawer row out of
                // sight, which is only while it is locked. Unlocked, the drawer row shows anyway.
                showPrivateSpace = homeState.privateSpace.isAvailable &&
                        homeState.privateSpace.isEntryHidden &&
                        homeState.privateSpace.isLocked,
                onPrivateSpaceClick = {
                    homeViewModel.openPrivateSpace()
                    // Return to the drawer Settings was opened from, as Back would, so it does not
                    // play its opening animation again. From Home, open the drawer.
                    val openedFromDrawer = drawerState.isOpen
                    navController.popBackStack(Routes.HOME, inclusive = false)
                    if (openedFromDrawer) drawerState.snapOpen() else drawerState.open()
                },
                onAppearanceClick = { navController.navigate(Routes.SETTINGS_APPEARANCE) },
                onHomeScreenClick = { navController.navigate(Routes.SETTINGS_HOME_SCREEN) },
                onAppListClick = { navController.navigate(Routes.SETTINGS_APP_LIST) },
                onCalendarClick = openCalendarSettings,
                onStandByClick = { navController.navigate(Routes.SETTINGS_STANDBY) },
                onFavouriteAppsClick = {
                    navController.navigate(Routes.FAVOURITE_APPS)
                },
                onAboutAppClick = {
                    navController.navigate(Routes.ABOUT_APP)
                }
            )
        }
        screen(route = Routes.ABOUT_APP) {
            AboutAppScreen(
                onBackClick = onBackPressed
            )
        }
        screen(route = Routes.HIDDEN_APPS) {
            HiddenAppsScreen(
                viewModel = hiltViewModel(it),
                onBackClick = onBackPressed
            )
        }
        screen(route = Routes.SETTINGS_APPEARANCE) {
            AppearanceScreen(
                viewModel = hiltViewModel(it),
                onBackClick = onBackPressed,
                onThemeClick = { navController.navigate(Routes.SETTINGS_THEME) },
                onFontClick = { navController.navigate(Routes.SETTINGS_FONT) },
                onLayoutClick = { navController.navigate(Routes.SETTINGS_HOME_LAYOUT) }
            )
        }
        screen(route = Routes.SETTINGS_STANDBY) {
            StandBySettingsScreen(
                standbyViewModel.store, standbyViewModel.calendar, onBackClick = onBackPressed
            )
        }
        screen(route = Routes.SETTINGS_HOME_LAYOUT) {
            LayoutScreen(viewModel = hiltViewModel(it), onBackClick = onBackPressed)
        }
        screen(route = Routes.SETTINGS_THEME) {
            ThemeScreen(viewModel = hiltViewModel(it), onBackClick = onBackPressed)
        }
        screen(route = Routes.SETTINGS_FONT) {
            FontScreen(viewModel = hiltViewModel(it), onBackClick = onBackPressed)
        }
        screen(route = Routes.SETTINGS_HOME_SCREEN) {
            HomeScreenSettings(viewModel = hiltViewModel(it), onBackClick = onBackPressed)
        }
        screen(route = Routes.SETTINGS_APP_LIST) {
            AppListSettings(viewModel = hiltViewModel(it), onBackClick = onBackPressed)
        }
        screen(route = Routes.SETTINGS_CALENDAR) {
            CalendarSettingsScreen(
                viewModel = calendarViewModel,
                onBackClick = onBackPressed
            )
        }
        screen(route = Routes.FAVOURITE_APPS) {
            FavouriteAppsScreen(
                viewModel = hiltViewModel(it),
                onBackClick = onBackPressed,
            )
        }
    }
}

/** A screen with the user's margin around it. Home, the drawer and the calendar add it themselves. */
private fun NavGraphBuilder.screen(
    route: String,
    content: @Composable (NavBackStackEntry) -> Unit
) = composable(route) { entry ->
    Box(Modifier.padding(LocalScreenMargin.current)) { content(entry) }
}
