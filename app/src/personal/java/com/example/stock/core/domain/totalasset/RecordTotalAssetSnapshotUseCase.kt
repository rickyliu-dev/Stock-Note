package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 存今天的整體資產（2026-12-18）。首頁更新報價後、打開整體資產頁時呼叫；同一天再存就覆蓋，所以一天只留最後一筆。
 * 期貨權益不回補：沒打開 App 的日子就沒有點。
 */
class RecordTotalAssetSnapshotUseCase @Inject constructor(
    private val observeHedgeOverview: ObserveHedgeOverviewUseCase,
    private val spotHoldingsSource: SpotHoldingsSource,
    private val repository: TotalAssetRepository,
    private val clock: HedgeClock
) {

    suspend operator fun invoke(): TotalAssetSnapshot {
        val overview = observeHedgeOverview().first()
        val snapshot = TotalAssetCalculator.compute(
            date = clock.today(),
            accounts = spotHoldingsSource.observeAccounts().first(),
            holdings = spotHoldingsSource.observeHoldings().first(),
            cashBalances = spotHoldingsSource.observeCashBalances().first(),
            selected = repository.observeSelectedAccountIds().first(),
            futuresEquity = futuresEquity(overview)
        )
        repository.save(snapshot)
        return snapshot
    }

    companion object {
        /** 用避險頁「估算權益數」那行；估算不出來時用最後一次輸入的權益數；都沒有時 null */
        fun futuresEquity(overview: HedgeOverview): Long? =
            overview.maintenanceEstimate?.equity ?: overview.latestMargin?.equity
    }
}
