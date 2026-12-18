package com.example.stock.di

import com.example.stock.core.data.repository.AppThemeRepositoryImpl
import com.example.stock.core.domain.repository.AppThemeRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// 主題顏色（2026-12-18 從避險搬到主設定），Basic 和 personal 都有
@Module
@InstallIn(SingletonComponent::class)
abstract class AppThemeModule {

    @Binds
    abstract fun bindAppThemeRepository(impl: AppThemeRepositoryImpl): AppThemeRepository
}
