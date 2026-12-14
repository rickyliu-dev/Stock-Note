package com.example.stock.core.domain.hedge.model

/** 風險預算狀態（卡 57，追蹤表「預算狀態」）：只看 Call 的未平倉最大虧損 */
enum class OptionBudgetStatus(val label: String) {
    NO_OPEN("無未平倉"),
    WITHIN("在預算內"),

    /** 使用率 > 80% */
    NEAR_LIMIT("接近上限"),

    /** 使用率 > 100%，或預算是 0 卻有未平倉 */
    OVER("超過預算")
}
