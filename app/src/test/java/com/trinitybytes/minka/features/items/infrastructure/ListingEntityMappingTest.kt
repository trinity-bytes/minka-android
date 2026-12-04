package com.trinitybytes.minka.features.items.infrastructure

import com.trinitybytes.minka.core.database.ListingEntity
import com.trinitybytes.minka.features.items.domain.Category
import com.trinitybytes.minka.features.items.domain.Condition
import com.trinitybytes.minka.features.items.domain.ListingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListingEntityMappingTest {
    private fun entity(
        category: String = "SPORTS",
        condition: String = "GOOD",
        wants: List<String> = listOf("BOOKS"),
        status: String = "ACTIVE",
        photos: List<String> = listOf("cover", "second"),
    ) = ListingEntity(
        viewerId = "viewer",
        id = "l1",
        ownerId = "carlos",
        ownerName = "Carlos R.",
        ownerDistrict = "Miraflores",
        ownerMemberSince = null,
        photos = photos,
        title = "Bicicleta",
        category = category,
        condition = condition,
        wants = wants,
        description = null,
        estimatedValue = null,
        district = "Miraflores",
        meetingPoint = null,
        hideExactLocation = false,
        homeDelivery = false,
        status = status,
        createdAt = 0,
        updatedAt = 0,
        distanceKm = 2.5,
    )

    @Test fun `a stored row becomes a listing`() {
        val listing = entity().toDomain()
        assertEquals("cover", listing?.cover)
        assertEquals(listOf("second"), listing?.morePhotos)
        assertEquals(Category.SPORTS, listing?.category)
        assertEquals(Condition.GOOD, listing?.condition)
        assertEquals(listOf(Category.BOOKS), listing?.wants)
        assertEquals(ListingStatus.ACTIVE, listing?.status)
    }

    @Test fun `a row without photos is skipped`() {
        assertNull(entity(photos = emptyList()).toDomain())
    }

    @Test fun `a row with an unknown stored enum is skipped instead of throwing`() {
        assertNull(entity(category = "GONE_CATEGORY").toDomain())
        assertNull(entity(condition = "GONE_CONDITION").toDomain())
        assertNull(entity(status = "GONE_STATUS").toDomain())
    }

    @Test fun `unknown wants do not hide recognized wants`() {
        val listing = entity(wants = listOf("BOOKS", "GONE_CATEGORY", "TOOLS")).toDomain()
        assertEquals(listOf(Category.BOOKS, Category.TOOLS), listing?.wants)
    }

    @Test fun `a row with only unknown wants is skipped`() {
        assertNull(entity(wants = listOf("GONE_CATEGORY")).toDomain())
    }
}
