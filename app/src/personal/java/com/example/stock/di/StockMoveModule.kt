package com.example.stock.di

import com.example.stock.core.data.hedge.HedgeDatabase
import com.example.stock.core.data.stockmove.StockMoveLogDao
import com.example.stock.core.data.stockmove.StockMoveLogHook
import com.example.stock.core.data.stockmove.StockMoveLogRepositoryImpl
import com.example.stock.core.data.swing.SwingStockMoveHook
import com.example.stock.core.domain.stockmove.StockMoveHook
import com.example.stock.core.domain.stockmove.StockMoveLogRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** 股票換帳戶的紀錄（2026-12-30，只有 personal 有），加進核心的 Set<StockMoveHook> */
@Module
@InstallIn(SingletonComponent::class)
abstract class StockMoveModule {

    @Binds
    abstract fun bindStockMoveLogRepository(impl: StockMoveLogRepositoryImpl): StockMoveLogRepository

    @Binds
    @IntoSet
    abstract fun bindStockMoveLogHook(impl: StockMoveLogHook): StockMoveHook

    @Binds
    @IntoSet
    abstract fun bindSwingStockMoveHook(impl: SwingStockMoveHook): StockMoveHook

    companion object {
        @Provides
        fun provideStockMoveLogDao(database: HedgeDatabase): StockMoveLogDao = database.stockMoveLogDao()
    }
}
