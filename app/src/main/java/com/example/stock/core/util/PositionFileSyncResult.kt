package com.example.stock.core.util

/** 部位檔同步的結果；不影響備份本身成不成功 */
sealed class PositionFileSyncResult {
    /** 沒有選帳戶，雲端也沒有要清掉的檔案 */
    data object Skipped : PositionFileSyncResult()

    /** 已寫上雲端 */
    data object Updated : PositionFileSyncResult()

    /** 雲端的部位檔已刪掉 */
    data object Removed : PositionFileSyncResult()

    /** 已經不上傳了，但雲端的部位檔這次刪不掉（沒網路、沒權限、沒登入），下次再試 */
    data object RemovalPending : PositionFileSyncResult()

    /** 沒登入，或還沒同意（已取消）部位檔的雲端權限，要使用者在畫面上確認 */
    data object NeedsPermission : PositionFileSyncResult()

    data class Failed(val message: String) : PositionFileSyncResult()
}
