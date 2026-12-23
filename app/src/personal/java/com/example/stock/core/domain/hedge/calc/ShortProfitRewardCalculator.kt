package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ShortProfitRewardSplit

/**
 * 空單取利出金自動分配自我獎勵（說明書 v0.11）：出金的 X% 進獎勵帳戶，其餘 (100 − X)% 回現金帳戶。
 * 獎勵金額四捨五入到整數元（0.5 進位），回現金帳戶的是出金減掉獎勵，兩邊加起來一定等於出金。
 */
object ShortProfitRewardCalculator {

    const val MIN_PCT = 0L
    const val MAX_PCT = 100L

    /**
     * @param amount 出金金額（元），> 0
     * @param rewardPct X（0–100）；超出範圍時夾回 0–100
     */
    fun split(amount: Long, rewardPct: Long): ShortProfitRewardSplit {
        require(amount > 0L) { "金額要大於 0" }
        val pct = rewardPct.coerceIn(MIN_PCT, MAX_PCT)
        val reward = (amount * pct + 50L) / 100L
        return ShortProfitRewardSplit(pct = pct, reward = reward, toCash = amount - reward)
    }
}
