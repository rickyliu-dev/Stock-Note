package com.example.stock.di

import com.example.stock.core.data.quote.MisRemoteDataSource
import com.example.stock.core.domain.quote.MisQuoteSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class MisQuoteModule {

    @Binds
    abstract fun bindMisQuoteSource(impl: MisRemoteDataSource): MisQuoteSource
}
