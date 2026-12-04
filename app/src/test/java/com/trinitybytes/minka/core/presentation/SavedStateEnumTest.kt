package com.trinitybytes.minka.core.presentation

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedStateEnumTest {

    private enum class Color { RED, GREEN }

    @Test
    fun `reads a saved enum by its name`() {
        val handle = SavedStateHandle(mapOf("color" to "GREEN"))

        assertEquals(Color.GREEN, handle.getEnum<Color>("color"))
    }

    @Test
    fun `an unknown name or a missing key is null`() {
        val handle = SavedStateHandle(mapOf("color" to "BLUE"))

        assertNull(handle.getEnum<Color>("color"))
        assertNull(handle.getEnum<Color>("absent"))
    }
}
