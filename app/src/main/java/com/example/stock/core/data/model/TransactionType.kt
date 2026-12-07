package com.example.stock.core.data.model

import kotlinx.serialization.Serializable
import androidx.compose.ui.graphics.Color

@Serializable
enum class TransactionType(val label: String) {
    BUY("買入"),
    SELL("賣出"),
    DIVIDEND("現金股息"),       // 領現金
    STOCK_DIVIDEND("股票股利"), // 領股票 (配股)
    DEPOSIT("入金"),          // 存入現金到帳戶
    WITHDRAW("出金"),         // 從帳戶領出資金
    ADJUSTMENT("調整"),        // 將現金餘額直接設為 total (校正與實際餘額的差額)
    CAPITAL_REDUCTION("減資"),  // 退還現金並減少股數
    SPLIT("股票分割");          // 股數增加，股價變小

    // 輔助屬性：定義每個類型的代表色
    fun getColor(): Color {
        return when (this) {
            BUY -> Color(0xFF10B981) // 綠色
            SELL -> Color.Red
            DIVIDEND, STOCK_DIVIDEND -> Color(0xFFFFA000) // 橘色 (股利類)
            DEPOSIT -> Color(0xFF3B82F6) // 藍色 (入金)
            WITHDRAW -> Color(0xFF6B7280) // 灰色 (出金)
            ADJUSTMENT -> Color(0xFF9333EA) // 紫色 (調整)
            CAPITAL_REDUCTION -> Color(0xFFF43F5E) // 玫瑰色
            SPLIT -> Color(0xFF06B6D4) // 青色
        }
    }
}
