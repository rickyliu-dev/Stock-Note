package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeCashAccountCalculator
import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.HedgeCashAccountConfigRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** 勾選／取消勾選某個帳戶參與避險備用金池（卡 29）。只有新台幣、有開現金管理的帳戶能勾 */
class UpdateHedgeCashAccountConfigUseCase @Inject constructor(
    private val spotHoldingsSource: SpotHoldingsSource,
    private val configRepository: HedgeCashAccountConfigRepository
) {

    /** @throws HedgeInputException 帳戶不存在，或要勾選不能勾的帳戶 */
    suspend operator fun invoke(accountId: Long, includeInPool: Boolean) {
        val account = spotHoldingsSource.observeAccounts().first().firstOrNull { it.id == accountId }
            ?: throw HedgeInputException("找不到這個帳戶")
        if (includeInPool) {
            if (!account.isHedgeCurrency) throw HedgeInputException(HedgeCashAccountCalculator.REASON_NOT_TWD)
            if (!account.cashManagementEnabled) throw HedgeInputException(HedgeCashAccountCalculator.REASON_NO_CASH_MANAGEMENT)
        }
        configRepository.save(HedgeCashAccountConfig(accountId, includeInPool))
    }
}
