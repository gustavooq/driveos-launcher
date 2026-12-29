package com.driveos.launcher

import com.driveos.launcher.data.apps.DrawerAppOrdering
import com.driveos.launcher.data.model.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerOrderTest {

    private val apps = listOf(
        AppInfo("Agenda", "pkg.a", "pkg.a/.Main"),
        AppInfo("Chrome", "pkg.c", "pkg.c/.Main"),
        AppInfo("Maps", "pkg.m", "pkg.m/.Main"),
        AppInfo("Spotify", "pkg.s", "pkg.s/.Main"),
        AppInfo("Waze", "pkg.w", "pkg.w/.Main")
    )

    @Test
    fun hiddenApps_areExcluded() {
        val result = DrawerAppOrdering.visibleAndOrdered(
            allApps = apps,
            hiddenComponents = setOf("pkg.a/.Main", "pkg.c/.Main"),
            customOrder = emptyList()
        )
        assertEquals(listOf("Maps", "Spotify", "Waze"), result.map { it.label })
    }

    @Test
    fun customOrder_putsOrderedFirstAndNewAppsAtEnd() {
        val result = DrawerAppOrdering.visibleAndOrdered(
            allApps = apps,
            hiddenComponents = emptySet(),
            customOrder = listOf("pkg.w/.Main", "pkg.s/.Main")
        )
        assertEquals(listOf("Waze", "Spotify", "Agenda", "Chrome", "Maps"), result.map { it.label })
    }

    @Test
    fun swapItems_movesElementCorrectly() {
        val initial = listOf("a", "b", "c", "d")
        val moved = DrawerAppOrdering.swapItems(initial, fromIndex = 3, toIndex = 1)
        assertEquals(listOf("a", "d", "b", "c"), moved)
    }
}
