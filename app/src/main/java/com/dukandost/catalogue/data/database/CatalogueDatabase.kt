package com.dukandost.catalogue.data.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [CategoryEntity::class, ProductEntity::class, ProductAliasEntity::class, PriceHistoryEntity::class], version = 1, exportSchema = true)
abstract class CatalogueDatabase : RoomDatabase() {
    abstract fun catalogueDao(): CatalogueDao
}
