package com.example.stock.di

import com.example.stock.core.domain.QuoteRefreshHook
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

@Module
@InstallIn(SingletonComponent::class)
abstract class QuoteRefreshHookModule {

    // 只宣告集合存在、不提供任何元素：flavor 沒有 @IntoSet 時（basic），注入的是空集合
    @Multibinds
    abstract fun quoteRefreshHooks(): Set<QuoteRefreshHook>
}
