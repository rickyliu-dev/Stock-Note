package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import com.example.stock.core.domain.swing.model.SwingWithdrawalWarning

/** 比對結算紀錄的 M 與核心那幾筆分紅提領出金（卡 41） */
object SwingWithdrawalChecker {

    /**
     * @param marks 這一季的標記；沒有標記（例如補登的歷史季、選擇不記錄）時不檢查
     * @param cashFlows 波段帳戶目前所有的入金／出金
     */
    fun check(settlement: SwingSettlement, marks: List<SwingWithdrawalMark>, cashFlows: List<SwingCashFlow>): SwingWithdrawalWarning? {
        if (marks.isEmpty()) return null
        val withdrawals = cashFlows.filter { it.type == SwingCashFlowType.WITHDRAW && !it.isStockMove }.associateBy { it.transactionId }
        val found = marks.mapNotNull { withdrawals[it.transactionId] }
        return when {
            found.size < marks.size -> SwingWithdrawalWarning.DELETED
            found.sumOf { it.amount } != settlement.input.withdrawn -> SwingWithdrawalWarning.AMOUNT_MISMATCH
            else -> null
        }
    }
}
