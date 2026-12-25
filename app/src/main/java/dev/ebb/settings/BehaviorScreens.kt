package dev.ebb.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimo.launcher.R
import com.minimo.launcher.ui.entities.AppInfo
import com.minimo.launcher.ui.settings.app_picker.AppPickerDialog
import com.minimo.launcher.ui.settings.customisation.CustomisationViewModel
import com.minimo.launcher.ui.settings.customisation.components.EnableAppUsageDialog
import com.minimo.launcher.ui.settings.customisation.components.EnableNotificationsDialog
import com.minimo.launcher.utils.FastScrollerAlignment
import com.minimo.launcher.utils.HomeTimeFormat
import com.minimo.launcher.utils.StringUtils
import com.minimo.launcher.utils.isAppUsagePermissionGranted
import com.minimo.launcher.utils.isNotificationPermissionGranted
import com.minimo.launcher.utils.openHomeSettings
import com.minimo.launcher.utils.openNotificationSettings
import com.minimo.launcher.utils.openUsageAccessSettings
import dev.ebb.ui.Pill
import dev.ebb.ui.SettingsChoice
import dev.ebb.ui.SettingsOptions
import dev.ebb.ui.SettingsPage
import dev.ebb.ui.SettingsRow
import dev.ebb.ui.SettingsSection
import dev.ebb.ui.SettingsToggle
import java.time.LocalTime

/** The first page: a plain list of the others. */
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onAppearanceClick: () -> Unit,
    onHomeScreenClick: () -> Unit,
    onAppListClick: () -> Unit,
    onCalendarClick: () -> Unit,
    onFavouriteAppsClick: () -> Unit,
    onHiddenAppsClick: () -> Unit,
    // Only while a locked private space is hidden from the drawer, the one time it has no other way in.
    showPrivateSpace: Boolean,
    onPrivateSpaceClick: () -> Unit,
    onAboutAppClick: () -> Unit
) {
    val context = LocalContext.current

    @Composable
    fun link(title: String, onClick: () -> Unit) =
        SettingsRow(title, modifier = Modifier.clickable(onClick = onClick))

    SettingsPage(stringResource(R.string.settings), onBackClick) {
        link("Appearance", onAppearanceClick)
        link("Home Screen", onHomeScreenClick)
        link("App List & Search", onAppListClick)
        link(stringResource(R.string.calendar), onCalendarClick)
        SettingsSection("Apps")
        link(stringResource(R.string.favourite_apps), onFavouriteAppsClick)
        link(stringResource(R.string.hidden_apps), onHiddenAppsClick)
        if (showPrivateSpace) link(stringResource(R.string.private_space), onPrivateSpaceClick)
        SettingsSection("ebb")
        link(stringResource(R.string.set_default_launcher), context::openHomeSettings)
        link(stringResource(R.string.about_app), onAboutAppClick)
    }
}

/** What Home shows, and its swipe. */
@Composable
fun HomeScreenSettings(viewModel: CustomisationViewModel, onBackClick: () -> Unit) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var askForNotifications by remember { mutableStateOf(false) }
    var askForUsage by remember { mutableStateOf(false) }
    // What an app is being picked for.
    var picking by remember { mutableStateOf<((AppInfo) -> Unit)?>(null) }

    LifecycleStartEffect(viewModel) {
        if (!context.isNotificationPermissionGranted()) {
            viewModel.onNotificationPermissionNotGrantedOnStarted()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !context.isAppUsagePermissionGranted()) {
            viewModel.onAppUsagePermissionNotGrantedOnStarted()
        }
        onStopOrDispose { }
    }

    SettingsPage("Home Screen", onBackClick) {
        if (!state.initialLoaded) return@SettingsPage
        SettingsSection("Widgets")
        SettingsToggle(
            stringResource(R.string.show_home_clock), state.showHomeClock,
            onToggle = viewModel::onToggleShowHomeClock
        )
        if (state.showHomeClock) TimeFormat(state.timeFormat, viewModel::onHomeTimeFormatChanged)
        SettingsToggle(
            stringResource(R.string.show_stopwatch), state.showStopwatch,
            onToggle = viewModel::onToggleStopwatch
        )
        SettingsToggle(
            stringResource(R.string.show_battery_level), state.showBatteryLevel,
            onToggle = viewModel::onToggleShowBatteryLevel
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            SettingsToggle(stringResource(R.string.show_screen_time), state.showScreenTimeWidget) {
                if (state.showScreenTimeWidget || context.isAppUsagePermissionGranted()) {
                    viewModel.onToggleShowScreenTimeWidget()
                } else {
                    askForUsage = true
                }
            }
            if (state.showScreenTimeWidget) {
                val details = stringResource(R.string.screen_time_details_option)
                AppChoice(
                    title = stringResource(R.string.screen_time_app),
                    app = if (state.screenTimeOpensDetails) "" else state.screenTimeAppName,
                    options = listOf(
                        AppOption(
                            stringResource(R.string.default_app),
                            !state.screenTimeOpensDetails && state.screenTimeAppName.isEmpty()
                        ) { viewModel.onScreenTimeAppChanged("") },
                        AppOption(details, state.screenTimeOpensDetails, viewModel::onScreenTimeDetailsSelected)
                    ),
                    onPickApp = { picking = { viewModel.onScreenTimeAppChanged(it.preferenceValue) } }
                )
            }
        }

        SettingsSection("Apps")
        SettingsToggle(
            stringResource(R.string.notification_dots), state.notificationDot,
            subtitle = stringResource(R.string.display_a_notification_dot_on_the_home_screen_apps)
        ) {
            if (state.notificationDot || context.isNotificationPermissionGranted()) {
                viewModel.onToggleNotificationDot()
            } else {
                askForNotifications = true
            }
        }
        AppChoice(
            title = "Swipe Left App",
            subtitle = "Opens when you swipe left where there is no app",
            app = state.swipeLeftAppName,
            options = listOf(
                AppOption(stringResource(R.string.none), state.swipeLeftAppName.isEmpty()) {
                    viewModel.onSwipeLeftAppChanged("")
                }
            ),
            onPickApp = { picking = { viewModel.onSwipeLeftAppChanged(it.preferenceValue) } }
        )
    }

    if (askForNotifications) {
        EnableNotificationsDialog(
            onConfirm = {
                context.openNotificationSettings()
                askForNotifications = false
                viewModel.onToggleNotificationDot()
            },
            onDismiss = { askForNotifications = false }
        )
    }
    if (askForUsage) {
        EnableAppUsageDialog(
            onConfirm = {
                context.openUsageAccessSettings()
                askForUsage = false
            },
            onDismiss = { askForUsage = false }
        )
    }
    picking?.let { onPicked ->
        AppPickerDialog(
            onDismissRequest = { picking = null },
            onAppSelected = {
                onPicked(it)
                picking = null
            }
        )
    }
}

