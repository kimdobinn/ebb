package dev.ebb.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimo.launcher.R
import com.minimo.launcher.ui.theme.LocalAppTextSize

// Every settings screen is made of these, so all of them follow the theme, font and text size.

/** Between the screen's margin and the text. */
val SettingsSpacing = 12.dp

// Past this, a name and its value no longer fit beside each other.
private val TEXT_SIZES = 16..28

@Composable
fun settingsTextSize(): TextUnit = LocalAppTextSize.current.coerceIn(TEXT_SIZES).sp

@Composable
fun settingsSmallTextSize(): TextUnit =
    (LocalAppTextSize.current.coerceIn(TEXT_SIZES) * 0.72f).coerceAtLeast(13f).sp

/** A screen's title and way back, over [content], which fills the rest. */
@Composable
fun SettingsFrame(
    title: String,
    onBackClick: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SettingsSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // The arrow itself lines up with the text below.
                IconButton(onClick = onBackClick, modifier = Modifier.offset(x = (-12).dp)) {
                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                }
                Spacer(Modifier.weight(1f))
                actions()
            }
            val size = settingsTextSize() * 1.7f
            Text(
                title,
                fontSize = size,
                lineHeight = size * 1.2f,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(horizontal = SettingsSpacing)
                    .padding(top = 8.dp, bottom = 16.dp)
                    .semantics { heading() }
            )
            content()
        }
    }
}

/** A [SettingsFrame] whose rows scroll. */
@Composable
fun SettingsPage(
    title: String,
    onBackClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    SettingsFrame(title, onBackClick) { SettingsScroll(Modifier.weight(1f), content) }
}

/** The scrolling rows of a [SettingsPage], for a page with something else beside them. */
@Composable
fun SettingsScroll(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Column(
        modifier
            .fillMaxWidth()
            .fadingEdges({ scroll.canScrollBackward }, { scroll.canScrollForward })
            .verticalScroll(scroll)
    ) {
        content()
        Spacer(
            Modifier
                .height(24.dp)
                .navigationBarsPadding()
        )
    }
}

/** What the rows below it are about. */
@Composable
fun SettingsSection(title: String) {
    Text(
        title,
        fontSize = settingsSmallTextSize(),
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(horizontal = SettingsSpacing)
            .padding(top = 28.dp, bottom = 4.dp)
            .semantics { heading() }
    )
}

/** A name, what it is set to, and [trailing]. */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    valueFont: FontFamily? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val size = settingsTextSize()
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsSpacing, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = size, lineHeight = size * 1.25f)
            if (!subtitle.isNullOrBlank()) SettingsNote(subtitle, Modifier.padding(top = 2.dp))
        }
        if (value != null) {
            Spacer(Modifier.width(16.dp))
            Text(
                value,
                fontSize = settingsSmallTextSize(),
                fontFamily = valueFont,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp)
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(16.dp))
            trailing()
        }
    }
}

/** Small, quiet text. */
@Composable
fun SettingsNote(text: String, modifier: Modifier = Modifier, color: Color? = null) {
    val size = settingsSmallTextSize()
    Text(
        text,
        fontSize = size,
        lineHeight = size * 1.35f,
        color = (color ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)),
        modifier = modifier
    )
}

@Composable
fun SettingsToggle(
    title: String,
    checked: Boolean,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit
) {
    SettingsRow(
        title = title,
        subtitle = subtitle,
        modifier = modifier.toggleable(checked, role = Role.Switch) { onToggle() },
        trailing = { SwitchMark(checked) }
    )
}

