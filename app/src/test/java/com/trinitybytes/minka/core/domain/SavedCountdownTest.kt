package com.trinitybytes.minka.core.domain

import androidx.lifecycle.SavedStateHandle
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SavedCountdownTest {
    private val key = "deadline"

    private fun TestScope.clock() = object : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(testScheduler.currentTime)
    }

    @Test
    fun `start stores the deadline and ticks down to zero`() = runTest {
        val handle = SavedStateHandle()
        val ticks = mutableListOf<Long>()
        SavedCountdown(this, clock(), handle, key, onTick = ticks::add).start(2)
        assertEquals(2_000L, handle.get<Long>(key))
        advanceTimeBy(2_500)
        assertEquals(listOf(2L, 1L, 0L), ticks)
    }

    @Test
    fun `the key is removed at zero by default`() = runTest {
        val handle = SavedStateHandle()
        SavedCountdown(this, clock(), handle, key) {}.start(1)
        advanceTimeBy(1_500)
        assertNull(handle.get<Long>(key))
    }

    @Test
    fun `the key stays at zero when clearAtZero is off`() = runTest {
        val handle = SavedStateHandle()
        SavedCountdown(this, clock(), handle, key, clearAtZero = false) {}.start(1)
        advanceTimeBy(1_500)
        assertEquals(1_000L, handle.get<Long>(key))
    }

    @Test
    fun `resume continues a stored deadline and does nothing without one`() = runTest {
        val ticks = mutableListOf<Long>()
        SavedCountdown(this, clock(), SavedStateHandle(), key, onTick = ticks::add).resume()
        assertEquals(emptyList<Long>(), ticks)
        SavedCountdown(this, clock(), SavedStateHandle(mapOf(key to 3_000L)), key, onTick = ticks::add).resume()
        assertEquals(listOf(3L), ticks)
        advanceTimeBy(3_500)
        assertEquals(listOf(3L, 2L, 1L, 0L), ticks)
    }

    @Test
    fun `cancel stops ticking and removes the key`() = runTest {
        val handle = SavedStateHandle()
        val ticks = mutableListOf<Long>()
        val saved = SavedCountdown(this, clock(), handle, key, onTick = ticks::add)
        saved.start(5)
        saved.cancel()
        advanceTimeBy(6_000)
        assertEquals(listOf(5L), ticks)
        assertNull(handle.get<Long>(key))
    }
}
