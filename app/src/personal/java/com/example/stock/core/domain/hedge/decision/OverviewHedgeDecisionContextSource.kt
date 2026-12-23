package com.example.stock.core.domain.hedge.decision

import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 從避險頁的計算結果讀切換當下的狀態（2026-12-19）。
 * 維持率用估算維持率（和避險頁那行一樣），估算不出來時用維持率那行（最後一次輸入的加減之後的出入金）；避險比例用淨空單名目 ÷ 避險基礎。
 */
class OverviewHedgeDecisionContextSource @Inject constructor(
    private val observeHedgeOverview: ObserveHedgeOverviewUseCase
) : HedgeDecisionContextSource {

    override suspend fun current(): HedgeDecisionContext {
        val overview = observeHedgeOverview().first()
        val maintenance = overview.maintenanceEstimate?.maintenance?.ratioPct ?: overview.maintenance?.ratioPct
        return HedgeDecisionContext(
            maintenancePctTimes100 = HedgeDecisionText.pctTimes100(maintenance),
            hedgeRatioBp = HedgeDecisionText.ratioBp(overview.ratio.ratio)
        )
    }
}
