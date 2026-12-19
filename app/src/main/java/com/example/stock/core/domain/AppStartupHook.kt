package com.example.stock.core.domain

/**
 * App 啟動時的插入點（2026-12-19）：flavor 可以用 Hilt @IntoSet 提供實作，例如 personal 重新排維持率通知的背景檢查。
 * 沒有提供時（basic）注入空集合，見 AppStartupHookModule。做法同 QuoteRefreshHook。
 */
interface AppStartupHook {

    /** 在 Application.onCreate 呼叫（主執行緒）；要快、不要丟例外，耗時的事自己丟到背景 */
    fun onAppStart()
}
