package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingCarryOver
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingSettlementInput
import com.example.stock.core.domain.swing.model.SwingSettlementResult
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 波段帳戶季結算（卡 41），規則同試算表「波段收益分配」，只有一處不同：
 * 季末留存 L = H − M（試算表是 H − K）；M = K 時兩者相同，M 比 K 少時沒領的錢不會被重複計算。
 *
 * 虧損季刻意不設高水位線：I = 0，下一季的 B 直接用 H（大跌後不必等回本才分紅）。
 */
object SwingSettlementCalculator {

    private val BP_DIVISOR = BigDecimal(10_000)

    fun calculate(input: SwingSettlementInput): SwingSettlementResult {
        val costLine = input.startBase + input.newCapital
        val settlementBase = input.endCash + input.endHoldings
        val excessProfit = maxOf(settlementBase - costLine, 0L)
        val entitledDividend = BigDecimal(excessProfit)
            .multiply(BigDecimal(input.profitShareBp))
            .divide(BP_DIVISOR)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong() + input.carriedDebt
        val cashCap = BigDecimal(input.endCash)
            .multiply(BigDecimal(input.cashCapBp))
            .divide(BP_DIVISOR)
            .setScale(0, RoundingMode.FLOOR)
            .toLong()
        // 季末現金是負的（資料異常）時上限也不會變成負數
        val withdrawable = maxOf(minOf(entitledDividend, cashCap), 0L)
        return SwingSettlementResult(
            costLine = costLine,
            settlementBase = settlementBase,
            excessProfit = excessProfit,
            entitledDividend = entitledDividend,
            withdrawable = withdrawable,
            retained = settlementBase - input.withdrawn,
            remainingDebt = entitledDividend - input.withdrawn
        )
    }

    /** 下一季的 B、E */
    fun carryOver(result: SwingSettlementResult): SwingCarryOver =
        SwingCarryOver(startBase = result.retained, carriedDebt = result.remainingDebt)

    /** 實際提領必須在 0 ～ 可提領 K 之間 */
    fun validateWithdrawn(withdrawn: Long, withdrawable: Long) {
        if (withdrawn < 0L) throw SwingInputException("提領金額不能是負數")
        if (withdrawn > withdrawable) throw SwingInputException("提領金額不能超過可提領 $withdrawable 元")
    }
}
