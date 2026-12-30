package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingSettlementCommand
import kotlinx.datetime.LocalDate

/** 檢查使用者送出的內容，組成要存的結算紀錄（分配明細依目前的分配項目凍結，卡 41） */
object SwingSettlementBuilder {

    /** @throws com.example.stock.core.domain.swing.model.SwingInputException 輸入不合法 */
    fun build(command: SwingSettlementCommand, buckets: List<SwingAllocationBucket>, settledDate: LocalDate): SwingSettlement {
        SwingInputValidator.validateInput(command.input)
        SwingInputValidator.validateBenchmarkPrice(command.benchmarkStartPriceTimes100)
        SwingInputValidator.validateBenchmarkPrice(command.benchmarkEndPriceTimes100)
        SwingAllocationCalculator.validateBuckets(buckets)
        return SwingSettlement(
            accountId = command.accountId,
            quarter = command.quarter,
            input = command.input,
            benchmarkStartPriceTimes100 = command.benchmarkStartPriceTimes100,
            benchmarkEndPriceTimes100 = command.benchmarkEndPriceTimes100,
            settledDate = settledDate,
            allocations = SwingAllocationCalculator.allocate(command.input.withdrawn, buckets).lines
        )
    }
}
