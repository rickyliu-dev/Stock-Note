package com.example.stock.di

import com.example.stock.core.data.report.MonthlyReportNotifierImpl
import com.example.stock.core.data.report.MonthlyReportPreferencesImpl
import com.example.stock.core.data.report.MonthlyReportRefreshHook
import com.example.stock.core.domain.QuoteRefreshHook
import com.example.stock.core.domain.totalasset.report.MonthlyReportNotifier
import com.example.stock.core.domain.totalasset.report.MonthlyReportPreferences
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** 每月資產月報（2026-12-19，只有 personal 有） */
@Module
@InstallIn(SingletonComponent::class)
abstract class MonthlyReportModule {

    @Binds
    abstract fun bindMonthlyReportPreferences(impl: MonthlyReportPreferencesImpl): MonthlyReportPreferences

    @Binds
    abstract fun bindMonthlyReportNotifier(impl: MonthlyReportNotifierImpl): MonthlyReportNotifier

    @Binds
    @IntoSet
    abstract fun bindMonthlyReportRefreshHook(impl: MonthlyReportRefreshHook): QuoteRefreshHook
}
