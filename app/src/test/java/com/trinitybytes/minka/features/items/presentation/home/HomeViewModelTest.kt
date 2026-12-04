package com.trinitybytes.minka.features.items.presentation.home

import androidx.lifecycle.SavedStateHandle
import com.trinitybytes.minka.core.domain.Loaded
import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.core.presentation.LoadState
import com.trinitybytes.minka.features.auth.application.ObserveSession
import com.trinitybytes.minka.features.auth.domain.Session
import com.trinitybytes.minka.features.auth.domain.SessionStore
import com.trinitybytes.minka.features.auth.domain.User
import com.trinitybytes.minka.features.items.application.GetFeed
import com.trinitybytes.minka.features.items.application.GetViewerIdentity
import com.trinitybytes.minka.features.items.domain.Category
import com.trinitybytes.minka.features.items.domain.Feed
import com.trinitybytes.minka.features.items.domain.ItemsError
import com.trinitybytes.minka.features.items.domain.ItemsRepository
import com.trinitybytes.minka.features.onboarding.application.GetSetupSummary
import com.trinitybytes.minka.features.onboarding.domain.ProfileRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var result: Any = Outcome.Success(Loaded(Feed(emptyList(), emptyList())))
    private var feedCalls = 0
    private val repository = Proxy.newProxyInstance(
        ItemsRepository::class.java.classLoader,
        arrayOf(ItemsRepository::class.java),
    ) { _, method, _ ->
        check(method.name == "feed")
        feedCalls++
        result
    } as ItemsRepository

    private val sessions = object : SessionStore {
        override val session = flowOf<Session?>(null)
        override suspend fun save(session: Session) = Unit
        override suspend fun clear() = Unit
    }
    private val profiles = Proxy.newProxyInstance(
        ProfileRepository::class.java.classLoader,
        arrayOf(ProfileRepository::class.java),
    ) { _, _, _ -> error("No profile expected without a session") } as ProfileRepository
    private val summary = GetSetupSummary(sessions, profiles)
    private var signedIn: Session? = null
    private val observedSessions = object : SessionStore {
        override val session get() = flowOf(signedIn)
        override suspend fun save(session: Session) = Unit
        override suspend fun clear() = Unit
    }
    private fun model(handle: SavedStateHandle = SavedStateHandle()) =
        HomeViewModel(GetFeed(repository), handle, GetViewerIdentity(ObserveSession(observedSessions), summary))

    @Before fun setup() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `a retry during the first load does not start a second request`() = runTest(dispatcher) {
        val viewModel = model()
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(1, feedCalls)
    }

    @Test fun `initial loading becomes feed`() = runTest(dispatcher) {
        val viewModel = model()
        assertEquals(HomeUiState(), viewModel.state.value)
        advanceUntilIdle()
        assertEquals(HomeUiState(load = LoadState.Content(), feed = Feed(emptyList(), emptyList())), viewModel.state.value)
    }

    @Test fun `cached feed remains visible offline`() = runTest(dispatcher) {
        result = Outcome.Success(Loaded(Feed(emptyList(), emptyList()), fromCache = true))
        val viewModel = model()
        advanceUntilIdle()
        assertEquals(true, viewModel.state.value.offline)
        assertEquals(Feed(emptyList(), emptyList()), viewModel.state.value.feed)
    }

    @Test fun `failure can be retried`() = runTest(dispatcher) {
        result = Outcome.Failure(ItemsError.Unexpected)
        val viewModel = model()
        advanceUntilIdle()
        assertEquals(true, viewModel.state.value.error)
        result = Outcome.Success(Loaded(Feed(emptyList(), emptyList())))
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(false, viewModel.state.value.error)
        assertEquals(Feed(emptyList(), emptyList()), viewModel.state.value.feed)
    }
    @Test fun `selected category survives refresh and saved state restoration`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val viewModel = model(handle)
        viewModel.selectCategory(Category.BOOKS)
        advanceUntilIdle()
        assertEquals(Category.BOOKS, viewModel.state.value.selectedCategory)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(Category.BOOKS, viewModel.state.value.selectedCategory)
        val restored = model(handle)
        advanceUntilIdle()
        assertEquals(Category.BOOKS, restored.state.value.selectedCategory)
        restored.selectCategory(Category.BOOKS)
        assertEquals(null, restored.state.value.selectedCategory)
    }

    @Test fun `Todo is the default and selecting it clears the category`() = runTest(dispatcher) {
        val viewModel = model()
        advanceUntilIdle()
        assertEquals(null, viewModel.state.value.selectedCategory)
        viewModel.selectCategory(Category.HOME)
        assertEquals(Category.HOME, viewModel.state.value.selectedCategory)
        viewModel.selectAll()
        assertEquals(null, viewModel.state.value.selectedCategory)
        viewModel.selectCategory(Category.BOOKS)
        viewModel.selectCategory(Category.PLANTS)
        assertEquals(Category.PLANTS, viewModel.state.value.selectedCategory)
    }

    @Test fun `the avatar shows two initials from the account name`() = runTest(dispatcher) {
        signedIn = Session("token", User("user-ana", "Ana Quispe", "ana.quispe@gmail.com"))
        val viewModel = model()
        advanceUntilIdle()
        assertEquals("AQ", viewModel.state.value.initials)
    }
}
