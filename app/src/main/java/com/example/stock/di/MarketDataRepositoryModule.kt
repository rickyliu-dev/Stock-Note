package com.example.stock.di

import com.example.stock.core.data.market.MarketDataRepositoryImpl
import com.example.stock.core.domain.market.MarketDataRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class MarketDataRepositoryModule {

    @Binds
    abstract fun bindMarketDataRepository(impl: MarketDataRepositoryImpl): MarketDataRepository
}
