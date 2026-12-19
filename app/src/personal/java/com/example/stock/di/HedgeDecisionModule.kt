package com.example.stock.di

import com.example.stock.core.data.hedge.HedgeDecisionLogRepositoryImpl
import com.example.stock.core.domain.hedge.decision.HedgeDecisionContextSource
import com.example.stock.core.domain.hedge.decision.HedgeDecisionLogRepository
import com.example.stock.core.domain.hedge.decision.OverviewHedgeDecisionContextSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 避險決策紀錄（2026-12-19，只有 personal 有）。和 HedgeRepositoryModule 分開放，之後合併其他分支比較不會衝突 */
@Module
@InstallIn(SingletonComponent::class)
abstract class HedgeDecisionModule {

    @Binds
    abstract fun bindHedgeDecisionLogRepository(impl: HedgeDecisionLogRepositoryImpl): HedgeDecisionLogRepository

    @Binds
    abstract fun bindHedgeDecisionContextSource(impl: OverviewHedgeDecisionContextSource): HedgeDecisionContextSource
}
