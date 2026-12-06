package com.example.stock.core.domain.swing.model

/**
 * 季結算的使用者輸入不合法時丟出，[reason] 是可以直接顯示在畫面上的說明。
 * 不共用避險的 HedgeInputException，讓 swing 與 hedge 兩個 package 互不依賴。
 */
class SwingInputException(val reason: String) : IllegalArgumentException(reason)
