package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 「記錄買回」預設帶入的現金帳戶（2026-12-17）：上一筆買回那筆出金進的帳戶；
 * 沒有的話照期貨出入金頁的規則（[GetDefaultTransferAccountUseCase]）。
 * 回傳的帳戶不一定還勾選參與避險，畫面只在清單裡有它時才預選。
 */
class GetDefaultBuyBackAccountUseCase @Inject constructor(
    private val optionTransferRepository: OptionIncomeTransferRepository,
    private val futuresTransferRepository: FuturesCashTransferRepository,
    private val getDefaultTransferAccount: GetDefaultTransferAccountUseCase
) {

    suspend operator fun invoke(): Long? {
        val lastBuyBack = optionTransferRepository.observeAll().first()
            .filter { it.kind == OptionIncomeTransferKind.BUY_BACK }
            .sortedWith(compareByDescending<OptionIncomeTransfer> { it.date }.thenByDescending { it.id })
            .firstNotNullOfOrNull { transfer ->
                transfer.futuresTransferId
                    ?.let { futuresTransferRepository.getById(it) }
                    ?.takeIf { it.hasCashLeg }
                    ?.cashAccountId
            }
        return lastBuyBack ?: getDefaultTransferAccount()
    }
}
