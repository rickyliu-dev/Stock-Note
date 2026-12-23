package com.example.stock.feature.hedge.futures

import kotlinx.serialization.Serializable

/**
 * 對話框裡一個「自動帶入、可以手動改」的金額欄位（卡 31）。
 *
 * @param text 目前顯示的文字
 * @param edited 使用者改過這一欄；改過之後就不再被自動帶入的值覆蓋
 */
@Serializable
data class FeeTaxField(
    val text: String = "",
    val edited: Boolean = false
) {
    /** 使用者輸入 */
    fun typed(newText: String) = FeeTaxField(newText, edited = true)

    /** 套用自動算出的值；使用者改過，或算不出來（[suggested] 為 null）時不動 */
    fun suggest(suggested: Long?): FeeTaxField =
        if (edited || suggested == null) this else copy(text = suggested.toString())
}
