package dev.ebb.settings

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimo.launcher.R
import com.minimo.launcher.data.CustomFont
import com.minimo.launcher.ui.settings.customisation.CustomisationState
import com.minimo.launcher.ui.settings.customisation.CustomisationViewModel
import com.minimo.launcher.ui.theme.CustomColors
import com.minimo.launcher.ui.theme.ThemeMode
import com.minimo.launcher.ui.theme.rememberFontFamily
import com.minimo.launcher.ui.theme.themeColorScheme
import com.minimo.launcher.utils.Constants
import com.minimo.launcher.utils.IconPackOption
import com.minimo.launcher.utils.StringUtils
import dev.ebb.home.HomeLayout
import dev.ebb.home.StackedClock
import dev.ebb.ui.ColorRow
import dev.ebb.ui.LocalBackdrop
import dev.ebb.ui.EbbFonts
import dev.ebb.ui.FontStyleGroup
import dev.ebb.ui.SettingsChoice
import dev.ebb.ui.SettingsFrame
import dev.ebb.ui.SettingsPage
import dev.ebb.ui.SettingsRow
import dev.ebb.ui.SettingsSection
import dev.ebb.ui.SettingsSlider
import dev.ebb.ui.SettingsSpacing
import dev.ebb.ui.SettingsToggle
import dev.ebb.ui.fadingEdges
import dev.ebb.ui.layoutWider
import dev.ebb.ui.settingsSmallTextSize
import dev.ebb.ui.settingsTextSize

/** Theme, font, sizes, margin, wallpaper and icons. */
@Composable
fun AppearanceScreen(
    viewModel: CustomisationViewModel,
    onBackClick: () -> Unit,
    onThemeClick: () -> Unit,
    onFontClick: () -> Unit,
    onLayoutClick: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        // Picks up packs installed or removed while the user was away from this screen.
        viewModel.refreshIconPacks()
        onStopOrDispose { }
    }

    SettingsPage("Appearance", onBackClick) {
        if (!state.initialLoaded) return@SettingsPage
        SettingsRow(
            stringResource(R.string.theme),
            value = StringUtils.themeModeText(context, state.themeMode),
            modifier = Modifier.clickable(onClick = onThemeClick)
        )
        SettingsRow(
            stringResource(R.string.font),
            value = fontLabel(state.fontPreference, state.customFonts),
            valueFont = rememberFontFamily(state.fontPreference),
            modifier = Modifier.clickable(onClick = onFontClick)
        )
        SettingsRow(
            "Home Layout", value = state.homeLayout.label,
            modifier = Modifier.clickable(onClick = onLayoutClick)
        )
        SettingsSlider(
            stringResource(R.string.text_size), state.textSize.toInt(),
            Constants.HOME_TEXT_SIZE_RANGE, onChange = viewModel::onTextSizeChanged
        )
        SettingsSlider(
            "Clock Size", state.clockSize, Constants.CLOCK_SIZE_RANGE, step = 4,
            onChange = viewModel::onClockSizeChanged
        )
        SettingsSlider(
            stringResource(R.string.screen_margin), state.screenMargin,
            Constants.SCREEN_MARGIN_RANGE, step = 4, onChange = viewModel::onScreenMarginChanged
        )
        SettingsToggle(
            stringResource(R.string.wallpaper), state.showWallpaper,
            subtitle = "Show the phone's wallpaper instead of the theme's background. Choosing a theme turns this off.",
            onToggle = viewModel::onToggleWallpaper
        )
        SettingsToggle(
            stringResource(R.string.app_icons), state.showAppIcons,
            onToggle = viewModel::onToggleAppIcons
        )
        if (state.showAppIcons) IconPacks(state, viewModel::onIconPackChanged)
    }
}

@Composable
private fun IconPacks(state: CustomisationState, onSelect: (String) -> Unit) {
    val default = stringResource(R.string.default_app)
    val loading = stringResource(R.string.loading)
    val packs = state.iconPacks.associateBy { it.packageName }
    SettingsChoice(
        title = stringResource(R.string.icon_pack),
        subtitle = stringResource(R.string.icon_pack_description),
        selected = state.iconPack,
        options = listOf("") + packs.keys,
        label = { pack ->
            when {
                pack.isEmpty() -> default
                pack in packs -> packs.getValue(pack).name
                state.loadingIconPacks -> loading
                else -> default
            }
        },
        leading = { pack ->
            val icon = packs[pack]?.icon
            if (icon != null) {
                Image(icon, contentDescription = null, Modifier.size(IconPackOption.ICON_SIZE_DP.dp))
            }
        },
        onSelect = onSelect
    )
}

@Composable
private fun fontLabel(font: String, customFonts: List<CustomFont>): String =
    customFonts.firstOrNull { it.value == font }?.name
        ?: font.takeIf { name -> EbbFonts.any { it.name == name } }
        ?: stringResource(R.string.system)

