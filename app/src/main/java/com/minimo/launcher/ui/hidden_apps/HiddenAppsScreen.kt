package com.minimo.launcher.ui.hidden_apps

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimo.launcher.R
import com.minimo.launcher.ui.components.ToggleAppItem
import com.minimo.launcher.ui.home.components.SearchItem
import com.minimo.launcher.ui.home.components.badgeRes
import com.minimo.launcher.utils.launchApp
import com.minimo.launcher.utils.startShortcut
import dev.ebb.ui.Pill
import dev.ebb.ui.SettingsFrame
import dev.ebb.ui.SettingsNote
import dev.ebb.ui.SettingsSpacing

@Composable
fun HiddenAppsScreen(
    viewModel: HiddenAppsViewModel,
    onBackClick: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    SettingsFrame(
        title = stringResource(R.string.hidden_apps),
        onBackClick = onBackClick,
        actions = {
            Pill(stringResource(R.string.hidden_only), state.showHiddenOnly) {
                viewModel.onToggleShowHiddenOnly()
            }
        }
    ) {
        SettingsNote(
            stringResource(R.string.hidden_apps_long_press_hint),
            Modifier.padding(start = SettingsSpacing, end = SettingsSpacing, bottom = 16.dp)
        )
        if (state.searchPreferencesLoaded) {
            SearchItem(
                modifier = Modifier.fillMaxWidth(),
                searchState = viewModel.searchState,
                startPadding = SettingsSpacing,
                endPadding = SettingsSpacing,
                searchBarBorderPercent = state.searchBarBorderPercent,
                searchBarBackground = state.searchBarBackground
            )
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 20.dp)
        ) {
            items(items = state.filteredAllApps, key = { it.id }) { appInfo ->
                ToggleAppItem(
                    modifier = Modifier.animateItem(),
                    appName = appInfo.name,
                    isChecked = appInfo.isHidden,
                    badgeRes = appInfo.profileType.badgeRes,
                    onToggleClick = { viewModel.onToggleHiddenAppClick(appInfo) },
                    onLongClick = {
                        if (appInfo.isShortcut) {
                            context.startShortcut(
                                appInfo.packageName,
                                appInfo.targetId,
                                appInfo.userHandle
                            )
                        } else {
                            val launched = context.launchApp(
                                appInfo.packageName,
                                appInfo.targetId,
                                appInfo.userHandle
                            )
                            if (!launched) viewModel.onAppLaunchFailed(appInfo)
                        }
                    }
                )
            }
        }
    }
}
