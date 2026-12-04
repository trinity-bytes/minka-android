package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.domain.Outcome
import com.trinitybytes.minka.core.network.InMemoryMockStorage
import com.trinitybytes.minka.core.network.MockApi
import com.trinitybytes.minka.core.network.MockConnection
import com.trinitybytes.minka.core.network.MockSessions
import com.trinitybytes.minka.core.network.MockStorage
import com.trinitybytes.minka.core.network.MockUserNames
import com.trinitybytes.minka.core.network.minkaHttpClient
import com.trinitybytes.minka.features.exchanges.domain.ExchangesOutcome
import com.trinitybytes.minka.features.items.domain.Listing
import com.trinitybytes.minka.features.items.infrastructure.FakeSessionStore
import com.trinitybytes.minka.features.items.infrastructure.InMemoryListingCache
import com.trinitybytes.minka.features.items.infrastructure.ItemsHarness
import com.trinitybytes.minka.features.items.infrastructure.KtorItemsRepository
import com.trinitybytes.minka.features.items.infrastructure.MockItemsServer
import com.trinitybytes.minka.features.items.infrastructure.OwnerReputations
import com.trinitybytes.minka.features.items.infrastructure.ViewerProfiles
import com.trinitybytes.minka.features.items.infrastructure.value
import com.trinitybytes.minka.features.onboarding.infrastructure.MockProfileServer
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.time.Duration as KotlinDuration

/** A clock tests move by hand (D5 expiry, D9 reveal). */
class MutableClock(var now: Instant = Instant.now()) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this

    override fun instant(): Instant = now

    fun advance(by: Duration) {
        now = now.plus(by)
    }
}

/** In-memory [ExchangesCache] with the DataStore one's key-keeping rule; [broken] makes every call fail. */
class InMemoryExchangesCache : ExchangesCache {
    private val lists = mutableMapOf<String, List<ExchangeDto>>()
    private val threads = mutableMapOf<Pair<String, String>, ThreadDto>()
    private val pending = mutableMapOf<String, List<PendingCloseDto>>()
    var broken = false

    private fun check() = check(!broken) { "cache unavailable" }

    override suspend fun putList(viewerId: String, exchanges: List<ExchangeDto>) {
        check()
        lists[viewerId] = exchanges
    }

    override suspend fun list(viewerId: String): List<ExchangeDto>? {
        check()
        return lists[viewerId]
    }

    override suspend fun putThread(viewerId: String, thread: ThreadDto) {
        check()
        val old = threads[viewerId to thread.exchange.id]
        threads[viewerId to thread.exchange.id] = thread.copy(closingKey = thread.closingKey ?: old?.closingKey)
    }

    override suspend fun thread(viewerId: String, id: String): ThreadDto? {
        check()
        return threads[viewerId to id]
    }

    override suspend fun pendingCloses(viewerId: String): List<PendingCloseDto> {
        check()
        return pending[viewerId].orEmpty()
    }

    override suspend fun savePendingCloses(viewerId: String, closes: List<PendingCloseDto>) {
        check()
        pending[viewerId] = closes
    }
}

/**
 * The items, profile and exchanges mock servers, the Ktor client and both repositories wired as in the app,
 * with a hand-moved clock and a switchable connection. Users are ids such as "ana" and "lucia" (real accounts,
 * never simulated); `seed-*` ids are the simulated neighbors.
 */
class ExchangesHarness(
    user: String = "ana",
    val storage: MockStorage = InMemoryMockStorage(),
    val clock: MutableClock = MutableClock(),
) {
    val sessions = FakeSessionStore(ItemsHarness.sessionOf(user))
    val cache = InMemoryExchangesCache()
    var offline = false
    private val names = MockUserNames { id -> id.replaceFirstChar { it.uppercase() } }
    private val profileServer = MockProfileServer(storage, MockSessions { it })
    val reviewBook = MockReviewBook(storage, clock)
    val itemsServer = MockItemsServer(
        storage,
        MockSessions { it },
        clock,
        names,
        ViewerProfiles(profileServer::profileOf),
        OwnerReputations(reviewBook::reputations),
    )
    val server = MockExchangesServer(
        storage,
        MockSessions { it },
        clock,
        names,
        ItemsExchangeListings(itemsServer),
        reviewBook,
        Random(SEED),
    )
    private val client = minkaHttpClient(
        MockApi(
            server.routes() + itemsServer.routes() + profileServer.routes(),
            KotlinDuration.ZERO,
            MockConnection { offline },
        ).engine(),
    )
    val repository = KtorExchangesRepository(client, sessions, cache)
    val items = KtorItemsRepository(client, sessions, InMemoryListingCache())

    suspend fun signInAs(user: String) = sessions.save(ItemsHarness.sessionOf(user))

    /** Publishes a complete listing as [user] and signs back in as whoever was signed in. */
    suspend fun publishAs(user: String, title: String): Listing {
        val previous = sessions.session.value
        signInAs(user)
        val listing = items.publish(items.saveDraft(null, ItemsHarness.completeDraft(title)).value().id).value()
        previous?.let { sessions.save(it) }
        return listing
    }

    private companion object {
        const val SEED = 42
    }
}

fun <T> ExchangesOutcome<T>.ok(): T = when (this) {
    is Outcome.Success -> value
    is Outcome.Failure -> throw AssertionError("expected success, got $error")
}

fun <T> ExchangesOutcome<T>.failure(): Any = (this as? Outcome.Failure)?.error
    ?: throw AssertionError("expected failure, got $this")
