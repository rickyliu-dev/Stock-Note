package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingDebtRepaymentCalculator
import com.example.stock.core.domain.swing.calc.SwingNewCapitalCalculator
import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.calc.SwingSettlementCalculator
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettlementDraft
import com.example.stock.core.domain.swing.model.SwingSettlementInput
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

/**
 * 結算某一季前，App 自動帶入的預設值（卡 41）：
 * B、E 接上一季（E 再扣掉本季償還的欠帳，雜項 28）；C 算當季出入金（排除分紅提領與償還欠帳）；F、G 讀季末（或之前最近）的資產快照；
 * 0050 季初價＝上季最後收盤、季末價＝本季最後收盤；M 預設等於可提領 K。
 */
class PrepareSwingSettlementUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource,
    private val clock: SwingClock
) {

    /** @throws SwingInputException 沒選波段帳戶、這一季還沒結束，或不是下一個要結算的季 */
    suspend operator fun invoke(quarter: SwingQuarter): SwingSettlementDraft {
        val settings = repository.observeSettings().first()
        val accountId = settings.swingAccountId ?: throw SwingInputException("請先在設定選擇波段帳戶")
        val settlements = repository.observeSettlements().first()
        SwingSettlementRules.requireSettlable(quarter, settlements, clock.today())

        val last = settlements.lastOrNull()
        val carry = last?.let { SwingSettlementCalculator.carryOver(SwingSettlementCalculator.calculate(it.input)) }
        val repayments = repository.observeDebtRepayments().first()
        val debtRepaid = if (last == null) 0L else SwingDebtRepaymentCalculator.repaidIn(repayments, quarter)
        val marks = repository.observeWithdrawalMarks().first().map { it.transactionId }.toSet() +
            SwingDebtRepaymentCalculator.transactionIds(repayments)
        val flows = accountSource.observeCashFlows(accountId).first()
        val endDate = SwingQuarterCalendar.endDate(quarter)
        val endValues = accountSource.valuesOnOrBefore(accountId, endDate)

        val withoutWithdrawal = SwingSettlementInput(
            startBase = carry?.startBase ?: 0L,
            newCapital = SwingNewCapitalCalculator.newCapital(flows, marks, quarter),
            carriedDebt = (carry?.carriedDebt ?: 0L) - debtRepaid,
            endCash = endValues?.cash ?: 0L,
            endHoldings = endValues?.holdings ?: 0L,
            withdrawn = 0L,
            profitShareBp = settings.profitShareBp,
            cashCapBp = settings.cashCapBp
        )
        val input = withoutWithdrawal.copy(withdrawn = SwingSettlementCalculator.calculate(withoutWithdrawal).withdrawable)
        return SwingSettlementDraft(
            quarter = quarter,
            input = input,
            result = SwingSettlementCalculator.calculate(input),
            benchmarkStartPriceTimes100 = accountSource.benchmarkCloseOnOrBefore(
                SwingQuarterCalendar.startDate(quarter).minus(1, DateTimeUnit.DAY)
            ),
            benchmarkEndPriceTimes100 = accountSource.benchmarkCloseOnOrBefore(endDate),
            isFirst = last == null,
            endValuesDate = endValues?.date,
            debtRepaid = debtRepaid
        )
    }
}
