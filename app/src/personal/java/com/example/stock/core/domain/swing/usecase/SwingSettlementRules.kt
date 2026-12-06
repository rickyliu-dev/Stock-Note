package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettlement
import kotlinx.datetime.LocalDate

/** 哪一季可以結算、修改、刪除（卡 41），幾個 UseCase 共用 */
internal object SwingSettlementRules {

    /** 新結算：季已經結束；有紀錄時必須是最後一季的下一季，沒有紀錄（補登第一季）時任何已結束的季都可以 */
    fun requireSettlable(quarter: SwingQuarter, settlements: List<SwingSettlement>, today: LocalDate) {
        if (quarter >= SwingQuarterCalendar.quarterOf(today)) throw SwingInputException("$quarter 還沒結束，不能結算")
        val last = settlements.lastOrNull() ?: return
        val expected = SwingQuarterCalendar.next(last.quarter)
        if (quarter != expected) throw SwingInputException("下一個要結算的是 $expected")
    }

    /** 修改、刪除：只能動最後一季 */
    fun requireLast(quarter: SwingQuarter, settlements: List<SwingSettlement>) {
        val last = settlements.lastOrNull()?.quarter ?: throw SwingInputException("還沒有任何結算紀錄")
        if (quarter != last) throw SwingInputException("只能修改或刪除最後一季（$last）")
    }
}
