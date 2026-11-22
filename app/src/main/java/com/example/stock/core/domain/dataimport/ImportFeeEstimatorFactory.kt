package com.example.stock.core.domain.dataimport

/** 依「現在的」台股設定（費率、折扣、最低手續費）建立補算工具；設定讀一次，整批共用 */
interface ImportFeeEstimatorFactory {
    suspend fun current(): ImportFeeEstimator
}
