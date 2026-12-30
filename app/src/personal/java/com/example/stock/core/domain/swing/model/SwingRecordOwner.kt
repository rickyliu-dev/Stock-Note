package com.example.stock.core.domain.swing.model

/**
 * 結算、償還、分紅提領標記的 accountId 除了核心的帳戶 id（從 1 開始），還有兩個特別的值（v42，2026-12-30）。
 */
object SwingRecordOwner {
    /** v41 以前的紀錄沒有存帳戶，升級後先放這裡，確認是哪個帳戶的之後才歸過去 */
    const val UNASSIGNED = 0L

    /** 使用者說原本的帳戶已經刪掉：只留著看，不接到任何帳戶 */
    const val DELETED = -1L
}
