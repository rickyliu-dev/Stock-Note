package com.example.stock.di

import com.example.stock.navigation.AccountPrompt
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

// 只宣告集合存在、不提供任何元素：flavor 沒有 @IntoSet 時，注入的是空集合而不是編譯錯誤
@Module
@InstallIn(SingletonComponent::class)
abstract class AccountPromptModule {

    @Multibinds
    abstract fun accountPrompts(): Set<AccountPrompt>
}
