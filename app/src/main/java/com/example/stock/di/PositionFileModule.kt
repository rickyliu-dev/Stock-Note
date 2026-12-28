package com.example.stock.di

import com.example.stock.core.data.positionfile.DrivePositionFileStore
import com.example.stock.core.data.positionfile.PositionFileSettingsRepositoryImpl
import com.example.stock.core.domain.positionfile.PositionFileSettingsRepository
import com.example.stock.core.domain.positionfile.PositionFileStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 部位檔（2026-12-28）。這個版本要不要有，看各 flavor 的 PositionFileAvailability */
@Module
@InstallIn(SingletonComponent::class)
abstract class PositionFileModule {

    @Binds
    abstract fun bindPositionFileSettingsRepository(
        impl: PositionFileSettingsRepositoryImpl
    ): PositionFileSettingsRepository

    @Binds
    abstract fun bindPositionFileStore(impl: DrivePositionFileStore): PositionFileStore
}
