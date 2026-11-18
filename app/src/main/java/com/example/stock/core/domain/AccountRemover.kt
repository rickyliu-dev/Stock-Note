package com.example.stock.core.domain

/**
 * 刪除核心帳戶的介面（domain 層）。實作在 data 層（AccountRemoverImpl），
 * 讓 DeleteAccountUseCase 不必 import data 層的 Repository 與 Entity。
 */
interface AccountRemover {

    /** 刪除帳戶；交易、資產走勢等核心資料靠外鍵一併刪除。帳戶不存在時不做任何事 */
    suspend fun removeAccount(accountId: Long)
}
