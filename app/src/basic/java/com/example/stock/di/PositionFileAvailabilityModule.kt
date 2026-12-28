package com.example.stock.di

import com.example.stock.core.domain.positionfile.PositionFileAvailability
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 部位檔：Basic 給家人用，不提供 */
@Module
@InstallIn(SingletonComponent::class)
object PositionFileAvailabilityModule {

    @Provides
    fun providePositionFileAvailability(): PositionFileAvailability = object : PositionFileAvailability {
        override val enabled: Boolean = false
    }
}
