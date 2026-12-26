package dev.ebb.standby

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ebb.calendar.CalendarStore
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

/** StandBy with the saved settings: a page beside Home, over the lock screen, or a screen saver. */
@Composable
fun StandByRoot(
    store: StandByStore,
    calendar: CalendarStore,
    host: StandByHost,
    modifier: Modifier = Modifier,
    // Beside Home it is built before it is seen; the light sensor and brightness wait for that.
    active: Boolean = true
) {
    val settings by store.settings.collectAsStateWithLifecycle(initialValue = null)
    Box(modifier.fillMaxSize().background(Color.Black)) {
        settings?.let { StandByScreen(it, store::update, calendar, host, active) }
    }
}

@Composable
private fun StandByScreen(
    settings: StandBySettings,
    onUpdate: ((StandBySettings) -> StandBySettings) -> Unit,
    calendar: CalendarStore,
    host: StandByHost,
    active: Boolean
) {
    val battery by rememberBattery()
    val night = rememberNight(settings.nightMode, active)
    val onBattery = !battery.charging
    val palette = if (night) Palette.Night else Palette.day(Color(settings.accent))

    // Any touch counts as interaction; a while without one dims the display.
    var lastTouch by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var idle by remember { mutableStateOf(false) }
    LaunchedEffect(lastTouch, active) {
        idle = false
        if (!active) return@LaunchedEffect
        delay(IDLE_AFTER_MS)
        idle = true
    }

    val brightness = when {
        !active -> null
        night -> 0f
        idle && onBattery -> 0.03f
        else -> null
    }
    DisposableEffect(brightness) {
        host.setBrightness(brightness)
        onDispose { }
    }
    DisposableEffect(Unit) { onDispose { host.setBrightness(null) } }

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
    val alpha by animateFloatAsState(if (idle) IDLE_ALPHA else 1f, tween(1500), label = "idle")

    CompositionLocalProvider(LocalPalette provides palette) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            lastTouch = SystemClock.elapsedRealtime()
                        }
                    }
                }
                .graphicsLayer { this.alpha = alpha }
        ) {
            val portrait = maxHeight > maxWidth
            BurnInShift {
                if (portrait) PortraitClock(now, settings.use24Hour, calendar)
                else LandscapePages(settings, onUpdate, calendar, battery, now)
            }
        }
    }
}

@Composable
private fun LandscapePages(
    settings: StandBySettings,
    onUpdate: ((StandBySettings) -> StandBySettings) -> Unit,
    calendar: CalendarStore,
    battery: Battery,
    now: LocalDateTime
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
                Page.CLOCK -> ClockPage(settings, onUpdate, now, sweepSeconds = battery.charging)
                Page.WIDGETS -> WidgetsPage(settings, onUpdate, now, battery, calendar)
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

private const val IDLE_AFTER_MS = 30_000L
private const val IDLE_ALPHA = 0.7f
