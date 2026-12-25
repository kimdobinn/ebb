package dev.ebb.home

import com.minimo.launcher.data.entities.AppItemType
import com.minimo.launcher.ui.entities.AppInfo
import com.minimo.launcher.utils.ProfileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeEditTest {
    private fun app(name: String) = AppInfo(
        packageName = "test.$name", itemType = AppItemType.APP, targetId = "Main", userHandle = 0,
        appName = name, alternateAppName = "", isFavourite = true, isHidden = false,
        profileType = ProfileType.MAIN, showNotificationDot = false, orderIndex = 0
    )

    private val apps = listOf("Clock", "Maps", "Notes", "Phone").map(::app)
    private val HomeEdit.names get() = order.map { it.name }

    @Test
    fun choosingAndMoving() {
        val edit = HomeEdit()
        edit.start(apps, apps[1].id)
        assertTrue(edit.isActive)
        edit.toggle(apps[3].id)
        assertEquals(listOf("Maps", "Phone"), edit.chosen.map { it.name })
        edit.toggle(apps[1].id)
        assertEquals(listOf("Phone"), edit.chosen.map { it.name })

        assertTrue(edit.move(apps[3].id, -1))
        assertEquals(listOf("Clock", "Maps", "Phone", "Notes"), edit.names)
        assertFalse("already first", edit.move(apps[0].id, -1))
        assertFalse("already last", edit.move(apps[2].id, 1))

        edit.finish()
        assertFalse(edit.isActive)
        assertTrue(edit.chosen.isEmpty())
    }

    @Test
    fun changesUnderneathKeepTheOrderShown() {
        val edit = HomeEdit()
        edit.start(apps, apps[0].id)
        edit.toggle(apps[2].id)
        edit.move(apps[3].id, -3)
        // Notes was uninstalled and Radio added, still in the old order.
        edit.sync(listOf(apps[0], apps[1], apps[3], app("Radio")))
        assertEquals(listOf("Phone", "Clock", "Maps", "Radio"), edit.names)
        assertEquals(listOf("Clock"), edit.chosen.map { it.name })
        edit.sync(emptyList())
        assertFalse(edit.isActive)
    }

    @Test
    fun searchPutsTheBestMatchFirst() {
        val names = listOf("Calculator", "Google Maps", "Emacs", "Maps", "Smart Mail")
        assertEquals(
            listOf("Maps", "Google Maps", "Smart Mail", "Emacs"),
            spotlightOrder("ma", names.filter { it.contains("ma", true) }.map(::app)).map { it.name }
        )
    }
}
