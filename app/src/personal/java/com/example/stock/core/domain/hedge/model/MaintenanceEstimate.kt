package com.example.stock.core.domain.hedge.model

/**
 * 估算維持率（2026-12-17，只當參考）：用最後一次輸入的權益數，加上之後 App 算出來的損益變化與淨入金，
 * 推算現在的權益數。可出金與參考動作還是用輸入的權益數，不用這個。
 *
 * @param equity 估算權益數（元）
 * @param originalMarginTotal 用來算的原始保證金合計：目前部位 Σ 口數 × 每口原始保證金，帶不出來時用紀錄上的
 * @param pnlChange 輸入之後的損益變化（元）
 * @param netTransferChange 輸入之後的淨入金（元，出金是負數）
 */
data class MaintenanceEstimate(
    val equity: Long,
    val originalMarginTotal: Long,
    val pnlChange: Long,
    val netTransferChange: Long,
    val maintenance: Maintenance
)
