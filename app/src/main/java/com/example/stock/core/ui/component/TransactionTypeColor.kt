package com.example.stock.core.ui.component

import androidx.compose.ui.graphics.Color
import com.example.stock.core.domain.model.TransactionType

/**
 * 交易類型在畫面上的代表色。雜項 4 第 3 批：從 TransactionType（domain）搬出來，domain 不依賴 Compose；
 * 呼叫方式（type.getColor()）與內容不變。
 */
// 輔助屬性：定義每個類型的代表色
fun TransactionType.getColor(): Color {
    return when (this) {
        TransactionType.BUY -> Color(0xFF10B981) // 綠色
        TransactionType.SELL -> Color.Red
        TransactionType.DIVIDEND, TransactionType.STOCK_DIVIDEND -> Color(0xFFFFA000) // 橘色 (股利類)
        TransactionType.DEPOSIT -> Color(0xFF3B82F6) // 藍色 (入金)
        TransactionType.WITHDRAW -> Color(0xFF6B7280) // 灰色 (出金)
        TransactionType.ADJUSTMENT -> Color(0xFF9333EA) // 紫色 (調整)
        TransactionType.CAPITAL_REDUCTION -> Color(0xFFF43F5E) // 玫瑰色
        TransactionType.SPLIT -> Color(0xFF06B6D4) // 青色
    }
}
