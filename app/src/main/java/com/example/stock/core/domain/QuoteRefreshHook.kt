package com.example.stock.core.domain

/**
 * 首頁「更新」報價之後的插入點（雜項 24）。
 *
 * 核心只更新現貨報價；flavor 可以用 Hilt @IntoSet 提供實作，順便更新自己的資料
 * （例如 personal 的期貨價格與原始保證金）。沒有提供時（basic）注入空集合，見 QuoteRefreshHookModule。
 * 做法同 AccountDeletionHook。
 */
interface QuoteRefreshHook {

    /** 首頁更新報價時呼叫（手動按更新、盤中自動更新都會叫）；自己處理節流與錯誤，不要丟例外 */
    suspend fun onQuotesRefreshed()
}
