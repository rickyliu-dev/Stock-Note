package com.example.stock.di

import com.example.stock.core.data.repository.AccountRemoverImpl
import com.example.stock.core.domain.AccountDeletionHook
import com.example.stock.core.domain.AccountRemover
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

@Module
@InstallIn(SingletonComponent::class)
abstract class AccountDeletionHookModule {

    // 只宣告集合存在、不提供任何元素：flavor 沒有 @IntoSet 時（basic），注入的是空集合而不是編譯錯誤
    @Multibinds
    abstract fun accountDeletionHooks(): Set<AccountDeletionHook>

    @Binds
    abstract fun bindAccountRemover(impl: AccountRemoverImpl): AccountRemover
}
