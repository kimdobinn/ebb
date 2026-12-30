package dev.ebb.calendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.minimo.launcher.data.CustomFonts
import com.minimo.launcher.ui.theme.AvailableFonts
import com.minimo.launcher.ui.theme.rememberFontFamily
import dev.ebb.calendar.CalendarSettings
import dev.ebb.calendar.CalendarSync
import dev.ebb.calendar.CalendarView
import dev.ebb.calendar.CalendarViewModel
import dev.ebb.calendar.ColumnMode
import dev.ebb.calendar.DisplayMode
import dev.ebb.calendar.WeekNumberMode
import dev.ebb.calendar.parseHex
import dev.ebb.calendar.text
import dev.ebb.calendar.toHex
import dev.ebb.ui.ColorRow
import dev.ebb.ui.Pill
import dev.ebb.ui.SettingsChoice
import dev.ebb.ui.SettingsNote
import dev.ebb.ui.SettingsPage
import dev.ebb.ui.SettingsSection
import dev.ebb.ui.SettingsSlider
import dev.ebb.ui.SettingsSpacing
import dev.ebb.ui.SettingsToggle
import dev.ebb.ui.settingsTextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CalendarSettingsScreen(viewModel: CalendarViewModel, onBackClick: () -> Unit) {
    val settings = viewModel.settings
    val sync = viewModel.sync
    SettingsPage("Calendar", onBackClick) {
        Account(sync)
        SettingsSection("Look")
        Look(settings)
        SettingsSection("Layout")
        Layout(settings)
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
    Column(
        Modifier.padding(horizontal = SettingsSpacing, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Glance", fontSize = settingsTextSize())
        SettingsNote(
            when {
                email != null -> email
                CalendarSync.isConfigured ->
                    "Sign in with the Google account Glance uses. Both then show one calendar, always."

                else -> ""
            }
        )
        SettingsNote(
            sync.signInError ?: sync.status.text,
            color = if (sync.signInError != null || sync.status is CalendarSync.Status.Failed) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        if (!CalendarSync.isConfigured) return@Column
        if (email == null) {
            Pill(
                if (sync.isSigningIn) "Signing in…" else "Sync with Glance", selected = true,
                enabled = !sync.isSigningIn
            ) { sync.signIn(context) }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Sync now", onClick = sync::syncNow)
                Pill("Sign out", onClick = sync::signOut)
            }
        }
    }
}

@Composable
private fun Look(settings: CalendarSettings) {
    if (settings.view != CalendarView.Month) TileLook(settings)
    val context = LocalContext.current
    // Fonts are added and removed in Appearance.
    val customFonts by produceState(emptyList()) {
        value = withContext(Dispatchers.IO) { CustomFonts.list(context) }
    }
    val fonts = listOf<String?>(null, "") + AvailableFonts + customFonts.map { it.value }
    SettingsChoice(
        title = "Font",
        selected = settings.font.takeIf { it in fonts },
        options = fonts,
        onSelect = settings::changeFont,
        font = { font -> font?.let { rememberFontFamily(it) ?: FontFamily.Default } },
        label = { font -> fontName(font, customFonts.associate { it.value to it.name }) }
    )
    SettingsSlider("Text size", settings.textSize, CalendarSettings.TEXT_SIZES, onChange = settings::changeTextSize)
}

/** Colours and distances, which the month view has its own of. */
@Composable
private fun TileLook(settings: CalendarSettings) {
    val look = settings.look
    SettingsToggle(
        title = "Use Glance's look",
        subtitle = "Colors and layout as on the Mac. Changing one below turns this off.",
        checked = settings.followsGlance,
        onToggle = {
            if (settings.followsGlance) settings.change { it } else settings.followGlance()
        }
    )
    ColorRow("Tile color", parseHex(look.tileColor) ?: Color.Gray) { color ->
        settings.change { it.copy(tileColor = color.toHex()) }
    }
    SettingsSlider("Tile opacity", Math.round(look.tileOpacity * 100), 0..100, "%") { value ->
        settings.change { it.copy(tileOpacity = value / 100f) }
    }
    ColorRow("Text color", parseHex(look.textColor) ?: Color.White) { color ->
        settings.change { it.copy(textColor = color.toHex()) }
    }
    ColorRow("Today's border", parseHex(look.todayColor) ?: Color.White) { color ->
        settings.change { it.copy(todayColor = color.toHex()) }
    }
    SettingsSlider("Rounded corners", Math.round(look.tileCornerRadius), 0..12) { value ->
        settings.change { it.copy(tileCornerRadius = value.toFloat()) }
    }
    SettingsSlider("Space between days", Math.round(look.tileGap), 0..12) { value ->
        settings.change { it.copy(tileGap = value.toFloat()) }
    }
    SettingsToggle(
        title = "Wallpaper",
        subtitle = "Show the wallpaper between the days",
        checked = settings.showWallpaper,
        onToggle = settings::toggleWallpaper
    )
    if (settings.showWallpaper) {
        SettingsSlider("Darken wallpaper", settings.dim, 0..90, "%", step = 5, onChange = settings::changeDim)
    }
}

private fun fontName(font: String?, custom: Map<String, String>): String = when (font) {
    null -> "Same as ebb"
    "" -> "System"
    else -> custom[font] ?: font
}

@Composable
private fun Layout(settings: CalendarSettings) {
    val look = settings.look
    SettingsChoice(
        title = "View",
        subtitle = "On its side, Planner and Day list become the grid.",
        selected = settings.view,
        options = CalendarView.entries,
        onSelect = settings::changeView,
        label = { it.label }
    )
    val month = settings.view == CalendarView.Month
    if (!month) SettingsChoice(
        title = "Grid shows",
        selected = look.displayMode,
        options = DisplayMode.entries,
        onSelect = { mode -> settings.change { it.copy(displayMode = mode) } },
        label = { it.label }
    )
    if (!month) SettingsChoice(
        title = "Weeks",
        selected = look.rows,
        options = listOf(0) + (4..8),
        onSelect = { rows -> settings.change { it.copy(rows = rows) } },
        label = { if (it == 0) "Auto" else "$it" }
    )
    if (!month && look.displayMode == DisplayMode.CrossMonth) {
        SettingsChoice(
            title = "Past weeks",
            selected = look.pastWeeks,
            options = (0..4).toList(),
            onSelect = { weeks -> settings.change { it.copy(pastWeeks = weeks) } },
            label = { "$it" }
        )
    }
    SettingsChoice(
        title = "Days",
        selected = look.columns,
        options = ColumnMode.entries,
        onSelect = { columns -> settings.change { it.copy(columns = columns) } },
        label = { it.label }
    )
    SettingsChoice(
        title = "Week starts on",
        selected = look.firstWeekday,
        options = listOf(1, 2),
        onSelect = { day -> settings.change { it.copy(firstWeekday = day) } },
        label = { if (it == 1) "Sunday" else "Monday" }
    )
    if (!month) SettingsChoice(
        title = "Week numbers",
        selected = look.weekNumbers,
        options = WeekNumberMode.entries,
        onSelect = { mode -> settings.change { it.copy(weekNumbers = mode) } },
        label = { it.label }
    )
}
