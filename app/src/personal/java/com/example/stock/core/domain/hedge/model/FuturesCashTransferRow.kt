package com.example.stock.core.domain.hedge.model

/**
 * 期貨出入金清單的一列（卡 56）。
 *
 * @param accountName 核心帳戶名稱；帳戶已刪除時 null
 * @param isCoreTransactionMissing 核心那筆交易已經不在（使用者在核心刪掉，或帳戶被刪）
 * @param linkedOptionKind 這筆是收租可花／撥捐款連動記的出金時，是哪一種；一般出入金是 null（2026-12-16）
 */
data class FuturesCashTransferRow(
    val transfer: FuturesCashTransfer,
    val accountName: String?,
    val isCoreTransactionMissing: Boolean,
    val linkedOptionKind: OptionIncomeTransferKind? = null
) {
    val isAccountDeleted: Boolean get() = accountName == null
}
