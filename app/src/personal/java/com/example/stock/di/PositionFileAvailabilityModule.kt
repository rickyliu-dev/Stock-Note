package com.example.stock.di

import com.example.stock.core.domain.positionfile.PositionFileAvailability
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 部位檔：Pro 可以選一個帳戶上傳 */
@Module
@InstallIn(SingletonComponent::class)
object PositionFileAvailabilityModule {

    @Provides
    fun providePositionFileAvailability(): PositionFileAvailability = object : PositionFileAvailability {
        override val enabled: Boolean = true
    }
}
