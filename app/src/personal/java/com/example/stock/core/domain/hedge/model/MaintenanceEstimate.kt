package com.example.stock.core.domain.hedge.model

/**
 * 估算維持率（2026-12-17，只當參考）：用最後一次輸入的權益總值，加上之後 App 算出來的損益變化與淨入金，
 * 推算現在的權益總值。可出金與參考動作用維持率那行（輸入的權益總值 + 之後的出入金），不含損益變化，不用這個。
 *
 * @param equity 估算權益總值（元）
 * @param originalMarginTotal 用來算的原始保證金合計：目前部位 Σ 口數 × 每口原始保證金，帶不出來時用紀錄上的
 * @param pnlChange 輸入之後的損益變化（元），已扣掉 [excludedSpreadPnl]
 * @param netTransferChange 輸入之後的淨入金（元，出金是負數）
 * @param excludedSpreadPnl 輸入時還開著、之後平倉的收租價差已實現損益合計（元，2026-12-18）：已經算在輸入的數字裡，所以不加
 */
data class MaintenanceEstimate(
    val equity: Long,
    val originalMarginTotal: Long,
    val pnlChange: Long,
    val netTransferChange: Long,
    val excludedSpreadPnl: Long = 0L,
    val maintenance: Maintenance
)
