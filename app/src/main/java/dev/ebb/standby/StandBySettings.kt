package dev.ebb.standby

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class Page(val label: String, val about: String) {
    CLOCK("Clock", "Digital, split-flap or analog"),
    WIDGETS("Widgets", "The clock beside Glance's next days or the battery"),
    PHOTOS("Photos", "A slideshow of a folder you choose")
}
enum class ClockStyle(val label: String) { DIGITAL("Digits"), FLIP("Flip"), ANALOG("Analog") }
enum class WidgetKind { CALENDAR, BATTERY }
enum class NightMode(val label: String) { AUTO("Automatic"), ALWAYS("Always"), OFF("Off") }

/** What StandBy shows and when. */
data class StandBySettings(
    val theme: StandByTheme = StandByTheme.CLASSIC,
    val clockStyle: ClockStyle = ClockStyle.DIGITAL,
    /** One of ebb's fonts, one the user added, or empty for the phone's own. */
    val font: String = "",
    /** A colour (ARGB) in place of the theme's accent. */
    val accent: Int? = null,
    /** See [StandByTheme.colorClock]. */
    val colorClock: Boolean = true,
    /** The clock's size in percent of what fits. */
    val clockSize: Int = 100,
    val showDate: Boolean = true,
    val showBattery: Boolean = false,
    /** Today in Glance under the upright clock. */
    val showToday: Boolean = true,
    /** Beside Home. Turned only by hand, never by how the phone is held. */
    val landscape: Boolean = false,
    /** The same for the screen saver, which is used elsewhere: on a charger. */
    val dreamLandscape: Boolean = true,
    /** Landscape with the phone's other long edge up. */
    val flipped: Boolean = false,
    val widgetKind: WidgetKind = WidgetKind.CALENDAR,
    val use24Hour: Boolean = true,
    val pages: Set<Page> = Page.entries.toSet(),
    val lastPage: Page = Page.CLOCK,
    val nightMode: NightMode = NightMode.AUTO,
    /** The tree URI of the folder picked for the slideshow. */
    val photoFolder: String? = null,
    /** Start StandBy when the phone wakes locked, in landscape and still. */
    val autoStart: Boolean = false,
    /** Off power: minutes without a touch before the screen is let go to sleep (0 = never). */
    val batteryTimeoutMinutes: Int = 30,
    /** Off power: StandBy closes at or below this charge. */
    val minBatteryPercent: Int = 20,
) {
    /** Dressed in [theme], dropping what was changed about the last one. */
    fun with(theme: StandByTheme) = copy(
        theme = theme, clockStyle = theme.clock, font = theme.font, accent = null,
        colorClock = theme.colorClock
    )
}

val CLOCK_SIZE_RANGE = 50..100

/** The accent colours offered in settings (ARGB). */
val Accents = mapOf(
    0xFFFF9F0A to "Orange", 0xFFFFFFFF to "White", 0xFF30D158 to "Green", 0xFF64D2FF to "Sky",
    0xFF0A84FF to "Blue", 0xFFBF5AF2 to "Purple", 0xFFFF375F to "Red", 0xFFFFD60A to "Yellow"
).mapKeys { it.key.toInt() }

private val Context.dataStore by preferencesDataStore("standby")

