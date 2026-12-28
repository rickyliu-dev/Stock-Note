package com.example.stock.feature.setting.positionfile

import com.example.stock.core.util.PositionFileSyncResult

/** 選帳戶或關閉部位檔之後，給使用者看的訊息 */
object PositionFileMessages {

    fun afterSelection(result: PositionFileSyncResult): String = when (result) {
        PositionFileSyncResult.Updated -> "部位檔已寫上雲端"
        PositionFileSyncResult.Removed -> "已關閉，雲端的部位檔也刪掉了"
        PositionFileSyncResult.Skipped -> "已關閉部位檔"
        PositionFileSyncResult.RemovalPending -> "已關閉，但雲端的部位檔還沒刪掉，下次備份會再試"
        PositionFileSyncResult.NeedsPermission,
        is PositionFileSyncResult.Failed -> "已選好帳戶，但這次沒寫上雲端，下次備份會再試"
    }
}
