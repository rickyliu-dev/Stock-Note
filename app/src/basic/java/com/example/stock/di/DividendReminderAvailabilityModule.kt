package com.example.stock.di

import com.example.stock.core.domain.dividend.DividendReminderAvailability
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 配息提醒：Basic 沒有避險功能，只有現貨的快除息、記股息 */
@Module
@InstallIn(SingletonComponent::class)
object DividendReminderAvailabilityModule {

    @Provides
    fun provideDividendReminderAvailability(): DividendReminderAvailability = object : DividendReminderAvailability {
        override val futuresReminder: Boolean = false
    }
}
