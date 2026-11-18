package com.example.stock.core.domain.hedge.model

/** 再平衡（或檢查點）的原因 */
enum class RebalanceReason {
    /** 建立基準：第一次記錄 */
    INITIAL,

    /** 加權市值較上次再平衡變動達到觸發幅度 */
    VALUE_MOVE,

    /** 結算 */
    SETTLEMENT
}
