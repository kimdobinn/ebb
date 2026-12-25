package com.minimo.launcher.ui.intro

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimo.launcher.R
import com.minimo.launcher.ui.components.AppButton
import com.minimo.launcher.ui.components.ToggleAppItem
import com.minimo.launcher.ui.home.components.SearchItem
import com.minimo.launcher.ui.home.components.badgeRes
import com.minimo.launcher.utils.Constants.INTRO_MINIMUM_FAVOURITE_COUNT
import dev.ebb.ui.SettingsSpacing
import dev.ebb.ui.settingsTextSize

@Composable
internal fun IntroPage2(
    viewModel: IntroViewModel,
    onContinueClick: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            stringResource(id = R.string.favourite_apps),
            fontSize = settingsTextSize() * 1.7f,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = SettingsSpacing, vertical = 16.dp)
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
                    isChecked = appInfo.isFavourite,
                    badgeRes = appInfo.profileType.badgeRes,
                    onToggleClick = { viewModel.onToggleFavouriteAppClick(appInfo) }
                )
            }
        }
        AppButton(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SettingsSpacing),
            text = if (state.minimumFavouriteAdded) {
                stringResource(R.string.btn_continue)
            } else {
                stringResource(R.string.add_at_least_to_continue, INTRO_MINIMUM_FAVOURITE_COUNT)
            },
            onClick = onContinueClick,
            enabled = state.minimumFavouriteAdded
        )
    }
}
