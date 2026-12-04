package com.example.stock.di

import android.content.Context
import androidx.room.Room
import com.example.stock.core.data.market.DailyCloseDao
import com.example.stock.core.data.market.LastTradeDao
import com.example.stock.core.data.market.MarketCacheDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MarketCacheModule {

    // 不使用 fallbackToDestructiveMigration()：遷移規則見 docs/database-migrations.md
    @Provides
    @Singleton
    fun provideMarketCacheDatabase(@ApplicationContext context: Context): MarketCacheDatabase =
        Room.databaseBuilder(context, MarketCacheDatabase::class.java, MarketCacheDatabase.DATABASE_NAME).build()

    @Provides
    fun provideDailyCloseDao(database: MarketCacheDatabase): DailyCloseDao = database.dailyCloseDao()

    @Provides
    fun provideLastTradeDao(database: MarketCacheDatabase): LastTradeDao = database.lastTradeDao()
}
