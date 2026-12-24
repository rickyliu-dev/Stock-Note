package com.example.stock.core.domain.totalasset

import kotlinx.datetime.LocalDate

/**
 * 整體資產（含避險）每天一筆（2026-12-18）：期貨權益數＋現金＋選的帳戶股票現值＋自己新增的其他資產。
 * 和首頁各帳戶的資產走勢分開存、分開畫。期貨權益不回補，從裝好那天起每天存一筆；同一天再存就覆蓋。
 *
 * @param futuresEquity 期貨權益數（元）：避險頁的估算權益數，估算不出來時用最後一次輸入的權益數，都沒有時 0
 * @param cash 選的帳戶的現金合計（元，只算開現金管理的新台幣帳戶）
 * @param stockValue 選的帳戶的股票現值合計（元，只算新台幣帳戶；沒有報價的用平均成本，同核心）
 * @param hasFuturesEquity 當天有沒有權益數可用；沒有時 futuresEquity 是 0，畫面要提示
 * @param debt 當天質押＋貸款的剩餘合計（元，2026-12-18 v26 起存）；null 代表存的時候還沒有負債功能，
 *   或手動紀錄沒填負債。畫面用現在的負債紀錄推回那天的數字（TotalAssetCalculator.fillMissingDebt）
 * @param manual 自己補的過去紀錄（2026-12-22，[TotalAssetManualEntry]）：只有資產合計和負債，
 *   資產合計整筆放在 stockValue，期貨、現金和其他資產是 0，所以不要拿來看組成
 * @param debtEstimated debt 是用負債紀錄推回來的，不是當天存的或自己填的（2026-12-24）
 * @param otherAssets 那天的其他資產合計（元，2026-12-24）；不存在每日紀錄裡，讀的時候用 [OtherAssetCalculator.fill] 補
 */
data class TotalAssetSnapshot(
    val date: LocalDate,
    val futuresEquity: Long,
    val cash: Long,
    val stockValue: Long,
    val hasFuturesEquity: Boolean = true,
    val debt: Long? = null,
    val manual: Boolean = false,
    val otherAssets: Long = 0L,
    val debtEstimated: Boolean = false
) {
    /** 資產合計（不扣負債） */
    val total: Long get() = futuresEquity + cash + stockValue + otherAssets

    /** 淨值 = 資產合計 − 負債；debt 是 null 時當 0（先用 fillMissingDebt 補） */
    val net: Long get() = total - (debt ?: 0L)
}
