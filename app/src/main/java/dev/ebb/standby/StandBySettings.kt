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
enum class ClockStyle { DIGITAL, FLIP, ANALOG }
enum class WidgetKind { CALENDAR, BATTERY }
enum class NightMode(val label: String) { AUTO("Automatic"), ALWAYS("Always"), OFF("Off") }

/** What StandBy shows and when. */
data class StandBySettings(
    val clockStyle: ClockStyle = ClockStyle.DIGITAL,
    val widgetKind: WidgetKind = WidgetKind.CALENDAR,
    val use24Hour: Boolean = true,
    val accent: Int = Accents.keys.first(),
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
)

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
            clockStyle = enumOr(p[CLOCK_STYLE], d.clockStyle),
            widgetKind = enumOr(p[WIDGET_KIND], d.widgetKind),
            use24Hour = p[USE_24_HOUR] ?: d.use24Hour,
            accent = p[ACCENT] ?: d.accent,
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
        p[CLOCK_STYLE] = s.clockStyle.name
        p[WIDGET_KIND] = s.widgetKind.name
        p[USE_24_HOUR] = s.use24Hour
        p[ACCENT] = s.accent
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
