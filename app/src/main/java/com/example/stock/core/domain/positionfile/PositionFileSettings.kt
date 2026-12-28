package com.example.stock.core.domain.positionfile

import java.time.Instant

/**
 * 部位檔的設定與狀態
 *
 * @param accountId 要寫出哪一個 App 帳戶的部位；null ＝ 不上傳
 * @param remoteFileMayExist 雲端可能還有一份部位檔。寫入前就先記下，刪除成功才清掉，
 *   所以關閉時沒網路，下次備份還會再刪一次
 * @param updatedAt 目前選的帳戶上次成功寫上雲端的時間；換帳戶後會清空
 */
data class PositionFileSettings(
    val accountId: Long? = null,
    val remoteFileMayExist: Boolean = false,
    val updatedAt: Instant? = null
)
