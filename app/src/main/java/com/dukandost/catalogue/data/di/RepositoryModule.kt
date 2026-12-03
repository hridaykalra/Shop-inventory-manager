package com.dukandost.catalogue.data.di

import com.dukandost.catalogue.data.repository.RoomCatalogueRepository
import com.dukandost.catalogue.domain.CatalogueRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun catalogueRepository(implementation: RoomCatalogueRepository): CatalogueRepository
}
