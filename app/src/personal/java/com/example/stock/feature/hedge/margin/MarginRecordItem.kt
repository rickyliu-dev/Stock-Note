package com.example.stock.feature.hedge.margin

import com.example.stock.core.domain.hedge.model.Maintenance
import com.example.stock.core.domain.hedge.model.MarginRecord

/** 維持率歷史清單的一列：紀錄本身＋用目前規則算出來的維持率與狀態 */
data class MarginRecordItem(
    val record: MarginRecord,
    val maintenance: Maintenance
)
