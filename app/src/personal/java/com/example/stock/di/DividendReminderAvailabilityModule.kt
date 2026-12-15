package com.example.stock.di

import com.example.stock.core.domain.dividend.DividendReminderAvailability
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 配息提醒：Pro 有避險功能，另外提醒股票期貨部位的除息扣款 */
@Module
@InstallIn(SingletonComponent::class)
object DividendReminderAvailabilityModule {

    @Provides
    fun provideDividendReminderAvailability(): DividendReminderAvailability = object : DividendReminderAvailability {
        override val futuresReminder: Boolean = true
    }
}