/** The switch as drawn: the row around it is what is tapped. */
@Composable
fun SwitchMark(checked: Boolean) {
    val colors = MaterialTheme.colorScheme
    val place by animateFloatAsState(if (checked) 1f else 0f, label = "switch")
    val track by animateColorAsState(
        if (checked) colors.primary else colors.onSurface.copy(alpha = 0.16f), label = "switch_track"
    )
    val knob by animateColorAsState(
        if (checked) colors.onPrimary else colors.onSurface.copy(alpha = 0.75f), label = "switch_knob"
    )
    Box(
        Modifier
            .size(40.dp, 24.dp)
            .drawBehind {
                drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
                val radius = size.height / 2 - 4.dp.toPx()
                val from = size.height / 2
                drawCircle(knob, radius, Offset(from + (size.width - 2 * from) * place, size.height / 2))
            }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSlider(
    title: String,
    value: Int,
    range: IntRange,
    unit: String = "",
    step: Int = 1,
    onChange: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column {
        SettingsRow(title, value = "$value$unit")
        Slider(
            value = value.toFloat(),
            onValueChange = { moved ->
                val snapped = range.first + Math.round((moved - range.first) / step) * step
                if (snapped != value) onChange(snapped)
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            thumb = {
                Box(
                    Modifier
                        .size(20.dp)
                        .background(colors.primary, CircleShape)
                )
            },
            track = { state ->
                val part = (state.value - state.valueRange.start) /
                        (state.valueRange.endInclusive - state.valueRange.start)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .drawBehind {
                            val round = CornerRadius(size.height / 2)
                            drawRoundRect(colors.onSurface.copy(alpha = 0.18f), cornerRadius = round)
                            drawRoundRect(
                                colors.primary, size = Size(size.width * part, size.height),
                                cornerRadius = round
                            )
                        }
                )
            },
            modifier = Modifier
                .padding(horizontal = SettingsSpacing)
                .offset(y = (-8).dp)
                .height(36.dp)
        )
    }
}

/** One of [options], which open under the row when it is tapped. */
@Composable
fun <T> SettingsChoice(
    title: String,
    selected: T?,
    options: List<T>,
    label: (T) -> String,
    subtitle: String? = null,
    font: @Composable (T) -> FontFamily? = { null },
    leading: (@Composable (T) -> Unit)? = null,
    onSelect: (T) -> Unit
) {
    // By place, as null can be an option too.
    val current = options.indexOf(selected)
    SettingsOptions(
        title = title,
        subtitle = subtitle,
        value = if (current < 0) "" else label(options[current]),
        valueFont = if (current < 0) null else font(options[current])
    ) { close ->
        options.forEach { option ->
            Pill(
                label(option), option == selected, font = font(option),
                leading = leading?.let { { it(option) } }
            ) {
                onSelect(option)
                close()
            }
        }
    }
}

/** A row that opens [pills] under it. */
@Composable
fun SettingsOptions(
    title: String,
    value: String,
    subtitle: String? = null,
    valueFont: FontFamily? = null,
    pills: @Composable (close: () -> Unit) -> Unit
) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Column {
        SettingsRow(
            title, subtitle = subtitle, value = value, valueFont = valueFont,
            modifier = Modifier
                .clickable(role = Role.DropdownList) { open = !open }
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
        )
        AnimatedVisibility(open) {
            FlowRow(
                Modifier.padding(start = SettingsSpacing, end = SettingsSpacing, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) { pills { open = false } }
        }
    }
}

@Composable
fun Pill(
    text: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    font: FontFamily? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (selected) colors.primary else colors.onSurface.copy(alpha = 0.09f))
            .selectable(selected, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text,
            fontSize = settingsSmallTextSize(),
            fontFamily = font,
            color = (if (selected) colors.onPrimary else colors.onSurface)
                .copy(alpha = if (enabled) 1f else 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A round sample of [color]. */
@Composable
fun ColorDot(color: Color, size: Dp = 28.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    )
}

/** Fades what scrolls out at the top and bottom instead of cutting it. */
fun Modifier.fadingEdges(
    above: () -> Boolean,
    below: () -> Boolean,
    height: Dp = 28.dp
): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val edge = height.toPx()
        if (above()) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, edge),
                size = Size(size.width, edge), blendMode = BlendMode.DstIn
            )
        }
        if (below()) {
            val top = size.height - edge
            drawRect(
                Brush.verticalGradient(listOf(Color.Black, Color.Transparent), top, size.height),
                topLeft = Offset(0f, top), size = Size(size.width, edge), blendMode = BlendMode.DstIn
            )
        }
    }

/** Lays out [by] wider on both sides than its place, for a row inside an already padded list. */
fun Modifier.layoutWider(by: Dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable = measurable.measure(constraints.copy(
        minWidth = 0, maxWidth = constraints.maxWidth + 2 * extra
    ))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}
