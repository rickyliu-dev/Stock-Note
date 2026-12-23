package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingSettlementBuilder
import com.example.stock.core.domain.swing.model.SwingSettlementCommand
import com.example.stock.core.domain.swing.model.toBuckets
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 修改最後一季的結算（卡 41）。結算日期保留原本的；分配明細照這一季結算當時的項目和比例重算，
 * 之後在設定改的分配項目不影響舊的一季（2026-12-23：改比例不溯及既往）。
 * 不會改核心那筆分紅提領出金：M 和出金對不上時，總覽頁顯示警告。command.recordWithdrawal 不使用。
 */
class UpdateLastSwingSettlementUseCase @Inject constructor(
    private val repository: SwingRepository
) {

    /** @throws com.example.stock.core.domain.swing.model.SwingInputException 不是最後一季或輸入不合法 */
    suspend operator fun invoke(command: SwingSettlementCommand) {
        val settlements = repository.observeSettlements().first()
        SwingSettlementRules.requireLast(command.quarter, settlements)
        val original = settlements.last()
        repository.saveSettlement(SwingSettlementBuilder.build(command, original.allocations.toBuckets(), original.settledDate))
    }
}
