package com.example.stock.di

import com.example.stock.core.data.repository.AssetHistoryRepositoryImpl
import com.example.stock.core.data.repository.AssetHistoryStaleRepositoryImpl
import com.example.stock.core.domain.asset.AssetHistoryStaleRepository
import com.example.stock.core.domain.repository.AssetHistoryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AssetHistoryRepositoryModule {

    @Binds
    abstract fun bindAssetHistoryRepository(impl: AssetHistoryRepositoryImpl): AssetHistoryRepository

    @Binds
    abstract fun bindAssetHistoryStaleRepository(impl: AssetHistoryStaleRepositoryImpl): AssetHistoryStaleRepository
}
