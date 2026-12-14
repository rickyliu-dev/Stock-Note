package com.example.stock.core.domain.hedge.model

/**
 * 收租錢的去處（卡 57，2026-12-14 決定）：可花、買回現貨、捐款（從可花出）。
 * 取利本身記在每組價差上（OptionSpread.takeProfitAmount），不在這裡。
 */
enum class OptionIncomeTransferKind(val label: String) {
    /** 可花：生活支出。不進空單取利的 X% 獎勵帳戶，另外顯示 */
    SPEND("可花"),

    /** 買回現貨：指數回到建議進場點以下時買回 */
    BUY_BACK("買回現貨"),

    /** 捐款：從可花的錢裡出，算進今年的捐款進度 */
    DONATE("捐款")
}
