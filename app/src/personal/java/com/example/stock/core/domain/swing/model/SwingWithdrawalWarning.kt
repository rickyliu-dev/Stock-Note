package com.example.stock.core.domain.swing.model

/** 結算紀錄與核心那筆分紅提領出金對不上時的警告（卡 41） */
enum class SwingWithdrawalWarning(val message: String) {
    /** 標記的出金在核心已經被刪除 */
    DELETED("對應的出金已刪除"),
    /** 標記的出金金額合計和本季實際提領不同 */
    AMOUNT_MISMATCH("對應的出金金額不同")
}
