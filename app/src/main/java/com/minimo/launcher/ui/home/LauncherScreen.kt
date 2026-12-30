package com.minimo.launcher.ui.home

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimo.launcher.ui.components.LocalBottomSheetsEnabled
import dev.ebb.calendar.CalendarViewModel
import dev.ebb.calendar.ui.CalendarPage
import dev.ebb.calendar.ui.calendarBackground
import dev.ebb.home.SpotlightLayer
import dev.ebb.home.animateSpotlight
import dev.ebb.standby.StandByHost
import dev.ebb.standby.StandByRoot
import dev.ebb.standby.StandByViewModel
import dev.ebb.ui.LocalBackdrop
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

// Home fades out over the first half of the swipe and the drawer fades in over the second, as
// the lockscreen and bouncer do, so their contents never overlap. Both drift by 1/8 of the height.
private const val FADE_SPLIT = 0.5f
private const val SLIDE_FRACTION = 1f / 8f

private val SPOTLIGHT_BLUR = 14.dp

/**
 * Home and the App Drawer as two layers of one screen, so the transition between them can follow
 * the finger. Both stay composed: building the drawer when a swipe starts would drop frames.
 */
@Composable
fun LauncherScreen(
    drawerState: LauncherDrawerState,
    calendarState: LauncherDrawerState,
    standbyState: LauncherDrawerState,
    standbyViewModel: StandByViewModel,
    calendarViewModel: CalendarViewModel,
    viewModel: HomeViewModel,
    enableWallpaper: Boolean,
    statusBarVisible: Boolean,
    navigationBarVisible: Boolean,
    homeBackground: Color,
    drawerBackground: Color,
    onSettingsClick: () -> Unit,
    onCalendarSettingsClick: () -> Unit,
    onStandBySettingsClick: () -> Unit,
    onScreenTimeDetailsClick: () -> Unit
) {
    val showsDrawer = drawerState.showsDrawer
    val showsCalendar = calendarState.showsDrawer
    val showsStandBy = standbyState.showsDrawer
    val showsPage = showsCalendar || showsStandBy

    val activity = LocalActivity.current as? ComponentActivity

    // A drag whose fling never arrives (the launcher went to the background mid-swipe) must not
    // leave the drawer half open, so settle it to the nearer state.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (drawerState.isDragging) drawerState.release(0f)
        if (calendarState.isDragging) calendarState.release(0f)
        // The phone is unlocked to use it, so it wakes on Home. Only StandBy's own settings, which
        // stop this screen but not the activity, lead back to it.
        if (activity?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) != true) {
            if (standbyState.isOpen) calendarState.snapClosed()
            standbyState.snapClosed()
        }
        viewModel.closeHomeLayers()
    }

    // Back on Home does nothing; a launcher has nowhere to go back to.
    BackHandler(enabled = !drawerState.isOpen) {}

    PredictiveBackHandler(enabled = drawerState.isOpen) { backEvents: Flow<BackEventCompat> ->
        // Start from where the drawer is: it may still be springing open.
        val start = drawerState.progress.coerceIn(0f, 1f)
        try {
            backEvents.collect { drawerState.snapTo(start * (1f - it.progress)) }
            drawerState.close()
        } catch (e: CancellationException) {
            drawerState.open()
            throw e
        }
    }

    val spotlight = viewModel.spotlight
    val spotlightShown = animateSpotlight(spotlight)
    val showsSpotlight by remember { derivedStateOf { spotlight.isOpen || spotlightShown.value > 0f } }
    BackHandler(enabled = viewModel.homeEdit.isActive) { viewModel.homeEdit.finish() }
    BackHandler(enabled = spotlight.isOpen) { spotlight.close() }

    // Built just after Home is first drawn: building it when a swipe starts would drop frames.
    var pagesBuilt by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        repeat(3) { withFrameNanos {} }
        pagesBuilt = true
    }

    // Home, the calendar and StandBy lie side by side, in this order. How far page [index] is from
    // the middle of the screen, in screens.
    fun pageOffset(index: Int): Float =
        index - calendarState.progress.coerceIn(0f, 1f) - standbyState.progress.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .observeLauncherTouches(calendarState)
            .observeLauncherTouches(standbyState)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = pageOffset(0) * size.width
                    // Home steps back out of focus behind the search.
                    val blur = spotlightShown.value * SPOTLIGHT_BLUR.toPx()
                    renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Clamp) else null
                }
                .hiddenLayer(showsPage || showsSpotlight)
                .observeLauncherTouches(drawerState)
                .drawBehind {
                    drawRect(
                        crossFade(
                            homeBackground,
                            drawerBackground,
                            drawerState.progress.coerceIn(0f, 1f)
                        )
                    )
                }
        ) {
            val backdrop = LocalBackdrop.current
            if (backdrop != null && !enableWallpaper) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(-1f)
                        // A layer of its own: drawn once, whatever moves over it.
                        .graphicsLayer()
                        .drawBehind { backdrop.paint(this) }
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // The layer in front is on top, so only it receives touches.
                    .zIndex(if (showsDrawer) 0f else 1f)
                    .hiddenLayer(showsDrawer)
                    .graphicsLayer {
                        val progress = drawerState.progress
                        alpha = 1f - (progress / FADE_SPLIT).coerceIn(0f, 1f)
                        translationY = -progress * size.height * SLIDE_FRACTION
                    }
            ) {
                // A menu left open on the layer going to the back closes, as if its screen was left.
                CompositionLocalProvider(LocalBottomSheetsEnabled provides (!showsDrawer && !showsPage)) {
                    HomeScreen(
                        viewModel = viewModel,
                        drawerState = drawerState,
                        calendarState = calendarState,
                        active = !showsDrawer && !showsPage,
                        enableWallpaper = enableWallpaper,
                        statusBarVisible = statusBarVisible,
                        navigationBarVisible = navigationBarVisible,
                        onSettingsClick = onSettingsClick,
                        onScreenTimeDetailsClick = onScreenTimeDetailsClick
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(if (showsDrawer) 1f else 0f)
                    .hiddenLayer(!showsDrawer)
                    .graphicsLayer {
                        val progress = drawerState.progress
                        alpha = ((progress - FADE_SPLIT) / (1f - FADE_SPLIT)).coerceIn(0f, 1f)
                        translationY = (1f - progress) * size.height * SLIDE_FRACTION
                    }
            ) {
                // Rebuilt each time the drawer finishes closing, so the next open starts fresh (search,
                // scroll, keyboard, app menus), as a newly opened screen would.
                key(drawerState.session) {
                    CompositionLocalProvider(LocalBottomSheetsEnabled provides showsDrawer) {
                        AppDrawerScreen(
                            viewModel = viewModel,
                            drawerState = drawerState,
                            active = showsDrawer,
                            statusBarVisible = statusBarVisible,
                            navigationBarVisible = navigationBarVisible,
                            onSettingsClick = onSettingsClick
                        )
                    }
                }
            }
        }

        if (pagesBuilt) {
            val settings = calendarViewModel.settings
            val background = calendarBackground(settings.showWallpaper, settings.dim)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = pageOffset(1) * size.width
                    }
                    .hiddenLayer(!showsCalendar || showsStandBy)
                    .drawBehind { drawRect(background) }
                    .pageSwipes(own = calendarState, next = standbyState)
            ) {
                CalendarPage(
                    viewModel = calendarViewModel,
                    active = showsCalendar && !showsStandBy,
                    onClose = calendarState::close,
                    onSettingsClick = onCalendarSettingsClick
                )
            }
        }

        if (pagesBuilt) {
            val view = LocalView.current
            // When it closes by itself, the phone is not in use: back to Home, past the calendar.
            val host = remember(standbyState, calendarState) {
                StandByHost { standbyState.close(); calendarState.close() }
            }
            BackHandler(enabled = standbyState.isOpen, onBack = standbyState::close)
            DisposableEffect(view, showsStandBy) {
                view.keepScreenOn = showsStandBy
                onDispose { view.keepScreenOn = false }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = pageOffset(2) * size.width
                    }
                    .hiddenLayer(!showsStandBy)
                    .pageSwipes(own = standbyState)
                    .nestedScroll(remember(standbyState) { StandByExitConnection(standbyState) })
            ) {
                StandByRoot(
                    standbyViewModel.store, standbyViewModel.calendar, host, activity?.window, active = showsStandBy,
                    onTurn = { standbyViewModel.store.update { it.copy(landscape = !it.landscape) } },
                    onSettings = onStandBySettingsClick
                )
            }
        }

        if (showsSpotlight) {
            val state by viewModel.state.collectAsStateWithLifecycle()
            SpotlightLayer(
                spotlight = spotlight,
                shown = spotlightShown,
                results = viewModel::spotlightResults,
                veil = when {
                    !enableWallpaper -> MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                    state.lightTextOnWallpaper -> Color.Black.copy(alpha = 0.45f)
                    else -> Color.White.copy(alpha = 0.45f)
                },
                autoOpen = state.autoOpenApp,
                onLaunch = viewModel::launchApp
            )
        }
    }
}

