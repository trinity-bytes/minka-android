package com.trinitybytes.minka.features.exchanges.infrastructure

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.coroutines.CoroutineContext

/** ANR audit (phase 5, ANR-1): cached exchange JSON is encoded and decoded off the caller's (main) dispatcher. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExchangesCacheCodecTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class CountingDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
        var dispatches = 0

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatches++
            delegate.dispatch(context, block)
        }
    }

    @Test
    fun `pending closes round-trip with the JSON work on the codec dispatcher`() = runTest {
        val storeScope = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
        val dataStore = PreferenceDataStoreFactory.create(scope = storeScope) {
            folder.root.resolve("exchanges_cache.preferences_pb")
        }
        val codec = CountingDispatcher(StandardTestDispatcher(testScheduler))
        val cache = DataStoreExchangesCache(dataStore, codec)
        val closes = listOf(PendingCloseDto("ex1", "MNK-TR-1234", attempts = 2))

        cache.savePendingCloses("viewer", closes)
        val saved = codec.dispatches
        val read = cache.pendingCloses("viewer")

        assertEquals(closes, read)
        assertTrue("encode did not run on the codec dispatcher", saved > 0)
        assertTrue("decode did not run on the codec dispatcher", codec.dispatches > saved)
        storeScope.cancel()
    }
}
