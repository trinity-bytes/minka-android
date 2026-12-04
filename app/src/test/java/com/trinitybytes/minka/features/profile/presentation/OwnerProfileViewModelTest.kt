package com.trinitybytes.minka.features.profile.presentation

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.BlockPerson
import com.trinitybytes.minka.features.exchanges.application.GetBlockedPeople
import com.trinitybytes.minka.features.exchanges.application.GetReviews
import com.trinitybytes.minka.features.exchanges.application.UnblockPerson
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.Review
import com.trinitybytes.minka.features.exchanges.domain.Reviews
import com.trinitybytes.minka.features.exchanges.presentation.FakeExchangesRepository
import com.trinitybytes.minka.features.items.application.GetOwnerProfile
import com.trinitybytes.minka.features.items.domain.Reputation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.trinitybytes.minka.features.items.domain.ItemsError
import com.trinitybytes.minka.features.items.domain.OwnerProfile
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeItemsRepository()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private val exchanges = FakeExchangesRepository()

    private fun viewModel() = OwnerProfileViewModel(
        GetOwnerProfile(repository),
        GetBlockedPeople(exchanges),
        BlockPerson(exchanges),
        UnblockPerson(exchanges),
        GetReviews(exchanges),
        "ana",
    )

    @Test fun `shows the owner and their active listings`() = runTest(dispatcher) {
        repository.profile = Outcome.Success(OwnerProfile(ANA, listOf(listing("a"))))
        val model = viewModel()
        assertTrue(model.state.value.loading)
        advanceUntilIdle()
        assertEquals(listOf("ownerProfile:ana"), repository.calls)
        assertFalse(model.state.value.loading)
        assertEquals("Ana Quispe", model.state.value.profile?.owner?.name)
        assertEquals("AQ", model.state.value.initials)
        assertEquals(listOf("a"), model.state.value.profile?.activeListings?.map { it.id })
    }

    @Test fun `member since is kept only when the account has a date`() = runTest(dispatcher) {
        val since = Instant.parse("2025-03-01T00:00:00Z")
        repository.profile = Outcome.Success(OwnerProfile(ANA.copy(memberSince = since), emptyList()))
        val model = viewModel()
        advanceUntilIdle()
        assertEquals(since, model.state.value.profile?.owner?.memberSince)
        repository.profile = Outcome.Success(OwnerProfile(ANA, emptyList()))
        model.refresh()
        advanceUntilIdle()
        assertNull(model.state.value.profile?.owner?.memberSince)
    }

    @Test fun `an unknown owner is reported as not found`() = runTest(dispatcher) {
        repository.profile = Outcome.Failure(ItemsError.NotFound)
        val model = viewModel()
        advanceUntilIdle()
        assertTrue(model.state.value.notFound)
        assertNull(model.state.value.profile)
    }

    @Test fun `offline can be retried`() = runTest(dispatcher) {
        repository.profile = Outcome.Failure(ItemsError.Offline)
        val model = viewModel()
        advanceUntilIdle()
        assertTrue(model.state.value.offline)
        repository.profile = Outcome.Success(OwnerProfile(ANA, emptyList()))
        model.refresh()
        advanceUntilIdle()
        assertFalse(model.state.value.offline)
        assertEquals("Ana Quispe", model.state.value.profile?.owner?.name)
    }

    @Test fun `the menu offers Bloquear, then Desbloquear once blocked (11_14, D8)`() = runTest(dispatcher) {
        repository.profile = Outcome.Success(OwnerProfile(ANA, emptyList()))
        val model = viewModel()
        advanceUntilIdle()
        assertEquals(false, model.state.value.blocked)

        model.block()
        advanceUntilIdle()
        assertEquals(true, model.state.value.blocked)
        assertTrue("block:ana" in exchanges.calls)
        assertEquals(setOf("ana"), exchanges.blocked)

        model.unblock()
        advanceUntilIdle()
        assertEquals(false, model.state.value.blocked)
        assertTrue("unblock:ana" in exchanges.calls)
        assertTrue(exchanges.blocked.isEmpty())
    }

    @Test fun `someone already blocked opens with Desbloquear`() = runTest(dispatcher) {
        repository.profile = Outcome.Success(OwnerProfile(ANA, emptyList()))
        exchanges.blocked += "ana"
        val model = viewModel()
        advanceUntilIdle()
        assertEquals(true, model.state.value.blocked)
    }

    @Test fun `a failed unblock keeps the person blocked and says so`() = runTest(dispatcher) {
        repository.profile = Outcome.Success(OwnerProfile(ANA, emptyList()))
        exchanges.blocked += "ana"
        val model = viewModel()
        advanceUntilIdle()
        exchanges.actionFailure = ExchangesError.Offline
        val failed = backgroundScope.launch { assertEquals(OwnerProfileEvent.ActionFailed, model.events.first()) }
        model.unblock()
        advanceUntilIdle()
        runCurrent()
        assertTrue(failed.isCompleted)
        assertEquals(true, model.state.value.blocked)
    }

    @Test fun `the Reseñas tab loads the revealed reviews once`() = runTest(dispatcher) {
        repository.profile = Outcome.Success(OwnerProfile(ANA, emptyList()))
        val review = Review("Lucía M.", 5, "Muy amable", emptyList(), Instant.EPOCH)
        exchanges.reviews = Outcome.Success(Reviews(Reputation.of(listOf(5), 1), listOf(review)))
        val model = viewModel()
        advanceUntilIdle()
        assertEquals(OwnerProfileTab.LISTINGS, model.state.value.tab)
        assertNull(model.state.value.reviews)
        model.selectTab(OwnerProfileTab.REVIEWS)
        model.selectTab(OwnerProfileTab.LISTINGS)
        model.selectTab(OwnerProfileTab.REVIEWS)
        advanceUntilIdle()
        assertEquals(OwnerProfileTab.REVIEWS, model.state.value.tab)
        assertEquals(listOf(review), model.state.value.reviews?.reviews)
        assertEquals(1, exchanges.calls.count { it == "reviewsOf:ana" })
    }
}
