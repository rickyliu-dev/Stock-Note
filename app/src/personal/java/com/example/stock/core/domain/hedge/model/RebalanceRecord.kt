package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 再平衡紀錄（避險功能架構 5.7），也包含「檢查後決定不動」（lotsBefore == lotsAfter）。
 * 最新一筆的 weightedBaseValue 就是「上次再平衡時的加權市值」。
 *
 * @param weightedBaseValue 當時的避險基礎（元）
 * @param shortNotional 調整後的淨空單名目（元）
 * @param ratioBeforeBp 調整前的比例（bp）；無法推算時為 null
 * @param ratioAfterBp 調整後的比例（bp）
 */
data class RebalanceRecord(
    val id: Long = 0L,
    val date: LocalDate,
    val reason: RebalanceReason,
    val weightedBaseValue: Long,
    val shortNotional: Long,
    val lotsBefore: Long,
    val lotsAfter: Long,
    val ratioBeforeBp: Long?,
    val ratioAfterBp: Long,
    val note: String = ""
)
