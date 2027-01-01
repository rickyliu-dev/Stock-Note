package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingBenchmarkCalculator
import com.example.stock.core.domain.swing.calc.SwingDebtRepaymentCalculator
import com.example.stock.core.domain.swing.calc.SwingDueCalculator
import com.example.stock.core.domain.swing.calc.SwingNewCapitalCalculator
import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.calc.SwingSettlementCalculator
import com.example.stock.core.domain.swing.calc.SwingWithdrawalChecker
import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingAccountTab
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCarryOver
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingDebtRepayment
import com.example.stock.core.domain.swing.model.SwingDebtStatus
import com.example.stock.core.domain.swing.model.SwingLegacyRecords
import com.example.stock.core.domain.swing.model.SwingOverview
import com.example.stock.core.domain.swing.model.SwingQuarterPreview
import com.example.stock.core.domain.swing.model.SwingRecordOwner
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingSettlementInput
import com.example.stock.core.domain.swing.model.SwingSettlementRow
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import com.example.stock.core.domain.swing.model.ofAccount
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart

/**
 * 季結算總覽頁：某個帳戶的歷史各季、到期未結算的季、進行中這一季的即時試算（卡 41）。
 * 每個帳戶各自一條（2026-12-30）：預設看目前的波段帳戶，也可以切過去看以前帳戶的紀錄（只能看）。
 */
class ObserveSwingOverviewUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource,
    private val clock: SwingClock,
    private val assignLegacyRecords: AssignLegacySwingRecordsUseCase
) {

    /** @param viewAccountId 要看哪個帳戶；null 或不在清單裡時看目前的波段帳戶 */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(viewAccountId: Flow<Long?> = flowOf(null)): Flow<SwingOverview> = combine(
        combine(
            repository.observeSettings(),
            repository.observeSettlements(),
            repository.observeWithdrawalMarks(),
            repository.observeDebtRepayments(),
            accountSource.observeAccounts()
        ) { settings, settlements, marks, repayments, accounts ->
            Records(settings, settlements, marks, repayments, accounts)
        },
        viewAccountId
    ) { records, requested -> Base(records, requested) }
        .flatMapLatest { base -> combine(observeLive(base), observeLegacy(base)) { live, legacy -> build(base, live, legacy) } }
        .onStart { assignLegacyRecords.assignIfProven() }

    /** 現在看的帳戶在核心的即時資料；帳戶已經刪掉或還沒確認時是空的 */
    private fun observeLive(base: Base): Flow<Live> {
        val id = base.viewedId?.takeIf { viewed -> base.records.accounts.any { it.id == viewed } } ?: return flowOf(Live())
        return combine(
            accountSource.observeCashFlows(id),
            accountSource.observeCurrentValues(id),
            accountSource.observeOpening(id)
        ) { flows, values, opening -> Live(flows, values, opening, exists = true) }
    }

    private fun observeLegacy(base: Base): Flow<SwingLegacyRecords?> {
        val legacy = base.records.settlements.ofAccount(SwingRecordOwner.UNASSIGNED)
        if (legacy.isEmpty()) return flowOf(null)
        val quarters = legacy.map { it.quarter }
        val accounts = base.records.accounts
        if (accounts.isEmpty()) return flowOf(SwingLegacyRecords(quarters, emptyList(), null))
        // 第一次結算的那一季結束時就已經有交易的帳戶才可能是原本的帳戶；之後才開的新帳戶不列
        val firstEnd = SwingQuarterCalendar.endDate(quarters.first())
        return combine(accounts.map { account -> accountSource.observeOpening(account.id) }) { openings ->
            val candidates = accounts.filterIndexed { index, _ -> openings[index]?.let { it.date <= firstEnd } == true }
                .map { SwingAccountTab(it.id, it.name) }
            SwingLegacyRecords(
                quarters = quarters,
                candidates = candidates,
                suggestedAccountId = base.account?.id?.takeIf { id -> candidates.any { it.id == id } }
            )
        }
    }

    private fun build(base: Base, live: Live, legacy: SwingLegacyRecords?): SwingOverview {
        val records = base.records
        val settlements = base.viewedId?.let { records.settlements.ofAccount(it) }.orEmpty()
        val marksByQuarter = records.marks.filter { it.accountId == base.viewedId }.groupBy { it.quarter }
        val last = settlements.lastOrNull()
        val history = settlements.map { settlement ->
            SwingSettlementRow(
                settlement = settlement,
                result = SwingSettlementCalculator.calculate(settlement.input),
                benchmarkReturnBp = SwingBenchmarkCalculator.returnBp(
                    settlement.benchmarkStartPriceTimes100,
                    settlement.benchmarkEndPriceTimes100
                ),
                // 帳戶不在了就拿不到出金，不檢查
                withdrawalWarning = if (!live.exists) null else
                    SwingWithdrawalChecker.check(settlement, marksByQuarter[settlement.quarter].orEmpty(), live.flows),
                isLast = settlement === last
            )
        }
        val overview = SwingOverview(
            settings = records.settings,
            account = base.account,
            tabs = base.tabs,
            viewedAccountId = base.viewedId,
            history = history,
            dueQuarters = emptyList(),
            currentPreview = null,
            legacy = legacy
        )
        // 結算、試算、償還只看目前的波段帳戶；舊紀錄還沒確認時先不算，免得接到錯的帳戶
        if (!overview.isViewingSelected || legacy != null) return overview

        val accountId = overview.viewedAccountId ?: return overview
        val repayments = records.repayments.filter { it.accountId == accountId }
        val excludedIds = records.marks.map { it.transactionId }.toSet() +
            SwingDebtRepaymentCalculator.transactionIds(records.repayments)
        val dueQuarters = SwingDueCalculator.dueQuarters(accountId, records.settlements, live.opening, clock.today())
        return overview.copy(
            dueQuarters = dueQuarters,
            currentPreview = if (dueQuarters.isEmpty()) preview(records.settings, last, repayments, live, excludedIds) else null,
            debtStatus = last?.let { debtStatus(it, repayments, live.flows, excludedIds) },
            startQuarter = live.opening?.let { SwingQuarterCalendar.quarterOf(it.date) }
        )
    }

    /** 有結算過就接最後一季；還沒結算過時，只有這一季才開始的帳戶能試算（從開始時的錢算起） */
    private fun preview(
        settings: SwingSettings,
        last: SwingSettlement?,
        repayments: List<SwingDebtRepayment>,
        live: Live,
        excludedIds: Set<Long>
    ): SwingQuarterPreview? {
        val values = live.values ?: return null
        val quarter = SwingQuarterCalendar.quarterOf(clock.today())
        val carry = when {
            last != null -> SwingSettlementCalculator.carryOver(SwingSettlementCalculator.calculate(last.input))
            live.opening != null && SwingQuarterCalendar.contains(quarter, live.opening.date) ->
                SwingCarryOver(startBase = live.opening.capital, carriedDebt = 0L)
            else -> return null
        }
        val input = SwingSettlementInput(
            startBase = carry.startBase,
            newCapital = SwingNewCapitalCalculator.newCapital(live.flows, excludedIds, quarter),
            carriedDebt = if (last == null) 0L else
                SwingDebtRepaymentCalculator.carriedDebt(carry.carriedDebt, repayments, quarter),
            endCash = values.cash,
            endHoldings = values.netHoldings,
            withdrawn = 0L,
            profitShareBp = settings.profitShareBp,
            cashCapBp = settings.cashCapBp
        )
        return SwingQuarterPreview(
            quarter = quarter,
            input = input,
            result = SwingSettlementCalculator.calculate(input),
            values = values,
            movedStocks = SwingNewCapitalCalculator.movedStocks(live.flows, quarter)
        )
    }

    private fun debtStatus(
        last: SwingSettlement,
        repayments: List<SwingDebtRepayment>,
        flows: List<SwingCashFlow>,
        excludedIds: Set<Long>
    ): SwingDebtStatus {
        val lastEnd = SwingQuarterCalendar.endDate(last.quarter)
        val (pending, settled) = repayments.partition { it.date > lastEnd }
        return SwingDebtStatus(
            lastQuarter = last.quarter,
            remainingDebt = SwingSettlementCalculator.calculate(last.input).remainingDebt,
            pendingRepayments = pending,
            settledRepayments = settled.asReversed(),
            linkableWithdrawals = flows
                .filter { it.type == SwingCashFlowType.WITHDRAW && !it.isStockMove && it.date > lastEnd && it.transactionId !in excludedIds }
                .sortedByDescending { it.date }
        )
    }

    private class Records(
        val settings: SwingSettings,
        val settlements: List<SwingSettlement>,
        val marks: List<SwingWithdrawalMark>,
        val repayments: List<SwingDebtRepayment>,
        val accounts: List<SwingAccount>
    )

    private class Live(
        val flows: List<SwingCashFlow> = emptyList(),
        val values: SwingAccountValues? = null,
        val opening: SwingAccountOpening? = null,
        val exists: Boolean = false
    )

    /** 有哪些帳戶可以看、現在看哪一個 */
    private class Base(val records: Records, requestedId: Long?) {
        val account: SwingAccount? = records.accounts.firstOrNull { it.id == records.settings.swingAccountId }

        /** 目前的波段帳戶在最前面，其他照最後結算的季由新到舊 */
        val tabs: List<SwingAccountTab> = run {
            val withRecords = records.settlements.groupBy { it.accountId }
                .entries.sortedByDescending { (_, list) -> list.maxOf { it.quarter } }
                .map { it.key }
            (listOfNotNull(account?.id) + withRecords).distinct().map { SwingAccountTab(it, nameOf(it)) }
        }

        /** 舊紀錄還沒確認時先看舊紀錄，讓使用者看得到要確認的是什麼 */
        val viewedId: Long? = listOfNotNull(requestedId, SwingRecordOwner.UNASSIGNED, account?.id)
            .firstOrNull { id -> tabs.any { it.id == id } }
            ?: tabs.firstOrNull()?.id

        private fun nameOf(id: Long): String = when (id) {
            SwingRecordOwner.UNASSIGNED -> "還沒確認的舊紀錄"
            else -> records.accounts.firstOrNull { it.id == id }?.name ?: "已刪除的帳戶"
        }
    }
}
