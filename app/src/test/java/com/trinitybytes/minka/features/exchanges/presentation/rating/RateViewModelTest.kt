package com.trinitybytes.minka.features.exchanges.presentation.rating

import com.trinitybytes.minka.features.exchanges.application.GetExchangeThread
import com.trinitybytes.minka.features.exchanges.application.RateExchange
import com.trinitybytes.minka.features.exchanges.domain.ExchangeStatus
import com.trinitybytes.minka.features.exchanges.domain.ExchangesError
import com.trinitybytes.minka.features.exchanges.domain.Rating
import com.trinitybytes.minka.features.exchanges.presentation.FakeExchangesRepository
import com.trinitybytes.minka.features.exchanges.presentation.exchange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

/** 6.17, 6.46 and 6.47 (finding 37): rating the other person after completing. */
@OptIn(ExperimentalCoroutinesApi::class)
class RateViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeExchangesRepository().apply {
        exchanges += exchange("ex", status = ExchangeStatus.COMPLETED)
    }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.model(): RateViewModel {
        val viewModel = RateViewModel("ex", GetExchangeThread(repository), RateExchange(repository))
        runCurrent()
        return viewModel
    }

    @Test
    fun `it loads who and what is rated`() = runTest(dispatcher) {
        val state = model().state.value
        assertEquals("Lucía M.", state.exchange?.counterpart?.name)
        assertEquals(0, state.stars)
        assertNull(state.starsError.takeIf { it })
    }

    @Test
    fun `sending with no stars shows Elige de 1 a 5 estrellas and sends nothing (6_46)`() = runTest(dispatcher) {
        val viewModel = model()
        viewModel.send()
        runCurrent()
        assertTrue(viewModel.state.value.starsError)
        assertTrue(repository.ratings.isEmpty())
        viewModel.setStars(3)
        assertFalse(viewModel.state.value.starsError)
    }

    @Test
    fun `stars, chips and the trimmed comment are sent, then Calificación enviada`() = runTest(dispatcher) {
        val viewModel = model()
        val sent = backgroundScope.launch { assertEquals(RateEvent.Sent, viewModel.events.first()) }
        viewModel.setStars(4)
        viewModel.toggleTag(RATING_TAGS[0])
        viewModel.toggleTag(RATING_TAGS[2])
        viewModel.toggleTag(RATING_TAGS[2])
        viewModel.toggleTag(RATING_TAGS[3])
        viewModel.onCommentChange("  Todo bien  ")
        viewModel.send()
        runCurrent()
        assertEquals(
            listOf("ex" to Rating(4, "Todo bien", listOf(RATING_TAGS[0], RATING_TAGS[3]))),
            repository.ratings,
        )
        assertTrue(sent.isCompleted)
    }

    @Test
    fun `the comment stops at 200 characters and a blank one is not sent`() = runTest(dispatcher) {
        val viewModel = model()
        viewModel.onCommentChange("a".repeat(250))
        assertEquals(COMMENT_MAX, viewModel.state.value.comment.length)
        viewModel.onCommentChange("   ")
        viewModel.setStars(5)
        viewModel.send()
        runCurrent()
        assertEquals(Rating(5, null, emptyList()), repository.ratings.single().second)
    }

    @Test
    fun `the four chips of 6_17`() {
        assertEquals(listOf("Puntual", "Amable", "Como se describía", "Buena comunicación"), RATING_TAGS)
    }

    @Test
    fun `a failed send keeps the form and says so`() = runTest(dispatcher) {
        val viewModel = model()
        repository.actionFailure = ExchangesError.Offline
        val failed = backgroundScope.launch { assertEquals(RateEvent.Failed, viewModel.events.first()) }
        viewModel.setStars(2)
        viewModel.send()
        runCurrent()
        assertTrue(failed.isCompleted)
        assertEquals(2, viewModel.state.value.stars)
        assertFalse(viewModel.state.value.sending)
    }
}
