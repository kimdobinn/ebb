package dev.ebb.calendar

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CalendarModule {
    // Outlives any screen: saving and sending go on after the launcher is left.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun preferences(context: Context): SharedPreferences =
        context.getSharedPreferences("calendar", Context.MODE_PRIVATE)

    @Provides
    @Singleton
    fun store(@ApplicationContext context: Context) = CalendarStore(
        file = CalendarFile(File(context.filesDir, "calendar.json"), scope),
        deviceId = deviceId(preferences(context)),
        scope = scope
    )

    private fun deviceId(preferences: SharedPreferences): String =
        preferences.getString("device_id", null)
            ?: "android-${UUID.randomUUID()}".also { preferences.edit { putString("device_id", it) } }

    @Provides
    @Singleton
    fun settings(@ApplicationContext context: Context) = CalendarSettings(preferences(context))

    @Provides
    @Singleton
    fun sync(
        @ApplicationContext context: Context,
        store: CalendarStore,
        settings: CalendarSettings
    ) = CalendarSync(context, store, settings, scope, preferences(context))
}

/** Hands the calendar's app-wide parts to its screens. */
@HiltViewModel
class CalendarViewModel @Inject constructor(
    val store: CalendarStore,
    val settings: CalendarSettings,
    val sync: CalendarSync
) : ViewModel()
