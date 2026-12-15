package com.example.stock.di

import com.example.stock.core.data.dividend.CoreDividendHoldingsSource
import com.example.stock.core.data.dividend.DividendReminderSettingsRepositoryImpl
import com.example.stock.core.data.dividend.ExDividendScheduleRepositoryImpl
import com.example.stock.core.domain.dividend.repository.DividendHoldingsSource
import com.example.stock.core.domain.dividend.repository.DividendReminderSettingsRepository
import com.example.stock.core.domain.dividend.repository.ExDividendScheduleRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 配息提醒（2026-12-15）：Basic、Pro 共用的部分。期貨的部分要不要有，看各 flavor 的 DividendReminderAvailability */
@Module
@InstallIn(SingletonComponent::class)
abstract class DividendReminderModule {

    @Binds
    abstract fun bindExDividendScheduleRepository(impl: ExDividendScheduleRepositoryImpl): ExDividendScheduleRepository

    @Binds
    abstract fun bindDividendReminderSettingsRepository(
        impl: DividendReminderSettingsRepositoryImpl
    ): DividendReminderSettingsRepository

    @Binds
    abstract fun bindDividendHoldingsSource(impl: CoreDividendHoldingsSource): DividendHoldingsSource
}
