package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.ofAccount
import kotlinx.datetime.LocalDate

/** 某個波段帳戶現在要結算哪幾季（2026-12-30，每個帳戶各自一條） */
object SwingDueCalculator {

    /**
     * 有結算過：接在這個帳戶的最後一季後面。
     *
     * 還沒結算過：帳戶是開始用季結算之後才開的（所有帳戶最早那次結算的季，或更晚），就從它開始的那一季問起；
     * 很久以前就有的帳戶不自動問，由使用者選從哪一季補登，免得一次問好幾年。
     * 完全沒有結算紀錄時，只有上一季才開始的帳戶會問。
     *
     * @param settlements 所有帳戶的結算
     * @param opening 還沒有任何交易時為 null，不問
     */
    fun dueQuarters(
        accountId: Long,
        settlements: List<SwingSettlement>,
        opening: SwingAccountOpening?,
        today: LocalDate
    ): List<SwingQuarter> {
        settlements.ofAccount(accountId).lastOrNull()?.let {
            return SwingQuarterCalendar.dueQuarters(it.quarter, today)
        }
        val start = opening?.let { SwingQuarterCalendar.quarterOf(it.date) } ?: return emptyList()
        val firstUsed = settlements.minOfOrNull { it.quarter }
            ?: SwingQuarterCalendar.previous(SwingQuarterCalendar.quarterOf(today))
        if (start < firstUsed) return emptyList()
        return SwingQuarterCalendar.dueQuarters(SwingQuarterCalendar.previous(start), today)
    }
}
