package com.example.stock.core.domain.market

/** 除息、除權、除權息 */
enum class ExRightType(val code: String) {
    CASH("cash"),
    STOCK("stock"),
    BOTH("both")
}
