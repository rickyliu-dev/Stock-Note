package com.example.stock.core.data.hedge

import com.example.stock.core.domain.AccountDeletionHook
import javax.inject.Inject

/**
 * 核心刪除帳戶後，清掉 hedge.db 裡那個帳戶的避險標的設定。
 *
 * hedge_symbol_config 以 accountId 對應核心的帳戶，但兩個資料庫之間無法建外鍵，不會自動刪除。
 * 其他避險的表（期貨部位、規則、維持率、再平衡、快照）是全域的，不分帳戶，所以不用清。
 * 由 HedgeRepositoryModule 用 @IntoSet 放進核心的 Set<AccountDeletionHook>。
 */
class HedgeAccountDeletionHook @Inject constructor(
    private val hedgeSymbolConfigDao: HedgeSymbolConfigDao
) : AccountDeletionHook {

    override suspend fun onAccountDeleted(accountId: Long) {
        hedgeSymbolConfigDao.deleteByAccount(accountId)
    }
}
