package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.ShortProfitRewardCalculator
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.ShortProfitRewardSplit
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 空單取利出金要拆多少給獎勵帳戶（說明書 v0.11），X 用規則參數 shortProfitRewardPct。
 * 存檔與畫面預覽用同一個計算。不是空單取利出金、或金額 ≤ 0 時回傳 null（不拆）。
 */
class PreviewShortProfitRewardUseCase @Inject constructor(
    private val rulesRepository: HedgeRulesRepository
) {

    suspend operator fun invoke(
        direction: FuturesCashTransferDirection,
        amount: Long,
        isShortProfit: Boolean
    ): ShortProfitRewardSplit? {
        if (!isShortProfit || direction != FuturesCashTransferDirection.WITHDRAW || amount <= 0L) return null
        val pct = rulesRepository.observe().first().shortProfitRewardPct
        return ShortProfitRewardCalculator.split(amount, pct)
    }
}
