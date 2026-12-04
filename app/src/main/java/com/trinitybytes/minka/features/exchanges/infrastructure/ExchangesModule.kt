package com.trinitybytes.minka.features.exchanges.infrastructure

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import com.trinitybytes.minka.core.datastore.minkaPreferencesDataStore
import com.trinitybytes.minka.core.network.MockRoute
import com.trinitybytes.minka.core.network.MockSessions
import com.trinitybytes.minka.core.network.MockStorage
import com.trinitybytes.minka.core.network.MockUserNames
import com.trinitybytes.minka.features.exchanges.domain.ExchangesRepository
import com.trinitybytes.minka.features.items.domain.ListingStatus
import com.trinitybytes.minka.features.items.infrastructure.MockItemsServer
import com.trinitybytes.minka.features.items.infrastructure.OwnerReputations
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ExchangesModule {

    @Binds
    @Singleton
    abstract fun bindExchangesRepository(repository: KtorExchangesRepository): ExchangesRepository

    companion object {
        @Provides
        @Singleton
        fun provideExchangesCache(@ApplicationContext context: Context): ExchangesCache = DataStoreExchangesCache(
            minkaPreferencesDataStore { context.preferencesDataStoreFile("exchanges_cache") },
        )

        @Provides
        @Singleton
        fun provideMockReviewBook(storage: MockStorage, clock: Clock) = MockReviewBook(storage, clock)

        /** The items server reads reputations from the review book, never from the exchanges server. */
        @Provides
        fun provideOwnerReputations(book: MockReviewBook): OwnerReputations = OwnerReputations(book::reputations)

        /** The device's time zone, read on each injection: day separators, "Hoy" and the meeting day (7.01). */
        @Provides
        fun provideZoneId(): ZoneId = ZoneId.systemDefault()

        @Provides
        fun provideExchangeListings(items: MockItemsServer): ExchangeListings = ItemsExchangeListings(items)

        @Provides
        @Singleton
        @Suppress("LongParameterList")
        fun provideMockExchangesServer(
            storage: MockStorage,
            sessions: MockSessions,
            clock: Clock,
            names: MockUserNames,
            listings: ExchangeListings,
            reviews: MockReviewBook,
        ) = MockExchangesServer(storage, sessions, clock, names, listings, reviews)

        @Provides
        @ElementsIntoSet
        fun provideExchangesRoutes(server: MockExchangesServer): Set<MockRoute> = server.routes()
    }
}

/** [ExchangeListings] on the items mock server. */
class ItemsExchangeListings(private val items: MockItemsServer) : ExchangeListings {
    override suspend fun find(ids: Collection<String>) = items.tradedListings(ids)

    override suspend fun move(ids: Collection<String>, from: Set<ListingStatus>, to: ListingStatus) =
        items.moveListings(ids, from, to)
}
