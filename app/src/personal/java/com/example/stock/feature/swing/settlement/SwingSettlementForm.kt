package com.example.stock.feature.swing.settlement

import com.example.stock.core.domain.swing.model.SwingSettlementInput
import com.example.stock.feature.swing.common.SwingInputParser

/** 結算頁的輸入欄位文字（卡 41），代號對應試算表的欄位 */
data class SwingSettlementForm(
    val startBase: String = "",
    val newCapital: String = "",
    val carriedDebt: String = "",
    val endCash: String = "",
    val endHoldings: String = "",
    val withdrawn: String = "",
    val benchmarkStart: String = "",
    val benchmarkEnd: String = "",
    /** 是否同時在核心記一筆分紅提領出金（只有新結算會用到） */
    val recordWithdrawal: Boolean = true
) {
    /** @throws com.example.stock.core.domain.swing.model.SwingInputException 欄位不是數字 */
    fun toInput(profitShareBp: Long, cashCapBp: Long): SwingSettlementInput = SwingSettlementInput(
        startBase = SwingInputParser.money(startBase, "季初實質起點"),
        newCapital = SwingInputParser.money(newCapital, "當季新投入資金"),
        carriedDebt = SwingInputParser.money(carriedDebt, "前季累積欠帳"),
        endCash = SwingInputParser.money(endCash, "季末帳戶現金"),
        endHoldings = SwingInputParser.money(endHoldings, "季末庫存價值"),
        withdrawn = SwingInputParser.money(withdrawn, "本季實際提領"),
        profitShareBp = profitShareBp,
        cashCapBp = cashCapBp
    )

    companion object {
        fun from(input: SwingSettlementInput, benchmarkStart: Long?, benchmarkEnd: Long?, recordWithdrawal: Boolean) =
            SwingSettlementForm(
                startBase = input.startBase.toString(),
                newCapital = input.newCapital.toString(),
                carriedDebt = input.carriedDebt.toString(),
                endCash = input.endCash.toString(),
                endHoldings = input.endHoldings.toString(),
                withdrawn = input.withdrawn.toString(),
                benchmarkStart = SwingInputParser.priceText(benchmarkStart),
                benchmarkEnd = SwingInputParser.priceText(benchmarkEnd),
                recordWithdrawal = recordWithdrawal
            )
    }
}
