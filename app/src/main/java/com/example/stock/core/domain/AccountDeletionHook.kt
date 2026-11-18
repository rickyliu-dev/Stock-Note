package com.example.stock.core.domain

/**
 * 帳戶刪除後的插入點。
 *
 * 核心資料庫裡跟著帳戶的資料（交易、資產走勢）靠外鍵自動刪除；
 * 但 flavor 自己的資料庫和核心之間無法建外鍵，所以由各 flavor 用 Hilt @IntoSet 提供實作，
 * 在帳戶刪除後清掉自己那邊以 accountId 對應的資料。
 * 沒有提供時（例如 basic）會注入空集合，見 AccountDeletionHookModule。做法同 BackupTarget、FeatureEntry。
 */
interface AccountDeletionHook {

    /** 核心已經把帳戶刪除成功之後呼叫 */
    suspend fun onAccountDeleted(accountId: Long)
}
