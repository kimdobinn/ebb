package dev.ebb.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minimo.launcher.R
import com.minimo.launcher.ui.entities.AppInfo
import com.minimo.launcher.ui.theme.LocalScreenMargin
import dev.ebb.ui.settingsTextSize
import kotlinx.coroutines.flow.first

/** Search over Home, after the Mac's Spotlight: one field, and only what matches it. */
@Stable
class Spotlight {
    var isOpen by mutableStateOf(false)
        private set
    val query = TextFieldState()

    fun open() {
        query.clearText()
        isOpen = true
    }

    fun close() {
        isOpen = false
    }

    companion object {
        const val MAX_RESULTS = 5
    }
}

/** The apps matching [query], best first: from the name's start, then a word's start, then the rest. */
fun spotlightOrder(query: String, matches: List<AppInfo>): List<AppInfo> = matches.sortedBy { app ->
    val name = app.name
    when {
        name.startsWith(query, ignoreCase = true) -> 0
        name.split(' ', '-', '.', '_').any { it.startsWith(query, ignoreCase = true) } -> 1
        else -> 2
    }
}

/** 0 closed, 1 open. The field takes typing from the first frame; only the look eases in. */
@Composable
fun animateSpotlight(spotlight: Spotlight): State<Float> = animateFloatAsState(
    if (spotlight.isOpen) 1f else 0f,
    tween(if (spotlight.isOpen) 160 else 110, easing = FastOutSlowInEasing), label = "spotlight"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpotlightLayer(
    spotlight: Spotlight,
    shown: State<Float>,
    /** Laid over Home behind it. */
    veil: Color,
    results: (query: String) -> List<AppInfo>,
    // Launch the only result without waiting for the keyboard's button.
    autoOpen: Boolean,
    onLaunch: (AppInfo) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val window = LocalWindowInfo.current
    val query = spotlight.query.text.toString().trim()
    val found = if (query.isEmpty()) emptyList() else results(query)

    fun launch(app: AppInfo) {
        keyboard?.hide()
        spotlight.close()
        onLaunch(app)
    }

    LaunchedEffect(spotlight.isOpen) {
        if (!spotlight.isOpen) {
            keyboard?.hide()
            return@LaunchedEffect
        }
        // Just back from an app, a keyboard asked for before the window has focus never shows.
        snapshotFlow { window.isWindowFocused }.first { it }
        focus.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(query) {
        if (autoOpen && spotlight.isOpen && found.size == 1) launch(found[0])
    }

    val textSize = settingsTextSize()
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shown.value }
            .background(veil)
            .pointerInput(spotlight) { detectTapGestures { spotlight.close() } }
            .semantics { paneTitle = "Search" }
            .windowInsetsPadding(WindowInsets.imeAnimationTarget),
        contentAlignment = Alignment.TopCenter
    ) {
        // A fixed place above the middle: the results and the keyboard both fit under it.
        val top = with(LocalDensity.current) {
            (window.containerSize.height * 0.21f).toDp()
        }
        Column(
            Modifier
                .padding(top = top, bottom = 12.dp)
                .padding(horizontal = LocalScreenMargin.current.coerceIn(20.dp, 40.dp))
                .widthIn(max = 520.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleX = 0.94f + 0.06f * shown.value
                    scaleY = scaleX
                }
                .shadow(28.dp, shape)
                .background(colors.surfaceContainerHighest, shape)
                .border(1.dp, colors.onSurface.copy(alpha = 0.14f), shape)
                .clip(shape)
                // Taps between the rows stay here.
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(R.drawable.ic_search), contentDescription = null,
                    tint = colors.onSurface.copy(alpha = 0.6f), modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(14.dp))
                val style = LocalTextStyle.current.copy(
                    fontSize = textSize * 1.15f, lineHeight = textSize * 1.5f, color = colors.onSurface
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (spotlight.query.text.isEmpty()) {
                        Text("Search", style = style, color = colors.onSurface.copy(alpha = 0.45f))
                    }
                    BasicTextField(
                        state = spotlight.query,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focus),
                        textStyle = style,
                        cursorBrush = SolidColor(colors.primary),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, autoCorrectEnabled = false),
                        onKeyboardAction = {
                            // Read afresh: the last letter may not have been drawn yet.
                            val typed = spotlight.query.text.toString().trim()
                            if (typed.isNotEmpty()) results(typed).firstOrNull()?.let(::launch)
                        }
                    )
                }
            }
            if (query.isNotEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.onSurface.copy(alpha = 0.12f))
                        .size(1.dp)
                )
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp)
                ) {
                    if (found.isEmpty()) {
                        Text(
                            "No matching app", fontSize = textSize * 0.85f,
                            color = colors.onSurface.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                    found.forEachIndexed { index, app ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                // The first is what the keyboard's button opens.
                                .background(colors.primary.copy(alpha = if (index == 0) 0.18f else 0f))
                                .clickable { launch(app) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                app.name, fontSize = textSize, lineHeight = textSize * 1.25f,
                                color = colors.onSurface, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                            )
                            if (app.isWorkProfile) {
                                Icon(
                                    painterResource(R.drawable.ic_work_profile),
                                    contentDescription = "Work", Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
