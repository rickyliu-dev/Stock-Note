package com.example.stock.core.domain.swing.model

/**
 * 日曆季（卡 41）：Q1 = 1–3 月、Q2 = 4–6 月、Q3 = 7–9 月、Q4 = 10–12 月。
 * 起訖日與前後季的計算在 [com.example.stock.core.domain.swing.calc.SwingQuarterCalendar]。
 */
data class SwingQuarter(val year: Int, val quarter: Int) : Comparable<SwingQuarter> {

    init {
        require(quarter in 1..4) { "quarter 必須是 1～4：$quarter" }
    }

    override fun compareTo(other: SwingQuarter): Int =
        compareValuesBy(this, other, SwingQuarter::year, SwingQuarter::quarter)

    /** 例如「2026 Q3」，與試算表相同 */
    override fun toString(): String = "$year Q$quarter"
}
