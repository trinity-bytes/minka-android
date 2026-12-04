package com.trinitybytes.minka.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class BackStackTest {
    @Test
    fun `pop removes the top while something is below`() {
        val stack = mutableListOf("welcome", "sign-in")
        stack.pop()
        assertEquals(listOf("welcome"), stack)
    }

    @Test
    fun `pop never removes the root`() {
        val stack = mutableListOf("welcome")
        stack.pop()
        assertEquals(listOf("welcome"), stack)
    }
}