private val BasicThemes = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark, ThemeMode.Custom)
private val SceneThemes = ThemeMode.entries.filter { it.backdrop != null }
private val QuietThemes = ThemeMode.entries.filter { it.preset?.quiet == true }
private val ColorThemes =
    ThemeMode.entries - BasicThemes.toSet() - SceneThemes.toSet() - QuietThemes.toSet()

/** Every theme as a small picture of Home. */
@Composable
fun ThemeScreen(viewModel: CustomisationViewModel, onBackClick: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shown = MaterialTheme.colorScheme
    val selected = state.themeMode ?: ThemeMode.System
    val customColors = state.customColors ?: CustomColors.Default

    fun choose(theme: ThemeMode) {
        // A custom theme starts from the one it replaces.
        if (theme == ThemeMode.Custom && state.customColors == null) {
            viewModel.onCustomColorsChanged(CustomColors(shown.surface, shown.onSurface, shown.primary))
        }
        viewModel.onThemeModeChanged(theme)
    }

    SettingsFrame(stringResource(R.string.theme), onBackClick) {
        if (!state.initialLoaded) return@SettingsFrame
        val grid = rememberLazyGridState()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(116.dp),
            state = grid,
            modifier = Modifier
                .weight(1f)
                .fadingEdges({ grid.canScrollBackward }, { grid.canScrollForward }),
            contentPadding = listPadding(horizontal = SettingsSpacing),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            fun section(title: String, themes: List<ThemeMode>) {
                wide(title) { Box(Modifier.offsetToEdge()) { SettingsSection(title) } }
                items(themes, key = { it.name }) { theme ->
                    ThemeCard(theme, theme == selected, state.blackTheme, customColors) { choose(theme) }
                }
            }
            section("Basic", BasicThemes)
            if (selected == ThemeMode.Custom) wide("colors") {
                Column(Modifier.offsetToEdge()) {
                    ColorRow(stringResource(R.string.background_color), customColors.background) {
                        viewModel.onCustomColorsChanged(customColors.copy(background = it))
                    }
                    ColorRow(stringResource(R.string.text_color), customColors.text) {
                        viewModel.onCustomColorsChanged(customColors.copy(text = it))
                    }
                    ColorRow(stringResource(R.string.accent_color), customColors.accent) {
                        viewModel.onCustomColorsChanged(customColors.copy(accent = it))
                    }
                }
            }
            if (selected == ThemeMode.System || selected == ThemeMode.Dark) wide("black") {
                Box(Modifier.offsetToEdge()) {
                    SettingsToggle(
                        stringResource(R.string.black_theme), state.blackTheme,
                        subtitle = stringResource(R.string.applied_only_when_the_app_theme_is_in_dark_mode),
                        onToggle = viewModel::onToggleBlackTheme
                    )
                }
            }
            section("Paper & Ink", QuietThemes)
            section("Scenes", SceneThemes)
            section("Colors", ColorThemes)
        }
    }
}

private fun LazyGridScope.wide(
    key: String, content: @Composable () -> Unit
) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

// Rows bring their own spacing, which the grid already has.
private fun Modifier.offsetToEdge() = layoutWider(SettingsSpacing)

@Composable
private fun ThemeCard(
    theme: ThemeMode,
    selected: Boolean,
    blackTheme: Boolean,
    customColors: CustomColors,
    onClick: () -> Unit
) {
    val colors = themeColorScheme(theme, blackTheme, useDynamicTheme = false, customColors)
    val outline = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val backdrop = theme.backdrop
    val name = StringUtils.themeModeText(LocalContext.current, theme)
    Column(Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)) {
        Column(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) outline.primary else outline.onSurface.copy(alpha = 0.2f), shape
                )
                .padding(if (selected) 5.dp else 0.dp)
                .clip(shape)
                .background(colors.surface)
                .drawBehind { backdrop?.paint?.invoke(this) }
                .padding(start = 14.dp, top = 16.dp)
        ) {
            Text("9:41", fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text("Sat, Dec 26", fontSize = 9.sp, lineHeight = 12.sp, color = colors.primary)
            listOf("Phone", "Notes", "Music").forEachIndexed { i, app ->
                Text(
                    app, fontSize = 11.sp, lineHeight = 14.sp, color = colors.onSurface,
                    modifier = Modifier.padding(top = if (i == 0) 16.dp else 7.dp)
                )
            }
        }
        Text(
            name,
            fontSize = settingsSmallTextSize(),
            fontWeight = if (selected) FontWeight.Bold else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, top = 6.dp, bottom = 4.dp)
        )
    }
}

/** Every layout of Home as a small picture, in the theme and font as they are. */
@Composable
fun LayoutScreen(viewModel: CustomisationViewModel, onBackClick: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsFrame("Home Layout", onBackClick) {
        if (!state.initialLoaded) return@SettingsFrame
        LazyVerticalGrid(
            columns = GridCells.Adaptive(116.dp),
            modifier = Modifier.weight(1f),
            contentPadding = listPadding(horizontal = SettingsSpacing),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(HomeLayout.entries, key = { it.name }) { layout ->
                LayoutCard(layout, layout == state.homeLayout, state.showAppIcons) {
                    viewModel.onHomeLayoutChanged(layout)
                }
            }
        }
    }
}

