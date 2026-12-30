package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingRecordOwner
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.ofAccount
import kotlinx.datetime.LocalDate

/** 哪一季可以結算、修改、刪除（卡 41），幾個 UseCase 共用；settlements 一律傳所有帳戶的，這裡只看 [accountId] 那一條 */
internal object SwingSettlementRules {

    /**
     * 新結算：季已經結束；這個帳戶有紀錄時必須是最後一季的下一季，
     * 沒有紀錄（第一季）時不能早於帳戶開始的那一季。
     */
    fun requireSettlable(
        accountId: Long,
        quarter: SwingQuarter,
        settlements: List<SwingSettlement>,
        opening: SwingAccountOpening?,
        today: LocalDate
    ) {
        if (settlements.any { it.accountId == SwingRecordOwner.UNASSIGNED }) {
            throw SwingInputException("請先到波段頁確認舊的結算紀錄是哪個帳戶的")
        }
        if (quarter >= SwingQuarterCalendar.quarterOf(today)) throw SwingInputException("$quarter 還沒結束，不能結算")
        val last = settlements.ofAccount(accountId).lastOrNull()
        if (last == null) {
            val start = opening?.let { SwingQuarterCalendar.quarterOf(it.date) } ?: return
            if (quarter < start) throw SwingInputException("這個帳戶從 $start 才開始，不用結算 $quarter")
            return
        }
        val expected = SwingQuarterCalendar.next(last.quarter)
        if (quarter != expected) throw SwingInputException("下一個要結算的是 $expected")
    }

    /** 修改、刪除：只能動這個帳戶的最後一季 */
    fun requireLast(accountId: Long, quarter: SwingQuarter, settlements: List<SwingSettlement>): SwingSettlement {
        val last = settlements.ofAccount(accountId).lastOrNull() ?: throw SwingInputException("還沒有任何結算紀錄")
        if (quarter != last.quarter) throw SwingInputException("只能修改或刪除最後一季（${last.quarter}）")
        return last
    }
}
