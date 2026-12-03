package com.dukandost.catalogue.data.di

import android.content.Context
import androidx.room.Room
import com.dukandost.catalogue.data.database.CatalogueDao
import com.dukandost.catalogue.data.database.CatalogueDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): CatalogueDatabase =
        Room.databaseBuilder(context, CatalogueDatabase::class.java, "catalogue.db")
            .build()

    @Provides
    fun dao(database: CatalogueDatabase): CatalogueDao = database.catalogueDao()
}
