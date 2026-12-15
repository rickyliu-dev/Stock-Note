package com.example.stock.feature.hedge.common

/**
 * 區塊標題旁 i 圖示點開的公式說明（2026-12-15，Ricky：公式補充在 App 裡，點 i 就看得到）。
 * 純文字，由各頁的 *FormulaText 組好，畫面只負責顯示。
 *
 * @param title 對話框標題
 * @param intro 一兩句白話，說這一區在算什麼；沒有就 null
 * @param items 每一個數字的公式與代入你的數字
 */
data class FormulaExplanation(
    val title: String,
    val intro: String? = null,
    val items: List<FormulaItem>
)

/**
 * 一個數字怎麼算。
 *
 * @param name 數字的名稱，和畫面上的標籤一樣
 * @param formula 公式（白話）
 * @param mine 用你現在的數字代進去；算不出來時寫原因；不需要時 null
 */
data class FormulaItem(
    val name: String,
    val formula: String,
    val mine: String? = null
)
