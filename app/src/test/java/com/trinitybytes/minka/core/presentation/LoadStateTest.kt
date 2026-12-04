package com.trinitybytes.minka.core.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadStateTest {
    @Test fun `offline is a cached copy or an offline failure, never anything else`() {
        assertTrue(LoadState.Content(fromCache = true).isOffline)
        assertTrue(LoadState.Failed(LoadFailure.Offline).isOffline)
        assertFalse(LoadState.Content().isOffline)
        assertFalse(LoadState.Loading.isOffline)
        assertFalse(LoadState.Failed(LoadFailure.NotFound).isOffline)
        assertFalse(LoadState.Failed(LoadFailure.Unexpected).isOffline)
    }

    @Test fun `only a failed state has a failure and only the first one is loading`() {
        assertEquals(LoadFailure.NotFound, LoadState.Failed(LoadFailure.NotFound).failedWith)
        assertNull(LoadState.Content().failedWith)
        assertTrue(LoadState.Loading.isLoading)
        assertFalse(LoadState.Content().isLoading)
    }

    @Test fun `a new attempt keeps loading, drops the failure and remembers being offline`() {
        assertEquals(LoadState.Loading, LoadState.Loading.restarted())
        assertEquals(LoadState.Content(), LoadState.Failed(LoadFailure.Unexpected).restarted())
        assertEquals(LoadState.Content(fromCache = true), LoadState.Failed(LoadFailure.Offline).restarted())
        assertEquals(LoadState.Content(fromCache = true), LoadState.Content(fromCache = true).restarted())
    }
}
