package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 維持率紀錄（避險功能架構 5.6）。維持率不存，用 MaintenanceEvaluator 算。
 *
 * @param equity 權益總值（元）：抄期貨商的權益總值 = 權益數＋未沖銷選擇權市值（2026-12-18 起；欄位名沿用 equity）
 * @param originalMarginTotal 原始保證金合計（元）
 * @param futuresPnlAtRecord 輸入這筆時 App 算的期貨累計損益（元，v23，2026-12-17）：
 *        全部期貨部位（未平倉未實現＋已平倉已實現）加上已平倉收租價差的已實現損益。
 *        估算維持率用「現在 − 這個值」推算權益數變了多少；舊紀錄或當時有部位無法計算時是 null
 * @param netTransfersAtRecord 輸入這筆時的期貨淨入金（入金 − 出金，元，v23）；舊紀錄是 null
 * @param transferIdsAtRecord 輸入這筆時已經記在 App 裡的期貨出入金 id（v37，2026-12-23）。這些已經算在輸入的權益總值裡；
 *        之後才記的，維持率會直接加減（見 MarginTransferCalculator）。null = v37 以前的紀錄，改用 [netTransfersAtRecord] 相減
 * @param openSpreadIdsAtRecord 輸入這筆時還開著的收租價差 id（v28，2026-12-18）。這些價差已經算在輸入的權益總值裡，
 *        之後平倉時估算不再加它們的已實現損益。null = v28 以前的紀錄，改用日期推斷（見 MaintenanceEstimateCalculator）
 */
data class MarginRecord(
    val id: Long = 0L,
    val date: LocalDate,
    val equity: Long,
    val originalMarginTotal: Long,
    val note: String = "",
    val futuresPnlAtRecord: Long? = null,
    val netTransfersAtRecord: Long? = null,
    val openSpreadIdsAtRecord: Set<Long>? = null,
    val transferIdsAtRecord: Set<Long>? = null
)
