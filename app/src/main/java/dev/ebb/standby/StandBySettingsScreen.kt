package dev.ebb.standby

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimo.launcher.R
import com.minimo.launcher.ui.theme.rememberFontFamily
import com.minimo.launcher.data.CustomFont
import com.minimo.launcher.data.CustomFonts
import dev.ebb.calendar.CalendarStore
import dev.ebb.ui.ColorDot
import dev.ebb.ui.EbbFonts
import dev.ebb.ui.SettingsChoice
import dev.ebb.ui.SettingsFrame
import dev.ebb.ui.SettingsNote
import dev.ebb.ui.SettingsRow
import dev.ebb.ui.SettingsScroll
import dev.ebb.ui.SettingsSection
import dev.ebb.ui.SettingsSlider
import dev.ebb.ui.SettingsSpacing
import dev.ebb.ui.SettingsToggle
import dev.ebb.ui.settingsSmallTextSize
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * How StandBy looks and what it shows, with a live picture of it that stays in view.
 * [inApp] is off over the lock screen and in the screen saver: what needs Android's own screens
 * is left out there.
 */
@Composable
fun StandBySettingsScreen(
    store: StandByStore,
    calendar: CalendarStore,
    onBackClick: () -> Unit,
    inApp: Boolean = true
) {
    val saved by store.settings.collectAsStateWithLifecycle(initialValue = null)
    SettingsFrame("StandBy", onBackClick) {
        val settings = saved ?: return@SettingsFrame
        BoxWithConstraints(Modifier.weight(1f)) {
            val wide = maxWidth > maxHeight
            // Over StandBy itself, the way it is turned right now.
            val landscape = if (inApp) settings.landscape else wide
            val now by rememberNow(everySecond = false)
            val battery by rememberBattery()

            @Composable
            fun Picture(landscape: Boolean, width: Dp) = StandByPicture(
                settings, calendar, battery, now, landscape, width,
                Modifier.clearAndSetSemantics { contentDescription = "Preview" }
            )
            if (wide) {
                Row {
                    Box(Modifier.padding(start = SettingsSpacing, end = 20.dp)) {
                        if (landscape) Picture(true, this@BoxWithConstraints.maxWidth * 0.36f)
                        else Picture(false, (this@BoxWithConstraints.maxHeight - 24.dp) / LONG_SIDE)
                    }
                    SettingsScroll(Modifier.weight(1f)) { Rows(settings, store, calendar, landscape, inApp) }
                }
            } else {
                Column {
                    Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), Alignment.Center) {
                        if (landscape) Picture(true, min(this@BoxWithConstraints.maxWidth - 24.dp, 320.dp))
                        else Picture(false, 104.dp)
                    }
                    SettingsScroll(Modifier.weight(1f)) { Rows(settings, store, calendar, landscape, inApp) }
                }
            }
        }
    }
}

/** The settings over StandBy itself, where the launcher's theme and screens are not around. */
@Composable
fun StandBySettingsOverlay(store: StandByStore, calendar: CalendarStore, onClose: () -> Unit) {
    // A screen saver has no Back of its own to listen to.
    if (LocalOnBackPressedDispatcherOwner.current != null) BackHandler(onBack = onClose)
    MaterialTheme(darkColorScheme(surface = Color.Black, primary = Color(0xFFFF9F0A), onPrimary = Color.Black)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                // Nothing gets through to StandBy under it.
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(20.dp)
        ) { StandBySettingsScreen(store, calendar, onClose, inApp = false) }
    }
}

/** A phone's long side for each of its short side. */
private const val LONG_SIDE = 2.05f
private val PICTURE_SHORT_SIDE = 380.dp

/** StandBy's clock as it would look on the phone, drawn at full size and shrunk to [width]. */
@Composable
private fun StandByPicture(
    settings: StandBySettings,
    calendar: CalendarStore,
    battery: Battery,
    now: LocalDateTime,
    landscape: Boolean,
    width: Dp,
    modifier: Modifier = Modifier
) {
    val long = PICTURE_SHORT_SIDE * LONG_SIDE
    val full = if (landscape) DpSize(long, PICTURE_SHORT_SIDE) else DpSize(PICTURE_SHORT_SIDE, long)
    val scale = width / full.width
    Box(
        modifier
            .size(width, full.height * scale)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints.fixed(full.width.roundToPx(), full.height.roundToPx())
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.placeWithLayer(0, 0) {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                }
            }
    ) {
        StandByLook(settings, night = false) {
            Box(Modifier.fillMaxSize().padding(12.dp)) {
                ClockFace(settings, now, battery, calendar, portrait = !landscape)
            }
        }
    }
}

private val SampleTime = LocalDateTime.of(2026, 1, 3, 9, 41)

