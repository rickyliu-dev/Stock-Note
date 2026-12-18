package com.example.stock.di

import com.example.stock.core.data.navigation.NavOrderRepositoryImpl
import com.example.stock.navigation.NavOrderRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// 底部導覽列順序（2026-12-18），Basic 和 personal 都有
@Module
@InstallIn(SingletonComponent::class)
abstract class NavOrderModule {

    @Binds
    abstract fun bindNavOrderRepository(impl: NavOrderRepositoryImpl): NavOrderRepository
}
