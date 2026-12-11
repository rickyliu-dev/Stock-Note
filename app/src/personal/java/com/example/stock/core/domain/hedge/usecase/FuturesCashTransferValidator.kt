package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeCashAccountCalculator
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.HedgeCashAccountConfigRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** 期貨出入金的共用檢查（卡 56）：金額 > 0；帳戶必須是勾選、開現金管理、新台幣的現金帳戶 */
class FuturesCashTransferValidator @Inject constructor(
    private val spotHoldingsSource: SpotHoldingsSource,
    private val cashAccountConfigRepository: HedgeCashAccountConfigRepository
) {

    fun checkAmount(amount: Long) {
        if (amount <= 0L) throw HedgeInputException("金額要大於 0")
    }

    suspend fun checkAccount(accountId: Long) {
        val rows = HedgeCashAccountCalculator.rows(
            spotHoldingsSource.observeAccounts().first(),
            spotHoldingsSource.observeCashBalances().first(),
            cashAccountConfigRepository.observeAll().first()
        )
        val row = rows.firstOrNull { it.accountId == accountId }
            ?: throw HedgeInputException("找不到這個現金帳戶")
        if (!row.isSelectable || !row.included) {
            throw HedgeInputException("只能選勾選參與避險、開現金管理的新台幣帳戶")
        }
    }
}
