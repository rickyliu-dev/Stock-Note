package com.example.stock.core.domain.hedge.model

/** 收租資金分配的紀錄類型（卡 57，追蹤表「資金分配」頁的取利實收／提領／回補） */
enum class OptionIncomeTransferKind(val label: String) {
    /**
     * 取利實收：OP 被突破（漲過 SC）時從 00685L 賣現貨取利的實收金額，用來補價差虧損。
     * 取利金額要大於 OP 損失，多出來的才進 50/50（2026-12-14 決定）
     */
    TAKE_PROFIT("取利實收"),

    /** 轉到記帳 App 的「可提領」 */
    WITHDRAW("提領"),

    /** 轉到「回補」，之後買回現貨 */
    REPLENISH("回補")
}
