package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingDebtRepaymentCalculator
import com.example.stock.core.domain.swing.calc.SwingDueCalculator
import com.example.stock.core.domain.swing.calc.SwingNewCapitalCalculator
import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.calc.SwingSettlementCalculator
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSellCost
import com.example.stock.core.domain.swing.model.SwingSettlementDraft
import com.example.stock.core.domain.swing.model.SwingSettlementInput
import com.example.stock.core.domain.swing.model.ofAccount
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/**
 * 結算某一季前，App 自動帶入的預設值（卡 41）：
 * B、E 接這個帳戶的上一季（E 再扣掉本季償還的欠帳，雜項 28）；C 算當季出入金（排除分紅提領與償還欠帳）；F、G 讀季末（或之前最近）的資產快照，
 * G 再扣掉照那天收盤價預估的賣出手續費與證交稅（2027-01-01）；
 * 0050 季初價＝上季最後收盤、季末價＝本季最後收盤；M 預設等於可提領 K。
 *
 * 每個帳戶各自一條（2026-12-30）：新帳戶的第一季不接舊帳戶，見 [firstStartBase]。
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
        val opening = accountSource.observeOpening(accountId).first()
        SwingSettlementRules.requireSettlable(accountId, quarter, settlements, opening, clock.today())

        val last = settlements.ofAccount(accountId).lastOrNull()
        val carry = last?.let { SwingSettlementCalculator.carryOver(SwingSettlementCalculator.calculate(it.input)) }
        val firstStart = if (last == null) firstStartBase(accountId, quarter, opening) else null
        val allRepayments = repository.observeDebtRepayments().first()
        val debtRepaid = if (last == null) 0L else
            SwingDebtRepaymentCalculator.repaidIn(allRepayments.filter { it.accountId == accountId }, quarter)
        // 交易 id 不分帳戶都是唯一的：排除用全部的標記，才不會漏掉
        val marks = repository.observeWithdrawalMarks().first().map { it.transactionId }.toSet() +
            SwingDebtRepaymentCalculator.transactionIds(allRepayments)
        val flows = accountSource.observeCashFlows(accountId).first()
        val endDate = SwingQuarterCalendar.endDate(quarter)
        val endValues = accountSource.valuesOnOrBefore(accountId, endDate)

        val withoutWithdrawal = SwingSettlementInput(
            startBase = carry?.startBase ?: firstStart?.amount ?: 0L,
            newCapital = SwingNewCapitalCalculator.newCapital(flows, marks, quarter),
            carriedDebt = (carry?.carriedDebt ?: 0L) - debtRepaid,
            endCash = endValues?.cash ?: 0L,
            endHoldings = endValues?.netHoldings ?: 0L,
            withdrawn = 0L,
            profitShareBp = settings.profitShareBp,
            cashCapBp = settings.cashCapBp
        )
        val input = withoutWithdrawal.copy(withdrawn = SwingSettlementCalculator.calculate(withoutWithdrawal).withdrawable)

        return SwingSettlementDraft(
            accountId = accountId,
            quarter = quarter,
            input = input,
            result = SwingSettlementCalculator.calculate(input),
            benchmarkStartPriceTimes100 = accountSource.benchmarkCloseOnOrBefore(
                SwingQuarterCalendar.startDate(quarter).minus(1, DateTimeUnit.DAY)
            ),
            benchmarkEndPriceTimes100 = accountSource.benchmarkCloseOnOrBefore(endDate),
            isFirst = last == null,
            startBaseDate = firstStart?.date,
            startSellCost = firstStart?.sellCost ?: SwingSellCost.NONE,
            isBackfill = last == null &&
                quarter !in SwingDueCalculator.dueQuarters(accountId, settlements, opening, clock.today()),
            endValues = endValues,
            debtRepaid = debtRepaid,
            movedStocks = SwingNewCapitalCalculator.movedStocks(flows, quarter)
        )
    }

    /**
     * 第一季的 B：帳戶就是這一季開始的，用開始時就有的錢（入金算在 C，不重複）；
     * 更早就有的帳戶，用上季末（或之前最近）的資產快照，一樣先扣賣出成本：和 G 同一種算法，這一季才不會把成本全部算成虧損。都沒有就回傳 null，由使用者填。
     */
    private suspend fun firstStartBase(accountId: Long, quarter: SwingQuarter, opening: SwingAccountOpening?): StartBase? {
        if (opening != null && SwingQuarterCalendar.contains(quarter, opening.date)) {
            return StartBase(opening.date, opening.capital)
        }
        val before = SwingQuarterCalendar.startDate(quarter).minus(1, DateTimeUnit.DAY)
        return accountSource.valuesOnOrBefore(accountId, before)?.let { StartBase(it.date, it.cash + it.netHoldings, it.sellCost) }
    }

    private class StartBase(val date: LocalDate, val amount: Long, val sellCost: SwingSellCost = SwingSellCost.NONE)
}
