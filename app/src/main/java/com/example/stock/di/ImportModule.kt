package com.example.stock.di

import com.example.stock.core.data.TwImportFeeEstimatorFactory
import com.example.stock.core.domain.dataimport.ImportFeeEstimatorFactory
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 資料匯入（卡 2a）：把 domain 的補算介面綁到 data 層的實作 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ImportModule {

    @Binds
    abstract fun bindImportFeeEstimatorFactory(impl: TwImportFeeEstimatorFactory): ImportFeeEstimatorFactory
}
