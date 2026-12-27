package com.minimo.launcher.ui.settings.customisation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minimo.launcher.R
import com.minimo.launcher.data.AppInfoDao
import com.minimo.launcher.data.CustomFont
import com.minimo.launcher.data.CustomFonts
import com.minimo.launcher.data.FontImportException
import com.minimo.launcher.data.HomePreferences
import com.minimo.launcher.data.Pref
import com.minimo.launcher.data.PreferenceHelper
import com.minimo.launcher.data.Prefs
import com.minimo.launcher.ui.entities.toAppPreferenceTarget
import com.minimo.launcher.ui.theme.AvailableFonts
import com.minimo.launcher.ui.theme.CustomColors
import com.minimo.launcher.ui.theme.ThemeMode
import com.minimo.launcher.utils.Constants
import com.minimo.launcher.utils.FastScrollerAlignment
import com.minimo.launcher.utils.HomeTimeFormat
import com.minimo.launcher.utils.IconPackRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import dev.ebb.home.HomeLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@HiltViewModel
class CustomisationViewModel @Inject constructor(
    private val preferenceHelper: PreferenceHelper,
    private val appInfoDao: AppInfoDao,
    private val iconPackRepository: IconPackRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {
    private val _state = MutableStateFlow(
        iconPackRepository.lastInstalledPacks.let { packs ->
            CustomisationState(iconPacks = packs.orEmpty(), loadingIconPacks = packs == null)
        }
    )
    val state: StateFlow<CustomisationState> = _state

    private var iconPacksJob: Job? = null
    private var resolvedTargets: Set<String>? = null
    private var resolvedAppNames: Map<String, String> = emptyMap()

    init {
        viewModelScope.launch {
            val fonts = withContext(Dispatchers.IO) { CustomFonts.list(context) }
            _state.update { it.copy(customFonts = fonts) }
            preferenceHelper.getCustomisationPreferencesFlow().collect { prefs ->
                val main = prefs.main
                val home = prefs.home
                val appNames = resolveAppNames(home)
                _state.update { state ->
                    state.copy(
                        initialLoaded = true,
                        themeMode = main.themeMode,
                        blackTheme = main.blackTheme,
                        fontPreference = main.fontPreference,
                        textSize = home.homeTextSize.toFloat(),
                        clockSize = home.homeTimeTextSize ?: Constants.DEFAULT_HOME_TIME_TEXT_SIZE,
                        customColors = main.customColors,
                        screenMargin = main.screenMargin,
                        showWallpaper = main.enableWallpaper,
                        showAppIcons = home.showAppIconInHome,
                        iconPack = home.iconPack,
                        homeLayout = home.homeLayout,
                        showHomeClock = home.showHomeClock,
                        timeFormat = home.timeFormat,
                        showBatteryLevel = home.showBatteryLevel,
                        showScreenTimeWidget = home.showScreenTimeWidget,
                        showStopwatch = home.showStopwatch,
                        screenTimeAppName = appNames[home.screenTimeAppPreference].orEmpty(),
                        screenTimeOpensDetails =
                            home.screenTimeAppPreference == Constants.SCREEN_TIME_DETAILS_TARGET,
                        notificationDot = prefs.notificationDot,
                        enableFastScroller = home.enableFastScroller,
                        fastScrollerAlignment = home.fastScrollerAlignment,
                        autoOpenKeyboardAllApps = home.autoOpenKeyboardAllApps,
                        autoOpenApp = home.autoOpenApp,
                        showHiddenAppsInSearch = home.showHiddenAppsInSearch
                    )
                }
            }
        }
    }

    /**
     * Names of the apps the app-target settings point at, keyed by target, for targets whose app
     * still exists. Looked up only when a target changes, not on every settings write. Targets
     * whose app is gone are cleared in one write.
     */
    private suspend fun resolveAppNames(home: HomePreferences): Map<String, String> {
        val targets = listOf(
            home.screenTimeAppPreference
        ).filterTo(mutableSetOf()) {
            it.isNotBlank() && it != Constants.SCREEN_TIME_DETAILS_TARGET
        }
        if (targets != resolvedTargets) {
            val names = targets.associateWith { getAppNameFromPref(it) }
            resolvedTargets = targets
            resolvedAppNames = names.filterValues { it.isNotEmpty() }
            preferenceHelper.clearAppTargets(targets - resolvedAppNames.keys)
        }
        return resolvedAppNames
    }

    private fun <T> save(pref: Pref<T, *>, value: T) {
        viewModelScope.launch { preferenceHelper.set(pref, value) }
    }

    private fun <T> saveBoth(home: Pref<T, *>, drawer: Pref<T, *>, value: T) {
        viewModelScope.launch {
            preferenceHelper.set(home, value)
            preferenceHelper.set(drawer, value)
        }
    }

    private suspend fun getAppNameFromPref(pref: String): String {
        if (pref.isBlank()) return ""
        val target = pref.toAppPreferenceTarget() ?: return ""
        val entity = appInfoDao.getApp(
            target.itemType,
            target.targetId,
            target.packageName,
            target.userHandle
        )
        if (entity != null) {
            return entity.alternateAppName.ifEmpty { entity.appName }
        }
        return ""
    }

    // Over the wallpaper a new theme would be seen in Settings only.
    private fun <T> saveTheme(pref: Pref<T, *>, value: T) {
        viewModelScope.launch { preferenceHelper.setAndShowTheme(pref, value) }
    }

    fun onThemeModeChanged(mode: ThemeMode) = saveTheme(Prefs.themeMode, mode)
    fun onCustomColorsChanged(colors: CustomColors) = saveTheme(Prefs.customColors, colors)
    fun onClockSizeChanged(size: Int) = save(Prefs.homeTimeTextSize, size)
    fun onScreenMarginChanged(margin: Int) = save(Prefs.screenMargin, margin)
    fun onToggleStopwatch() = save(Prefs.showStopwatch, !_state.value.showStopwatch)
    fun onFontPreferenceChanged(font: String) = save(Prefs.fontPreference, font)

    fun refreshIconPacks() {
        // A refresh that is still running lists the same packs, and two could finish out of order.
        if (iconPacksJob?.isActive == true) return
        iconPacksJob = viewModelScope.launch {
            try {
                val packs = iconPackRepository.installedPacks()
                // Checked inside the preference edit, so it works before the saved pack has loaded.
                val installed = packs.mapTo(HashSet()) { it.packageName }
                preferenceHelper.clearIconPackIfUnavailable(installed)
                _state.update { it.copy(iconPacks = packs) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Unable to list icon packs")
            } finally {
                _state.update { it.copy(loadingIconPacks = false) }
            }
        }
    }

    fun onIconPackChanged(packageName: String) = save(Prefs.iconPack, packageName)

    fun importFont(uri: Uri) {
        if (_state.value.importingFont) return
        _state.update { it.copy(importingFont = true, fontError = null) }
        viewModelScope.launch {
            try {
                // Keep imported names distinct from the other entries in the font list.
                val reservedNames = AvailableFonts + listOf(
                    context.getString(R.string.system),
                    context.getString(R.string.use_app_font)
                )
                val font = withContext(Dispatchers.IO) {
                    CustomFonts.importFont(context, uri, reservedNames)
                }
                val fonts = withContext(Dispatchers.IO) { CustomFonts.list(context) }
                _state.update { it.copy(customFonts = fonts) }
                // Awaited here, so a failed write shows the import error.
                preferenceHelper.set(Prefs.fontPreference, font.value)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        fontError = (error as? FontImportException)?.messageRes
                            ?: R.string.font_import_failed
                    )
                }
            } finally {
                _state.update { it.copy(importingFont = false) }
            }
        }
    }

    fun deleteFont(font: CustomFont) {
        if (_state.value.importingFont) return
        viewModelScope.launch {
            try {
                // Switch settings away from the font before its file disappears.
                preferenceHelper.clearFontPreferences(font.value)
                val fonts = withContext(Dispatchers.IO) {
                    CustomFonts.delete(context, font.value)
                    CustomFonts.list(context)
                }
                _state.update { it.copy(customFonts = fonts) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(fontError = R.string.font_delete_failed) }
            }
        }
    }

    fun clearFontError() {
        _state.update { it.copy(fontError = null) }
    }

    fun onTextSizeChanged(size: Int) = saveBoth(Prefs.homeTextSize, Prefs.drawerTextSize, size)
    fun onToggleWallpaper() = saveBoth(
        Prefs.enableWallpaper, Prefs.enableWallpaperOnDrawer, !_state.value.showWallpaper
    )

    fun onToggleAppIcons() = saveBoth(
        Prefs.showAppIconInHome, Prefs.showAppIconInDrawer, !_state.value.showAppIcons
    )

    fun onHomeLayoutChanged(layout: HomeLayout) {
        save(Prefs.homeLayout, layout)
        // It is all about the clock.
        if (layout == HomeLayout.Stacked) save(Prefs.showHomeClock, true)
    }

    fun onToggleBlackTheme() = saveTheme(Prefs.blackTheme, !_state.value.blackTheme)
    fun onToggleShowHomeClock() = save(Prefs.showHomeClock, !_state.value.showHomeClock)
    fun onHomeTimeFormatChanged(format: HomeTimeFormat) = save(Prefs.timeFormat, format)
    fun onToggleShowBatteryLevel() = save(Prefs.showBatteryLevel, !_state.value.showBatteryLevel)
    fun onToggleShowScreenTimeWidget() =
        save(Prefs.showScreenTimeWidget, !_state.value.showScreenTimeWidget)

    fun onAppUsagePermissionNotGrantedOnStarted() = save(Prefs.showScreenTimeWidget, false)
    fun onScreenTimeAppChanged(appData: String) = save(Prefs.screenTimeApp, appData)
    fun onScreenTimeDetailsSelected() =
        save(Prefs.screenTimeApp, Constants.SCREEN_TIME_DETAILS_TARGET)

    fun onToggleNotificationDot() = save(Prefs.notificationDot, !_state.value.notificationDot)
    fun onNotificationPermissionNotGrantedOnStarted() = save(Prefs.notificationDot, false)
    fun onToggleFastScroller() = save(Prefs.enableFastScroller, !_state.value.enableFastScroller)
    fun onFastScrollerAlignmentChanged(alignment: FastScrollerAlignment) =
        save(Prefs.fastScrollerAlignment, alignment)

    fun onToggleAutoOpenKeyboardAllApps() =
        save(Prefs.autoOpenKeyboardAllApps, !_state.value.autoOpenKeyboardAllApps)

    fun onToggleAutoOpenApp() = save(Prefs.autoOpenApp, !_state.value.autoOpenApp)
    fun onToggleShowHiddenAppsInSearch() =
        save(Prefs.showHiddenAppsInSearch, !_state.value.showHiddenAppsInSearch)
}
