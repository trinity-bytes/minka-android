package com.trinitybytes.minka.features.exchanges.application

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UndoWindowTest {
    private val window = 10.seconds

    private fun kotlinx.coroutines.test.TestScope.undoWindow() =
        UndoWindow(CoroutineScope(StandardTestDispatcher(testScheduler)), window)

    @Test fun `the action is sent when the window ends`() = runTest {
        val sent = mutableListOf<String>()
        undoWindow().start { sent += "a" }
        advanceTimeBy(window.inWholeMilliseconds - 1)
        assertEquals(emptyList<String>(), sent)
        advanceTimeBy(2)
        assertEquals(listOf("a"), sent)
    }

    @Test fun `undo within the window sends nothing`() = runTest {
        val sent = mutableListOf<String>()
        val undoWindow = undoWindow()
        undoWindow.start { sent += "a" }
        advanceTimeBy(window.inWholeMilliseconds - 1)
        assertTrue(undoWindow.undo())
        advanceTimeBy(window.inWholeMilliseconds)
        runCurrent()
        assertEquals(emptyList<String>(), sent)
    }

    @Test fun `undo after the request started refuses and the request completes`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val sent = mutableListOf<String>()
        val undoWindow = undoWindow()
        undoWindow.start {
            gate.await()
            sent += "a"
        }
        advanceTimeBy(window.inWholeMilliseconds + 1)
        assertFalse(undoWindow.undo())
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("a"), sent)
    }

    @Test fun `undo with nothing waiting refuses`() = runTest {
        assertFalse(undoWindow().undo())
    }

    @Test fun `flush sends a waiting action now, once`() = runTest {
        val sent = mutableListOf<String>()
        val undoWindow = undoWindow()
        undoWindow.start { sent += "a" }
        undoWindow.flush()
        runCurrent()
        assertEquals(listOf("a"), sent)
        advanceTimeBy(window.inWholeMilliseconds + 1)
        undoWindow.flush()
        runCurrent()
        assertEquals(listOf("a"), sent)
        assertFalse(undoWindow.undo())
    }

    @Test fun `an expired timer cannot claim a replacement installed before it takes the slot`() = runTest {
        val sent = mutableListOf<String>()
        lateinit var undoWindow: UndoWindow
        var replaced = false
        undoWindow = UndoWindow(CoroutineScope(StandardTestDispatcher(testScheduler)), window) {
            if (!replaced) {
                replaced = true
                undoWindow.start { sent += "replacement" }
            }
        }
        undoWindow.start { sent += "original" }
        advanceTimeBy(window.inWholeMilliseconds)
        runCurrent()
        assertEquals(listOf("original"), sent)
        assertTrue(undoWindow.undo())
        advanceTimeBy(window.inWholeMilliseconds + 1)
        assertEquals(listOf("original"), sent)
    }

    @Test fun `starting another action sends the waiting one first`() = runTest {
        val sent = mutableListOf<String>()
        val undoWindow = undoWindow()
        undoWindow.start { sent += "a" }
        undoWindow.start { sent += "b" }
        runCurrent()
        assertEquals(listOf("a"), sent)
        advanceTimeBy(window.inWholeMilliseconds + 1)
        assertEquals(listOf("a", "b"), sent)
    }
}