@Composable
private fun ThemeCard(
    theme: StandByTheme,
    settings: StandBySettings,
    calendar: CalendarStore,
    landscape: Boolean,
    onClick: () -> Unit
) {
    val selected = theme == settings.theme
    val colors = MaterialTheme.colorScheme
    Column(Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)) {
        Box(
            Modifier
                .border(2.5.dp, if (selected) colors.primary else Color.Transparent, RoundedCornerShape(18.dp))
                .padding(4.dp)
        ) {
            StandByPicture(
                // Just the look: the user's own tasks don't belong in a sample.
                settings.with(theme).copy(showToday = false), calendar,
                Battery(80, charging = false, full = false), SampleTime,
                landscape, width = if (landscape) 168.dp else 92.dp,
                Modifier.clearAndSetSemantics { }
            )
        }
        Text(
            theme.label, fontSize = settingsSmallTextSize(),
            fontWeight = if (selected) FontWeight.Bold else null, maxLines = 1,
            modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 4.dp)
        )
    }
}

@Composable
private fun Themes(
    settings: StandBySettings, store: StandByStore, calendar: CalendarStore, landscape: Boolean
) {
    ThemeGroup.entries.forEach { group ->
        SettingsSection(group.label)
        val themes = StandByTheme.entries.filter { it.group == group }
        LazyRow(
            // Opens at the chosen one.
            state = rememberLazyListState(themes.indexOf(settings.theme).coerceAtLeast(0)),
            contentPadding = PaddingValues(horizontal = SettingsSpacing - 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(themes, key = { it.name }) { theme ->
                ThemeCard(theme, settings, calendar, landscape) { store.update { it.with(theme) } }
            }
        }
    }
}

@Composable
private fun Rows(
    settings: StandBySettings, store: StandByStore, calendar: CalendarStore, landscape: Boolean,
    inApp: Boolean
) {
    Column {
        SettingsNote(
            "Double-tap StandBy to turn it, hold it to come here. Swipe up or down for another " +
                    "clock, sideways for the next page.",
            Modifier.padding(horizontal = SettingsSpacing)
        )
        Themes(settings, store, calendar, landscape)

        SettingsSection("Look")
        SettingsChoice("Clock Style", settings.clockStyle, ClockStyle.entries, label = { it.label }) { style ->
            store.update { it.copy(clockStyle = style) }
        }
        Fonts(settings, store)
        SettingsChoice(
            "Color", settings.accent, listOf(null) + Accents.keys,
            label = { if (it == null) "Theme's Own" else Accents[it].orEmpty() },
            leading = { ColorDot(it?.let(::Color) ?: settings.theme.accent, 18.dp) }
        ) { accent -> store.update { it.copy(accent = accent) } }
        SettingsToggle("Color the Clock", settings.colorClock, subtitle = "Instead of the date") {
            store.update { it.copy(colorClock = !it.colorClock) }
        }
        SettingsSlider("Clock Size", settings.clockSize, CLOCK_SIZE_RANGE, unit = "%", step = 5) { size ->
            store.update { it.copy(clockSize = size) }
        }
        SettingsToggle("24-Hour Time", settings.use24Hour) {
            store.update { it.copy(use24Hour = !it.use24Hour) }
        }
        SettingsChoice(
            "Red in the Dark", settings.nightMode, NightMode.entries, label = { it.label },
            subtitle = "Red on black when the room is dark"
        ) { mode -> store.update { it.copy(nightMode = mode) } }

        SettingsSection("Show")
        SettingsToggle("Date", settings.showDate) { store.update { it.copy(showDate = !it.showDate) } }
        SettingsToggle("Battery Level", settings.showBattery) {
            store.update { it.copy(showBattery = !it.showBattery) }
        }
        SettingsToggle("Today in Glance", settings.showToday, subtitle = "Under the clock when upright") {
            store.update { it.copy(showToday = !it.showToday) }
        }

        SettingsSection("Pages")
        Page.entries.forEach { page ->
            val on = page in settings.pages
            SettingsToggle(page.label, on, subtitle = page.about) {
                // One page always stays.
                if (!on || settings.pages.size > 1) store.update {
                    it.copy(pages = if (on) it.pages - page else it.pages + page)
                }
            }
        }
        if (inApp && Page.PHOTOS in settings.pages) PhotoFolder(settings, store)

        SettingsSection("Position")
        if (inApp) SettingsToggle("Landscape", settings.landscape, subtitle = "The same as a double tap") {
            store.update { it.copy(landscape = !it.landscape) }
        }
        SettingsToggle(
            "Landscape the Other Way", settings.flipped, subtitle = "If it is upside down on your stand"
        ) { store.update { it.copy(flipped = !it.flipped) } }
        if (!inApp) return@Column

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
private fun Fonts(settings: StandBySettings, store: StandByStore) {
    val context = LocalContext.current
    val system = stringResource(R.string.system)
    val own by produceState(emptyList<CustomFont>()) {
        value = withContext(Dispatchers.IO) { CustomFonts.list(context) }
    }
    SettingsChoice(
        stringResource(R.string.font), settings.font, listOf("") + EbbFonts.map { it.name } + own.map { it.value },
        label = { font -> own.firstOrNull { it.value == font }?.name ?: font.ifEmpty { system } },
        font = { rememberFontFamily(it) }
    ) { font -> store.update { it.copy(font = font) } }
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
