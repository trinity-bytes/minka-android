package com.trinitybytes.minka.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabSwitchTest {
    private fun entry(key: String) = NavEntry(key) {}

    private class FakeScene(override val entries: List<NavEntry<String>>) : Scene<String> {
        override val key: Any = entries.last().contentKey
        override val previousEntries: List<NavEntry<String>> = emptyList()
        override val content: @androidx.compose.runtime.Composable () -> Unit = {}
    }

    private val homeRoot = entry("home")
    private val homeDetail = entry("detail")
    private val searchRoot = entry("search")
    private val searchDetail = entry("detail") // same key as homeDetail, other stack
    private val tabs = mapOf("home" to listOf(homeRoot, homeDetail), "search" to listOf(searchRoot, searchDetail))

    @Test fun `scenes from two tabs are a tab switch`() {
        assertTrue(tabSwitch(tabs, FakeScene(listOf(homeRoot)), FakeScene(listOf(searchRoot))))
    }

    @Test fun `it stays a tab switch for as long as the transition reads it, not one composition`() {
        val initial = FakeScene(listOf(homeRoot, homeDetail))
        val target = FakeScene(listOf(searchRoot, searchDetail))
        repeat(3) { assertTrue(tabSwitch(tabs, initial, target)) }
    }

    @Test fun `a push inside one tab is not a tab switch even when another tab shows an equal key`() {
        assertFalse(tabSwitch(tabs, FakeScene(listOf(homeRoot)), FakeScene(listOf(homeRoot, homeDetail))))
    }

    @Test fun `a scene outside every tab is not a tab switch`() {
        assertFalse(tabSwitch(tabs, FakeScene(listOf(entry("other"))), FakeScene(listOf(searchRoot))))
    }
}
