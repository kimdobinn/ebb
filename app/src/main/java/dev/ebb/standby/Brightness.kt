package dev.ebb.standby

import android.content.Context
import android.provider.Settings
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt
import kotlinx.coroutines.delay

/** The finger's way from the darkest to the brightest. */
private val FULL_DRAG = 320.dp

/**
 * StandBy's own brightness, set by dragging up or down. Until then, and again once StandBy is
 * left, the brightness is the phone's.
 */
@Stable
class StandByBrightness(private val context: Context, level: Float) {
    /** On a scale that looks even to the eye, 0 to 1; [PHONE] while it is the phone's. */
    var level by mutableFloatStateOf(level)
        private set
    var dragging by mutableStateOf(false)
        internal set

    /** Whether the finger is on the left half: the bar then shows on the right. */
    internal var fromLeft by mutableStateOf(false)

    fun changeBy(amount: Float) {
        val from = if (level == PHONE) phoneLevel(context) else level
        level = (from + amount).coerceIn(0f, 1f)
    }

    fun reset() {
        level = PHONE
    }

    companion object {
        const val PHONE = -1f
    }
}

/** Sets [window] to the brightness chosen while StandBy is [active]. */
@Composable
fun rememberStandByBrightness(window: Window?, active: Boolean): StandByBrightness {
    val context = LocalContext.current
    // Kept while StandBy's settings are open.
    var saved by rememberSaveable { mutableFloatStateOf(StandByBrightness.PHONE) }
    val brightness = remember(context) { StandByBrightness(context, saved) }
    val level = brightness.level
    LaunchedEffect(level) { saved = level }
    LaunchedEffect(active) { if (!active) brightness.reset() }
    if (active && level != StandByBrightness.PHONE) {
        LaunchedEffect(window, level) { window?.setBrightness(Backlight.of(level)) }
        DisposableEffect(window) {
            onDispose { window?.setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) }
        }
    }
    return brightness
}

private fun Window.setBrightness(value: Float) {
    attributes = attributes.apply { screenBrightness = value }
    // An activity passes this on by itself, a screen saver doesn't.
    if (decorView.isAttachedToWindow) windowManager.updateViewLayout(decorView, attributes)
}

/** Where the phone's own brightness is now; Android keeps this up to date on automatic too. */
private fun phoneLevel(context: Context): Float {
    val setting = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    return Backlight.level((setting - 1) / 254f)
}

/**
 * Between the screen's power, 0 to 1, and how bright it looks. The curve is the one behind
 * Android's own slider (hybrid log-gamma); without it the dark half would pass in a few dp.
 */
internal object Backlight {
    private const val A = 0.17883277f
    private const val B = 0.28466892f
    private const val C = 0.55991073f

    /** Zero may mean "off" to a phone. */
    private const val DARKEST = 1f / 255

    fun of(level: Float): Float {
        val x = level.coerceIn(0f, 1f)
        val light = if (x <= 0.5f) x * x * 4 else exp((x - C) / A) + B
        return (light / 12).coerceIn(DARKEST, 1f)
    }

    fun level(power: Float): Float {
        val light = power.coerceIn(0f, 1f) * 12
        return (if (light <= 1f) sqrt(light) / 2 else A * ln(light - B) + C).coerceIn(0f, 1f)
    }
}

/** Dragging up makes StandBy brighter, dragging down darker, from wherever it starts. */
internal fun Modifier.brightnessDrag(brightness: StandByBrightness): Modifier =
    pointerInput(brightness) {
        val full = FULL_DRAG.toPx()
        detectVerticalDragGestures(
            onDragStart = {
                brightness.fromLeft = it.x < size.width / 2
                brightness.dragging = true
            },
            onDragEnd = { brightness.dragging = false },
            onDragCancel = { brightness.dragging = false }
        ) { change, amount ->
            change.consume()
            brightness.changeBy(-amount / full)
        }
    }

/** How bright it is, on the side the finger is not on, while it is being changed. */
@Composable
internal fun BoxScope.BrightnessBar(brightness: StandByBrightness) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(brightness.dragging) {
        if (!brightness.dragging) delay(500)
        shown = brightness.dragging
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(200), label = "brightness")
    if (alpha == 0f) return
    val palette = LocalPalette.current
    Box(
        Modifier
            .align(if (brightness.fromLeft) Alignment.CenterEnd else Alignment.CenterStart)
            .graphicsLayer { this.alpha = alpha }
            .padding(horizontal = 14.dp)
            // Stands out from digits of the same colour, and from a photo.
            .background(palette.background, CircleShape)
            .border(1.dp, palette.primary.copy(alpha = 0.3f), CircleShape)
            .padding(12.dp)
            .size(8.dp, 160.dp)
            .clip(CircleShape)
            .background(palette.primary.copy(alpha = 0.25f)),
        Alignment.BottomCenter
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(brightness.level.coerceAtLeast(0f)).background(palette.primary))
    }
}
