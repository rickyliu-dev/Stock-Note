package com.example.stock.di

import com.example.stock.core.data.hedge.HedgeDatabase
import com.example.stock.core.data.swing.CoreSwingAccountSource
import com.example.stock.core.data.swing.SwingAccountDeletionHook
import com.example.stock.core.data.swing.SwingAllocationBucketDao
import com.example.stock.core.data.swing.SwingConfigDao
import com.example.stock.core.data.swing.SwingDebtRepaymentDao
import com.example.stock.core.data.swing.SwingRepositoryImpl
import com.example.stock.core.data.swing.SwingSettlementDao
import com.example.stock.core.data.swing.SwingWithdrawalMarkDao
import com.example.stock.core.data.swing.SystemSwingClock
import com.example.stock.core.domain.AccountDeletionHook
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import com.example.stock.feature.swing.SwingFeatureEntry
import com.example.stock.feature.swing.prompt.SwingDuePrompt
import com.example.stock.navigation.AccountPrompt
import com.example.stock.navigation.FeatureEntry
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/**
 * 波段帳戶季結算（卡 41，只有 personal 有）：swing_* 表的 DAO（放在 HedgeDatabase）、
 * domain 介面綁到 data 層的實作，以及加進核心插入點（刪除帳戶 hook、首頁入口、進入帳戶詢問）的實作。
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SwingModule {

    @Binds
    abstract fun bindSwingRepository(impl: SwingRepositoryImpl): SwingRepository

    @Binds
    abstract fun bindSwingAccountSource(impl: CoreSwingAccountSource): SwingAccountSource

    @Binds
    abstract fun bindSwingClock(impl: SystemSwingClock): SwingClock

    @Binds
    @IntoSet
    abstract fun bindSwingAccountDeletionHook(impl: SwingAccountDeletionHook): AccountDeletionHook

    // 加進核心宣告的 Set<FeatureEntry>（首頁入口）與 Set<AccountPrompt>（進入帳戶時的到期詢問）
    @Binds
    @IntoSet
    abstract fun bindSwingFeatureEntry(entry: SwingFeatureEntry): FeatureEntry

    @Binds
    @IntoSet
    abstract fun bindSwingDuePrompt(prompt: SwingDuePrompt): AccountPrompt

    companion object {
        @Provides
        fun provideSwingConfigDao(database: HedgeDatabase): SwingConfigDao = database.swingConfigDao()

        @Provides
        fun provideSwingAllocationBucketDao(database: HedgeDatabase): SwingAllocationBucketDao =
            database.swingAllocationBucketDao()

        @Provides
        fun provideSwingSettlementDao(database: HedgeDatabase): SwingSettlementDao = database.swingSettlementDao()

        @Provides
        fun provideSwingWithdrawalMarkDao(database: HedgeDatabase): SwingWithdrawalMarkDao =
            database.swingWithdrawalMarkDao()

        @Provides
        fun provideSwingDebtRepaymentDao(database: HedgeDatabase): SwingDebtRepaymentDao =
            database.swingDebtRepaymentDao()
    }
}
