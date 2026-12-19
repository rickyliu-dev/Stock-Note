package com.example.stock.core.domain.widget

import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** 算桌面小工具的數字（2026-12-19）：用快取的報價算，不抓網路、不存整體資產 */
class GetAssetWidgetSummaryUseCase @Inject constructor(
    private val observeHedgeOverview: ObserveHedgeOverviewUseCase,
    private val totalAsset: RecordTotalAssetSnapshotUseCase,
    private val clock: HedgeClock
) {

    suspend operator fun invoke(): AssetWidgetSummary {
        val overview = observeHedgeOverview().first()
        val snapshot = totalAsset.compute(overview)
        val maintenance = overview.maintenanceEstimate?.maintenance
        return AssetWidgetSummary(
            net = snapshot.net,
            total = snapshot.total,
            debt = snapshot.debt ?: 0L,
            hasFuturesEquity = snapshot.hasFuturesEquity,
            maintenanceRatioPct = maintenance?.ratioPct,
            maintenanceStatus = maintenance?.status,
            computedAt = clock.now()
        )
    }
}

/** 更新桌面小工具（Glance 在 data 層） */
interface AssetWidgetUpdater {
    /** 桌面上有沒有放這個小工具 */
    fun hasWidgets(): Boolean

    suspend fun updateAll()
}
