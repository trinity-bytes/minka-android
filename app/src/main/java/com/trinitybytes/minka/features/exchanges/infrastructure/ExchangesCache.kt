package com.trinitybytes.minka.features.exchanges.infrastructure

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.trinitybytes.minka.core.network.MinkaJson
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer

/**
 * Port to the device copy behind [KtorExchangesRepository], scoped to [viewerId]: the last list and threads
 * (offline reading, as items do), with each thread's closing key so a scanned code can be verified offline
 * (D3), and the closes confirmed offline that still have to reach the server (6.15).
 */
interface ExchangesCache {
    suspend fun putList(viewerId: String, exchanges: List<ExchangeDto>)

    suspend fun list(viewerId: String): List<ExchangeDto>?

    suspend fun putThread(viewerId: String, thread: ThreadDto)

    suspend fun thread(viewerId: String, id: String): ThreadDto?

    suspend fun pendingCloses(viewerId: String): List<PendingCloseDto>

    suspend fun savePendingCloses(viewerId: String, closes: List<PendingCloseDto>)
}

/** [ExchangesCache] in a Preferences DataStore, one JSON value per key. */
class DataStoreExchangesCache(
    private val dataStore: DataStore<Preferences>,
    private val codec: CoroutineDispatcher = Dispatchers.Default,
) : ExchangesCache {
    override suspend fun putList(viewerId: String, exchanges: List<ExchangeDto>) =
        write("list:$viewerId", encode { MinkaJson.encodeToString(EXCHANGES, exchanges) })

    override suspend fun list(viewerId: String): List<ExchangeDto>? =
        read("list:$viewerId")?.let { decode { MinkaJson.decodeFromString(EXCHANGES, it) } }

    override suspend fun putThread(viewerId: String, thread: ThreadDto) {
        val old = thread(viewerId, thread.exchange.id)
        // A later fetch without the key (the exchange ended) must not erase a key a pending close still needs.
        val kept = thread.copy(closingKey = thread.closingKey ?: old?.closingKey)
        val json = encode { MinkaJson.encodeToString(ThreadDto.serializer(), kept) }
        write("thread:$viewerId:${thread.exchange.id}", json)
    }

    override suspend fun thread(viewerId: String, id: String): ThreadDto? =
        read("thread:$viewerId:$id")?.let { decode { MinkaJson.decodeFromString(ThreadDto.serializer(), it) } }

    override suspend fun pendingCloses(viewerId: String): List<PendingCloseDto> =
        read("pending:$viewerId")?.let { decode { MinkaJson.decodeFromString(PENDING, it) } }.orEmpty()

    override suspend fun savePendingCloses(viewerId: String, closes: List<PendingCloseDto>) =
        write("pending:$viewerId", encode { MinkaJson.encodeToString(PENDING, closes) })

    // Threads grow with every message: (de)serialize on [codec], never on the caller's main dispatcher.
    private suspend fun encode(block: () -> String): String = withContext(codec) { block() }

    private suspend fun <T> decode(block: () -> T): T = withContext(codec) { block() }

    private suspend fun read(key: String): String? = dataStore.data.first()[stringPreferencesKey(key)]

    private suspend fun write(key: String, value: String) {
        dataStore.edit { it[stringPreferencesKey(key)] = value }
    }

    private companion object {
        val EXCHANGES = ListSerializer(ExchangeDto.serializer())
        val PENDING = ListSerializer(PendingCloseDto.serializer())
    }
}
