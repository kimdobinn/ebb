package dev.ebb.standby

import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.min
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

/** A slow slideshow of the picked folder, in a new order each time. Tap for the next photo. */
@Composable
fun PhotosPage(settings: StandBySettings, now: LocalDateTime) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val folder = settings.photoFolder
    val photos by produceState<List<Uri>?>(null, folder) {
        value = if (folder == null) emptyList() else withContext(Dispatchers.IO) { Photos.list(context, Uri.parse(folder)).shuffled() }
    }
    val list = photos ?: return
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            BasicText(
                if (folder == null) "Pick a photo folder in ebb's StandBy settings." else "There are no photos in the picked folder.",
                style = clockText(20.dp, palette.secondary, FontWeight.Medium).copy(textAlign = TextAlign.Center),
            )
        }
        return
    }
    var index by remember(list) { mutableIntStateOf(0) }
    LaunchedEffect(list, index) {
        if (list.size > 1) {
            delay(PHOTO_MS)
            index = (index + 1) % list.size
        }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(28.dp))
            .pointerInput(list) { detectTapGestures { index = (index + 1) % list.size } },
    ) {
        val shortSide = with(LocalDensity.current) { min(maxWidth, maxHeight).roundToPx() }
        // The last photo stays until the next one is read.
        val shown by produceState<ImageBitmap?>(null, list[index], shortSide) {
            value = withContext(Dispatchers.IO) { Photos.load(context, list[index], shortSide) } ?: value
        }
        Crossfade(targetState = shown, animationSpec = tween(2500), label = "photo") { photo ->
            if (photo != null) Image(
                photo,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                colorFilter = palette.imageFilter
            )
        }
        // The time stays readable over any photo.
        val timeSize = (maxHeight * 0.17f).coerceIn(28.dp, 72.dp)
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(timeSize * 3)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)))),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = timeSize * 0.45f, bottom = timeSize * 0.4f)) {
            BasicText(Format.time(now, settings.use24Hour), style = clockText(timeSize, palette.primary))
            Spacer(Modifier.height(timeSize * 0.14f))
            BasicText(Format.date(now), style = clockText(timeSize * 0.3f, palette.primary, FontWeight.SemiBold))
        }
    }
}

private const val PHOTO_MS = 30_000L
