package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.ofAccount
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 刪除一筆償還欠帳（雜項 28）：已經算進某一季結算的不能刪（要先刪那一季）；
 * 出金是 App 記的就一起刪，連到核心原有出金的只刪連結。
 */
class DeleteSwingDebtRepaymentUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource
) {

    /** @throws SwingInputException 已經算進結算 */
    suspend operator fun invoke(id: Long) {
        val repayment = repository.observeDebtRepayments().first().firstOrNull { it.id == id } ?: return
        val last = repository.observeSettlements().first().ofAccount(repayment.accountId).lastOrNull()
        val quarter = SwingQuarterCalendar.quarterOf(repayment.date)
        if (last != null && quarter <= last.quarter) {
            throw SwingInputException("這筆已經算進 $quarter 的結算，要先刪掉那一季的結算")
        }
        repository.deleteDebtRepayment(id)
        val transactionId = repayment.transactionId
        if (repayment.createdCoreWithdrawal && transactionId != null) accountSource.deleteTransaction(transactionId)
    }
}
