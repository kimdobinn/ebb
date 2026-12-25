package com.minimo.launcher.ui.settings.customisation

import android.content.ActivityNotFoundException
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.minimo.launcher.R
import com.minimo.launcher.ui.settings.app_picker.AppPickerDialog
import com.minimo.launcher.ui.settings.customisation.components.EnableAccessibilityDialog
import com.minimo.launcher.ui.settings.customisation.components.EnableAppUsageDialog
import com.minimo.launcher.ui.settings.customisation.components.EnableNotificationsDialog
import com.minimo.launcher.ui.settings.customisation.components.FontDropdown
import com.minimo.launcher.ui.settings.customisation.components.IconPackDropdown
import com.minimo.launcher.ui.settings.customisation.components.SettingsDropdownRow
import com.minimo.launcher.ui.settings.customisation.components.SettingsItem
import com.minimo.launcher.ui.settings.customisation.components.ThemeDropdown
import com.minimo.launcher.ui.settings.customisation.components.TimeFormatDropdown
import com.minimo.launcher.ui.settings.customisation.components.ToggleItem
import com.minimo.launcher.ui.theme.Dimens
import com.minimo.launcher.ui.theme.ThemeMode
import com.minimo.launcher.utils.Constants
import com.minimo.launcher.utils.FastScrollerAlignment
import com.minimo.launcher.utils.StringUtils
import com.minimo.launcher.utils.hasLockScreenPermission
import com.minimo.launcher.utils.isAppUsagePermissionGranted
import com.minimo.launcher.utils.isNotificationPermissionGranted
import com.minimo.launcher.utils.openNotificationSettings
import com.minimo.launcher.utils.openUsageAccessSettings
import com.minimo.launcher.utils.removeLockScreenPermission
import com.minimo.launcher.utils.requestLockScreenPermission
import kotlin.math.roundToInt

