package com.trinitybytes.minka.features.exchanges.infrastructure

import com.trinitybytes.minka.core.network.InMemoryMockStorage
import com.trinitybytes.minka.core.network.MinkaJson
import com.trinitybytes.minka.features.items.domain.SearchQuery
import com.trinitybytes.minka.features.items.domain.SearchSort
import com.trinitybytes.minka.features.items.infrastructure.ItemsHarness
import com.trinitybytes.minka.features.items.infrastructure.value
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The items side of phase 4: reputation in search (D9) and the seed of the exchanges. */
class ItemsReputationTest {
    private val harness = ExchangesHarness(user = "user-ana")
    private val items = harness.items

    @Test
    fun `Mejor calificado ranks rated owners by average and unrated ones last`() = runTest {
        val results = items.search(SearchQuery(sort = SearchSort.BEST_RATED)).value()
        val averages = results.map { it.owner.reputation.average }
        val rated = averages.takeWhile { it != null }.map { it!! }
        assertEquals(rated.sortedDescending(), rated)
        assertTrue(averages.drop(rated.size).all { it == null })
        assertEquals("seed-lucia", results.first().owner.id)
        assertTrue(results.any { it.owner.id == "seed-rosa" })
    }

    @Test
    fun `Reputación mínima drops lower averages and keeps unrated owners (D9)`() = runTest {
        val owners = items.search(SearchQuery(minRating = 4.5)).value().map { it.owner.id }.toSet()
        // Lucía 4,8 stays; Carlos 4,33 and María 4,5 against 4,5: Carlos goes, María stays.
        assertTrue("seed-lucia" in owners)
        assertTrue("seed-maria" in owners)
        assertTrue("seed-carlos" !in owners)
        assertTrue("seed-rosa" in owners)
        assertTrue("seed-diego" in owners)
        assertEquals(items.search(SearchQuery()).value().size, items.search(SearchQuery(minRating = null)).value().size)
    }

    @Test
    fun `the default sorts ignore reputation`() = runTest {
        val plain = ItemsHarness(user = "user-ana").repository
        val withReputation = items.search(SearchQuery(sort = SearchSort.NEWEST)).value().map { it.id }
        assertEquals(plain.search(SearchQuery(sort = SearchSort.NEWEST)).value().map { it.id }, withReputation)
        val nearest = items.search(SearchQuery(sort = SearchSort.NEAREST)).value().map { it.id }
        assertEquals(plain.search(SearchQuery(sort = SearchSort.NEAREST)).value().map { it.id }, nearest)
    }

    @Test
    fun `an items store from before phase 4 gets the exchange listings without losing its own`() = runTest {
        val storage = InMemoryMockStorage()
        val old = ItemsHarness(storage = storage)
        val mine = old.publishedDraft("Mío")
        // Rewrite the stored document as phase 3 left it: no exchange listings and no seed version.
        val json = MinkaJson.parseToJsonElement(storage.read("items")!!).jsonObject
        val phase3 = json["listings"]!!.jsonArray.filterNot {
            it.jsonObject["id"]!!.jsonPrimitive.content in EXCHANGE_LISTINGS
        }
        storage.write(
            "items",
            JsonObject(json - "seedVersion" + ("listings" to kotlinx.serialization.json.JsonArray(phase3))).toString(),
        )
        val upgraded = ExchangesHarness(user = "user-ana", storage = storage)
        assertEquals(mine.id, upgraded.items.detail(mine.id).value().value.id)
        EXCHANGE_LISTINGS.forEach { assertEquals(it, upgraded.items.detail(it).value().value.id) }
        val stored = MinkaJson.parseToJsonElement(storage.read("items")!!).jsonObject
        assertEquals(JsonPrimitive(2), stored["seedVersion"])
    }

    private companion object {
        val EXCHANGE_LISTINGS = listOf("seed-lucia-lamp", "seed-ana-books", "seed-ana-radio")
    }
}
