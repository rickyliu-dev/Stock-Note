package com.example.stock.core.domain.model

/**
 * 各帳戶的損益顯示模式：true＝累積損益、false＝庫存損益。
 * 還沒切換過的帳戶用 default（改成各帳戶分開記之前，全部帳戶共用的那個設定）。
 */
data class AccountProfitModes(
    val default: Boolean = true,
    val byAccount: Map<Long, Boolean> = emptyMap()
) {
    fun isCumulative(accountId: Long): Boolean = byAccount[accountId] ?: default
}
