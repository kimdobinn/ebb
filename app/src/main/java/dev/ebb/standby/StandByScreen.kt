package dev.ebb.standby

import android.os.SystemClock
import android.view.Window
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimo.launcher.ui.theme.rememberFontFamily
import dev.ebb.calendar.CalendarStore
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

/**
 * StandBy with the saved settings: a page beside Home, or a screen saver.
 * A double tap turns it, holding it opens its settings, and dragging up or down on it changes
 * the brightness of [window].
 */
@Composable
fun StandByRoot(
    store: StandByStore,
    calendar: CalendarStore,
    host: StandByHost,
    window: Window?,
    modifier: Modifier = Modifier,
    // Beside Home it is built before it is seen; the light sensor waits for that.
    active: Boolean = true,
    onTurn: () -> Unit,
    // Where there is no screen for them to go to, the settings open over StandBy itself.
    onSettings: (() -> Unit)? = null
) {
    val saved by store.settings.collectAsStateWithLifecycle(initialValue = null)
    val settings = saved ?: return Box(modifier.fillMaxSize().background(Color.Black))
    var settingsOpen by rememberSaveable { mutableStateOf(false) }

    val brightness = rememberStandByBrightness(window, active)
    val turn by rememberUpdatedState(onTurn)
    val openSettings by rememberUpdatedState(onSettings ?: { settingsOpen = true })
    val touches = remember { StandByTouches({ turn() }, { openSettings() }) }
    // Any touch counts as use, in the settings too.
    var lastTouch by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    Box(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastTouch = SystemClock.elapsedRealtime()
                    }
                }
            }
    ) {
        CompositionLocalProvider(LocalStandByTouches provides touches) {
            StandByScreen(settings, store::update, calendar, host, brightness, active, lastTouch)
        }
        if (settingsOpen) StandBySettingsOverlay(store, calendar) { settingsOpen = false }
    }
}

/** What a double tap and a long press do, wherever on StandBy they land. */
class StandByTouches(val onTurn: () -> Unit, val onSettings: () -> Unit)

private val LocalStandByTouches = staticCompositionLocalOf { StandByTouches({}, {}) }

/** Takes StandBy's touches, and a page's own [onTap] with them, as the two can't be told apart later. */
@Composable
internal fun Modifier.standByTouches(onTap: (() -> Unit)? = null): Modifier {
    val touches = LocalStandByTouches.current
    val haptics = LocalHapticFeedback.current
    val tap by rememberUpdatedState(onTap)
    return pointerInput(touches) {
        detectTapGestures(
            onDoubleTap = { touches.onTurn() },
            onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                touches.onSettings()
            },
            onTap = { tap?.invoke() }
        )
    }
}

@Composable
private fun StandByScreen(
    settings: StandBySettings,
    onUpdate: ((StandBySettings) -> StandBySettings) -> Unit,
    calendar: CalendarStore,
    host: StandByHost,
    brightness: StandByBrightness,
    active: Boolean,
    lastTouch: Long
) {
    val battery by rememberBattery()
    val night = rememberNight(settings.nightMode, active)
    val onBattery = !battery.charging

    // Off power the phone is let go to sleep: after a while untouched, or when the battery runs low.
    val close by rememberUpdatedState(host::close)
    LaunchedEffect(active, lastTouch, onBattery, settings.batteryTimeoutMinutes) {
        if (active && onBattery && settings.batteryTimeoutMinutes > 0) {
            delay(settings.batteryTimeoutMinutes * 60_000L)
            close()
        }
    }

    val low by rememberUpdatedState(onBattery && battery.percent <= settings.minBatteryPercent)
    LaunchedEffect(active) {
        // Only when it runs low while shown: opened by hand on a low battery, it stays.
        if (active) snapshotFlow { low }.drop(1).collect { if (it) close() }
    }

    val now by rememberNow(everySecond = active && !onBattery)
    val touches = LocalStandByTouches.current

    StandByLook(settings, night) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .standByTouches()
                .brightnessDrag(brightness)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction("Turn") { touches.onTurn(); true },
                        CustomAccessibilityAction("StandBy settings") { touches.onSettings(); true },
                        CustomAccessibilityAction("Brighter") { brightness.changeBy(0.1f); true },
                        CustomAccessibilityAction("Darker") { brightness.changeBy(-0.1f); true }
                    )
                }
        ) {
            val portrait = maxHeight > maxWidth
            BurnInShift { Pages(settings, onUpdate, calendar, battery, now, portrait) }
            BrightnessBar(brightness)
        }
    }
}

/** The pictures are softer than on Home: here text goes everywhere, for hours. */
internal const val PICTURE_ALPHA = 0.6f

/** The theme's colours, font and picture around [content]. */
@Composable
internal fun StandByLook(settings: StandBySettings, night: Boolean, content: @Composable () -> Unit) {
    val palette = if (night) Palette.Night else remember(settings) { Palette.day(settings) }
    val font = rememberFontFamily(settings.font) ?: FontFamily.SansSerif
    CompositionLocalProvider(LocalPalette provides palette, LocalStandByFont provides font) {
        Box(Modifier.fillMaxSize().background(palette.background)) {
            val backdrop = palette.backdrop
            if (backdrop != null) {
                // A layer of its own: drawn once, whatever changes over it.
                Box(Modifier.fillMaxSize().clipToBounds().graphicsLayer { alpha = PICTURE_ALPHA }.drawBehind { backdrop.paint(this) })
            }
            content()
        }
    }
}

@Composable
private fun Pages(
    settings: StandBySettings,
    onUpdate: ((StandBySettings) -> StandBySettings) -> Unit,
    calendar: CalendarStore,
    battery: Battery,
    now: LocalDateTime,
    portrait: Boolean
) {
    val pages = remember(settings.pages) {
        Page.entries.filter { it in settings.pages }.ifEmpty { listOf(Page.CLOCK) }
    }
    key(pages) {
        val pager = rememberPagerState(
            initialPage = pages.indexOf(settings.lastPage).coerceAtLeast(0)
        ) { pages.size }
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.drop(1)
                .collect { index -> onUpdate { it.copy(lastPage = pages[index]) } }
        }
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
            when (pages[index]) {
                Page.CLOCK -> ClockFace(settings, now, battery, calendar, portrait)
                Page.WIDGETS -> WidgetsPage(settings, now, battery, calendar, portrait)
                Page.PHOTOS -> PhotosPage(settings, now)
            }
        }
    }
}

/**
 * OLED care: the whole layout moves a few pixels once a minute, slowly enough not to be noticed,
 * so no pixel shows the same thing for hours.
 */
@Composable
private fun BurnInShift(content: @Composable () -> Unit) {
    val step by produceState(0) {
        while (true) {
            delay(60_000)
            value = (value + 1) % ShiftPath.size
        }
    }
    val unit = with(LocalDensity.current) { 5.dp.roundToPx() }
    val (x, y) = ShiftPath[step]
    val offset by animateIntOffsetAsState(IntOffset(x * unit, y * unit), tween(4000), label = "shift")
    Box(Modifier.fillMaxSize().padding(12.dp).offset { offset }) { content() }
}

private val ShiftPath = listOf(
    0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1, 2 to 0, 0 to 2,
    -2 to 0, 0 to -2
)