/** Settings not offered here keep the defaults in [com.minimo.launcher.data.Prefs]. */
@Composable
fun CustomisationScreen(
    viewModel: CustomisationViewModel,
    onBackClick: () -> Unit,
    onWeatherSettingsClick: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()

    val fontPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.importFont(uri)
        }
    val openFontPicker: () -> Unit = {
        try {
            // Providers often report TTF files as generic binary data; validate after selection.
            fontPicker.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.font_picker_unavailable, Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(state.fontError) {
        state.fontError?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.clearFontError()
        }
    }

    var showEnableAccessibilityDialog by remember { mutableStateOf(false) }
    var hasLockScreenPermission by remember {
        mutableStateOf(context.hasLockScreenPermission())
    }
    var showEnableNotificationPermissionDialog by remember { mutableStateOf(false) }
    var showEnableAppUsagePermissionDialog by remember { mutableStateOf(false) }
    var showScreenTimeAppPicker by remember { mutableStateOf(false) }
    var showSwipeLeftAppPicker by remember { mutableStateOf(false) }
    var showSwipeRightAppPicker by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            hasLockScreenPermission = context.hasLockScreenPermission()
            // Picks up packs installed or removed while the user was away from this screen.
            viewModel.refreshIconPacks()

            if (!context.isNotificationPermissionGranted()) {
                viewModel.onNotificationPermissionNotGrantedOnStarted()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !context.isAppUsagePermissionGranted()) {
                viewModel.onAppUsagePermissionNotGrantedOnStarted()
            }
        }
    }

    Scaffold(
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .padding(horizontal = 4.dp)
                    .height(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.customisation),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 64.dp)
                )

                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = "Back",
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { paddingValues ->
        if (!state.initialLoaded) return@Scaffold

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            ThemeDropdown(
                selectedTheme = state.themeMode ?: ThemeMode.System,
                blackTheme = state.blackTheme,
                useDynamicTheme = false,
                onOptionSelected = viewModel::onThemeModeChanged
            )

            if (state.themeMode?.isCustom != true) {
                ToggleItem(
                    title = stringResource(R.string.black_theme),
                    subtitle = stringResource(R.string.applied_only_when_the_app_theme_is_in_dark_mode),
                    isChecked = state.blackTheme,
                    onToggleClick = viewModel::onToggleBlackTheme
                )
            }

            FontDropdown(
                selectedFont = state.fontPreference,
                onFontSelected = viewModel::onFontPreferenceChanged,
                customFonts = state.customFonts,
                importingFont = state.importingFont,
                onAddFont = { openFontPicker() },
                onDeleteFont = viewModel::deleteFont
            )

            TextSizeSlider(
                textSize = state.textSize,
                onTextSizeChanged = viewModel::onTextSizeChanged
            )

            ToggleItem(
                title = stringResource(R.string.wallpaper),
                isChecked = state.showWallpaper,
                onToggleClick = viewModel::onToggleWallpaper
            )

            Spacer(modifier = Modifier.height(4.dp))

            ToggleItem(
                title = stringResource(R.string.app_icons),
                isChecked = state.showAppIcons,
                onToggleClick = viewModel::onToggleAppIcons
            )

            if (state.showAppIcons) {
                IconPackDropdown(
                    selectedPackage = state.iconPack,
                    packs = state.iconPacks,
                    loading = state.loadingIconPacks,
                    onPackSelected = viewModel::onIconPackChanged
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            ToggleItem(
                title = stringResource(R.string.show_home_clock),
                isChecked = state.showHomeClock,
                onToggleClick = viewModel::onToggleShowHomeClock
            )

            if (state.showHomeClock) {
                TimeFormatDropdown(
                    selectedFormat = state.timeFormat,
                    onFormatSelected = viewModel::onHomeTimeFormatChanged
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            ToggleItem(
                title = stringResource(R.string.show_battery_level),
                isChecked = state.showBatteryLevel,
                onToggleClick = viewModel::onToggleShowBatteryLevel
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ToggleItem(
                    title = stringResource(R.string.show_screen_time),
                    subtitle = stringResource(R.string.show_screen_time_description),
                    isChecked = state.showScreenTimeWidget,
                    onToggleClick = {
                        if (state.showScreenTimeWidget) {
                            viewModel.onToggleShowScreenTimeWidget()
                        } else {
                            if (context.isAppUsagePermissionGranted()) {
                                viewModel.onToggleShowScreenTimeWidget()
                            } else {
                                showEnableAppUsagePermissionDialog = true
                            }
                        }
                    }
                )

                if (state.showScreenTimeWidget) {
                    Spacer(modifier = Modifier.height(12.dp))

                    val screenTimeDetailsName = stringResource(R.string.screen_time_details_option)
                    AppSelectionItem(
                        title = stringResource(R.string.screen_time_app),
                        selectedAppName = if (state.screenTimeOpensDetails) {
                            screenTimeDetailsName
                        } else {
                            state.screenTimeAppName
                        },
                        onDefaultClick = { viewModel.onScreenTimeAppChanged("") },
                        onChooseClick = { showScreenTimeAppPicker = true },
                        extraOption = screenTimeDetailsName,
                        onExtraOptionClick = viewModel::onScreenTimeDetailsSelected
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            ToggleItem(
                title = stringResource(R.string.show_weather),
                subtitle = stringResource(R.string.show_weather_description),
                isChecked = state.showWeatherWidget,
                onToggleClick = {
                    val turningOn = !state.showWeatherWidget
                    viewModel.onToggleShowWeatherWidget()
                    // Without a location there is no weather: open Weather settings to set one.
                    if (turningOn && !state.weatherHasLocation) onWeatherSettingsClick()
                }
            )

            if (state.showWeatherWidget) {
                Spacer(modifier = Modifier.height(12.dp))

                SettingsItem(
                    name = stringResource(R.string.weather_settings),
                    onClick = onWeatherSettingsClick
                )
            }

            ToggleItem(
                title = stringResource(R.string.notification_dots),
                subtitle = stringResource(R.string.display_a_notification_dot_on_the_home_screen_apps),
                isChecked = state.notificationDot,
                onToggleClick = {
                    if (state.notificationDot) {
                        viewModel.onToggleNotificationDot()
                    } else {
                        if (context.isNotificationPermissionGranted()) {
                            viewModel.onToggleNotificationDot()
                        } else {
                            showEnableNotificationPermissionDialog = true
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            ToggleItem(
                title = stringResource(R.string.double_tap_to_lock),
                subtitle = stringResource(R.string.on_home_screen_double_tap_on_empty_space_to_lock),
                // Show the effective state without erasing the saved user choice when the OS
                // temporarily reports the lock-screen permission as unavailable.
                isChecked = state.doubleTapToLock && hasLockScreenPermission,
                onToggleClick = {
                    // Recheck on each tap because the permission may have changed outside the app.
                    val permissionGranted = context.hasLockScreenPermission()
                    hasLockScreenPermission = permissionGranted

                    when {
                        // The feature is active, so this tap explicitly disables the preference.
                        // On Android 8, removeLockScreenPermission also revokes device admin.
                        state.doubleTapToLock && permissionGranted -> {
                            viewModel.onDoubleTapToLockChanged(false)
                            context.removeLockScreenPermission()
                        }

                        // Permission already exists; no system settings round trip is required.
                        permissionGranted -> {
                            viewModel.onDoubleTapToLockChanged(true)
                        }

                        // Android 9+ requires the user to enable Minimo's accessibility service.
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                            showEnableAccessibilityDialog = true
                        }

                        // Android 8 uses the legacy device-admin permission flow directly.
                        else -> {
                            viewModel.onDoubleTapToLockChanged(true)
                            context.requestLockScreenPermission()
                        }
                    }
                }
            )

            AppSelectionItem(
                title = stringResource(R.string.home_swipe_left_app),
                selectedAppName = state.swipeLeftAppName,
                defaultText = stringResource(R.string.none),
                onDefaultClick = { viewModel.onSwipeLeftAppChanged("") },
                onChooseClick = { showSwipeLeftAppPicker = true }
            )

            Spacer(modifier = Modifier.height(4.dp))

            AppSelectionItem(
                title = stringResource(R.string.home_swipe_right_app),
                selectedAppName = state.swipeRightAppName,
                defaultText = stringResource(R.string.none),
                onDefaultClick = { viewModel.onSwipeRightAppChanged("") },
                onChooseClick = { showSwipeRightAppPicker = true }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            ToggleItem(
                title = stringResource(R.string.fast_scroller),
                subtitle = stringResource(R.string.fast_scroller_description),
                isChecked = state.enableFastScroller,
                onToggleClick = viewModel::onToggleFastScroller
            )

            if (state.enableFastScroller) {
                Spacer(modifier = Modifier.height(8.dp))

                SettingsDropdownRow(
                    title = stringResource(R.string.fast_scroller_alignment),
                    selectedOption = state.fastScrollerAlignment,
                    options = FastScrollerAlignment.entries,
                    onOptionSelected = viewModel::onFastScrollerAlignmentChanged,
                    optionLabel = { StringUtils.fastScrollerAlignmentText(context, it) }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            ToggleItem(
                title = stringResource(R.string.show_keyboard),
                subtitle = stringResource(R.string.show_keyboard_when_the_drawer_is_opened),
                isChecked = state.autoOpenKeyboardAllApps,
                onToggleClick = viewModel::onToggleAutoOpenKeyboardAllApps
            )

            Spacer(modifier = Modifier.height(4.dp))

            ToggleItem(
                title = stringResource(R.string.auto_open_app),
                subtitle = stringResource(R.string.automatically_open_the_app_if_it_is_the_only_search_result),
                isChecked = state.autoOpenApp,
                onToggleClick = viewModel::onToggleAutoOpenApp
            )

            Spacer(modifier = Modifier.height(4.dp))

            ToggleItem(
                title = stringResource(R.string.show_hidden_apps),
                subtitle = stringResource(R.string.show_hidden_apps_in_the_search_result_of_the_app_drawer),
                isChecked = state.showHiddenAppsInSearch,
                onToggleClick = viewModel::onToggleShowHiddenAppsInSearch
            )

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (showEnableAccessibilityDialog) {
            EnableAccessibilityDialog(
                onConfirm = {
                    // Persist the user's intent before leaving the app. The switch only appears
                    // enabled after the lifecycle permission check observes the granted service.
                    viewModel.onDoubleTapToLockChanged(true)
                    context.requestLockScreenPermission()
                    showEnableAccessibilityDialog = false
                },
                onDismiss = {
                    showEnableAccessibilityDialog = false
                }
            )
        }

        if (showEnableNotificationPermissionDialog) {
            EnableNotificationsDialog(
                onConfirm = {
                    context.openNotificationSettings()
                    showEnableNotificationPermissionDialog = false
                    viewModel.onToggleNotificationDot()
                },
                onDismiss = {
                    showEnableNotificationPermissionDialog = false
                }
            )
        }

        if (showEnableAppUsagePermissionDialog) {
            EnableAppUsageDialog(
                onConfirm = {
                    context.openUsageAccessSettings()
                    showEnableAppUsagePermissionDialog = false
                },
                onDismiss = {
                    showEnableAppUsagePermissionDialog = false
                }
            )
        }

        if (showScreenTimeAppPicker) {
            AppPickerDialog(
                onDismissRequest = { showScreenTimeAppPicker = false },
                onAppSelected = { appInfo ->
                    viewModel.onScreenTimeAppChanged(appInfo.preferenceValue)
                    showScreenTimeAppPicker = false
                }
            )
        }

        if (showSwipeLeftAppPicker) {
            AppPickerDialog(
                onDismissRequest = { showSwipeLeftAppPicker = false },
                onAppSelected = { appInfo ->
                    viewModel.onSwipeLeftAppChanged(appInfo.preferenceValue)
                    showSwipeLeftAppPicker = false
                }
            )
        }

        if (showSwipeRightAppPicker) {
            AppPickerDialog(
                onDismissRequest = { showSwipeRightAppPicker = false },
                onAppSelected = { appInfo ->
                    viewModel.onSwipeRightAppChanged(appInfo.preferenceValue)
                    showSwipeRightAppPicker = false
                }
            )
        }
    }
}

@Composable
private fun TextSizeSlider(textSize: Float, onTextSizeChanged: (Int) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = Dimens.APP_HORIZONTAL_SPACING, vertical = 8.dp)
    ) {
        Row {
            Text(
                text = stringResource(R.string.text_size),
                fontSize = 20.sp,
                modifier = Modifier.weight(1f)
            )
            Text(text = textSize.roundToInt().toString(), fontSize = 20.sp)
        }
        Slider(
            value = textSize,
            onValueChange = { onTextSizeChanged(it.roundToInt()) },
            valueRange = Constants.HOME_TEXT_SIZE_RANGE,
            steps = 16
        )
        Text(
            text = stringResource(R.string.sample_app),
            fontSize = textSize.sp,
            lineHeight = textSize.sp
        )
    }
}

@Composable
fun AppSelectionItem(
    title: String,
    selectedAppName: String,
    defaultText: String = stringResource(R.string.default_app),
    onDefaultClick: () -> Unit,
    onChooseClick: () -> Unit,
    // A third choice after Choose, such as Minimo's own screen.
    extraOption: String? = null,
    onExtraOptionClick: () -> Unit = {}
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showMenu = true }
            .padding(
                horizontal = Dimens.APP_HORIZONTAL_SPACING,
                vertical = 16.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(0.65f),
            fontSize = 20.sp
        )
        Spacer(modifier = Modifier.width(16.dp))
        Box(
            modifier = Modifier.weight(0.35f),
            contentAlignment = Alignment.CenterEnd
        ) {
            Box {
                Text(
                    text = selectedAppName.ifEmpty { defaultText },
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(defaultText) },
                        onClick = {
                            showMenu = false
                            onDefaultClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.choose)) },
                        onClick = {
                            showMenu = false
                            onChooseClick()
                        }
                    )
                    if (extraOption != null) {
                        DropdownMenuItem(
                            text = { Text(extraOption) },
                            onClick = {
                                showMenu = false
                                onExtraOptionClick()
                            }
                        )
                    }
                }
            }
        }
    }
}
