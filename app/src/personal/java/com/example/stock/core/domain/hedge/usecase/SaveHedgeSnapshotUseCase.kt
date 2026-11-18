package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeDisplayRounding
import com.example.stock.core.domain.hedge.model.HedgeSnapshot
import com.example.stock.core.domain.hedge.repository.HedgeSnapshotRepository
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 儲存本週快照：以當下的週檢視資料寫入當天的快照，同一天再存就覆蓋。
 */
class SaveHedgeSnapshotUseCase @Inject constructor(
    private val observeHedgeOverview: ObserveHedgeOverviewUseCase,
    private val snapshotRepository: HedgeSnapshotRepository
) {

    suspend operator fun invoke(): HedgeSnapshot {
        val overview = observeHedgeOverview().first()
        val snapshot = HedgeSnapshot(
            date = overview.today,
            weightedBaseValue = overview.baseValue,
            shortNotional = overview.notional.net,
            ratioBp = overview.ratio.ratio?.let { HedgeDisplayRounding.ratioToBp(it) } ?: 0L,
            shortLots = overview.netShortLots,
            // 維持率是安全指標，存整數時無條件捨去（299.6% 不要變成 300%）
            maintenancePct = overview.maintenance?.ratioPct?.setScale(0, RoundingMode.DOWN)?.toLong()
        )
        snapshotRepository.save(snapshot)
        return snapshot
    }
}
