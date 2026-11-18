package com.example.stock.feature.hedge.history

import com.example.stock.core.domain.hedge.model.HedgeSnapshot
import com.example.stock.core.domain.hedge.model.RebalanceRecord

/** 紀錄頁的狀態：再平衡紀錄與週快照，都是最新的在最前面 */
data class HedgeHistoryUiState(
    val isLoading: Boolean = true,
    val rebalanceRecords: List<RebalanceRecord> = emptyList(),
    val snapshots: List<HedgeSnapshot> = emptyList()
)
