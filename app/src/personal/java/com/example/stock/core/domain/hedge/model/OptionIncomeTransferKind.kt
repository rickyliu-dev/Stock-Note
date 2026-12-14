package com.example.stock.core.domain.hedge.model

/** 收租資金分配的紀錄類型（卡 57，追蹤表「資金分配」頁的提領／回補） */
enum class OptionIncomeTransferKind(val label: String) {
    /** 轉到記帳 App 的「可提領」 */
    WITHDRAW("提領"),

    /** 轉到「回補」，之後買回現貨 */
    REPLENISH("回補")
}
