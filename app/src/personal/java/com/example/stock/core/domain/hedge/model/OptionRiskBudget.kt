package com.example.stock.core.domain.hedge.model

/**
 * 收租的風險預算（卡 57，架構 15.3）：Call、Put 各自一份，由 OptionRiskBudgetCalculator 算。
 *
 * @param call Bear Call：長方名目（避險基礎 ＋ 未平倉期貨多單名目）撐
 * @param put Bull Put：淨空單名目撐（跌破 SP 時空單在賺）
 */
data class OptionRiskBudget(
    val call: OptionSideBudget,
    val put: OptionSideBudget
) {
    fun of(type: OptionSpreadType): OptionSideBudget = when (type) {
        OptionSpreadType.CALL -> call
        OptionSpreadType.PUT -> put
    }
}
