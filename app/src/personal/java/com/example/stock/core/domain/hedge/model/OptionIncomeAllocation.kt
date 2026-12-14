package com.example.stock.core.domain.hedge.model

/**
 * 收租的資金分配（卡 57，2026-12-14 決定，取代追蹤表的 50/50），由 OptionIncomeAllocationCalculator 算。
 *
 * 兩筆錢各用一組固定比例：
 * 1. 取利可用：突破點位後賣現貨取利，先扣這組的最大虧損當「預留金」，剩下的分「可花」和「買回現貨」（預設各 50%）。
 * 2. 結算回收：平倉後退回的預留金 ＋ 結算損益（沒被突破就是租金），分「留存」「買回現貨」「可花」（預設各 1/3）。
 *    留存是下次虧損的準備：超過預留金的虧損先從留存扣。
 * 捐款從可花的錢裡出，不照比例自動分。
 *
 * @param takeProfitTotal 取利實收合計（元）
 * @param reserved 預留金（元）：未平倉、已取利的組，各自 min(取利, 最大虧損) 的合計
 * @param takeProfitAvailable 取利可用 = 每組（取利 − 預留金）的合計
 * @param takeProfitSpend 取利可用裡的可花，四捨五入到元
 * @param takeProfitBuyBack 取利可用裡的買回現貨 = 取利可用 − 可花
 * @param settlementReturn 結算回收 = 已平倉各組 max(0, 預留金 ＋ 已實現損益) 的合計
 * @param rentKeep 結算回收裡的留存
 * @param rentBuyBack 結算回收裡的買回現貨
 * @param rentSpend 結算回收裡的可花 = 結算回收 − 留存 − 買回
 * @param lossBeyondReserve 超過預留金的虧損（元，≥ 0）= 已平倉各組 max(0, −(預留金 ＋ 已實現損益)) 的合計
 * @param lossReserveBalance 虧損準備餘額 = 留存 − 超過預留金的虧損；負數代表準備不夠，差額要從現貨取利補
 * @param spendShare 可花應得 = 取利可花 ＋ 收租可花
 * @param buyBackShare 買回現貨應得 = 取利買回 ＋ 收租買回
 * @param spent 累計可花紀錄（不含捐款）
 * @param donatedTotal 累計捐款（從可花出）
 * @param boughtBack 累計買回現貨紀錄
 * @param spendOwed 可花欠額 = 應得 − 已花 − 已捐；負數代表多花了
 * @param buyBackOwed 買回現貨欠額 = 應得 − 已買回
 * @param donation 今年的捐款進度
 */
data class OptionIncomeAllocation(
    val takeProfitTotal: Long,
    val reserved: Long,
    val takeProfitAvailable: Long,
    val takeProfitSpend: Long,
    val takeProfitBuyBack: Long,
    val settlementReturn: Long,
    val rentKeep: Long,
    val rentBuyBack: Long,
    val rentSpend: Long,
    val lossBeyondReserve: Long,
    val lossReserveBalance: Long,
    val spendShare: Long,
    val buyBackShare: Long,
    val spent: Long,
    val donatedTotal: Long,
    val boughtBack: Long,
    val spendOwed: Long,
    val buyBackOwed: Long,
    val donation: OptionDonationProgress
)
