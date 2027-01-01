package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingRecordOwner
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.ofAccount
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * v41 以前的結算沒有存是哪個帳戶的，升級後歸到原本的帳戶（2026-12-30）。只改帳戶，數字不動。
 *
 * 不直接當成「現在選的波段帳戶」：可能更新前就換過帳戶。[assignIfProven] 有證據才自動歸，沒有就由使用者在總覽頁選。
 */
class AssignLegacySwingRecordsUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource
) {

    /**
     * 證據依序是：①當時記的分紅提領、償還出金在哪個帳戶；②結算存的季末現金和庫存，和哪個帳戶那天的資產快照完全一樣。
     * 剛好對到一個帳戶才歸；對到兩個以上或都對不到就不動。
     */
    suspend fun assignIfProven() {
        val settlements = repository.observeSettlements().first().ofAccount(SwingRecordOwner.UNASSIGNED)
        val transactionIds = legacyTransactionIds()
        if (settlements.isEmpty() && transactionIds.isEmpty()) return
        val accounts = accountSource.observeAccounts().first()
        val byTransactions = accounts.filter { account ->
            transactionIds.isNotEmpty() &&
                accountSource.observeCashFlows(account.id).first().any { !it.isStockMove && it.transactionId in transactionIds }
        }
        val owners = byTransactions.ifEmpty { accounts.filter { matchesSnapshot(it, settlements) } }
        owners.singleOrNull()?.let { repository.assignLegacyRecords(it.id) }
    }

    /**
     * 使用者選的帳戶；[SwingRecordOwner.DELETED] 代表原本的帳戶已經刪掉，只留著看。
     * @throws SwingInputException 找不到帳戶
     */
    suspend operator fun invoke(accountId: Long) {
        if (accountId != SwingRecordOwner.DELETED && accountSource.observeAccounts().first().none { it.id == accountId }) {
            throw SwingInputException("找不到這個帳戶")
        }
        repository.assignLegacyRecords(accountId)
    }

    private suspend fun legacyTransactionIds(): Set<Long> =
        repository.observeWithdrawalMarks().first()
            .filter { it.accountId == SwingRecordOwner.UNASSIGNED }.map { it.transactionId }.toSet() +
            repository.observeDebtRepayments().first()
                .filter { it.accountId == SwingRecordOwner.UNASSIGNED }.mapNotNull { it.transactionId }

    private suspend fun matchesSnapshot(account: SwingAccount, settlements: List<SwingSettlement>): Boolean =
        settlements.any { settlement ->
            val input = settlement.input
            // 0 對 0 不算證據
            if (input.endCash == 0L && input.endHoldings == 0L) return@any false
            // 舊紀錄存的是還沒扣賣出成本的市值，所以比原本的快照
            val values = accountSource.snapshotOnOrBefore(account.id, SwingQuarterCalendar.endDate(settlement.quarter))
            values != null && values.cash == input.endCash && values.holdings == input.endHoldings
        }
}
