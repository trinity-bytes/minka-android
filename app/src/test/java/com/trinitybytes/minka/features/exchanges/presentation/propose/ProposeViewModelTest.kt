package com.trinitybytes.minka.features.exchanges.presentation.propose

import androidx.lifecycle.SavedStateHandle
import com.trinitybytes.minka.core.domain.Loaded
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.features.exchanges.application.LoadProposalContext
import com.trinitybytes.minka.features.exchanges.application.ProposeExchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.isOfferable
import com.trinitybytes.minka.features.exchanges.presentation.FakeExchangesRepository
import com.trinitybytes.minka.features.exchanges.presentation.ProposeRoute
import com.trinitybytes.minka.features.items.application.GetListingDetail
import com.trinitybytes.minka.features.items.application.GetMyListings
import com.trinitybytes.minka.features.items.domain.Feed
import com.trinitybytes.minka.features.items.domain.ItemsError
import com.trinitybytes.minka.features.items.domain.ItemsOutcome
import com.trinitybytes.minka.features.items.domain.ItemsRepository
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.domain.ListingDraft
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.domain.OwnerProfile
import com.trinitybytes.minka.features.items.domain.SavedDraft
import com.trinitybytes.minka.features.items.domain.SearchQuery
import com.trinitybytes.minka.features.items.domain.SearchSuggestion
import com.trinitybytes.minka.features.profile.presentation.listing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProposeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val items = ProposeItems()
    private val exchanges = FakeExchangesRepository()
    private val handle = SavedStateHandle()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.loaded(): Pair<ProposeViewModel, MutableList<ProposeEvent>> {
        val model = ProposeViewModel(
            ProposeRoute("bike"),
            LoadProposalContext(GetListingDetail(items), GetMyListings(items)),
            ProposeExchange(exchanges),
            handle,
        )
        val events = mutableListOf<ProposeEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.toList(events) }
        advanceUntilIdle()
        return model to events
    }

    private fun seedMine() {
        items.mine += listing("cookbook")
        items.mine += listing("novels")
        items.mine += listing("drill", ListingStatus.RESERVED)
        items.mine += listing("lamp", ListingStatus.PAUSED)
    }

    @Test fun `loads the listing and the viewer's listings, unavailable ones last`() = runTest(dispatcher) {
        seedMine()
        val (model, _) = loaded()
        val state = model.state.value
        assertFalse(state.loading)
        assertEquals("bike", state.listing?.id)
        assertEquals(listOf("cookbook", "novels", "drill", "lamp"), state.mine.map { it.id })
        assertEquals(listOf(true, true, false, false), state.mine.map { it.isOfferable })
        assertFalse(state.hasNoListings)
    }

    @Test fun `nothing published shows 6_02`() = runTest(dispatcher) {
        val (model, _) = loaded()
        assertTrue(model.state.value.hasNoListings)
    }

    @Test fun `a failed load shows the offline page`() = runTest(dispatcher) {
        items.failure = ItemsError.Offline
        val (model, _) = loaded()
        assertTrue(model.state.value.failed)
        assertTrue(model.state.value.offline)
    }

    @Test fun `reserved and paused listings cannot be chosen, nor an eleventh one`() = runTest(dispatcher) {
        seedMine()
        repeat(10) { items.mine += listing("extra$it") }
        val (model, _) = loaded()
        model.toggle("drill")
        model.toggle("lamp")
        assertEquals(emptyList<String>(), model.state.value.selected)
        model.toggle("cookbook")
        model.toggle("novels")
        (0 until 9).forEach { model.toggle("extra$it") }
        assertEquals(MAX_OFFERED, model.state.value.selected.size)
        assertFalse("extra8" in model.state.value.selected)
        model.toggle("novels")
        assertFalse("novels" in model.state.value.selected)
    }

    @Test fun `Enviar with nothing chosen shows the error and sends nothing (6_20)`() = runTest(dispatcher) {
        seedMine()
        val (model, events) = loaded()
        model.send()
        advanceUntilIdle()
        assertTrue(model.state.value.showPickError)
        assertTrue(exchanges.calls.none { it.startsWith("propose") })
        assertTrue(events.isEmpty())
        model.toggle("cookbook")
        assertFalse(model.state.value.showPickError)
    }

    @Test fun `Enviar sends the chosen listings and the message and opens 6_03`() = runTest(dispatcher) {
        seedMine()
        val (model, events) = loaded()
        model.toggle("novels")
        model.toggle("cookbook")
        model.setMessage("  Hola Lucía  ")
        model.send()
        advanceUntilIdle()
        assertEquals(listOf("propose:bike:novels,cookbook:Hola Lucía"), exchanges.calls)
        val sent = events.single() as ProposeEvent.Sent
        assertEquals("new", sent.route.exchangeId)
        assertEquals(listOf("Bicicleta"), sent.route.get.titles)
        assertFalse(model.state.value.sending)
    }

    @Test fun `a blank message is sent as none`() = runTest(dispatcher) {
        seedMine()
        val (model, _) = loaded()
        model.toggle("novels")
        model.setMessage("   ")
        model.send()
        advanceUntilIdle()
        assertEquals(listOf("propose:bike:novels:null"), exchanges.calls)
    }

    @Test fun `a send error keeps the form and reports it`() = runTest(dispatcher) {
        seedMine()
        exchanges.actionFailure = ExchangesError.Offline
        val (model, events) = loaded()
        model.toggle("novels")
        model.send()
        advanceUntilIdle()
        assertEquals(listOf<ProposeEvent>(ProposeEvent.SendFailed), events)
        assertEquals(listOf("novels"), model.state.value.selected)
    }

    @Test fun `an existing proposal on the listing opens its thread (finding 25)`() = runTest(dispatcher) {
        seedMine()
        exchanges.actionFailure = ExchangesError.AlreadyProposed("ex-1")
        val (model, events) = loaded()
        model.toggle("novels")
        model.send()
        advanceUntilIdle()
        assertEquals(listOf<ProposeEvent>(ProposeEvent.AlreadyProposed("ex-1")), events)
    }

    @Test fun `back without changes leaves at once`() = runTest(dispatcher) {
        seedMine()
        val (model, events) = loaded()
        model.back()
        advanceUntilIdle()
        assertEquals(listOf<ProposeEvent>(ProposeEvent.Leave), events)
        assertFalse(model.state.value.confirmingDiscard)
    }

    @Test fun `back with changes asks first (6_21), then keeps editing or discards`() = runTest(dispatcher) {
        seedMine()
        val (model, events) = loaded()
        model.toggle("novels")
        model.back()
        advanceUntilIdle()
        assertTrue(model.state.value.confirmingDiscard)
        assertTrue(events.isEmpty())
        model.keepEditing()
        assertFalse(model.state.value.confirmingDiscard)
        assertEquals(listOf("novels"), model.state.value.selected)
        model.back()
        model.discard()
        advanceUntilIdle()
        assertEquals(listOf<ProposeEvent>(ProposeEvent.Leave), events)
        assertEquals(emptyList<String>(), model.state.value.selected)
    }

    @Test fun `choices and message survive recreation`() = runTest(dispatcher) {
        seedMine()
        val (model, _) = loaded()
        model.toggle("novels")
        model.setMessage("Hola")
        val (recreated, _) = loaded()
        assertEquals(listOf("novels"), recreated.state.value.selected)
        assertEquals("Hola", recreated.state.value.message)
    }
}

