package com.example.stock.core.domain.hedge.model

/**
 * 使用者輸入不合法時由 UseCase 丟出，[reason] 是可以直接顯示在畫面上的說明。
 */
class HedgeInputException(val reason: String) : IllegalArgumentException(reason)
