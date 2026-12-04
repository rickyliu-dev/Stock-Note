package com.example.stock.di

import com.example.stock.core.data.quote.InMemoryQuoteOriginStore
import com.example.stock.core.data.quote.RoomLastTradeStore
import com.example.stock.core.data.quote.StockPriceQuoteStore
import com.example.stock.core.data.quote.TwQuoteRepositoryImpl
import com.example.stock.core.data.quote.YahooFallbackQuoteSource
import com.example.stock.core.domain.quote.FallbackQuoteSource
import com.example.stock.core.domain.quote.LastTradeStore
import com.example.stock.core.domain.quote.QuoteOriginStore
import com.example.stock.core.domain.quote.QuoteStore
import com.example.stock.core.domain.quote.TwQuoteRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class QuoteModule {

    @Binds
    abstract fun bindTwQuoteRepository(impl: TwQuoteRepositoryImpl): TwQuoteRepository

    @Binds
    abstract fun bindFallbackQuoteSource(impl: YahooFallbackQuoteSource): FallbackQuoteSource

    @Binds
    abstract fun bindQuoteStore(impl: StockPriceQuoteStore): QuoteStore

    @Binds
    abstract fun bindLastTradeStore(impl: RoomLastTradeStore): LastTradeStore

    @Binds
    abstract fun bindQuoteOriginStore(impl: InMemoryQuoteOriginStore): QuoteOriginStore
}
