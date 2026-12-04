package com.trinitybytes.minka.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ItemsDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), ItemsDatabase::class.java)

    @Test
    fun version_1_rows_survive_and_read_as_unrated() {
        helper.createDatabase(DB, 1).apply {
            execSQL(
                "INSERT INTO listings (viewerId, id, ownerId, ownerName, ownerDistrict, ownerMemberSince, photos, " +
                    "title, category, condition, wants, description, estimatedValue, district, meetingPoint, " +
                    "hideExactLocation, homeDelivery, status, createdAt, updatedAt, distanceKm) VALUES " +
                    "('ana', 'l1', 'lucia', 'Lucía', 'Miraflores', NULL, '[\"cover\"]', 'Mesa', 'HOME', 'GOOD', " +
                    "'[\"BOOKS\"]', NULL, NULL, 'Miraflores', NULL, 1, 0, 'ACTIVE', 1, 2, 1.5)",
            )
            close()
        }
        val migrated = helper.runMigrationsAndValidate(DB, 2, true)
        migrated.query("SELECT title, ownerRating, ownerReviewCount, ownerExchangeCount FROM listings").use {
            assertTrue(it.moveToFirst())
            assertEquals("Mesa", it.getString(0))
            assertTrue(it.isNull(1))
            assertEquals(0, it.getInt(2))
            assertEquals(0, it.getInt(3))
        }
        migrated.close()
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
