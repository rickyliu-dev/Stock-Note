package com.example.stock.core.domain.hedge.model

/** 期貨出入金的方向（卡 56）。另一邊一律是勾選的現金帳戶（卡 53 不拆獨立備用金帳戶） */
enum class FuturesCashTransferDirection(val label: String) {
    /** 期貨出金 → 現金帳戶「入金」 */
    WITHDRAW("期貨出金"),

    /** 現金帳戶「出金」 → 期貨入金（補回維持率） */
    DEPOSIT("期貨入金")
}
