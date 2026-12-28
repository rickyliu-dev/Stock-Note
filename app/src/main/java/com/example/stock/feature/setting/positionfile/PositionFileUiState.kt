package com.example.stock.feature.setting.positionfile

import com.example.stock.core.domain.model.Account
import java.time.Instant

/**
 * 雲端備份頁「部位檔」卡片
 *
 * @param isAvailable 這個版本有沒有部位檔；沒有就不顯示卡片
 * @param selectedAccountId 選中的帳戶；null ＝ 不上傳
 * @param updatedAt 選中的帳戶上次成功寫上雲端的時間；null ＝ 還沒寫成功過
 * @param hasLeftoverFile 已經不上傳了，但雲端的舊部位檔還沒刪掉
 */
data class PositionFileUiState(
    val isAvailable: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val selectedAccountId: Long? = null,
    val updatedAt: Instant? = null,
    val hasLeftoverFile: Boolean = false
)
