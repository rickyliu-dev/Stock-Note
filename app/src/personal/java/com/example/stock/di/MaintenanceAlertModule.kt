package com.example.stock.di

import com.example.stock.core.data.alert.MaintenanceAlertNotifierImpl
import com.example.stock.core.data.alert.MaintenanceAlertPreferencesImpl
import com.example.stock.core.data.alert.MaintenanceAlertSchedulerImpl
import com.example.stock.core.data.alert.MaintenanceAlertStartupHook
import com.example.stock.core.domain.AppStartupHook
import com.example.stock.core.domain.alert.MaintenanceAlertNotifier
import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import com.example.stock.core.domain.alert.MaintenanceAlertScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** 維持率通知（2026-12-19，只有 personal） */
@Module
@InstallIn(SingletonComponent::class)
abstract class MaintenanceAlertModule {

    @Binds
    abstract fun bindPreferences(impl: MaintenanceAlertPreferencesImpl): MaintenanceAlertPreferences

    @Binds
    abstract fun bindNotifier(impl: MaintenanceAlertNotifierImpl): MaintenanceAlertNotifier

    @Binds
    abstract fun bindScheduler(impl: MaintenanceAlertSchedulerImpl): MaintenanceAlertScheduler

    @Binds
    @IntoSet
    abstract fun bindStartupHook(impl: MaintenanceAlertStartupHook): AppStartupHook
}
