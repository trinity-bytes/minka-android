package com.trinitybytes.minka.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class TabNavigationTest {
    @Test fun `switching tabs preserves stacks and reselecting clears only current stack`() {
        val home = mutableListOf("home", "home-detail")
        val search = mutableListOf("search", "search-detail")
        val exchanges = mutableListOf("exchanges", "thread")
        val profile = mutableListOf("profile", "profile-detail")
        val stacks = mapOf("home" to home, "search" to search, "exchanges" to exchanges, "profile" to profile)
        assertEquals("search", selectTab("home", "search", stacks))
        assertEquals(listOf("home", "home-detail"), home)
        assertEquals(listOf("search", "search-detail"), search)
        assertEquals("search", selectTab("search", "search", stacks))
        assertEquals(listOf("search"), search)
        assertEquals(listOf("profile", "profile-detail"), profile)
        assertEquals(listOf("exchanges", "thread"), exchanges)
        assertEquals("exchanges", selectTab("search", "exchanges", stacks))
        assertEquals("exchanges", selectTab("exchanges", "exchanges", stacks))
        assertEquals(listOf("exchanges"), exchanges)
    }

    @Test fun `Ir al intercambio resets Intercambios to the list with the thread on top`() {
        val exchanges = mutableListOf("exchanges", "thread-old", "detail")
        resetAbove(exchanges, "thread-new")
        assertEquals(listOf("exchanges", "thread-new"), exchanges)
        resetAbove(exchanges, null)
        assertEquals(listOf("exchanges"), exchanges)
    }

    @Test fun `6_03 replaces 6_01 so back skips the sent form`() {
        val search = mutableListOf("search", "detail", "propose")
        replaceTop(search, "sent")
        assertEquals(listOf("search", "detail", "sent"), search)
        val root = mutableListOf("search")
        replaceTop(root, "sent")
        assertEquals(listOf("search", "sent"), root)
    }
}
