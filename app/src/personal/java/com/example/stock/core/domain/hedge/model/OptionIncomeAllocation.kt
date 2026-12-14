package com.example.stock.core.domain.hedge.model

/**
 * 收租的資金分配（卡 57，2026-12-14 決定，取代追蹤表的 50/50），由 OptionIncomeAllocationCalculator 算。
 *
 * 突破點位後賣現貨取利；取利入帳先扣這組的最大虧損當「預留金」，其餘是可用資金。
 * 結算時：虧滿由預留金付；虧一部分，剩下的預留金轉可用；沒被突破，預留金全轉可用，結算租金也直接算可用。
 * 可用資金照比例分成「可花」和「買回現貨」。
 *
 * @param takeProfitTotal 取利實收合計（元）
 * @param reserved 預留金（元）：未平倉、已取利的組，各自 min(取利, 最大虧損) 的合計
 * @param realizedTotal 已平倉淨已實現損益合計（元，含虧損）
 * @param lossBeyondReserve 超過預留金的虧損（元，≥ 0）：沒取利或取利不夠的組虧掉的部分，已經從可用資金扣掉
 * @param available 可用資金（元）= 取利實收 − 預留金 ＋ 已平倉淨已實現損益；可能是負數
 * @param spendShare 可花應得 = max(0, 可用資金) × 可花比例，四捨五入到元
 * @param buyBackShare 買回現貨應得 = max(0, 可用資金) − 可花應得
 * @param spent 累計可花紀錄
 * @param boughtBack 累計買回現貨紀錄
 * @param unallocated 還沒分出去的 = 可用資金 − 累計可花 − 累計買回
 * @param spendOwed 可花欠額 = 應得 − 累計；負數代表多花了
 * @param buyBackOwed 買回現貨欠額 = 應得 − 累計
 */
data class OptionIncomeAllocation(
    val takeProfitTotal: Long,
    val reserved: Long,
    val realizedTotal: Long,
    val lossBeyondReserve: Long,
    val available: Long,
    val spendShare: Long,
    val buyBackShare: Long,
    val spent: Long,
    val boughtBack: Long,
    val unallocated: Long,
    val spendOwed: Long,
    val buyBackOwed: Long
)
