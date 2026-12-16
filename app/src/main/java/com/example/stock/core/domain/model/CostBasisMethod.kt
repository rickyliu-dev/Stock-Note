package com.example.stock.core.domain.model

/**
 * 賣出時要沖銷哪幾筆買入（沖銷方式），決定已實現損益、剩餘成本與每筆買入的預估損益
 * 存在設定裡用的是 name，所以不要改 enum 名稱
 */
enum class CostBasisMethod(val label: String, val description: String) {
    AVERAGE_COST("平均成本法", "賣出時所有買入一起按比例扣，成本都用平均價"),
    FIFO("先進先出法", "同一天整張的買賣先互相抵銷（現沖，零股不算），其餘賣出先扣最早的買入，跟多數券商的庫存明細一樣"),
    LIFO("後進先出法", "賣出時先扣最近的買入");
}
