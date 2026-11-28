package com.trinitybytes.minka.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Device cache of the listings a user has seen, so Inicio and "Mis publicaciones" still show their last
 * content without a connection (Figma 2.05). The server stays the source of truth.
 *
 * Version 2 adds the owner's reputation columns (phase 4); the automatic migration keeps cached rows, which
 * read as "Sin reseñas aún" until the next refresh.
 */
@Database(
    entities = [ListingEntity::class, FeedEntryEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(ListingConverters::class)
abstract class ItemsDatabase : RoomDatabase() {
    abstract fun listings(): ListingDao
}
