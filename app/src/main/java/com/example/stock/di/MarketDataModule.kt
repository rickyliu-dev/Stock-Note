package com.example.stock.di

import com.example.stock.BuildConfig
import com.example.stock.core.data.market.OkHttpMarketDataRemoteDataSource
import com.example.stock.core.domain.market.MarketDataRemoteDataSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MarketDataModule {
    @Provides
    @Singleton
    fun provideMarketDataRemoteDataSource(client: OkHttpClient): MarketDataRemoteDataSource =
        OkHttpMarketDataRemoteDataSource(client, BuildConfig.MARKET_DATA_BASE_URL)
}
