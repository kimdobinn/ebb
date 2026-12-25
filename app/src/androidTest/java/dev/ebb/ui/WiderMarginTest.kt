package dev.ebb.ui

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.minimo.launcher.data.PreferenceMigrations
import com.minimo.launcher.data.Prefs
import com.minimo.launcher.data.get
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class WiderMarginTest {
    private fun migrated(before: Preferences): Preferences = runBlocking {
        PreferenceMigrations.ALL.fold(before) { prefs, step ->
            if (step.shouldMigrate(prefs)) step.migrate(prefs) else prefs
        }
    }

    @Test
    fun aChosenMarginGrowsOnce() {
        val once = migrated(mutablePreferencesOf(Prefs.screenMargin.key to 24))
        assertEquals(40, once[Prefs.screenMargin])
        assertEquals(40, migrated(once)[Prefs.screenMargin])
    }

    @Test
    fun withoutOneTheDefaultAppliesAndALaterChoiceStays() {
        val fresh = migrated(mutablePreferencesOf())
        assertEquals(32, fresh[Prefs.screenMargin])
        val chosen = fresh.toMutablePreferences().apply { this[Prefs.screenMargin.key] = 8 }
        assertEquals(8, migrated(chosen)[Prefs.screenMargin])
    }
}
