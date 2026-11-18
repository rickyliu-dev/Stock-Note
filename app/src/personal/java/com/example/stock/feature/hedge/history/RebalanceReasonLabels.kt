package com.example.stock.feature.hedge.history

import com.example.stock.core.domain.hedge.model.RebalanceReason

// 再平衡原因的顯示文字，紀錄頁與週檢視頁共用。這個檔只有函式，沒有類別。

fun RebalanceReason.label(): String = when (this) {
    RebalanceReason.INITIAL -> "建立基準"
    RebalanceReason.VALUE_MOVE -> "市值變動"
    RebalanceReason.SETTLEMENT -> "結算"
}
