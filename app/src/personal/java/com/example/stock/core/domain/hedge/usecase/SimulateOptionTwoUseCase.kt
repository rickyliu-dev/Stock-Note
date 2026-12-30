package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.OptionTwoCalculator
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.OptionTwoResult
import com.example.stock.core.domain.hedge.model.SpotPurchase
import javax.inject.Inject

/**
 * 選擇 2（出金買現貨）試算（輔助 B）。不寫資料庫。
 * 以週檢視當下的資料為準（由呼叫端傳入），讓畫面可以邊輸入邊即時重算。
 */
class SimulateOptionTwoUseCase @Inject constructor() {

    /**
     * @throws HedgeInputException 沒有任何一檔、金額不是正數、總池不高於 T（有缺口）、沒有可買回的錢、買進合計超過可買回
     */
    operator fun invoke(overview: HedgeOverview, purchases: List<SpotPurchase>): OptionTwoResult {
        if (purchases.isEmpty()) throw HedgeInputException("請至少新增一檔要買的標的")
        purchases.forEach { purchase ->
            if (purchase.amount <= 0L) throw HedgeInputException("${purchase.symbol} 的買進金額要大於 0")
        }
        // 卡 29（架構 6.8 v1.9，說明書 v0.6）：上限改成「總池 − T」，取代 2026-11-18 的「出金合計 ≤ 可出金金額」。
        // 卡 53：T = 避險基礎 × 比例。沒有維持率紀錄時期貨權益當 0，T 照算，上限 = 現金合計 − T
        val pool = overview.reservePool ?: throw HedgeInputException("備用金池還沒算好，請稍後再試")
        if (pool.difference <= 0L) {
            throw HedgeInputException("總池低於目標值 T，不能試算買進（缺口 ${pool.gap} 元）")
        }
        // 2026-12-30：上限改成可買回（溢出的錢再扣掉還沒花的可花）
        if (pool.buyable <= 0L) {
            throw HedgeInputException("總池溢出的 ${pool.difference} 元要留給還沒花的可花，現在沒有可買回的錢")
        }
        val total = purchases.sumOf { it.amount }
        if (total > pool.buyable) {
            throw HedgeInputException("超過可買回 ${pool.buyable} 元")
        }
        return OptionTwoCalculator.simulate(
            baseValue = overview.baseValue,
            netShortNotional = overview.notional.net,
            pool = pool,
            purchases = purchases,
            rules = overview.rules
        )
    }
}
