package com.example.stock.core.domain.positionfile

import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** 部位檔的設定（雲端備份頁「部位檔」） */
interface PositionFileSettingsRepository {

    val settings: Flow<PositionFileSettings>

    /** 選要上傳的帳戶；null ＝ 不上傳 */
    suspend fun selectAccount(accountId: Long?)

    /** 選的帳戶已經從 App 刪除，改成不上傳；這時如果已經改選別的帳戶就不動 */
    suspend fun clearDeletedAccount(accountId: Long)

    /** 準備寫上雲端：先記下雲端可能有檔案 */
    suspend fun markRemoteFileMayExist()

    /** 寫好了。寫的途中如果改選別的帳戶，就不記這個時間 */
    suspend fun markUpdated(accountId: Long, at: Instant)

    /** 雲端的部位檔已經刪掉 */
    suspend fun markRemoteFileRemoved()
}
