package com.example.stock.feature.move

import com.example.stock.core.domain.stockmove.StockMovePlan

/** 換帳戶確認視窗和提示的文字（2026-12-30） */
object StockMoveTexts {

    const val RULE = "買賣紀錄、成本、買進日期和股息都跟著股票走，兩邊帳戶的現金維持不變。"

    const val RECORD_FAILED = "股票已經移動，現金也沒變，但移動的紀錄沒存好，波段季結算可能會把這次移動算成賺賠"

    /** 現金怎麼維持不變：要補幾筆、抵掉幾筆 */
    fun cashLines(plan: StockMovePlan): List<String> = buildList {
        val added = listOf(plan.source.name to plan.addedToSource, plan.target.name to plan.addedToTarget).filter { it.second > 0 }
        if (added.isNotEmpty()) {
            add(
                "App 會在原本的交易日補上出金或入金：" + added.joinToString("、") { (name, count) -> "「$name」$count 筆" } +
                    "，備註寫「換帳戶」。之後移回來會自動抵掉。"
            )
        }
        if (plan.offsetEntries > 0) add("之前移動時補的現金紀錄，這次會抵掉 ${plan.offsetEntries} 筆。")
        if (plan.cashRecordCount > 0) add("選到的 ${plan.cashRecordCount} 筆入金、出金或調整會連錢一起搬過去。")
    }
}
