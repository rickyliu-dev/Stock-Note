package com.example.stock.core.domain.swing.model

/** 季結算設定（卡 41），比例單位 bp */
data class SwingSettings(
    /** 還沒選波段帳戶時為 null */
    val swingAccountId: Long? = null,
    val profitShareBp: Long = DEFAULT_PROFIT_SHARE_BP,
    val cashCapBp: Long = DEFAULT_CASH_CAP_BP
) {
    companion object {
        const val DEFAULT_PROFIT_SHARE_BP = 5_000L
        const val DEFAULT_CASH_CAP_BP = 8_000L
    }
}
