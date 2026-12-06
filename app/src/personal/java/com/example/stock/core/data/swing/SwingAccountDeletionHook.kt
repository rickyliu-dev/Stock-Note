package com.example.stock.core.data.swing

import com.example.stock.core.domain.AccountDeletionHook
import javax.inject.Inject

/**
 * 核心刪除帳戶後：刪的是波段帳戶就把 swing_config 的選擇清掉（卡 41）。
 * 結算紀錄與提領標記保留當歷史。由 SwingModule 用 @IntoSet 放進核心的 Set<AccountDeletionHook>。
 */
class SwingAccountDeletionHook @Inject constructor(
    private val configDao: SwingConfigDao
) : AccountDeletionHook {

    override suspend fun onAccountDeleted(accountId: Long) {
        configDao.clearAccount(accountId)
    }
}