private class AppOption(val label: String, val selected: Boolean, val onSelect: () -> Unit)

/** One of a few fixed [options], or any app; [app] is the chosen app's name, or empty. */
@Composable
private fun AppChoice(
    title: String,
    app: String,
    options: List<AppOption>,
    subtitle: String? = null,
    onPickApp: () -> Unit
) {
    SettingsOptions(
        title = title,
        subtitle = subtitle,
        value = app.ifEmpty { options.firstOrNull { it.selected }?.label.orEmpty() }
    ) { close ->
        options.forEach { option ->
            Pill(option.label, option.selected) { option.onSelect(); close() }
        }
        Pill(app.ifEmpty { "Choose an app…" }, selected = app.isNotEmpty()) { onPickApp(); close() }
    }
}

@Composable
private fun TimeFormat(selected: HomeTimeFormat, onSelect: (HomeTimeFormat) -> Unit) {
    // Each option is a time written that way.
    val locale = LocalConfiguration.current.locales[0]
    val labels = remember(locale) {
        HomeTimeFormat.entries.associateWith {
            LocalTime.of(14, 30).format(it.createFormatter(locale))
        }
    }
    SettingsChoice(
        title = stringResource(R.string.time_format),
        selected = selected,
        options = HomeTimeFormat.entries,
        label = labels::getValue,
        onSelect = onSelect
    )
}

/** The list of all apps, and both kinds of search. */
@Composable
fun AppListSettings(viewModel: CustomisationViewModel, onBackClick: () -> Unit) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsPage("App List & Search", onBackClick) {
        if (!state.initialLoaded) return@SettingsPage
        SettingsToggle(
            stringResource(R.string.show_keyboard), state.autoOpenKeyboardAllApps,
            subtitle = "Open the keyboard with the app list",
            onToggle = viewModel::onToggleAutoOpenKeyboardAllApps
        )
        SettingsToggle(
            stringResource(R.string.auto_open_app), state.autoOpenApp,
            subtitle = "Open the app at once when it is the only result",
            onToggle = viewModel::onToggleAutoOpenApp
        )
        SettingsToggle(
            stringResource(R.string.show_hidden_apps), state.showHiddenAppsInSearch,
            subtitle = "Find hidden apps when searching",
            onToggle = viewModel::onToggleShowHiddenAppsInSearch
        )
        SettingsToggle(
            stringResource(R.string.fast_scroller), state.enableFastScroller,
            subtitle = "Letters beside the app list to jump with",
            onToggle = viewModel::onToggleFastScroller
        )
        if (state.enableFastScroller) {
            SettingsChoice(
                title = stringResource(R.string.fast_scroller_alignment),
                selected = state.fastScrollerAlignment,
                options = FastScrollerAlignment.entries,
                label = { StringUtils.fastScrollerAlignmentText(context, it) },
                onSelect = viewModel::onFastScrollerAlignmentChanged
            )
        }
    }
}
