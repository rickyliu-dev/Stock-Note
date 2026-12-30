package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingDebtRepayment
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.ofAccount
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/**
 * 在季結算以外償還前季欠帳分紅（雜項 28）。
 *
 * 金額從「日期所在那一季結算的 E」扣掉，對應的核心出金不算進那一季的 C。不設上限：
 * 還得比欠帳多時 E 會變成負數，之後的分紅先扣回來。只能記在最後一個已結算季之後、今天以前。
 */
class RecordSwingDebtRepaymentUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource,
    private val clock: SwingClock
) {

    /** 在核心新增一筆出金，並記成償還 */
    suspend fun recordNew(date: LocalDate, amount: Long, note: String = "") {
        val accountId = requireAccountId()
        requireDate(date, requireLastSettlement(accountId))
        if (amount <= 0L) throw SwingInputException("償還金額要大於 0")

        val transactionId = accountSource.addWithdrawal(
            accountId = accountId,
            date = date,
            amount = amount,
            note = note.trim().ifEmpty { NOTE }
        )
        try {
            repository.addDebtRepayment(
                SwingDebtRepayment(0L, accountId, date, amount, transactionId, createdCoreWithdrawal = true, note = note)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 兩個資料庫不在同一個 transaction：記不進來就把剛剛的出金刪掉，不留下沒對應的出金
            accountSource.deleteTransaction(transactionId)
            throw e
        }
    }

    /** 把核心本來就有的一筆出金記成償還（不再新增出金） */
    suspend fun linkExisting(transactionId: Long, note: String = "") {
        val accountId = requireAccountId()
        val last = requireLastSettlement(accountId)
        val flow = accountSource.observeCashFlows(accountId).first()
            .firstOrNull { it.transactionId == transactionId && it.type == SwingCashFlowType.WITHDRAW && !it.isStockMove }
            ?: throw SwingInputException("找不到這筆出金")
        val marked = repository.observeWithdrawalMarks().first().any { it.transactionId == transactionId }
        val linked = repository.observeDebtRepayments().first().any { it.transactionId == transactionId }
        if (marked || linked) throw SwingInputException("這筆出金已經算成分紅提領或償還了")
        requireDate(flow.date, last)
        if (flow.amount <= 0L) throw SwingInputException("償還金額要大於 0")

        repository.addDebtRepayment(
            SwingDebtRepayment(0L, accountId, flow.date, flow.amount, transactionId, createdCoreWithdrawal = false, note = note)
        )
    }

    private suspend fun requireAccountId(): Long =
        repository.observeSettings().first().swingAccountId ?: throw SwingInputException("請先在設定選擇波段帳戶")

    private suspend fun requireLastSettlement(accountId: Long): SwingSettlement =
        repository.observeSettlements().first().ofAccount(accountId).lastOrNull()
            ?: throw SwingInputException("還沒有任何結算紀錄，沒有欠帳可以還")

    private fun requireDate(date: LocalDate, last: SwingSettlement) {
        if (date > clock.today()) throw SwingInputException("日期不能晚於今天")
        if (date <= SwingQuarterCalendar.endDate(last.quarter)) {
            throw SwingInputException("${last.quarter} 已經結算，日期要在 ${SwingQuarterCalendar.endDate(last.quarter)} 之後")
        }
    }

    companion object {
        const val NOTE = "償還欠帳分紅"
    }
}
