package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 檢查點判斷的結果。
 *
 * @param baseChange 目前避險基礎較上次再平衡的變動（0.062 代表 +6.2%）；沒有基準或基準為 0 時是 null
 * @param valueMoveReached 市值變動是否達到觸發幅度
 * @param settlementReached 今天落在結算週（結算日所在那週的週一到結算日當天），而且本週還沒記錄過再平衡
 * @param settlementHandled 今天落在結算週，但本週已經記錄過再平衡，所以不再因結算觸發
 * @param nextSettlementDate 最近到期的未平倉契約的結算日（預估，不處理假日順延）；沒有未平倉契約時是 null
 * @param daysToSettlement 距離結算日還有幾天（當天為 0）
 */
data class Checkpoint(
    val status: CheckpointStatus,
    val baseChange: BigDecimal?,
    val valueMoveReached: Boolean,
    val settlementReached: Boolean,
    val settlementHandled: Boolean = false,
    val nextSettlementDate: LocalDate?,
    val daysToSettlement: Int?
)
