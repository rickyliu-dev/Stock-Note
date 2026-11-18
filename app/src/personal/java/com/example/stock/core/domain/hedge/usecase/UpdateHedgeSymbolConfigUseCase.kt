package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.HedgeSymbolConfigRepository
import com.example.stock.core.domain.hedge.calc.HedgeWeightParser
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 勾選／取消勾選避險標的，或修改權重。使用者動到才寫入資料庫。
 */
class UpdateHedgeSymbolConfigUseCase @Inject constructor(
    private val configRepository: HedgeSymbolConfigRepository,
    private val spotHoldingsSource: SpotHoldingsSource
) {

    /**
     * @throws HedgeInputException 權重超出 0.01–9.99，或想把非新台幣帳戶的標的勾選計入
     */
    suspend operator fun invoke(
        accountId: Long,
        symbol: String,
        includeInExposure: Boolean,
        weightTimes100: Long
    ) {
        HedgeWeightParser.validate(weightTimes100)
        if (includeInExposure) {
            val account = spotHoldingsSource.observeAccounts().first().firstOrNull { it.id == accountId }
            if (account != null && !account.isHedgeCurrency) {
                throw HedgeInputException("「${account.name}」是 ${account.currency} 帳戶，沒有匯率可換算，不能計入避險基礎")
            }
        }
        configRepository.upsertConfig(
            HedgeSymbolConfig(
                accountId = accountId,
                symbol = symbol,
                includeInExposure = includeInExposure,
                weightTimes100 = weightTimes100
            )
        )
    }
}
