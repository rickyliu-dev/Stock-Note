package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingBenchmarkCalculator
import com.example.stock.core.domain.swing.calc.SwingNewCapitalCalculator
import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.calc.SwingSettlementCalculator
import com.example.stock.core.domain.swing.calc.SwingWithdrawalChecker
import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingOverview
import com.example.stock.core.domain.swing.model.SwingQuarterPreview
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingSettlementInput
import com.example.stock.core.domain.swing.model.SwingSettlementRow
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** 季結算總覽頁：歷史各季、到期未結算的季、進行中這一季的即時試算（卡 41） */
class ObserveSwingOverviewUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource,
    private val clock: SwingClock
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<SwingOverview> = combine(
        repository.observeSettings(),
        repository.observeSettlements(),
        repository.observeWithdrawalMarks(),
        accountSource.observeAccounts()
    ) { settings, settlements, marks, accounts ->
        Base(settings, settlements, marks, accounts.firstOrNull { it.id == settings.swingAccountId })
    }.flatMapLatest { base ->
        val account = base.account
        if (account == null) {
            flowOf(build(base, emptyList(), null))
        } else {
            combine(
                accountSource.observeCashFlows(account.id),
                accountSource.observeCurrentValues(account.id)
            ) { flows, values -> build(base, flows, values) }
        }
    }

    private fun build(base: Base, flows: List<SwingCashFlow>, currentValues: SwingAccountValues?): SwingOverview {
        val marksByQuarter = base.marks.groupBy { it.quarter }
        val last = base.settlements.lastOrNull()
        val history = base.settlements.map { settlement ->
            SwingSettlementRow(
                settlement = settlement,
                result = SwingSettlementCalculator.calculate(settlement.input),
                benchmarkReturnBp = SwingBenchmarkCalculator.returnBp(
                    settlement.benchmarkStartPriceTimes100,
                    settlement.benchmarkEndPriceTimes100
                ),
                // 沒選帳戶時拿不到出金，不檢查
                withdrawalWarning = if (base.account == null) null else
                    SwingWithdrawalChecker.check(settlement, marksByQuarter[settlement.quarter].orEmpty(), flows),
                isLast = settlement === last
            )
        }
        val today = clock.today()
        val dueQuarters = if (base.account == null) emptyList() else SwingQuarterCalendar.dueQuarters(last?.quarter, today)
        val preview = if (base.account != null && last != null && dueQuarters.isEmpty() && currentValues != null) {
            val quarter = SwingQuarterCalendar.quarterOf(today)
            val carry = SwingSettlementCalculator.carryOver(SwingSettlementCalculator.calculate(last.input))
            val input = SwingSettlementInput(
                startBase = carry.startBase,
                newCapital = SwingNewCapitalCalculator.newCapital(flows, base.marks.map { it.transactionId }.toSet(), quarter),
                carriedDebt = carry.carriedDebt,
                endCash = currentValues.cash,
                endHoldings = currentValues.holdings,
                withdrawn = 0L,
                profitShareBp = base.settings.profitShareBp,
                cashCapBp = base.settings.cashCapBp
            )
            SwingQuarterPreview(quarter, input, SwingSettlementCalculator.calculate(input), currentValues)
        } else {
            null
        }
        return SwingOverview(
            settings = base.settings,
            account = base.account,
            history = history,
            dueQuarters = dueQuarters,
            currentPreview = preview
        )
    }

    private class Base(
        val settings: SwingSettings,
        val settlements: List<SwingSettlement>,
        val marks: List<SwingWithdrawalMark>,
        val account: SwingAccount?
    )
}
