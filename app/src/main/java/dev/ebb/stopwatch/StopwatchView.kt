package dev.ebb.stopwatch

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.minimo.launcher.R
import com.minimo.launcher.ui.components.ShadowedIcon
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** Home's stopwatch: the time, start or pause, and reset once there is something to reset. */
@Composable
fun StopwatchView(
    horizontalAlignment: Alignment.Horizontal,
    textColor: Color,
    textShadow: Shadow?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val stopwatch = remember { Stopwatch.get(context) }
    val isRunning = stopwatch.isRunning
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(isRunning, lifecycleOwner) {
        // Ticks only while it can be seen, just as each second turns.
        if (isRunning) lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = System.currentTimeMillis()
                delay((1000 - stopwatch.elapsed(now) % 1000).milliseconds)
            }
        }
    }

    @Composable
    fun button(@DrawableRes icon: Int, description: String, onClick: () -> Unit) = Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        ShadowedIcon(iconRes = icon, size = 22.dp, tint = textColor, shadow = textShadow)
    }

    Row(
        modifier
            .fillMaxWidth()
            .wrapContentWidth(horizontalAlignment),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stopwatchText(stopwatch.elapsed(now)),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            style = LocalTextStyle.current.copy(shadow = textShadow, fontFeatureSettings = "tnum")
        )
        if (isRunning) {
            button(R.drawable.ic_pause, "Pause stopwatch", stopwatch::pause)
        } else {
            button(R.drawable.ic_play, "Start stopwatch", stopwatch::start)
        }
        if (!stopwatch.isReset) button(R.drawable.ic_close, "Reset stopwatch", stopwatch::reset)
    }
}
