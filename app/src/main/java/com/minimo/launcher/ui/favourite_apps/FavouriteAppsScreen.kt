package com.minimo.launcher.ui.favourite_apps

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimo.launcher.R
import com.minimo.launcher.ui.components.ToggleAppItem
import com.minimo.launcher.ui.home.components.SearchItem
import com.minimo.launcher.ui.home.components.badgeRes
import dev.ebb.ui.Pill
import dev.ebb.ui.SettingsFrame
import dev.ebb.ui.SettingsSpacing

@Composable
fun FavouriteAppsScreen(
    viewModel: FavouriteAppsViewModel,
    onBackClick: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsFrame(
        title = stringResource(R.string.favourite_apps),
        onBackClick = onBackClick,
        actions = {
            Pill(stringResource(R.string.favourites_only), state.showFavouritesOnly) {
                viewModel.onToggleShowFavouritesOnly()
            }
        }
    ) {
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
                    isChecked = appInfo.isFavourite,
                    badgeRes = appInfo.profileType.badgeRes,
                    onToggleClick = { viewModel.onToggleFavouriteAppClick(appInfo) }
                )
            }
        }
    }
}
