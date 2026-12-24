package com.example.stock.core.domain.totalasset.report

import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.totalasset.OtherAssetCalculator
import com.example.stock.core.domain.totalasset.OtherAssetRepository
import com.example.stock.core.domain.totalasset.TotalAssetCalculator
import com.example.stock.core.domain.totalasset.TotalAssetFlowSource
import com.example.stock.core.domain.totalasset.TotalAssetHistory
import com.example.stock.core.domain.totalasset.TotalAssetRepository
import com.example.stock.core.domain.totalasset.TotalAssetReturnCalculator
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 每個月的資產月報（2026-12-19）：用整體資產頁同一份資料（真實紀錄＋手動補的紀錄、同一個帳戶選擇、同一套出入金），
 * 所以月報的數字和整體資產頁對得起來。算法見 [MonthlyAssetReportCalculator]。
 */
class ObserveMonthlyAssetReportsUseCase @Inject constructor(
    private val repository: TotalAssetRepository,
    private val spotHoldingsSource: SpotHoldingsSource,
    private val debtRepository: DebtRepository,
    private val futuresCashTransferRepository: FuturesCashTransferRepository,
    private val totalAssetFlowSource: TotalAssetFlowSource,
    private val optionSpreadRepository: OptionSpreadRepository,
    private val otherAssetRepository: OtherAssetRepository,
    private val clock: HedgeClock
) {

    operator fun invoke(): Flow<List<MonthlyAssetReport>> {
        val accountIds = combine(
            repository.observeSelectedAccountIds(),
            spotHoldingsSource.observeAccounts()
        ) { selected, accounts -> TotalAssetCalculator.effectiveAccountIds(accounts, selected) }
            .distinctUntilChanged()

        val snapshots = combine(
            repository.observeSnapshots(),
            repository.observeManualEntries(),
            debtRepository.observeAll(),
            otherAssetRepository.observeAll()
        ) { recorded, manual, debts, others ->
            val filled = OtherAssetCalculator.fill(recorded, others)
            TotalAssetCalculator.fillMissingDebt(TotalAssetHistory.merge(filled, manual), debts)
        }

        val flows = combine(
            totalAssetFlowSource.observeAccountFlows(),
            futuresCashTransferRepository.observeAll(),
            accountIds,
            otherAssetRepository.observeAll()
        ) { accountFlows, transfers, ids, others ->
            TotalAssetReturnCalculator.selectFlows(accountFlows, transfers, ids, others)
        }

        return combine(
            snapshots,
            flows,
            optionSpreadRepository.observeAll(),
            otherAssetRepository.observeAll()
        ) { points, selectedFlows, spreads, others ->
            MonthlyAssetReportCalculator.build(
                snapshots = points,
                flows = selectedFlows,
                spreads = spreads,
                today = clock.today(),
                removals = OtherAssetCalculator.removals(others)
            )
        }
    }
}