/**
 * Keeps the layer behind out of reach of TalkBack, and of Tab and D-pad focus. Code can still
 * focus it (requestFocus enters with [FocusDirection.Enter]), so the drawer's keyboard can open
 * while the drawer is still fading in. The focus group stays either way, so the focused search
 * field keeps its focus when the layers swap.
 */
private fun Modifier.hiddenLayer(hidden: Boolean): Modifier =
    then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier)
        .focusProperties {
            if (hidden) {
                onEnter =
                    { if (requestedFocusDirection != FocusDirection.Enter) cancelFocusChange() }
            }
        }
        .focusGroup()

/**
 * Blends two backgrounds as two fading layers would. A plain lerp treats transparent as black,
 * so a fade between the wallpaper and a light surface would pass through gray.
 */
private fun crossFade(from: Color, to: Color, fraction: Float): Color {
    val fromAlpha = from.alpha * (1f - fraction)
    val toAlpha = to.alpha * fraction
    val alpha = fromAlpha + toAlpha
    if (alpha == 0f) return Color.Transparent
    // Each channel weighted by how opaque its layer is; never leaves 0..1.
    fun mix(fromChannel: Float, toChannel: Float) =
        (fromChannel * fromAlpha + toChannel * toAlpha) / alpha
    return Color(
        red = mix(from.red, to.red),
        green = mix(from.green, to.green),
        blue = mix(from.blue, to.blue),
        alpha = alpha.coerceAtMost(1f)
    )
}
