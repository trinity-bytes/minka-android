package com.trinitybytes.minka.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabSwitchTest {
    private fun entry(key: String, tab: String? = null) =
        NavEntry(key, metadata = if (tab == null) emptyMap() else mapOf(ShellTabMetadata to tab)) {}

    private class FakeScene(override val entries: List<NavEntry<String>>) : Scene<String> {
        override val key: Any = entries.last().contentKey
        override val previousEntries: List<NavEntry<String>> = emptyList()
        override val content: @androidx.compose.runtime.Composable () -> Unit = {}
    }

    private val homeRoot = entry("home", "home")
    private val homeDetail = entry("detail", "home")
    private val searchRoot = entry("search", "search")
    private val searchDetail = entry("detail", "search") // same key as homeDetail, other stack

    @Test fun `scenes from two tabs are a tab switch`() {
        assertTrue(tabSwitch(FakeScene(listOf(homeRoot)), FakeScene(listOf(searchRoot))))
    }

    @Test fun `it stays a tab switch for as long as the transition reads it, not one composition`() {
        val initial = FakeScene(listOf(homeRoot, homeDetail))
        val target = FakeScene(listOf(searchRoot, searchDetail))
        repeat(3) { assertTrue(tabSwitch(initial, target)) }
    }

    @Test fun `a push inside one tab is not a tab switch even when another tab shows an equal key`() {
        assertFalse(tabSwitch(FakeScene(listOf(homeRoot)), FakeScene(listOf(homeRoot, homeDetail))))
    }

    @Test fun `a scene outside every tab is not a tab switch`() {
        assertFalse(tabSwitch(FakeScene(listOf(entry("other"))), FakeScene(listOf(searchRoot))))
    }
}
