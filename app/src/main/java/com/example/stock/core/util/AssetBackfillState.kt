package com.example.stock.core.util

/** 清除走勢後「立即補回」的狀態（卡 A3） */
sealed class AssetBackfillState {
    /** 沒有在補（或已取消） */
    data object Idle : AssetBackfillState()

    /** 已排入，等網路或等系統開始 */
    data object Waiting : AssetBackfillState()

    /** 補回中；total 為 0 代表還在準備（讀交易日、算要補幾天） */
    data class Running(val done: Int, val total: Int) : AssetBackfillState()

    /** 完成，寫入了幾天 */
    data class Finished(val written: Int) : AssetBackfillState()

    /** 重試多次仍失敗；已寫入的點保留，晚上的定期工作會接著補 */
    data object Failed : AssetBackfillState()
}
