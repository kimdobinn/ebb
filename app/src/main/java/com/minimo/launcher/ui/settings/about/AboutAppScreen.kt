package com.minimo.launcher.ui.settings.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.minimo.launcher.BuildConfig
import com.minimo.launcher.R
import com.minimo.launcher.utils.openGithubLink
import com.minimo.launcher.utils.openMinimoLink
import dev.ebb.ui.SettingsNote
import dev.ebb.ui.SettingsPage
import dev.ebb.ui.SettingsRow
import dev.ebb.ui.SettingsSection
import dev.ebb.ui.SettingsSpacing

@Composable
fun AboutAppScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current

    @Composable
    fun text(file: Int): String = remember(file) {
        context.resources.openRawResource(file).bufferedReader().use { it.readText() }
    }

    val inset = Modifier.padding(horizontal = SettingsSpacing, vertical = 8.dp)
    SettingsPage(stringResource(R.string.app_name), onBackClick) {
        SettingsNote("${stringResource(R.string.version)} ${BuildConfig.VERSION_NAME}", inset)
        SettingsNote(stringResource(R.string.about_app_description), inset)

        SettingsSection(stringResource(R.string.links))
        SettingsRow(
            stringResource(R.string.github), modifier = Modifier.clickable(onClick = context::openGithubLink)
        )
        SettingsRow(
            stringResource(R.string.based_on_minimo),
            modifier = Modifier.clickable(onClick = context::openMinimoLink)
        )

        // Both licences ask for their notice in every copy of the app.
        SettingsSection("Licences")
        SettingsNote(text(R.raw.licence), inset)
        SettingsNote(text(R.raw.font_licences), inset)
    }
}
