package com.example.stock.core.domain.hedge.model

import com.example.stock.core.domain.hedge.HedgeSymbolConfig

/**
 * 同一帳戶、同一檔台股還有帶 .TW／.TWO 後綴的避險設定，要使用者選一筆保留（雜項 19）。
 * 代號遷移（HedgeDatabase v10）遇到同帳戶 .TW 與 .TWO 都有、沒有純代號時不替使用者決定，兩筆都留著。
 * 還沒選之前，這檔股票的持股（交易已是純代號）找不到設定，不計入避險基礎。
 *
 * @param code 純代號，例如 1234
 * @param options 這檔的所有設定：帶後綴的，以及已存在的純代號那筆；依代號排序
 */
data class SuffixedSymbolConflict(
    val accountId: Long,
    val accountName: String,
    val code: String,
    val options: List<HedgeSymbolConfig>
)
