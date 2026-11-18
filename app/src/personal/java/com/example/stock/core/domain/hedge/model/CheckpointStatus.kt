package com.example.stock.core.domain.hedge.model

/** 現在是不是可以動口數的檢查點（避險功能架構 6.5） */
sealed interface CheckpointStatus {

    /** 還沒有任何再平衡紀錄，要先記錄一次建立基準 */
    data object NoBaseline : CheckpointStatus

    /** 市值變動與結算兩個條件都沒到，不動作 */
    data object NotReached : CheckpointStatus

    /** 到檢查點了；兩個條件同時成立時 reason 以市值變動為主 */
    data class Reached(val reason: RebalanceReason) : CheckpointStatus
}
