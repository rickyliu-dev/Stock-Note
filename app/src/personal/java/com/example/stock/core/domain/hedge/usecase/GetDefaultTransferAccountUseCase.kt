package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeCashAccountCalculator
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.HedgeCashAccountConfigRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 記錄出入金時預設帶入的現金帳戶（卡 56 已確認 3）：
 * 只勾一個就是它；勾多個時用最新一筆出入金紀錄的帳戶（還在勾選中才算）；其他情況 null，要使用者選。
 */
class GetDefaultTransferAccountUseCase @Inject constructor(
    private val spotHoldingsSource: SpotHoldingsSource,
    private val cashAccountConfigRepository: HedgeCashAccountConfigRepository,
    private val transferRepository: FuturesCashTransferRepository
) {

    suspend operator fun invoke(): Long? {
        val included = HedgeCashAccountCalculator.rows(
            spotHoldingsSource.observeAccounts().first(),
            spotHoldingsSource.observeCashBalances().first(),
            cashAccountConfigRepository.observeAll().first()
        ).filter { it.included }.map { it.accountId }
        if (included.size == 1) return included.single()
        if (included.isEmpty()) return null
        // 只記期貨出金的那種沒有現金帳戶，跳過
        val latest = transferRepository.observeAll().first().firstOrNull { it.hasCashLeg }?.cashAccountId
        return latest?.takeIf { it in included }
    }
}
