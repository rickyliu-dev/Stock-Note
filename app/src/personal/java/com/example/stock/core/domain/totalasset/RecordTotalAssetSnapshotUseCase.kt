package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRepository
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
    private val debtRepository: DebtRepository,
    private val otherAssetRepository: OtherAssetRepository,
    private val clock: HedgeClock
) {

    suspend operator fun invoke(): TotalAssetSnapshot {
        val snapshot = compute()
        repository.save(snapshot)
        return snapshot
    }

    /** 算今天的整體資產但不存（2026-12-19，桌面小工具用）；已經有週檢視資料時傳進來，不用再算一次 */
    suspend fun compute(overview: HedgeOverview? = null): TotalAssetSnapshot {
        val hedge = overview ?: observeHedgeOverview().first()
        val today = clock.today()
        return TotalAssetCalculator.compute(
            date = today,
            accounts = spotHoldingsSource.observeAccounts().first(),
            holdings = spotHoldingsSource.observeHoldings().first(),
            cashBalances = spotHoldingsSource.observeCashBalances().first(),
            selected = repository.observeSelectedAccountIds().first(),
            futuresEquity = futuresEquity(hedge),
            // 2026-12-18：質押＋貸款今天的剩餘，一起存，之後改負債紀錄不會改到過去的點（要改用過去紀錄的「重算負債」）
            debt = DebtCalculator.totalDebt(debtRepository.observeAll().first(), today),
            // 2026-12-24：自己新增的其他資產；只在讀的時候算，不存進每日紀錄
            otherAssets = OtherAssetCalculator.amountOn(otherAssetRepository.observeAll().first(), today)
        )
    }

    companion object {
        /** 用避險頁「估算權益數」那行；估算不出來時用最後一次輸入的權益數加上之後的出入金；都沒有時 null */
        fun futuresEquity(overview: HedgeOverview): Long? =
            overview.maintenanceEstimate?.equity ?: overview.marginEquity
    }
}
