package com.trinitybytes.minka.core.coroutines

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ApplicationScopeTest {
    @Test fun reportsUnhandledLaunchFailuresAndKeepsSiblingWorkAlive() = runBlocking {
        val reported = CompletableDeferred<Throwable>()
        val scope = applicationScope { reported.complete(it) }
        try {
            assertNotNull(scope.coroutineContext[CoroutineExceptionHandler])
            val failure = IllegalStateException("unexpected failure")
            val finish = CompletableDeferred<Unit>()
            val sibling = scope.async { finish.await(); "finished" }
            scope.launch { throw failure }
            withTimeout(5_000) {
                assertEquals(failure, reported.await())
                finish.complete(Unit)
                assertEquals("finished", sibling.await())
            }
        } finally {
            scope.cancel()
        }
    }
}
