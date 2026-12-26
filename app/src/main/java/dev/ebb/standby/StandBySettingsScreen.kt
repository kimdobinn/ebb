package dev.ebb.standby

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ebb.ui.ColorDot
import dev.ebb.ui.SettingsChoice
import dev.ebb.ui.SettingsNote
import dev.ebb.ui.SettingsPage
import dev.ebb.ui.SettingsRow
import dev.ebb.ui.SettingsSection
import dev.ebb.ui.SettingsSpacing
import dev.ebb.ui.SettingsToggle

@Composable
fun StandBySettingsScreen(store: StandByStore, onBackClick: () -> Unit) {
    val saved by store.settings.collectAsStateWithLifecycle(initialValue = null)
    SettingsPage("StandBy", onBackClick) {
        val settings = saved ?: return@SettingsPage
        SettingsNote(
            "Swipe left on Home. Turn the phone on its side for more: swipe up or down for " +
                    "another clock, sideways for the next page.",
            Modifier.padding(horizontal = SettingsSpacing)
        )
        SettingsSection("Look")
        SettingsToggle("24-Hour Time", settings.use24Hour) {
            store.update { it.copy(use24Hour = !it.use24Hour) }
        }
        SettingsChoice(
            "Color", settings.accent, Accents.keys.toList(),
            label = { Accents[it].orEmpty() },
            leading = { ColorDot(Color(it), 18.dp) }
        ) { accent -> store.update { it.copy(accent = accent) } }
        SettingsChoice(
            "Red in the Dark", settings.nightMode, NightMode.entries, label = { it.label },
            subtitle = "Dim and red, so it does not light the room"
        ) { mode -> store.update { it.copy(nightMode = mode) } }

        SettingsSection("On Its Side")
        Page.entries.forEach { page ->
            val on = page in settings.pages
            SettingsToggle(page.label, on, subtitle = page.about) {
                // One page always stays.
                if (!on || settings.pages.size > 1) store.update {
                    it.copy(pages = if (on) it.pages - page else it.pages + page)
                }
            }
        }
        if (Page.PHOTOS in settings.pages) PhotoFolder(settings, store)

        SettingsSection("Start by Itself")
        AutoStart(settings, store)
        val context = LocalContext.current
        SettingsRow(
            "Screen Saver", subtitle = "While charging: choose ebb StandBy in Android's settings",
            modifier = Modifier.clickable { context.open(Intent(Settings.ACTION_DREAM_SETTINGS)) }
        )

        SettingsSection("Without a Charger")
        SettingsChoice(
            "Turn Off After", settings.batteryTimeoutMinutes, listOf(5, 15, 30, 60, 0),
            label = { if (it == 0) "Never" else "$it min" },
            subtitle = "Keeps the screen on this long without a touch"
        ) { minutes -> store.update { it.copy(batteryTimeoutMinutes = minutes) } }
        SettingsChoice(
            "Turn Off Below", settings.minBatteryPercent, listOf(0, 10, 20, 30, 50),
            label = { if (it == 0) "Off" else "$it%" }
        ) { percent -> store.update { it.copy(minBatteryPercent = percent) } }
    }
}

@Composable
private fun PhotoFolder(settings: StandBySettings, store: StandByStore) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        // Keeps the new folder readable after a restart, and lets the old one go.
        runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        settings.photoFolder?.takeIf { it != uri.toString() }?.let {
            runCatching {
                resolver.releasePersistableUriPermission(
                    Uri.parse(it), Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        store.update { it.copy(photoFolder = uri.toString()) }
    }
    SettingsRow(
        "Photo Folder",
        value = settings.photoFolder?.let { Photos.folderName(Uri.parse(it)) } ?: "Choose…",
        modifier = Modifier.clickable { picker.launch(null) }
    )
}

/** The switch, and while it is on, what Android still has to allow for it. */
@Composable
private fun AutoStart(settings: StandBySettings, store: StandByStore) {
    val context = LocalContext.current
    // Changed in Android's own screens, so looked at again on each return.
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose { }
    }
    val askForNotifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            resumes++
            // Denied twice, Android no longer asks.
            if (!ok) context.open(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    SettingsToggle(
        "When Locked and on Its Side", settings.autoStart,
        subtitle = "Opens when the locked phone wakes resting on its side. No charger needed."
    ) {
        store.update { it.copy(autoStart = !it.autoStart) }
        TriggerService.sync(context, !settings.autoStart)
    }
    if (!settings.autoStart) return
    val access = remember(resumes) { Access.read(context) }

    @Composable
    fun need(title: String, about: String, allowed: Boolean, allow: () -> Unit) = SettingsRow(
        title, subtitle = about, value = if (allowed) "Allowed" else "Allow…",
        modifier = if (allowed) Modifier else Modifier.clickable(onClick = allow)
    )
    need("Notifications", "Android opens StandBy through a silent one", access.notifications) {
        if (Build.VERSION.SDK_INT >= 33) {
            askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    if (Build.VERSION.SDK_INT >= 34) {
        need("Full-Screen Notifications", "Lets it take the whole screen", access.fullScreen) {
            context.open(
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, context.packageUri())
            )
        }
    }
    need("Appear on Top", "Optional: opens a moment sooner", access.overlay) {
        context.open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, context.packageUri()))
    }
    need("Unrestricted Battery Use", "Keeps One UI from stopping it", access.unrestricted) {
        context.open(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, context.packageUri())
        )
    }
}

private class Access(
    val notifications: Boolean, val fullScreen: Boolean, val overlay: Boolean,
    val unrestricted: Boolean
) {
    companion object {
        fun read(context: Context): Access {
            val manager = context.getSystemService(NotificationManager::class.java)
            return Access(
                notifications = manager.areNotificationsEnabled(),
                fullScreen = Build.VERSION.SDK_INT < 34 || manager.canUseFullScreenIntent(),
                overlay = Settings.canDrawOverlays(context),
                unrestricted = context.getSystemService(PowerManager::class.java)
                    .isIgnoringBatteryOptimizations(context.packageName)
            )
        }
    }
}

private fun Context.packageUri(): Uri = Uri.parse("package:$packageName")

/** Opens one of Android's settings screens, if this phone has it. */
private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent) }
}
