package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingSettlementInput

/** 季結算輸入值的檢查（卡 41），錯誤訊息可以直接顯示在畫面上 */
object SwingInputValidator {

    private const val MAX_BP = 10_000L

    fun validateRatios(profitShareBp: Long, cashCapBp: Long) {
        if (profitShareBp !in 0L..MAX_BP) throw SwingInputException("分紅比例必須在 0% ～ 100% 之間")
        if (cashCapBp !in 0L..MAX_BP) throw SwingInputException("現金提領上限必須在 0% ～ 100% 之間")
    }

    /** 結算前檢查：起點、欠帳、市值不能是負數；比例在範圍內；提領在 0 ～ K（季末現金可以是負的，K 會是 0） */
    fun validateInput(input: SwingSettlementInput) {
        if (input.startBase < 0L) throw SwingInputException("季初實質起點不能是負數")
        if (input.carriedDebt < 0L) throw SwingInputException("前季累積欠帳不能是負數")
        if (input.endHoldings < 0L) throw SwingInputException("季末庫存價值不能是負數")
        validateRatios(input.profitShareBp, input.cashCapBp)
        SwingSettlementCalculator.validateWithdrawn(
            input.withdrawn,
            SwingSettlementCalculator.calculate(input).withdrawable
        )
    }

    fun validateBenchmarkPrice(priceTimes100: Long?) {
        if (priceTimes100 != null && priceTimes100 <= 0L) throw SwingInputException("0050 價格必須大於 0")
    }
}