@Composable
private fun LayoutCard(layout: HomeLayout, selected: Boolean, icons: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val backdrop = LocalBackdrop.current
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)) {
        Column(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.52f)
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) colors.primary else colors.onSurface.copy(alpha = 0.2f), shape
                )
                .padding(if (selected) 5.dp else 0.dp)
                .clip(shape)
                .background(colors.surface)
                .drawBehind { backdrop?.paint?.invoke(this) }
                .padding(horizontal = 14.dp, vertical = 18.dp)
        ) {
            val clock = 28 * layout.clockScale
            if (layout == HomeLayout.Stacked) {
                StackedClock(
                    "09", "41", clock.sp, maxHeight = 100.dp, LocalTextStyle.current.fontFamily,
                    colors.onSurface, shadow = null, description = "9:41"
                )
                Spacer(Modifier.height(5.dp))
            } else {
                Text(
                    "9:41", fontSize = clock.sp, lineHeight = clock.sp * 1.1f,
                    fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false
                )
            }
            Text(
                "Sat, 26 December", fontSize = 8.sp, lineHeight = 11.sp, maxLines = 1, softWrap = false,
                color = colors.onSurface.copy(alpha = layout.dateAlpha)
            )
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(
                    7.dp, if (layout == HomeLayout.Classic) Alignment.CenterVertically else Alignment.Bottom
                )
            ) {
                listOf("Phone", "Messages", "Maps", "Notes", "Music").forEach { app ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (icons) Box(
                            Modifier
                                .padding(end = 6.dp)
                                .size(11.dp)
                                .background(colors.onSurface.copy(alpha = 0.3f), CircleShape)
                        )
                        Text(app, fontSize = 10.sp, lineHeight = 12.sp)
                    }
                }
            }
        }
        Text(
            layout.label,
            fontSize = settingsSmallTextSize(),
            fontWeight = if (selected) FontWeight.Bold else null,
            modifier = Modifier.padding(start = 2.dp, top = 6.dp, bottom = 4.dp)
        )
    }
}

/** Every font, each written in itself. */
@Composable
fun FontScreen(viewModel: CustomisationViewModel, onBackClick: () -> Unit) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<CustomFont?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importFont(uri)
    }
    LaunchedEffect(state.fontError) {
        state.fontError?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.clearFontError()
        }
    }

    SettingsFrame(stringResource(R.string.font), onBackClick) {
        if (!state.initialLoaded) return@SettingsFrame
        val list = rememberLazyListState()
        val selected = state.fontPreference
        LazyColumn(
            state = list,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .fadingEdges({ list.canScrollBackward }, { list.canScrollForward }),
            contentPadding = listPadding(horizontal = 0.dp)
        ) {
            item("system") {
                FontRow(stringResource(R.string.system), FontFamily.Default, selected.isEmpty()) {
                    viewModel.onFontPreferenceChanged("")
                }
            }
            FontStyleGroup.entries.forEach { group ->
                item(group.name) { SettingsSection(group.label) }
                items(EbbFonts.filter { it.group == group }, key = { it.name }) { font ->
                    FontRow(
                        font.name, font.family, selected == font.name,
                        sample = if (group == FontStyleGroup.Korean) "가나다" else "9:41"
                    ) {
                        viewModel.onFontPreferenceChanged(font.name)
                    }
                }
            }
            item("yours") { SettingsSection("Your own") }
            items(state.customFonts, key = { it.value }) { font ->
                FontRow(
                    font.name, rememberFontFamily(font.value), selected == font.value,
                    onDelete = { toDelete = font }.takeIf { !state.importingFont }
                ) { viewModel.onFontPreferenceChanged(font.value) }
            }
            item("add") {
                SettingsRow(
                    stringResource(if (state.importingFont) R.string.importing_font else R.string.add_font),
                    modifier = Modifier.clickable(enabled = !state.importingFont) {
                        try {
                            // Providers often report TTF files as generic binary data; validate after selection.
                            picker.launch(arrayOf("*/*"))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, R.string.font_picker_unavailable, Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
        }
    }

    toDelete?.let { font ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_font)) },
            text = { Text(stringResource(R.string.delete_font_confirmation, font.name)) },
            confirmButton = {
                TextButton(onClick = { toDelete = null; viewModel.deleteFont(font) }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun FontRow(
    name: String,
    family: FontFamily?,
    selected: Boolean,
    sample: String = "9:41",
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val size = settingsTextSize() * 1.15f
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = SettingsSpacing, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            name, fontFamily = family, fontSize = size, lineHeight = size * 1.25f,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else null,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.delete_font))
            }
        }
        Text(
            sample, fontFamily = family, fontSize = settingsTextSize() * 0.9f, maxLines = 1,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 12.dp)
        )
        if (selected) {
            Box(
                Modifier
                    .padding(start = 10.dp)
                    .size(8.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }
    }
}

@Composable
internal fun listPadding(horizontal: Dp): PaddingValues {
    val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(start = horizontal, end = horizontal, bottom = navigation + 24.dp)
}
