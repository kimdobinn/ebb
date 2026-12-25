package dev.ebb.calendar.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimo.launcher.R
import com.minimo.launcher.data.CustomFonts
import com.minimo.launcher.ui.settings.customisation.components.SettingsDropdownRow
import com.minimo.launcher.ui.settings.customisation.components.ToggleItem
import com.minimo.launcher.ui.theme.AvailableFonts
import com.minimo.launcher.ui.theme.Dimens
import dev.ebb.calendar.CalendarSettings
import dev.ebb.calendar.CalendarSync
import dev.ebb.calendar.CalendarViewModel
import dev.ebb.calendar.ColumnMode
import dev.ebb.calendar.DisplayMode
import dev.ebb.calendar.WeekNumberMode
import dev.ebb.calendar.parseHex
import dev.ebb.calendar.text
import dev.ebb.calendar.toHex
import dev.ebb.ui.ColorRow
import dev.ebb.ui.SliderRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarSettingsScreen(viewModel: CalendarViewModel, onBackClick: () -> Unit) {
    val settings = viewModel.settings
    val sync = viewModel.sync
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Calendar") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { paddingValues ->
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Account(sync)
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Look(settings)
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Layout(settings)
        }
    }

    AccountQuestion(sync)
}

/** Asked when the account is not the one this phone's calendar was last synced with. */
@Composable
internal fun AccountQuestion(sync: CalendarSync) {
    if (!sync.askAboutAccount) return
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Sync with ${sync.email ?: "this account"}?") },
        text = {
            Text(
                "This phone's calendar was last synced with a different account. Merge puts " +
                        "both calendars together in this account. Replace uses only the " +
                        "account's calendar, and removes the one on this phone."
            )
        },
        confirmButton = {
            Row {
                TextButton(onClick = sync::signOut) { Text("Cancel") }
                TextButton(onClick = { sync.useAccount(merge = false) }) { Text("Replace") }
                TextButton(onClick = { sync.useAccount(merge = true) }) { Text("Merge") }
            }
        }
    )
}

@Composable
private fun Account(sync: CalendarSync) {
    val context = LocalContext.current
    val email = sync.email
    Column(Modifier.padding(horizontal = Dimens.APP_HORIZONTAL_SPACING, vertical = 8.dp)) {
        Text("Glance", fontSize = 20.sp)
        Text(
            when {
                email != null -> email
                CalendarSync.isConfigured ->
                    "Sign in with the Google account Glance uses. Both then show one calendar, always."

                else -> ""
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            sync.signInError ?: sync.status.text,
            color = if (sync.signInError != null || sync.status is CalendarSync.Status.Failed) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        if (!CalendarSync.isConfigured) return@Column
        if (email == null) {
            OutlinedButton(enabled = !sync.isSigningIn, onClick = { sync.signIn(context) }) {
                Text(if (sync.isSigningIn) "Signing in…" else "Sync with Glance")
            }
        } else {
            Row {
                TextButton(onClick = sync::syncNow) { Text("Sync now") }
                TextButton(onClick = sync::signOut) { Text("Sign out") }
            }
        }
    }
}

@Composable
private fun Look(settings: CalendarSettings) {
    val look = settings.look
    val context = LocalContext.current
    ToggleItem(
        title = "Use Glance's look",
        subtitle = "Colors and layout as on the Mac. Changing one below turns this off.",
        isChecked = settings.followsGlance,
        onToggleClick = {
            if (settings.followsGlance) settings.change { it } else settings.followGlance()
        }
    )
    ColorRow("Tile color", parseHex(look.tileColor) ?: Color.Gray) { color ->
        settings.change { it.copy(tileColor = color.toHex()) }
    }
    SliderRow("Tile opacity", Math.round(look.tileOpacity * 100), 0..100, "%") { value ->
        settings.change { it.copy(tileOpacity = value / 100f) }
    }
    ColorRow("Text color", parseHex(look.textColor) ?: Color.White) { color ->
        settings.change { it.copy(textColor = color.toHex()) }
    }
    ColorRow("Today's border", parseHex(look.todayColor) ?: Color.White) { color ->
        settings.change { it.copy(todayColor = color.toHex()) }
    }
    SliderRow("Rounded corners", Math.round(look.tileCornerRadius), 0..12) { value ->
        settings.change { it.copy(tileCornerRadius = value.toFloat()) }
    }
    SliderRow("Space between days", Math.round(look.tileGap), 0..12) { value ->
        settings.change { it.copy(tileGap = value.toFloat()) }
    }
    ToggleItem(
        title = "Wallpaper",
        subtitle = "Show the wallpaper between the days",
        isChecked = settings.showWallpaper,
        onToggleClick = settings::toggleWallpaper
    )
    if (settings.showWallpaper) {
        SliderRow("Darken wallpaper", settings.dim, 0..90, "%", step = 5, onChange = settings::changeDim)
    }

    // Fonts are added and removed in Customization.
    val customFonts by produceState(emptyList()) {
        value = withContext(Dispatchers.IO) { CustomFonts.list(context) }
    }
    val fonts = listOf<String?>(null, "") + AvailableFonts + customFonts.map { it.value }
    SettingsDropdownRow(
        title = "Font",
        selectedOption = settings.font.takeIf { it in fonts },
        options = fonts,
        onOptionSelected = settings::changeFont,
        optionLabel = { font -> fontName(font, customFonts.associate { it.value to it.name }) }
    )
    SliderRow("Text size", settings.textSize, CalendarSettings.TEXT_SIZES, onChange = settings::changeTextSize)
}

private fun fontName(font: String?, custom: Map<String, String>): String = when (font) {
    null -> "Same as ebb"
    "" -> "System"
    else -> custom[font] ?: font
}

@Composable
private fun Layout(settings: CalendarSettings) {
    val look = settings.look
    SettingsDropdownRow(
        title = "Shows",
        selectedOption = look.displayMode,
        options = DisplayMode.entries,
        onOptionSelected = { mode -> settings.change { it.copy(displayMode = mode) } },
        optionLabel = { it.label }
    )
    SettingsDropdownRow(
        title = "Weeks",
        selectedOption = look.rows,
        options = listOf(0) + (4..8),
        onOptionSelected = { rows -> settings.change { it.copy(rows = rows) } },
        optionLabel = { if (it == 0) "Auto" else "$it" }
    )
    if (look.displayMode == DisplayMode.CrossMonth) {
        SettingsDropdownRow(
            title = "Past weeks",
            selectedOption = look.pastWeeks,
            options = (0..4).toList(),
            onOptionSelected = { weeks -> settings.change { it.copy(pastWeeks = weeks) } },
            optionLabel = { "$it" }
        )
    }
    SettingsDropdownRow(
        title = "Days",
        selectedOption = look.columns,
        options = ColumnMode.entries,
        onOptionSelected = { columns -> settings.change { it.copy(columns = columns) } },
        optionLabel = { it.label }
    )
    SettingsDropdownRow(
        title = "Week starts on",
        selectedOption = look.firstWeekday,
        options = listOf(1, 2),
        onOptionSelected = { day -> settings.change { it.copy(firstWeekday = day) } },
        optionLabel = { if (it == 1) "Sunday" else "Monday" }
    )
    SettingsDropdownRow(
        title = "Week numbers",
        selectedOption = look.weekNumbers,
        options = WeekNumberMode.entries,
        onOptionSelected = { mode -> settings.change { it.copy(weekNumbers = mode) } },
        optionLabel = { it.label }
    )
}
