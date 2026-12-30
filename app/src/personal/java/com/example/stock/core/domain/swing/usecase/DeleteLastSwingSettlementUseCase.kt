package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** 刪除某個帳戶最後一季的結算（卡 41）：一併刪掉核心那幾筆分紅提領出金與標記（撤銷） */
class DeleteLastSwingSettlementUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource
) {

    /** @throws com.example.stock.core.domain.swing.model.SwingInputException 不是最後一季 */
    suspend operator fun invoke(accountId: Long, quarter: SwingQuarter) {
        SwingSettlementRules.requireLast(accountId, quarter, repository.observeSettlements().first())
        // 核心那筆已經被手動刪掉也沒關係：刪除不存在的 id 不會出錯
        repository.findWithdrawalMarks(accountId, quarter).forEach { accountSource.deleteTransaction(it.transactionId) }
        repository.deleteWithdrawalMarks(accountId, quarter)
        repository.deleteSettlement(accountId, quarter)
    }
}