@Singleton
class StandByStore @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.dataStore

    // A change is saved even when the screen it was made on is left at once.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings: Flow<StandBySettings> = store.data.map(::read).distinctUntilChanged()

    fun update(transform: (StandBySettings) -> StandBySettings) {
        scope.launch { store.edit { write(it, transform(read(it))) } }
    }

    private fun read(p: Preferences): StandBySettings {
        val d = StandBySettings()
        return StandBySettings(
            theme = enumOr(p[THEME], d.theme),
            clockStyle = enumOr(p[CLOCK_STYLE], d.clockStyle),
            font = p[FONT] ?: d.font,
            accent = p[ACCENT],
            colorClock = p[COLOR_CLOCK] ?: d.colorClock,
            clockSize = (p[CLOCK_SIZE] ?: d.clockSize).coerceIn(CLOCK_SIZE_RANGE),
            showDate = p[SHOW_DATE] ?: d.showDate,
            showBattery = p[SHOW_BATTERY] ?: d.showBattery,
            showToday = p[SHOW_TODAY] ?: d.showToday,
            landscape = p[LANDSCAPE] ?: d.landscape,
            dreamLandscape = p[DREAM_LANDSCAPE] ?: d.dreamLandscape,
            flipped = p[FLIPPED] ?: d.flipped,
            widgetKind = enumOr(p[WIDGET_KIND], d.widgetKind),
            use24Hour = p[USE_24_HOUR] ?: d.use24Hour,
            pages = p[PAGES]?.mapNotNull { name -> Page.entries.firstOrNull { it.name == name } }?.toSet() ?: d.pages,
            lastPage = enumOr(p[LAST_PAGE], d.lastPage),
            nightMode = enumOr(p[NIGHT_MODE], d.nightMode),
            photoFolder = p[PHOTO_FOLDER],
            autoStart = p[AUTO_START] ?: d.autoStart,
            batteryTimeoutMinutes = p[BATTERY_TIMEOUT] ?: d.batteryTimeoutMinutes,
            minBatteryPercent = p[MIN_BATTERY] ?: d.minBatteryPercent,
        )
    }

    private fun write(p: MutablePreferences, s: StandBySettings) {
        p[THEME] = s.theme.name
        p[CLOCK_STYLE] = s.clockStyle.name
        p[FONT] = s.font
        if (s.accent == null) p.remove(ACCENT) else p[ACCENT] = s.accent
        p[COLOR_CLOCK] = s.colorClock
        p[CLOCK_SIZE] = s.clockSize
        p[SHOW_DATE] = s.showDate
        p[SHOW_BATTERY] = s.showBattery
        p[SHOW_TODAY] = s.showToday
        p[LANDSCAPE] = s.landscape
        p[DREAM_LANDSCAPE] = s.dreamLandscape
        p[FLIPPED] = s.flipped
        p[WIDGET_KIND] = s.widgetKind.name
        p[USE_24_HOUR] = s.use24Hour
        p[PAGES] = s.pages.map { it.name }.toSet()
        p[LAST_PAGE] = s.lastPage.name
        p[NIGHT_MODE] = s.nightMode.name
        if (s.photoFolder == null) p.remove(PHOTO_FOLDER) else p[PHOTO_FOLDER] = s.photoFolder
        p[AUTO_START] = s.autoStart
        p[BATTERY_TIMEOUT] = s.batteryTimeoutMinutes
        p[MIN_BATTERY] = s.minBatteryPercent
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val FONT = stringPreferencesKey("font")
        val COLOR_CLOCK = booleanPreferencesKey("color_clock")
        val CLOCK_SIZE = intPreferencesKey("clock_size")
        val SHOW_DATE = booleanPreferencesKey("show_date")
        val SHOW_BATTERY = booleanPreferencesKey("show_battery")
        val SHOW_TODAY = booleanPreferencesKey("show_today")
        val LANDSCAPE = booleanPreferencesKey("landscape")
        val DREAM_LANDSCAPE = booleanPreferencesKey("dream_landscape")
        val FLIPPED = booleanPreferencesKey("flipped")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val WIDGET_KIND = stringPreferencesKey("widget_kind")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val ACCENT = intPreferencesKey("accent")
        val PAGES = stringSetPreferencesKey("pages")
        val LAST_PAGE = stringPreferencesKey("last_page")
        val NIGHT_MODE = stringPreferencesKey("night_mode")
        val PHOTO_FOLDER = stringPreferencesKey("photo_folder")
        val AUTO_START = booleanPreferencesKey("auto_start")
        val BATTERY_TIMEOUT = intPreferencesKey("battery_timeout_minutes")
        val MIN_BATTERY = intPreferencesKey("min_battery_percent")
    }
}