/** The items calls 6.01 makes: the requested listing and the viewer's listings by status. */
internal class ProposeItems : ItemsRepository {
    val mine = mutableListOf<Listing>()
    var failure: ItemsError? = null

    override suspend fun detail(id: String): ItemsOutcome<Loaded<Listing>> =
        failure?.let { Outcome.Failure(it) } ?: Outcome.Success(Loaded(listing(id).copy(title = "Bicicleta")))

    override suspend fun myListings(status: ListingStatus): ItemsOutcome<Loaded<List<Listing>>> =
        failure?.let { Outcome.Failure(it) } ?: Outcome.Success(Loaded(mine.filter { it.status == status }))

    override suspend fun feed(): ItemsOutcome<Loaded<Feed>> = unused()
    override suspend fun search(query: SearchQuery): ItemsOutcome<List<Listing>> = unused()
    override suspend fun suggestions(text: String): ItemsOutcome<List<SearchSuggestion>> = unused()
    override suspend fun recentSearches(): ItemsOutcome<List<String>> = unused()
    override suspend fun addRecentSearch(text: String): ItemsOutcome<List<String>> = unused()
    override suspend fun clearRecentSearches(): ItemsOutcome<Unit> = unused()
    override suspend fun myDrafts(): ItemsOutcome<List<SavedDraft>> = unused()
    override suspend fun saveDraft(id: String?, draft: ListingDraft): ItemsOutcome<SavedDraft> = unused()
    override suspend fun draft(id: String): ItemsOutcome<SavedDraft> = unused()
    override suspend fun publish(id: String): ItemsOutcome<Listing> = unused()
    override suspend fun setStatus(id: String, status: ListingStatus): ItemsOutcome<Listing> = unused()
    override suspend fun delete(id: String): ItemsOutcome<Unit> = unused()
    override suspend fun hide(id: String): ItemsOutcome<Unit> = unused()
    override suspend fun unhide(id: String): ItemsOutcome<Unit> = unused()
    override suspend fun ownerProfile(id: String): ItemsOutcome<OwnerProfile> = unused()

    private fun unused(): Nothing = error("6.01 never calls this")
}
