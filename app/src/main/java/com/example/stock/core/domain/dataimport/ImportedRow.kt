package com.example.stock.core.domain.dataimport

import com.example.stock.core.domain.model.TransactionItem

/**
 * CSV 的一列解析結果（卡 2a）：不是「可以匯入的交易」就是「錯誤原因」，不會默默略過。
 *
 * [lineNumber] 是檔案裡的行號（從 1 起算，含標題列），畫面上顯示給使用者對照。
 */
sealed interface ImportedRow {
    val lineNumber: Int

    /**
     * @param item 交易內容；accountId、id 在寫入時才決定
     * @param feeEstimated 手續費是 App 依目前設定補算的（CSV 沒填 fee，也沒有 total 可以反推）
     * @param taxEstimated 證交稅是 App 依規則補算的
     * @param feeFromTotal 手續費是從 total 反推的（買入：total − 價格 × 股數；賣出：扣除額 − 稅）
     * @param taxFromTotal 證交稅是從 total 拆出來的（照規則算，不超過實際扣除額）
     */
    data class Valid(
        override val lineNumber: Int,
        val item: TransactionItem,
        val feeEstimated: Boolean = false,
        val taxEstimated: Boolean = false,
        val feeFromTotal: Boolean = false,
        val taxFromTotal: Boolean = false
    ) : ImportedRow

    /** @param reason 可以直接顯示的錯誤原因 */
    data class Invalid(
        override val lineNumber: Int,
        val rawLine: String,
        val reason: String
    ) : ImportedRow
}
